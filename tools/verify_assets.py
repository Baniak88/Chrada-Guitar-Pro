#!/usr/bin/env python3
"""Verify bundled instrument and backing content without network access."""
import hashlib
from pathlib import Path
import json
import struct

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"


def digest(data):
    return hashlib.sha256(data).hexdigest()


def verify_bank(file):
    manifest = json.loads(file.with_name(f"{file.stem}-manifest.json").read_text())
    assert manifest["license"] == "CC0-1.0"
    assert file.with_name(f"{file.stem}-license.txt").is_file()
    data = file.read_bytes()
    assert manifest["bank_sha256"] == digest(data)
    magic, rate, count = struct.unpack_from("<4sII", data)
    assert magic == b"CGS1" and rate == manifest["sample_rate"] and count == len(manifest["samples"])
    position = 12
    for sample in manifest["samples"]:
        string, note, layer, take, size = struct.unpack_from("<BBBBI", data, position)
        assert (string, note, layer + 1, size) == (sample["string"], sample["note"],
                                                   sample["velocity_layer"], sample["sample_count"])
        assert take + 1 == sample.get("round_robin", 1)
        position += 8
        assert digest(data[position:position + size * 2]) == sample["pcm_sha256"]
        position += size * 2
    assert position == len(data)
    return count


def main():
    banks = list(ASSETS.glob("*.cgs"))
    assert len(banks) == 6
    count = sum(verify_bank(file) for file in banks)
    backing = ASSETS / "backing"
    catalog = json.loads((backing / "catalog.json").read_text())
    assert catalog["version"] == 1
    tracks = catalog["tracks"]
    assert len(tracks) == len({t["file"] for t in tracks}) == len({t["sha256"] for t in tracks}) == 100
    assert len({t["title"] for t in tracks}) == len({t["title_pl"] for t in tracks}) == 100
    assert {t["file"] for t in tracks} == {f.name for f in backing.glob("*.ogg")}
    for track in tracks:
        data = (backing / track["file"]).read_bytes()
        assert data.startswith(b"OggS") and track["sha256"] == digest(data)
        assert len(track["chord_progression"]) == track["bars"] and track["beats_per_bar"] in (3, 4, 6)
        assert abs(60 / track["bpm"] * track["beats_per_bar"] * track["bars"] - track["seconds"]) < .01
    print(f"Verified {count} instrument samples across {len(banks)} banks and {len(tracks)} backing tracks")


if __name__ == "__main__":
    main()
