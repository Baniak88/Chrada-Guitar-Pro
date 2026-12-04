# Chrada Guitar Pro

Native Android guitar simulator built with Kotlin, Jetpack Compose, the Android NDK, C++, and Oboe. The core app runs offline, includes English and Polish UI resources, and requires Android 8.0 or newer. Implementation and release status are tracked in [TASKS.md](TASKS.md).

## Build and install

Use JDK 17 and install Android platform 36, build-tools 35.0.0, NDK 27.2.12479018, and CMake 3.22.1.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Each successful push build also replaces the `debug-latest` pre-release on the repository's Releases page with `chrada-guitar-pro-debug.apk`, its `.sha256` file, and emulator screenshots, so the APK can be downloaded directly on a phone. Alternatively, open the Android Actions run and download the `chrada-guitar-pro-debug` artifact. It contains `app-debug.apk` and `app-debug.apk.sha256`. Check the download from the extracted directory with `sha256sum -c app-debug.apk.sha256`. The artifact uses Android's debug signing certificate. A release signing key is separate.

## Release builds

Version 1.4 (`versionCode` 14) follows 1.2, the first non-debug release. Each push to `main` (or a `v*` tag) runs `.github/workflows/release.yml`. When no `v<versionName>` release exists yet, it runs the unit tests and release lint and then assembles the release APK. When the repository has the secrets `CHRADA_KEYSTORE_BASE64` (the base64-encoded PKCS12 keystore), `CHRADA_KEYSTORE_PASSWORD`, `CHRADA_KEY_ALIAS`, and `CHRADA_KEY_PASSWORD`, Gradle signs the APK with APK Signature Scheme v2 and v3. The workflow then verifies the signature and 16 KiB alignment and publishes `chrada-guitar-pro-<version>.apk` with its SHA-256 on the Releases page. Without those secrets it publishes nothing and attaches the unsigned APK to the workflow run as an artifact. An existing draft release for the same version is replaced by the signed release. The keystore and passwords are never committed. Keep a backup: Android installs updates only when they are signed with the same key.

A release-signed APK cannot update an installed debug build, because the signing keys differ. Uninstall the debug build first.

## Use

**Play** opens a full-screen stage. In landscape the system bars hide; swipe from an edge to show them. The toolbar opens the menu, instrument and tuning, the chord library, backing tracks, recording, effects, and play options. The strip under the toolbar is a miniature neck: tap or drag it to move the visible window, and use − and + to show more or fewer frets. The button between them shows the visible fret count and opens a "Choose zoom level" slider that goes from 4 frets up to the whole neck; the choice is remembered. Free, Solo, and Chord modes are next to the toolbar. In Chord mode a column of chord buttons appears beside the fretboard: tap a chord and swipe across the strings to strum it, long-press to remove it, and use + to add one. Plucked strings vibrate on screen.

**Play options** set the capo (0 to 12), note names on the fretboard, let ring (notes keep sounding after you lift a finger), vibration on touch, left-handed mode, note buttons for screen readers, and the app language (System, English, or Polski). Android 13 and newer also list the app's languages in system settings.

The other sections use a bottom navigation bar in portrait and a side rail in landscape: **Play**, **Chords**, **Learn**, **Backing**, and **More**. **More** opens Scales, Effects, Tools, instrument settings, and play options. Android's Back gesture returns to the previous level. While a backing track plays, a mini player with a Stop button appears above every screen.

- **Chords** selects a root and chord type from chips or by search. Each chord shows a diagram, alternate shapes, playback, a favorite star, and **Strum on fretboard**. **Scales** highlights the chosen scale on the same fretboard.
- **Learn** provides original lessons in both languages with tab, a count-in, variable tempo, note and timing feedback, and saved scores.
- **Backing** provides offline arrangements filtered by key and tempo chips, with volume and loop controls.
- **Effects** is a pedalboard of 20 effects, each with an on/off switch and an amount slider: overdrive, distortion, fuzz, compressor, EQ, noise gate, chorus, flanger, phaser, tremolo, delay, reverb, auto wah, amp, cabinet, octave up, ring modulator, bitcrusher, pitch vibrato, and tone. It also has 60 presets, global bypass, a control that turns every effect off, and a **Play test chord** button that strums an E major chord so changes can be heard without leaving the screen. The audio engine keeps the effect settings itself, so they survive an audio restart (rotation, route change, or audio focus loss). The overdrive, distortion, fuzz, and amp stages clip at 4x oversampling with filtering before and after, so they produce less aliasing at 44.1 and 48 kHz. The reverb is a Freeverb-style network (eight damped combs, four allpasses, and a pre-delay). Each delay repeat is darker than the last. Effect amounts change smoothly, without clicks. Sample playback uses 4-point Hermite interpolation. The output passes through a soft limiter instead of a hard clip.
- **Tools** shows one tool at a time: microphone tuner, metronome, session recording with WAV and MIDI export, six-line ASCII tab import, and Android MIDI ports. The tuner requests microphone access when started. Recordings capture virtual guitar note events and effects settings. Keep exported takes through Android's document picker.

## Verification

```sh
python3 tools/verify_assets.py
g++ -std=c++17 -O2 -Wall -Wextra -Werror -Iapp/src/main/cpp tests/mixer_test.cpp -o /tmp/chrada-mixer-test
/tmp/chrada-mixer-test app/src/main/assets/steel.cgs app/src/main/assets/archtop.cgs
./gradlew :app:connectedDebugAndroidTest
```

The last command needs an emulator or device. See [ASSETS.md](ASSETS.md) for instrument and track provenance and [SPECIFICATION.md](SPECIFICATION.md) for the full product acceptance criteria.
