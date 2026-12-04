# Asset provenance
For every sample, graphic, lesson, backing track and impulse response record source URL or original author, licence identifier, attribution, redistribution and modification permissions, local path and checksum. Prefer original recordings or verified CC0/redistributable assets; verify each licence separately. Do not use ripped commercial app assets or unlicensed songs. Synthetic samples may be temporary development fixtures only and must be clearly marked and replaced before release.

## Bundled assets

Instrument banks reside in `app/src/main/assets`. Each bank has a matching `*-manifest.json` and `*-license.txt`. The manifest lists root pitch, string zone, recorded velocity layer, articulation, and hashes for the original file and converted PCM. CC0 1.0 permits redistribution, modification, and commercial use without attribution. Credits are included for provenance.

| Bank | Source and credit | Adaptation |
| --- | --- | --- |
| `steel.cgs` | [Meta Steel Guitar](https://github.com/facebookincubator/Meta-open-sound/tree/514c926efecdb3c7812bf00eedf8e5c8d61dd681/systems/instruments/meta-steel-guitar), Meta Open Sound | 144 selected string- and velocity-mapped recordings |
| `nylon.cgs` | [Meta Nylon Guitar](https://github.com/facebookincubator/Meta-open-sound/tree/514c926efecdb3c7812bf00eedf8e5c8d61dd681/systems/instruments/meta-nylon-guitar), Meta Open Sound | 132 selected string-mapped fingerstyle and pick recordings |
| `electric.cgs` | [FreePats FSBS Clean](https://github.com/freepats/electric-guitar-FSBS-clean/tree/192cf0d9bf2c4ba6ead8e3524ba3f78818e4fe91), FreePats | 13 mapped root recordings |
| `electric-jazz.cgs` | [FreePats FSBS Jazz](https://github.com/freepats/electric-guitar-FSBS-jazz/tree/9a5430a220725ee26f272f62de1381de8da982ed), FreePats | 13 mapped root recordings |
| `bass.cgs` | [FreePats Finger Bass YR](https://github.com/freepats/electric-bass-YR/tree/8dcb7ea9116f417273ef8c030d15e7b3aa654301), Andrea Biasior and FreePats | 12 mapped root recordings |
| `archtop.cgs` | [Shinyguitar](https://github.com/sfzinstruments/karoryfer.shinyguitar/tree/57243cca85277dbcc120ce17c6178032f93c80f3), D. Smolken and Karoryfer Samples | 96 archtop recordings with three dynamics and two alternating takes |

The bank conversion scripts under `tools/` verify source hashes or pinned Git blobs, decode to mono PCM at 24 kHz, and write per-sample checksums. The seven-string mode uses the electric bank with an extended range. The twelve-string mode uses octave and unison steel-string courses.

The 100 bundled backing arrangements were created for this project from ten original progressions and ten groove arrangements. `tools/build_backings.py` renders them using the steel and bass banks and three CC0 recordings from the [Versilian Community Sample Library](https://github.com/sgossner/VCSL/tree/c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e). `app/src/main/assets/backing/percussion.json` records the source paths and hashes, `VCSL-LICENSE.txt` records the license, and `catalog.json` records each arrangement, path, and Ogg checksum.

The fretboard, chord diagrams, and launcher icon were drawn for Chrada Guitar Pro. The navigation and control glyphs in `StudioUi.kt` reuse SVG path data from Google's [Material icons](https://github.com/google/material-design-icons) (Apache License 2.0): play arrow, apps grid, school, music note, more, tune, arrow back, stop, star, chevrons, add, remove, close, menu, settings, bar chart, build, and search (zoom). The guitar and record glyphs and the stage artwork in `Stage.kt` and `MainActivity.kt` are original: procedural wood grain, nut, frets, strings, inlays, and the neck overview are drawn in code. No graphics, layouts, sounds, or code from other guitar apps are used. The English and Polish lesson text and exercises were authored for this project in `Lessons.kt`. The project uses algorithmic cabinet and room filters and includes no third-party impulse responses.

| Original artwork or educational content | Repository path | SHA-256 of the source file |
| --- | --- | --- |
| Fretboard and chord diagrams | `app/src/main/java/com/chrada/guitar/MainActivity.kt` | `70b5efdf901b02e6ee931f3cbe89a5c8003c7097be83da7196231cf39039bbab` |
| Lesson text and exercise notation | `app/src/main/java/com/chrada/guitar/Lessons.kt` | `f296a943fb3a9de4cb007b1acb443f96e907f0c6a4d7f511f5b481cd364c4cff` |
| Launcher artwork | `app/src/main/res/drawable/ic_chrada.xml` | `a379d9b031f9d3249e3266eaa8649d6324d684cec71243037e45d71297d0fc2d` |
