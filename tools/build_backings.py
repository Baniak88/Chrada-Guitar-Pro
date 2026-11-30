#!/usr/bin/env python3
"""Render the original backing arrangements from the bundled CC0 guitar/bass and VCSL drums."""
import argparse
import concurrent.futures
import hashlib
import json
from pathlib import Path
import struct
import subprocess

import numpy as np

ROOT = Path(__file__).resolve().parents[1]
RATE = 24000
PITCHES = ("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B")
QUALITIES = {
    "major": (0, 4, 7), "minor": (0, 3, 7), "power": (0, 7, 12),
    "7": (0, 4, 7, 10), "maj7": (0, 4, 7, 11), "m7": (0, 3, 7, 10),
    "m7b5": (0, 3, 6, 10), "sus": (0, 5, 7), "add9": (0, 4, 7, 14),
}
# Tonic, displayed mode, and each bar's pair of root offset and chord quality.
PROGRESSIONS = (
    ("Copper Blues", "Miedziany blues", 4, "blues", ((0,"7"),(5,"7"),(0,"7"),(0,"7"),
        (5,"7"),(5,"7"),(0,"7"),(0,"7"),(7,"7"),(5,"7"),(0,"7"),(7,"7"))),
    ("Harbour Lights", "Światła portu", 9, "minor", ((0,"minor"),(8,"major"),(3,"major"),(10,"sus"),
        (0,"m7"),(5,"minor"),(7,"7"),(0,"minor"))),
    ("Northbound", "Na północ", 2, "Dorian", ((0,"m7"),(5,"7"),(0,"m7"),(10,"maj7"),
        (3,"maj7"),(5,"7"),(7,"m7"),(0,"m7"))),
    ("After the Rain", "Po deszczu", 0, "major", ((0,"maj7"),(9,"m7"),(2,"m7"),(7,"7"),
        (5,"maj7"),(4,"m7"),(2,"m7"),(7,"7"))),
    ("Field Road", "Polna droga", 7, "major", ((0,"major"),(5,"add9"),(0,"major"),(7,"sus"),
        (9,"minor"),(5,"major"),(7,"major"),(0,"add9"))),
    ("Red Courtyard", "Czerwony dziedziniec", 9, "minor", ((0,"minor"),(10,"major"),(8,"major"),(7,"major"),
        (5,"minor"),(8,"maj7"),(10,"major"),(7,"7"))),
    ("Relay", "Sztafeta", 4, "minor", ((0,"power"),(3,"power"),(5,"power"),(0,"power"),
        (8,"power"),(5,"power"),(10,"power"),(7,"power"))),
    ("Glass Roof", "Szklany dach", 5, "Lydian", ((0,"maj7"),(2,"major"),(0,"add9"),(7,"maj7"),
        (4,"m7"),(2,"major"),(7,"maj7"),(0,"maj7"))),
    ("Wide River", "Szeroka rzeka", 2, "Mixolydian", ((0,"major"),(10,"add9"),(5,"major"),(0,"sus"),
        (7,"minor"),(5,"major"),(10,"major"),(0,"major"))),
    ("Night Shift", "Nocna zmiana", 11, "minor", ((0,"m7"),(5,"m7"),(2,"m7b5"),(7,"7"),
        (0,"m7"),(8,"maj7"),(2,"m7b5"),(7,"7"))),
)
# Meter, pulse, kick/snare patterns, cymbal spacing, bass motion, and guitar comping.
GROOVES = (
    ("Pocket", "Równy puls", 4, 92, (0,2.5), (1,3), .5, ((0,0),(2,7),(3.5,0)), (0,1.5,3)),
    ("Half Time", "Półtempo", 4, 76, (0,1.5), (2,), .5, ((0,0),(2.5,7)), (0,2.5)),
    ("Shuffle", "Shuffle", 4, 104, (0,2,2.67), (1,3), .667, ((0,0),(1,7),(2,9),(3,7)), (0,1.67,2.67,3.67)),
    ("Straight Eighths", "Proste ósemki", 4, 118, (0,2,3.5), (1,3), .5, ((0,0),(1.5,0),(2,7),(3.5,12)), (.5,1.5,2.5,3.5)),
    ("Waltz", "Walc", 3, 82, (0,), (2,), 1, ((0,0),(2,7)), (1,2)),
    ("Walking", "Walking", 4, 124, (0,2), (1,3), 1, ((0,0),(1,7),(2,12),(3,7)), (0,1,2,3)),
    ("Sparse", "Oszczędny rytm", 4, 64, (0,), (2,), 1, ((0,0),(3.5,7)), (0,3)),
    ("Syncopated", "Synkopa", 4, 108, (0,1.75,2.5), (1,3), .5, ((0,0),(.75,12),(2,7),(2.75,0)), (.75,1.5,2.75,3.5)),
    ("Six Eight", "Sześć ósmych", 6, 152, (0,3.5), (3,), 1, ((0,0),(3,7),(5,12)), (0,2,3,5)),
    ("Driving", "Mocny puls", 4, 140, (0,1,2,3), (1,3), .5, ((0,0),(.5,0),(1,0),(2,7),(2.5,7),(3.5,0)), (0,1,2.5,3)),
)


