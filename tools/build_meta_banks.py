#!/usr/bin/env python3
"""Build the pinned CC0 Meta steel and nylon sample banks using Python 3 and ffmpeg."""
import argparse
import concurrent.futures
import hashlib
import json
from pathlib import Path
import re
import struct
import subprocess
from urllib.request import urlopen

REVISION = "514c926efecdb3c7812bf00eedf8e5c8d61dd681"
BASE = f"https://raw.githubusercontent.com/facebookincubator/Meta-open-sound/{REVISION}/systems/instruments"
ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
SAMPLE_RATE = 24000
STRINGS = ("LowE", "A", "D", "G", "B", "HighE")


def fetch(base, path):
    with urlopen(f"{base}/{path}", timeout=45) as reply:
        return reply.read()


def sha(data):
    return hashlib.sha256(data).hexdigest()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("kind", choices=("steel", "nylon"), nargs="?", default="steel")
    parser.add_argument("--output", type=Path, default=ASSETS)
    args = parser.parse_args()
    kind = args.kind
    directory = f"meta-{kind}-guitar"
    base = f"{BASE}/{directory}"
    mapping_name = f"{directory}.sfz"
    hashes = dict(line.split("  ")[::-1] for line in fetch(base, "SHA256SUMS").decode().splitlines())
    mapping = fetch(base, mapping_name)
    license_text = fetch(base, "LICENSE")
    for path, data in (("LICENSE", license_text), (mapping_name, mapping)):
        if sha(data) != hashes[path]:
            raise ValueError(f"Checksum mismatch for {path}")
    source = {}
    for note, name, layer in re.findall(
        r"key=(\d+) sample=(INSGuitar(?:Steel|Nylon)_String\w+?_Vel0([123])(?:Finger|Pick)?_\w+\.ogg)",
        mapping.decode(),
    ):
        string = STRINGS.index(name.split("_")[1].removeprefix("String"))
        source[string, int(note), int(layer) - 1] = f"ogg/{name}"
    keys = []
    for string in range(6):
        roots = sorted(note for s, note, layer in source if s == string and layer == 0)
        chosen = sorted(set(roots[::3] + roots[-1:]))
        keys.extend((string, note, layer) for note in chosen for layer in range(3))

    def convert(key):
        path = source[key]
        data = fetch(base, path)
        if sha(data) != hashes[path]:
            raise ValueError(f"Checksum mismatch for {path}")
        pcm = subprocess.run(
            ["ffmpeg", "-v", "error", "-i", "pipe:0", "-map", "0:a:0", "-ac", "1",
             "-ar", str(SAMPLE_RATE), "-t", "3", "-af", "afade=t=out:st=2.9:d=0.1",
             "-f", "s16le", "pipe:1"], input=data, stdout=subprocess.PIPE, check=True,
        ).stdout
        if not pcm or len(pcm) % 2:
            raise ValueError(f"Invalid PCM for {path}")
        return pcm, dict(string=key[0], note=key[1], velocity_layer=key[2] + 1,
                         articulation="sustain", sample_count=len(pcm) // 2, source=path,
                         source_sha256=hashes[path], pcm_sha256=sha(pcm))

    bank = bytearray(struct.pack("<4sII", b"CGS1", SAMPLE_RATE, len(keys)))
    manifest = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
        for pcm, item in pool.map(convert, keys):
            bank += struct.pack("<BBBBI", item["string"], item["note"],
                                item["velocity_layer"] - 1, 0, item["sample_count"])
            bank += pcm
            manifest.append(item)

    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / f"{kind}.cgs").write_bytes(bank)
    (args.output / f"{kind}-license.txt").write_bytes(license_text)
    (args.output / f"{kind}-manifest.json").write_text(json.dumps(dict(
        source=base, author="Meta Open Sound", license="CC0-1.0", sample_rate=SAMPLE_RATE,
        bank_sha256=sha(bank), samples=manifest,
    ), indent=2) + "\n")
    print(f"{len(keys)} samples, {len(bank)} bytes, SHA256 {sha(bank)}")


if __name__ == "__main__":
    main()
