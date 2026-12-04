# Implementation roadmap
- [x] Inspect repository, initialize Gradle wrapper and native Android project, CI and tests.
- [x] Implement audio engine, JNI, playable fretboard, touch event tests, initial licensed instrument.
- [ ] Implement all instruments, articulation and original graphics; verify asset licences.
- [ ] Build chord/scale/tuning generator and validate 2500+ distinct voicings.
- [ ] Build lesson engine and author 150 lessons/200 exercises with content validation.
- [x] Produce 100 original/licensed backing tracks and player.
- [x] Implement 15 DSP effects and 50 presets with parameter and audio tests.
- [x] Implement tuner, metronome, MIDI, recording, WAV export and tab import.
- [ ] Add PL/EN localization, accessibility, offline packs and tablet layouts.
- [ ] Run CI, emulator and real-device tests; measure latency, document failures; publish debug APK and checksum.
Each stage must compile and include tests. Keep checkboxes truthful; update README with build and installation steps. No release claim until all acceptance criteria are verified.

## Implementation status

- [x] Android application and Gradle wrapper configured with Android 16 target, Android 8 minimum, three ABIs, Compose, NDK, and Oboe. GitHub Actions builds and publishes a debug APK and SHA-256 when its build job succeeds.
- [x] Original 100-track backing catalog, independent volume, filters, looping, and manifest/hash verification.
- [x] 20 DSP effects (the 15 required plus octave up, ring modulator, bitcrusher, pitch vibrato, and tone) and 60 distinct presets with adjustable amounts and bypass. Host tests detect finite, changed output for each effect at 44.1, 48, and 96 kHz.
- [x] 23 named tunings and 32 scales. JVM tests check 51,672 distinct E-standard chord shapes for valid pitch classes, no more than four stopped strings, and bounded fret span. Guitarist review of muting and fingering comfort remains open.
- [x] Tuner and metronome, virtual note-event recording and replay, WAV and MIDI export, bounded six-line ASCII tab import, and Android MIDI input/output UI. JVM tests cover pitch estimation, file structure, tab parsing, and MIDI parsing.
- [x] 20 original bilingual lessons and 40 unique scored exercises with tab, tempo, count-in, feedback, and Room progress.

- [x] Refresh the portrait and landscape layouts with a fretboard-first Play screen, consolidated instrument setup, a two-column chord browser on wide screens, grouped controls on the practice and utility screens, and a persistent Stop control during backing playback.
- [x] Simplify navigation to five sections (bottom bar in portrait, side rail in landscape) with Scales, Effects, Tools and instrument settings under More and Back support. Replace drop-downs and sliders on Play with segmented modes, technique chips, side arrows and zoom buttons; chord selection uses root/type chips; tools show one at a time; a mini player with Stop appears on every screen during backing playback.
- [x] Full-screen stage for Play with an original realistic fretboard, a draggable neck overview, an editable chord panel, and play options: capo, note names, let ring, haptics, note buttons, and an in-app language switch (System, English, Polski).
- [x] Zoom: −/+ buttons and a "Choose zoom level" slider dialog show from 4 frets up to the whole neck on Play and Scales. The zoom on Play is remembered.
- [x] Effects sound quality: 4x oversampled drive stages with biquad tone shaping, a Freeverb-style reverb, damped delay repeats, parameter smoothing, Hermite sample interpolation, and a soft output limiter. In the native test signal, distortion aliasing fell from about −31 dB to −82 dB.

## Remaining release work

- [ ] Expand the curriculum to 150 substantive lessons and 200 original exercises. Advanced technique training and curriculum review remain open.
- [ ] Complete exact instrument coverage. The hollow-body archtop has a dedicated licensed bank. The clean and jazz electric recordings come from the same sampled guitar. Model-specific SG-, LP-, ST-, and TL-style coverage and dedicated seven- and twelve-string multisamples remain missing. See `ASSETS.md` for the implemented banks.
- [ ] Verify guitar articulation and playing feel by instrument. The app applies sample-based palm mute, slide, hammer-on and pull-off, a preset whole-step bend, and vibrato. Velocity-zone and sample coverage differ by bank.
- [ ] Finish localization of music terminology and device accessibility checks. The core content is already bundled for offline use.
- [ ] Validate microphone tuning on instruments, USB/Bluetooth MIDI with peripherals, audio focus and route changes, touch-to-audio latency, dropouts under load, background/foreground, rotation, and memory pressure on physical devices. The cloud executor has no physical Android device or KVM.
- [x] Release build type, version 1.3, and a tag-triggered release workflow that signs from repository secrets or drafts an unsigned APK. Versions 1.2 and later are signed with the project release key, which is kept outside the repository.
- [ ] Store distribution after physical-device and content gates pass.

## Verification notes

At source revision `6d9f75c`, 13 JVM tests, native mixer tests, asset manifest checks, Android lint, and APK assembly passed. The asset checks covered 410 recorded instrument samples across six banks and all 100 bundled Ogg tracks. Android SDK tools verified the APK signature and 16 KiB alignment.

Both jobs passed in the [GitHub Actions run](https://github.com/Baniak88/Chrada-Guitar-Pro/actions/runs/46516912003). The API 35 x86_64 emulator passed two smoke tests for launch, guitar and chord interaction, bundled backing access, and native clip rendering. The [APK artifact](https://github.com/Baniak88/Chrada-Guitar-Pro/actions/runs/46516912003/artifacts/15424529722) contains the signed debug APK and its SHA-256. No physical Android device was attached. The real-device touch-to-audio target under 20 ms has no measured result yet.

The UI revision at `148947e` passed lint, 13 JVM tests, and four emulator tests. The [CI run](https://github.com/Baniak88/Chrada-Guitar-Pro/actions/runs/46524025449) published the signed APK with SHA-256 and eight screenshots, including the Play screen in portrait and compact landscape.

The navigation revision at `c5ce110` passed lint, 13 JVM tests, five emulator tests on API 35, and APK signature and alignment checks in [CI run 46528698573](https://github.com/Baniak88/Chrada-Guitar-Pro/actions/runs/46528698573). CI now replaces the [`debug-latest` pre-release](https://github.com/Baniak88/Chrada-Guitar-Pro/releases/tag/debug-latest) with the debug APK, its SHA-256 and nine screenshots after each successful push build. The emulator screen is 320×640 dp, and no physical device was tested.

Version 1.2 (`versionCode` 12) is the first release build. Its APK is signed with the project release key (certificate SHA-256 `80:08:16:5D:EE:6E:18:F4:A8:6B:97:77:19:B3:20:72:C7:2F:7C:31:75:30:49:D2:B1:17:F5:AA:CB:CD:64:00`) using APK Signature Scheme v2 and v3. It is not debuggable, and its native libraries are aligned to 16 KiB. The repository secrets now let the release workflow sign and publish it on GitHub Releases.
