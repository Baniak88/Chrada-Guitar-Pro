#!/usr/bin/env python3
"""Prepare root-key selections from three pinned, CC0 FreePats sound banks."""
import argparse
import concurrent.futures
import hashlib
import json
from pathlib import Path
import re
import struct
import subprocess
from urllib.parse import quote
from urllib.request import urlopen

RATE = 24000
BANKS = (
    ("electric", "electric-guitar-FSBS-clean", "192cf0d9bf2c4ba6ead8e3524ba3f78818e4fe91",
     "EGuitarFSBS-clean bridge small 20260807.sfz", "FreePats"),
    ("electric-jazz", "electric-guitar-FSBS-jazz", "9a5430a220725ee26f272f62de1381de8da982ed",
     "EGuitarFSBS-jazz bridge small 20260807.sfz", "FreePats"),
    ("bass", "electric-bass-YR", "8dcb7ea9116f417273ef8c030d15e7b3aa654301",
     "FingerBassYR 20190930.sfz", "Andrea Biasior and FreePats"),
)


def fetch(uri):
    with urlopen(uri, timeout=45) as reply:
        return reply.read()


def build(output, kind, repository, revision, mapping, author):
    origin = f"https://github.com/freepats/{repository}/tree/{revision}"
    raw = f"https://raw.githubusercontent.com/freepats/{repository}/{revision}"
    tree = json.loads(fetch(f"https://api.github.com/repos/freepats/{repository}/git/trees/{revision}?recursive=1"))
    blobs = {item["path"]: item["sha"] for item in tree["tree"] if item["type"] == "blob"}

    def verified(path):
        data = fetch(f"{raw}/{quote(path)}")
        identity = hashlib.sha1(f"blob {len(data)}\0".encode() + data).hexdigest()
        if identity != blobs[path]:
            raise ValueError(f"Pinned blob mismatch for {path}")
        return data

    license_data = verified("LICENSE.txt")
    if b"CC0 1.0 Universal" not in license_data:
        raise ValueError(f"Unexpected license for {repository}")
    sfz = verified(mapping).decode()
    items = []
    for region in sfz.split("<region>")[1:]:
        note = re.search(r"(?:pitch_keycenter|\bkey)=(\d+)", region)
        sample = re.search(r"sample=([^\r\n]+)", region)
        if note and sample:
            items.append((int(note[1]), sample[1].strip()))
    if len(items) < 8:
        raise ValueError(f"Too few mapped roots for {repository}")

    def convert(item):
        note, path = item
        source = verified(path)
        pcm = subprocess.run(
            ["ffmpeg", "-v", "error", "-i", "pipe:0", "-ac", "1", "-ar", str(RATE),
             "-t", "3", "-af", "afade=t=out:st=2.9:d=0.1", "-f", "s16le", "pipe:1"],
            input=source, stdout=subprocess.PIPE, check=True,
        ).stdout
        if not pcm or len(pcm) % 2:
            raise ValueError(f"Invalid PCM for {path}")
        return pcm, dict(string=0, note=note, velocity_layer=1, articulation="sustain",
                         sample_count=len(pcm)//2, source=path, source_sha256=hashlib.sha256(source).hexdigest(),
                         pcm_sha256=hashlib.sha256(pcm).hexdigest())

    bank = bytearray(struct.pack("<4sII", b"CGS1", RATE, len(items)))
    manifest = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        for pcm, entry in pool.map(convert, items):
            bank += struct.pack("<BBBBI", 0, entry["note"], 0, 0, entry["sample_count"])
            bank += pcm
            manifest.append(entry)
    digest = hashlib.sha256(bank).hexdigest()
    (output / f"{kind}.cgs").write_bytes(bank)
    (output / f"{kind}-license.txt").write_bytes(license_data)
    (output / f"{kind}-manifest.json").write_text(json.dumps(dict(
        source=origin, author=author, license="CC0-1.0", sample_rate=RATE,
        bank_sha256=digest, samples=manifest,
    ), indent=2) + "\n")
    print(f"{kind}: {len(items)} samples, {len(bank)} bytes, SHA256 {digest}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parents[1] / "app/src/main/assets")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    for bank in BANKS:
        build(args.output, *bank)


if __name__ == "__main__":
    main()
