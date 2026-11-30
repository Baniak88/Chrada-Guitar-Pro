#!/usr/bin/env python3
"""Build the CC0 Shinyguitar archtop bank with three dynamics and two takes."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
from pathlib import Path
import re
import struct
import subprocess
from urllib.parse import quote
from urllib.error import URLError
from urllib.request import urlopen
from time import sleep

REPO = "sfzinstruments/karoryfer.shinyguitar"
REV = "57243cca85277dbcc120ce17c6178032f93c80f3"
RATE = 24000
PITCHES = dict(c=0, d=2, e=4, f=5, g=7, a=9, b=11)


def fetch(uri):
    for attempt in range(3):
        try:
            with urlopen(uri, timeout=18) as reply:
                return reply.read()
        except (TimeoutError, URLError):
            if attempt == 2:
                raise
            sleep(attempt + 1)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parents[1] / "app/src/main/assets")
    args = parser.parse_args()
    source = f"https://github.com/{REPO}/tree/{REV}"
    raw = f"https://raw.githubusercontent.com/{REPO}/{REV}"
    tree = json.loads(fetch(f"https://api.github.com/repos/{REPO}/git/trees/{REV}?recursive=1"))
    blobs = {item["path"]: item["sha"] for item in tree["tree"] if item["type"] == "blob"}

    def verified(path):
        data = fetch(f"{raw}/{quote(path)}")
        assert hashlib.sha1(f"blob {len(data)}\0".encode() + data).hexdigest() == blobs[path]
        return data

    license_data = verified("LICENSE")
    assert b"CC0 1.0 Universal" in license_data
    entries = []
    for path in blobs:
        match = re.fullmatch(r"Samples/electric/([a-g])([#sb]?)([2-6])_vl([1-4])_rr([12])_2\.wav", path)
        if match and match[4] in ("1", "2", "4"):
            note = PITCHES[match[1]] + (-1 if match[2] == "b" else bool(match[2])) + (int(match[3]) + 1) * 12
            if not 40 <= note <= 84:
                continue
            entries.append((note, {"1":0, "2":1, "4":2}[match[4]], int(match[5]) - 1, path))
    entries.sort()
    assert len(entries) >= 36

    def convert(item):
        note, layer, take, path = item
        data = verified(path)
        pcm = subprocess.run(
            ["ffmpeg", "-v", "error", "-i", "pipe:0", "-ac", "1", "-ar", str(RATE),
             "-t", "2.4", "-af", "afade=t=out:st=2.3:d=0.1", "-f", "s16le", "pipe:1"],
            input=data, stdout=subprocess.PIPE, check=True,
        ).stdout
        assert pcm and len(pcm) % 2 == 0
        return pcm, dict(string=0, note=note, velocity_layer=layer+1, round_robin=take+1,
                         articulation="sustain", sample_count=len(pcm)//2, source=path,
                         source_sha256=hashlib.sha256(data).hexdigest(), pcm_sha256=hashlib.sha256(pcm).hexdigest())

    bank = bytearray(struct.pack("<4sII", b"CGS1", RATE, len(entries)))
    manifest = []
    with ThreadPoolExecutor(max_workers=6) as pool:
        for pcm, item in pool.map(convert, entries):
            bank += struct.pack("<BBBBI", 0, item["note"], item["velocity_layer"] - 1,
                                item["round_robin"] - 1, item["sample_count"])
            bank += pcm
            manifest.append(item)
    digest = hashlib.sha256(bank).hexdigest()
    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / "archtop.cgs").write_bytes(bank)
    (args.output / "archtop-license.txt").write_bytes(license_data)
    (args.output / "archtop-manifest.json").write_text(json.dumps(dict(
        source=source, author="D. Smolken / Karoryfer Samples", license="CC0-1.0", sample_rate=RATE,
        bank_sha256=digest, samples=manifest), indent=2) + "\n")
    print(f"{len(entries)} archtop samples, {len(bank)} bytes, SHA256 {digest}")


if __name__ == "__main__":
    main()
