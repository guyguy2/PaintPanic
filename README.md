# Paint Panic

**Paint Panic** is a 16-bit libGDX (Kotlin) spiritual successor to Fernando Herrera and First Star Software's 1983 Atari 8-bit classic *Bristles*. Play as **Pip the Painter** (or crewmates **Penny**, **Pablo**, and **Percy**) dashing through 48 multi-story cutaway houses across 6 skill tiers, dodging Steam Pipes, Snatch Buckets, Zippy Pints, **Betsy the Imp**, and **Bucket Boss** to coat every wall panel before time expires.

---

## Atari 8-Bit *Bristles* & Classical *Nutcracker* Heritage

- **Dual Rulesets (`ARCADE 16-BIT` & `CLASSIC 1983`):** Choose mobile-tuned `ARCADE 16-BIT` (14 u ladder snap, subtle Clear Varnish sheen, warm headlamp + sonar rings in Dark House, room-sweep combos, non-lethal low-floor shaft stun) or strict `CLASSIC 1983` (6 u snap, authentic 10-brush start with `+2` per house, pure Clear Varnish, blackout audio-guided Dark House, full open-shaft brush penalty).
- **48 Cutaway Houses (6 Skill Tiers x 8 Templates):** Scales from 3-story *Cottage* (36 panels) to 5-story *Grand Mansion* (84 panels), unlocking 48 hidden words across 6 studio mottos:
  1. **Tier 1 - Primer Coat:** Classic vibrant coats (`"Measure Twice Paint Once Never Drop Your Brush"`).
  2. **Tier 2 - Clear Varnish:** Transparent varnish challenge (`"Steady Feet Skip Every Open Elevator Shaft Safely"`).
  3. **Tier 3 - Quick-Dry Rush:** 8-panel Dry Brush tank with floor Paint Vats (`"A Fresh Dip Keeps Every Corner Bright Today"`).
  4. **Tier 4 - Dimmer Switch:** Dark House headlamp & audio-visual sonar (`"Listen Close Follow Chimes Through Every Dark Room"`).
  5. **Tier 5 - Double Coat:** Clear Varnish + Dry Brush combined (`"Sweet Peppermint Buys Time While Painting Clear Coats"`).
  6. **Tier 6 - Master Decorator:** Dark House + Dry Brush gauntlet (`"True Craft Shines Brightest When Every Wall Gleams"`).
- **Tchaikovsky's *The Nutcracker Suite, Op. 71a* (Public Domain):** All 6 cues (*March*, *Russian Dance / Trepak*, *Chinese Dance / Tea*, *Miniature Overture*, *Dance of the Sugar Plum Fairy*, *March Fanfare*) arranged in both **16-Bit Orchestra** and **Atari POKEY Classic** styles (switchable live in Settings, plus `Off`), paired with 24 upgraded 16-bit foley SFX (`-0.7 dB` peak) and 2 mechanical loops (`-4.0 dB` peak).

---

## Screenshots (`Pixel_10`, `emulator-5564`)

| Title & Ruleset Select | Primer Coat Gameplay |
|---|---|
| ![Title Screen](screenshots/01_title.png) | ![Primer Coat Gameplay](screenshots/03_gameplay_primer.png) |

| Dry Brush & Paint Vats | Dimmer Switch Dark House |
|---|---|
| ![Dry Brush Gameplay](screenshots/07_gameplay_dry_brush.png) | ![Dark House Gameplay](screenshots/08_gameplay_dark_house.png) |

| 48-House Tier Select | Settings (Live Music & Hand Swap) |
|---|---|
| ![Tier Select](screenshots/02_tier_select.png) | ![Settings](screenshots/04_settings.png) |

---

## Architecture

```text
paint-panic/
├── scripts/
│   ├── process_sprites.py            # #FF00FF BFS alpha-cut, interior cutouts, 2px despill, contact sheet
│   └── generate_audio.py             # 6 Nutcracker tracks (16-Bit & POKEY) + 24 SFX + 2 loops
└── app/src/main/java/com/happypuppy/paintpanic/
    ├── AndroidLauncher.kt            # Android 12+ splash hold, edge-to-edge bars, ANIMATOR_DURATION_SCALE
    ├── PaintPanicGdxGame.kt          # ApplicationAdapter, ExtendViewport(960, 540), lifecycle auto-pause
    ├── sim/                          # 100% pure Kotlin (zero android.* / com.badlogic.gdx.* imports)
    │   ├── PaintModels.kt
    │   ├── HouseCatalog.kt           # 6 tiers x 8 cutaway houses (48 total) + 6 hidden mottos
    │   ├── MovementAndHazards.kt     # Walk, ladder snap, jump arc, cyclic elevators, shaft falls, steam pipes
    │   ├── PaintingSystem.kt         # Wall coat, Paint Roller 2x, Clear Varnish, Dry Brush + Paint Vats
    │   ├── EnemyAndTrapAi.kt         # Zippy Pint, Snatch Bucket, Betsy + Cane, Bucket Boss + Paint Mixer
    │   ├── PaintEngine.kt            # 60 Hz fixed-step accumulator, scoring, reactive music cues
    │   └── PaintSaveCodec.kt         # Corruption-safe local progress & 48-word motto persistence
    ├── render/
    │   ├── PaintSprites.kt
    │   ├── NeighborhoodBackdropRenderer.kt
    │   └── HouseAndEntityRenderer.kt
    ├── input/
    │   └── PaintInputController.kt   # Pointer-isolated D-pad + JUMP/USE, 1-tap hand swap, keyboard
    ├── audio/
    │   └── PaintAudioController.kt   # Live 16-Bit Orchestra / Atari POKEY Classic / Off switcher
    ├── ui/
    │   ├── PaintTheme.kt             # Pure-Kotlin Option A tokens & WCAG contrast calculator
    │   ├── GameUiPrimitives.kt
    │   ├── StartupSplashController.kt
    │   └── PaintHudAndModals.kt
    └── data/
        └── GameRepository.kt
```

---

## Build, Test & Verify

```bash
# Unit tests (50 deterministic JVM tests including 48-house BFS reachability proofs), lint, & R8 release APK
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease

# Install & launch on Pixel_10 emulator
adb -s emulator-5564 install -r app/build/outputs/apk/release/app-release.apk
adb -s emulator-5564 shell am start -W -n com.happypuppy.paintpanic/.AndroidLauncher
```

---

## License

Licensed under the [MIT](LICENSE) License.
