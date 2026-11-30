# Product specification
Native Android 8+ phone/tablet app, landscape-first with usable portrait layouts, PL/EN, no ads or subscription. Original visual identity, inspired by guitar simulator functionality.
## Features and acceptance
- Interactive six-string fretboard, 22/24 frets, multitouch, independent held notes, strumming both directions, chord/solo/free play, left-handed mode, zoom and fret navigation. Seven-string, twelve-string and bass modes use correct string counts.
- Ten instruments: steel acoustic, nylon classical, SG-style, LP-style, ST-style, TL-style, hollow-body, seven-string, twelve-string and bass. Original graphics and licensed multisamples; velocity layers, round robin, sustain/release, mute, bend, vibrato, slide, hammer-on and pull-off.
- Chord library: 2500+ validated distinct playable voicings, diagrams, fingering, search, favourites, alternate positions; 30+ scales and 20+ named tunings with correct pitches.
- Learning: 150 substantive original lessons and 200 exercises, from basic chords to advanced technique, tab, timing, adjustable tempo, feedback, progress and replay. No duplicated filler.
- 100 original or appropriately licensed backing tracks with tempo/key filters, looping and independent volume.
- 15 effects including overdrive, distortion, fuzz, compressor, EQ, noise gate, chorus, flanger, phaser, tremolo, delay, reverb, wah, amp and cabinet simulation; 50 useful presets. Bypass and adjustable parameters.
- Chromatic microphone tuner with permission handling, metronome, recording and playback, WAV and MIDI export, text tab import, external MIDI input/output where supported.
- Offline core assets bundled or installed as optional offline packs; accessible navigation, saved preferences, no unnecessary permissions.
## Quality gates
Every feature must work end to end, all content counts must be verified by automated checks; validate chord pitches and fingering feasibility. Measure touch-to-audio latency on real devices (target under 20 ms where hardware supports it, report actual values), check audio dropouts and polyphony, rotation, background/foreground, audio focus, Bluetooth limitations, low memory. No proprietary assets without permission. Do not label release complete until gates pass.