def bank_samples(path):
    content = path.read_bytes()
    _, rate, count = struct.unpack_from("<4sII", content)
    assert rate == RATE
    output = {}
    start = 12
    for _ in range(count):
        string, note, layer, _, size = struct.unpack_from("<BBBBI", content, start)
        start += 8
        output[string, note, layer] = np.frombuffer(content, dtype="<i2", count=size, offset=start).astype("float32") / 32768
        start += size * 2
    return output


def decode_drum(path):
    pcm = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-ar", str(RATE),
                          "-ac", "1", "-f", "f32le", "pipe:1"], stdout=subprocess.PIPE, check=True).stdout
    samples = np.frombuffer(pcm, dtype="<f4")
    return samples / max(np.max(np.abs(samples)), .01)


def timbre(bank, note, seconds, layer=None):
    root = min((key for key in bank if layer is None or key[2] == layer),
               key=lambda key: abs(key[1] - note))
    src = bank[root]
    step = 2 ** ((note - root[1]) / 12)
    frames = min(round(seconds * RATE), int((src.size - 2) / step))
    idx = np.arange(frames) * step
    signal = np.interp(idx, np.arange(src.size), src).astype("float32")
    peak = np.max(np.abs(signal))
    signal *= 1 / max(peak, .07)
    fade = min(800, frames // 4)
    signal[-fade:] *= np.linspace(1, 0, fade)
    return signal


def render(output, arrangement, drums, bass, guitar):
    progression_id, groove_id = arrangement
    name, polish, tonic, mode, chords = PROGRESSIONS[progression_id]
    groove, groove_pl, meter, bpm, kick, snare, hat, bass_pattern, comp = GROOVES[groove_id]
    bpm += (progression_id % 5 - 2) * 2
    beat = RATE * 60 / bpm
    frames = round(len(chords) * meter * beat)
    mix = np.zeros(frames, dtype="float32")
    def add(position, wi, signal):
        offset = round(position) % frames
        count = min(signal.size, frames - offset)
        mix[offset:offset+count] += wi * signal[:count]
        if count < signal.size:
            mix[:signal.size-count] += wi * signal[count:]

    note_cache = {}
    def sound(source, pitch, seconds, layer=None):
        key = (source, pitch, seconds, layer)
        if key not in note_cache:
            note_cache[key] = timbre(bass if source == "bass" else guitar, pitch, seconds, layer)
        return note_cache[key]

    for bar, (distance, quality) in enumerate(chords):
        start = meter * beat * bar
        root = 36 + (tonic + distance) % 12
        chord = QUALITIES[quality]
        for index, time in enumerate(kick):
            add(start + beat*time, .30 if index == 0 else .23, drums[0])
        for time in snare:
            add(start + beat*time, .18, drums[1])
        hats = ((0,1/3) if groove == "Shuffle" else (0,))
        for pulse in np.arange(0, meter, 1 if groove == "Shuffle" else hat):
            add(start + beat*pulse, .066 if pulse % 1 == 0 else .038, drums[2][:int(.16 * RATE)])
            for split in hats[1:]:
                add(start + beat*(pulse + 1 - split), .041, drums[2][:int(.16 * RATE)])
        for time, offset in bass_pattern:
            add(start + beat*time, .24, sound("bass", root + offset - 12, .51 if groove_id in (3,7,9) else .83))
        for attack, time in enumerate(comp):
            tones = chord if (attack + groove_id) % 3 != 1 else chord[1:]
            for index, semitone in enumerate(tones):
                late = index * (0.012 if attack % 2 == 0 else .007) * RATE
                add(start + beat*time + late, .105 if index == 0 else .081,
                    sound("guitar", root + 12 + semitone, .46 if groove_id in (3,7,9) else 1.06, 1))

    mix = np.tanh(mix * 1.35) * .89
    file = f"jam_{progression_id:02}_{groove_id:02}.ogg"
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1",
                    "-i", "pipe:0", "-c:a", "libvorbis", "-q:a", "3", str(output / file)],
                   input=mix.tobytes(), check=True)
    return dict(file=file, title=f"{name} · {groove}", title_pl=f"{polish} · {groove_pl}", bpm=bpm,
                key=PITCHES[tonic], mode=mode, bars=len(chords), beats_per_bar=meter,
                seconds=round(frames / RATE, 3), chord_progression=chords,
                sha256=hashlib.sha256((output / file).read_bytes()).hexdigest())


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--bank-dir", type=Path, default=ROOT / "app/src/main/assets")
    parser.add_argument("--drums", type=Path, required=True)
    parser.add_argument("--output", type=Path, default=ROOT / "app/src/main/assets/backing")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    drums = [decode_drum(args.drums / f"{name}.wav") for name in ("kick", "snare", "hat")]
    bass = bank_samples(args.bank_dir / "bass.cgs")
    guitar = bank_samples(args.bank_dir / "steel.cgs")
    arrangements = [(p, g) for p in range(len(PROGRESSIONS)) for g in range(len(GROOVES))]
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        tracks = list(pool.map(lambda piece: render(args.output, piece, drums, bass, guitar), arrangements))
    assert len(tracks) == len({track["sha256"] for track in tracks}) == 100
    (args.output / "catalog.json").write_text(json.dumps({"version": 1, "tracks": tracks}, ensure_ascii=False, indent=2)+"\n")
    print(f"Rendered and hashed {len(tracks)} arrangements")


if __name__ == "__main__":
    main()
