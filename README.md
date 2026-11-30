# Chrada Guitar Pro

Native Android guitar simulator built with Kotlin, Jetpack Compose, the Android NDK, C++, and Oboe. The core app runs offline, includes English and Polish UI resources, and requires Android 8.0 or newer. Implementation and release status are tracked in [TASKS.md](TASKS.md).

## Build and install

Use JDK 17 and install Android platform 36, build-tools 35.0.0, NDK 27.2.12479018, and CMake 3.22.1.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Each successful push build also replaces the `debug-latest` pre-release on the repository's Releases page with `chrada-guitar-pro-debug.apk`, its `.sha256` file, and emulator screenshots, so the APK can be downloaded directly on a phone. Alternatively, open the Android Actions run and download the `chrada-guitar-pro-debug` artifact. It contains `app-debug.apk` and `app-debug.apk.sha256`. Check the download from the extracted directory with `sha256sum -c app-debug.apk.sha256`. The artifact uses Android's debug signing certificate. A release signing key is separate.

## Use

Portrait layouts use a bottom navigation bar and landscape layouts use a side rail, each with five sections: **Play**, **Chords**, **Learn**, **Backing**, and **More**. **More** opens Scales, Effects, Tools, and instrument settings. Android's Back gesture returns to the previous level. While a backing track plays, a mini player with a Stop button stays above every screen.

- **Play** has three modes (Free, Solo, Chord) and one-tap technique chips. The chip in the header changes the instrument, tuning, or handedness. Swipe across strings to strum. The arrows beside the fretboard move along the neck and the − and + buttons change how many frets are visible. Enable individual note buttons for screen reader use.
- **Chords** selects a root and chord type from chips or by search. Each chord shows a diagram, alternate shapes, playback, a favorite star, and **Strum on fretboard**. **Scales** highlights the chosen scale on the same fretboard.
- **Learn** provides original lessons in both languages with tab, a count-in, variable tempo, note and timing feedback, and saved scores.
- **Backing** provides offline arrangements filtered by key and tempo chips, with volume and loop controls.
- **Effects** provides an adjustable guitar signal chain, presets, and global bypass.
- **Tools** shows one tool at a time: microphone tuner, metronome, session recording with WAV and MIDI export, six-line ASCII tab import, and Android MIDI ports. The tuner requests microphone access when started. Recordings capture virtual guitar note events and effects settings. Keep exported takes through Android's document picker.

## Verification

```sh
python3 tools/verify_assets.py
g++ -std=c++17 -O2 -Wall -Wextra -Werror -Iapp/src/main/cpp tests/mixer_test.cpp -o /tmp/chrada-mixer-test
/tmp/chrada-mixer-test app/src/main/assets/steel.cgs app/src/main/assets/archtop.cgs
./gradlew :app:connectedDebugAndroidTest
```

The last command needs an emulator or device. See [ASSETS.md](ASSETS.md) for instrument and track provenance and [SPECIFICATION.md](SPECIFICATION.md) for the full product acceptance criteria.
