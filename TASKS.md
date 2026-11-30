# Implementation roadmap
- [x] Inspect repository, initialize Gradle wrapper and native Android project, CI and tests.
- [ ] Implement audio engine, JNI, playable fretboard, touch event tests, initial licensed instrument.
- [ ] Implement all instruments, articulation and original graphics; verify asset licences.
- [ ] Build chord/scale/tuning generator and validate 2500+ distinct voicings.
- [ ] Build lesson engine and author 150 lessons/200 exercises with content validation.
- [x] Produce 100 original/licensed backing tracks and player.
- [x] Implement 15 DSP effects and 50 presets with parameter and audio tests.
- [ ] Implement tuner, metronome, MIDI, recording, WAV export and tab import.
- [ ] Add PL/EN localization, accessibility, offline packs and tablet layouts.
- [ ] Run CI, emulator and real-device tests; measure latency, document failures; publish debug APK and checksum.
Each stage must compile and include tests. Keep checkboxes truthful; update README with build and installation steps. No release claim until all acceptance criteria are verified.

## Implementation status

- [x] Android application and Gradle wrapper configured with Android 16 target, Android 8 minimum, three ABIs, Compose, NDK, and Oboe. GitHub Actions builds and publishes a debug APK and SHA-256 when its build job succeeds.
- [x] Original 100-track backing catalog, independent volume, filters, looping, and manifest/hash verification.
- [x] 15 DSP effects and 50 distinct presets with adjustable amounts and bypass. Host tests detect finite, changed output for each effect at 44.1, 48, and 96 kHz.
- [x] 23 named tunings and 32 scales. JVM tests check 2,500+ distinct E-standard chord shapes for valid pitch classes, no more than four stopped strings, and bounded fret span. Guitarist review of muting and fingering comfort remains open.
- [x] Tuner and metronome, virtual note-event recording and replay, WAV and MIDI export, bounded six-line ASCII tab import, and Android MIDI input/output UI. JVM tests cover pitch estimation, file structure, tab parsing, and MIDI parsing.
- [x] 20 original bilingual lessons and 40 unique scored exercises with tab, tempo, count-in, feedback, and Room progress.

## Remaining release work

- [ ] Expand the curriculum to 150 substantive lessons and 200 original exercises. Advanced technique training and curriculum review remain open.
- [ ] Complete exact instrument coverage. The hollow-body archtop has a dedicated licensed bank. The clean and jazz electric recordings come from the same sampled guitar. Dedicated SG-, LP-, and TL-style recordings and dedicated seven- and twelve-string multisamples remain missing. See `ASSETS.md` for the implemented banks.
- [ ] Verify guitar articulation and playing feel by instrument. The app applies sample-based palm mute, slide, hammer-on and pull-off, a preset whole-step bend, and vibrato. Velocity-zone and sample coverage differ by bank.
- [ ] Finish localization of music terminology and device accessibility checks. The core content is already bundled for offline use.
- [ ] Validate microphone tuning on instruments, USB/Bluetooth MIDI with peripherals, audio focus and route changes, touch-to-audio latency, dropouts under load, background/foreground, rotation, and memory pressure on physical devices. The cloud executor has no physical Android device or KVM.
- [ ] Complete release signing and distribution after physical-device and content gates pass.

## Verification notes

Native mixer and asset checks ran locally, as did JVM unit tests and Android APK assembly. The pipeline also builds an instrumentation APK and has a GitHub-hosted Android emulator job for instrumented smoke tests. A debug APK is available for testing. The real-device target under 20 ms is a release gate and has no measured result yet.
