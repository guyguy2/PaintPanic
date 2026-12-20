# Paint Panic - 16-Bit Atari Bristles Spiritual Successor Design & Implementation Plan

## 1. Atari 8-Bit *Bristles* (1983) Research Summary & Mobile Adaptation

### 1.1 Original Heritage & Mechanics (First Star Software / Fernando Herrera)
*Bristles*, designed and programmed by **Fernando Herrera** (co-founder of First Star Software and winner of the first Atari Star Award) and published by **First Star Software** in 1983 for Atari 8-bit home computers, is a beloved non-scrolling cutaway-house platformer later ported to the Commodore 64 (programmed by Adam Bellin), ZX Spectrum, Atari 5200, and Exidy's Max-A-Flex coin-op arcade system:
- **Core Premise:** Playing as **Peter the Painter**, your job is to paint every wall panel across a cutaway multi-story building before the clock runs out. The full game spans **6 skill levels** of **8 progressively larger houses** each (**48 total structures**).
- **Lives & Progression:** You begin with **10 paintbrushes** (lives) and earn **+2 bonus brushes** for every completed building. Remaining time converts into bonus points, and each cleared building reveals part of a hidden proverb/message (6 total messages, one per skill level). The original also supported up to 4 alternating players using "P" painter names.
- **Traversal & Environmental Hazards:**
  - **Ladders & Moving Elevators:** Navigate vertically between floors via fixed ladders and moving elevator cabs. Stepping into an **open elevator shaft** when the cab is absent drops Peter all the way to the ground floor, costing precious time and/or a brush.
  - **Protruding Steam Pipes:** Floor-mounted steam pipes emit hazards that trip Peter unless he jumps cleanly over them.
  - **Bonus Paint Rollers:** Spawn periodically to award extra points and faster coverage unless intercepted by patrolling buckets first.
- **Iconic Enemy Roster & Counters:**
  - **Flying Half-Pints:** Airborne paint-can critters sweeping horizontally across floors that knock Peter down on collision.
  - **Dumb Buckets:** Ground-patrolling buckets that steal a paintbrush on contact and swallow unclaimed Paint Rollers.
  - **Brenda the Brat:** Appears in later houses, dashing behind Peter to slap messy handprints onto freshly painted walls so they must be repainted. Picking up a **Candy Cane** and bumping into her pacifies her for **15 seconds**.
  - **The Bucket Chucker:** A relentless pursuer introduced in later levels who chases Peter across floors and elevators; can be lured into and temporarily trapped inside an interactive **Paint Mixer**.
- **Higher Skill Level Twists (Highlighted in *Antic* Magazine & Original Manuals):**
  - **Invisible Varnish (Skill Level 2+):** Coating walls with clear varnish leaves no stark color change, testing spatial memory.
  - **Dry Brush:** Paintbrushes hold finite paint and dry out, forcing trips back to paint supplies/vats to reload.
  - **Painting in the Dark:** Plunges the house interior into darkness so players navigate rooms and confirm brush coverage primarily through audio cues.

### 1.2 Original Classical Soundtrack (Public Domain)
Arranged for the Atari POKEY chip by **Jerry White** from Pyotr Ilyich Tchaikovsky's ***The Nutcracker Suite, Op. 71a*** (1892, Public Domain), *Bristles* paired frantic house-painting action with dynamic classical cues:
- ***March* (*Marche*, Op. 71a No. 2a):** Primary energetic gameplay theme.
- ***Russian Dance* (*Trepak*, Op. 71a No. 2c):** Brush-lost / knocked-down / high-urgency cue.
- ***Chinese Dance* (*Tea*, Op. 71a No. 2e):** Brenda the Brat active mischief cue when smudging freshly painted walls.

### 1.3 Mobile Touch UX Challenges & Concrete Solutions

| Mobile UX Friction Point | Root Cause on Phones | Paint Panic Mobile Solution |
|---|---|---|
| **Ladder & Elevator Alignment** | Virtual D-pads lack crisp 8-way micro-switches, causing painters to miss ladders by a few pixels while chased. | **Forgiving Ladder Snap & Input Buffer:** `ARCADE 16-BIT` snaps smoothly to ladders within `14 u` (`6 u` in `CLASSIC 1983`) and buffers jump/climb inputs for `120 ms` so transitions feel effortless. |
| **Jumping Steam Pipes & Shafts on Glass** | Simultaneous move + jump with a single thumb fails when directional pad and jump button are too close or share pointer IDs. | **Pointer-Isolated Dual-Zone Controls:** Left thumb drives a `12%`-deadzone D-pad/stick (`16-24 u` safe inset); right thumb hits dedicated `>= 56 u` `JUMP` and `USE / MIX` buttons tracked independently by `pointerId`. |
| **Accidental Open-Shaft Plunges** | Small phone screens make open elevator shafts easy to step into unintentionally during horizontal sprints. | **Shaft Edge Warning & Mode Tuning:** Audible elevator door chimes + glowing shaft threshold beacons in `ARCADE 16-BIT` (brief `1.1 s` floor stun on shaft fall), while `CLASSIC 1983` enforces full original brush penalty. |
| **Clear Varnish Glare Outdoors** | Truly invisible varnish on glossy OLED screens in daylight looks broken rather than challenging. | **Subtle Sheen vs. Pure Clear:** `ARCADE 16-BIT` renders coated varnish panels with a faint glossy diagonal sheen (`14%` specular tint) so players read progress without clutter; `CLASSIC 1983` uses pure invisible coat + audio feedback. |
| **Dark House Without Speakers** | Mobile players frequently play muted on transit, making pure audio-only Dark House navigation impossible. | **Dual Audio + Visual Sonar:** Retains distinct wet/coated/dry audio pings while `ARCADE 16-BIT` adds a soft warm headlamp cone around Pip plus subtle rhythmic edge sonar rings; `CLASSIC 1983` keeps strict near-blackout audio play. |
| **Left/Right Handed Comfort** | Different players prefer directional pad on the right or jump/action buttons on the left. | **1-Tap Control Swap in Settings:** Mirrors virtual D-pad and action buttons cleanly (`Left D-Pad / Right Action` default vs `Left Action / Right D-Pad`). |

---

## 2. Project Identity, Recommended Decisions & Toolchain

- **Title:** Paint Panic
- **Repository Directory:** `/Users/guy/dev/android/games/paint-panic/`
- **Package ID:** `com.happypuppy.paintpanic` (`cicd/apps.json` alias: `paintpanic`)
- **Engine & Language:** libGDX `1.14.2` (Kotlin, JVM `17` target)
- **Recommended Design & UX Decisions:**
  1. **Play-Safe Original Studio IP (`E` Everyone):** Original studio characters inspired by *Bristles*: **Pip the Painter** (plus 4 selectable "P" crew colorways: **Pip**, **Penny**, **Pablo**, **Percy**), **Zippy Pints**, **Snatch Buckets**, **Betsy the Imp** (pacified by **Peppermint Cane**), and **Bucket Boss** (trapped inside **Paint Mixer**).
  2. **Dual Rulesets (`ARCADE 16-BIT` Default vs `CLASSIC 1983`):**
     - `ARCADE 16-BIT`: `14 u` ladder snap, subtle varnish sheen, headlamp + sonar in Dark House, `6.0 s` 2x-wide Paint Roller turbo, room-completion score combos, and non-lethal stun on first shaft slip.
     - `CLASSIC 1983`: Authentic 10-brush start (`+2` per house), strict shaft-fall brush loss, pure Clear Varnish, true blackout Dark House guided by sound, and classic pacing across all 48 houses.
  3. **16-Bit SNES / Amiga Pixel Art:** Custom cohesive sprites generated on flat `#FF00FF` magenta via `image-generator` and alpha-cut via `scripts/process_sprites.py` with mandatory dark checkerboard contact-sheet QA.
  4. **Original *Nutcracker Suite* Music + Upgraded 16-Bit Foley SFX:** Preserves Tchaikovsky's *The Nutcracker Suite, Op. 71a* (100% Public Domain) synthesized as lush 16-bit SNES/Amiga orchestral-FM `.wav` tracks (`-6.0 dB` peak) alongside a Settings toggle for **`16-Bit Orchestra` / `Atari POKEY Classic` / `Off`**, paired with **24 upgraded 16-bit arcade SFX** (`-0.7 dB` peak) and **2 mechanical loops** (`-4.0 dB` peak).
  5. **Landscape Cutaway Layout (`sensorLandscape`):** `ExtendViewport(960f, 540f)` Y-up with cover-aspect neighborhood backdrops, `52 u` Option A Top HUD Bar (`y = 488..540`), and `936 x 472` cutaway house stage (`x = 12..948, y = 12..484`).
- **Build & Google Play Compliance:**
  - Gradle `9.9.2`, AGP `9.5.2` (built-in Kotlin; do not apply `org.jetbrains.kotlin.android`), Gradle daemon pinned to JDK 21 via `gradle/gradle-daemon-jvm.properties`.
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (enforced via `androidComponents` release variant policy gate).
  - `abiFilters += listOf("arm64-v8a", "x86_64")`.
  - Extract `natives-arm64-v8a` and `natives-x86_64` `.so` files into git-ignored `app/src/main/jniLibs/` via `:app:copyAndroidNatives`, with `packaging.jniLibs.useLegacyPackaging = false` for 16 KB ELF alignment.
  - Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, explicit `app/proguard-rules.pro` keeping `com.badlogic.gdx.**` and native methods, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`.
  - Zero `INTERNET` permission in `AndroidManifest.xml` (100% offline-first, no ads, no telemetry).
  - Dependencies: `androidx.core:core-splashscreen:1.2.0`, `com.badlogicgames.gdx:gdx:1.14.2`, `com.badlogicgames.gdx:gdx-backend-android:1.14.2`, `junit:junit:4.13.2`.
  - Workspace compliance: MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, and shared skills synced via `bash /Users/guy/dev/android/android-hub/scripts/sync-skills.sh --repo /Users/guy/dev/android/games/paint-panic`.
- **Reference Templates:**
  - `/Users/guy/dev/android/games/carrier-fury/` (Gradle `9.9.2` / AGP `9.5.2` / JDK 21 / `libGDX 1.14.2` / R8 / splash / Option A UI patterns)
  - `/Users/guy/dev/android/games/gizmo-works/` (multi-chapter progression + save codec + pure-Kotlin `sim/` tests)
  - `/Users/guy/dev/android/games/root-beer-rush/` (16-bit `#FF00FF` sprite alpha-cut + normalized `.wav` audio pipeline)
  - `/Users/guy/dev/android/games/common_ui/STANDARDS.md`, `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md`, `/Users/guy/dev/android/games/common_ui/libgdx/LIBGDX_GUIDE.md`
- **Canonical Emulator:** `Pixel_10` on `emulator-5564` (always pass `-s emulator-5564`, use `-read-only` for parallel instances, never use bare `adb`, never install test builds on physical phones).

---

## 3. Pure-Kotlin Simulation Architecture (`sim/`)

All cutaway house layouts, wall painting state, physics, elevator cycles, steam pipe timers, enemy AI, mixer traps, 48-house campaign data, and save serialization live in 100% pure Kotlin under `app/src/main/java/com/happypuppy/paintpanic/sim/` with zero `android.*` or `com.badlogic.gdx.*` imports so `./gradlew :app:testDebugUnitTest` executes deterministically on the JVM in under a second.

### 3.1 Fixed-Timestep Loop & Determinism (`PaintEngine.kt`)
- **Fixed Step:** `STEP = 1f / 60f` (`60 Hz`), `dt` clamped at `<= 0.05f`, max `4` substeps per frame.
- **Deterministic PRNG:** Pure-Kotlin `SplitMix64` for bonus pickup spawn slots and non-gameplay particle offsets.
- **Per-Tick Execution Order:**
  1. **Player Traversal & Jump/Ladder Physics (`MovementAndHazards.kt`):** Walk speed `185 u/s`, climb speed `140 u/s`, jump impulse `vy = 290 u/s` under `gravity = -820 u/s^2`. Snap horizontally onto ladders within `14 u` (`ARCADE 16-BIT`) or `6 u` (`CLASSIC 1983`).
  2. **Elevators & Shaft Falls (`MovementAndHazards.kt`):** Each elevator shaft runs a deterministic dwell-and-travel schedule across floors (`110 u/s`, `0.65 s` floor stop with arrival bell). Stepping across an unaligned shaft opens `FALLING_SHAFT` straight to floor `0`: costs `1` brush + `1.0 s` recovery stun in `CLASSIC 1983` (or `1.1 s` floor stun + combo break in `ARCADE 16-BIT`; brush lost only if falling >= 3 stories).
  3. **Steam Pipes (`MovementAndHazards.kt`):** Rhythmic cycle (`2.4 s` idle -> `0.6 s` telegraph hiss -> `1.2 s` active steam plume). Touching an active plume trips Pip (`0.75 s` tumble) unless jumped over (`footY >= floorY + 22 u`).
  4. **Wall Painting & Dry Brush (`PaintingSystem.kt`):** Moving along a floor coats overlapping `WallPanel`s (`UNPAINTED` / `SMUDGED` -> `PAINTED` or `VARNISHED`), awarding `+25` pts per panel and `+200` room-sweep bonus when all panels in a room finish cleanly. Active `PAINT_ROLLER` boost widens coat radius to `2` panels for `6.0 s` and doubles movement speed `+20%`. Under `DRY_BRUSH`, brush holds `8` panel charges before requiring a tap/walk-over at a floor `PAINT_VAT` (`instant 8/8` refill).
  5. **Enemy AI & Interactive Traps (`EnemyAndTrapAi.kt`):**
     - `ZIPPY_PINT`: Sinusoidal horizontal flyers (`125..165 u/s`) reversing at outer walls; contact knocks Pip down (`0.65 s` stun, `-1` brush in `CLASSIC 1983`).
     - `SNATCH_BUCKET`: Patrols floor corridors and rides elevators (`95..130 u/s`); contact steals `1` brush (with `1.8 s` invulnerability grace) and swallows any unclaimed `PAINT_ROLLER` it passes.
     - `BETSY_IMP`: Emerges in House 3+ of each tier; seeks `PAINTED`/`VARNISHED` panels and slaps sticky handprints (`SMUDGED`), triggering the *Chinese Dance* music cue. Carrying `PEPPERMINT_CANE` and touching Betsy pacifies her for `15.0 s` (`+500` pts).
     - `BUCKET_BOSS`: Emerges in House 5+ of each tier; pursues Pip relentlessly across ladders and elevators (`108..140 u/s`). Luring him onto the `PAINT_MIXER` tile and pressing `USE / MIX` (or stepping on the adjacent lever) traps him spinning inside for `12.0 s` (`+1000` pts).
  6. **Win/Loss & Bonus Tally:** Clearing `100%` of paintable wall panels with `0` active handprint smudges completes the house immediately, converting remaining seconds (`x 20` pts) into bonus score, granting `+2` bonus brushes, and revealing the next motto word. Running out of brushes or hitting `0:00` triggers `GAME_OVER`.

### 3.2 48-House Campaign (6 Skill Tiers x 8 Houses) & Hidden Mottos (`HouseCatalog.kt`)
Each tier progresses through **8 architectural cutaway templates** (`Cottage`, `Townhouse`, `Duplex`, `Manor`, `Apartment`, `Hotel`, `Clocktower Loft`, `Grand Mansion`), scaling from 3 floors / 36 panels to 5 floors / 84 panels and revealing 1 word per house toward that tier's 8-word studio motto:

| Tier | Name | Architectural Twist | Enemy Mix | Hidden 8-Word Motto Theme |
|---|---|---|---|---|
| **1** | **Primer Coat** | Standard vibrant pastel coats | Zippy Pints, Snatch Buckets, Betsy (H4+), Boss (H6+) | `"Measure Twice Paint Once Never Drop Your Brush"` |
| **2** | **Clear Varnish** | Invisible Varnish (`14%` sheen in Arcade / clear in Classic) | Full roster introduced from House 2 onward | `"Steady Feet Skip Every Open Elevator Shaft Safely"` |
| **3** | **Quick-Dry Rush** | Dry Brush (`8` panel tank + floor Paint Vats) | Faster Snatch Buckets + frequent Betsy visits | `"A Fresh Dip Keeps Every Corner Bright Today"` |
| **4** | **Dimmer Switch** | Dark House (headlamp + sonar in Arcade / audio-only in Classic) | Reduced speed enemies + glowing Steam Pipe telegraphs | `"Listen Close Follow Chimes Through Every Dark Room"` |
| **5** | **Double Coat** | Clear Varnish + Dry Brush combined | Aggressive Betsy & Bucket Boss from House 1 | `"Sweet Peppermint Buys Time While Painting Clear Coats"` |
| **6** | **Master Decorator** | Dimmer Switch + Dry Brush + tight clock | Full gauntlet across 4-5 story Grand Mansions | `"True Craft Shines Brightest When Every Wall Gleams"` |

### 3.3 Canonical `GamePhase` State Machine & Persistence (`PaintSaveCodec.kt`)

```text
INTRO ---> READY ---> TIER_SELECT ---> PLAYING <---> PAUSED
                                          |             |
                                          v             v
                                   HOUSE_COMPLETE   (RESTART / MENU)
                                   (Motto Reveal)
                                          |
                                          v
                              TIER_COMPLETE / GAME_OVER
```

- **Auto-Pause & Lifecycle Safety:** `onPause()` or Android `BACK` transitions `PLAYING -> PAUSED` cleanly and silences `elevator_hum_loop` / `mixer_spin_loop` + music.
- **Corruption-Safe Persistence (`PaintSaveCodec.kt`):** Atomic local serialization of high scores per ruleset (`ARCADE 16-BIT` and `CLASSIC 1983`), unlocked tiers/houses, collected motto words (`48` boolean flags), selected crew outfit (`Pip`/`Penny`/`Pablo`/`Percy`), and all Settings toggles, with safe default fallbacks on missing or corrupt data.

---

## 4. 16-Bit Art Direction, Asset Manifest & Classical + Updated Audio Pipeline

Follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` strictly so every visual and audio asset is original, cohesive, license-safe, and verified before integration.

### 4.1 Visual Asset Direction & Processing (`scripts/process_sprites.py`)
- **Unified Style Prefix (`image-generator` subagents):**
  > `1990s 16-bit SNES/Amiga arcade platformer pixel art, crisp dark outlines, warm architectural wood plaster and vibrant paint tones, readable cutaway silhouettes, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`
- **Chroma-Key Rules:** All sprites generated `1:1` on flat solid `#FF00FF` magenta with generous margins, zero floor shadow, canonical `facing RIGHT` orientation, and **strictly no pink or magenta anywhere on characters or props** (Betsy wears teal overalls and orange hair ribbons; peppermint cane is crisp red `#E11D48` and white `#F8FAFC`; paint coats use sky cyan, warm butter yellow, sage mint, and coral terracotta).
- **Post-Processing & QA:**
  - `scripts/process_sprites.py` runs via `uv run --no-project --with pillow --with numpy` for corner-seeded 4-neighbor BFS alpha-cut, enclosed interior cutout pass (critical for ladder rungs, elevator cage bars, bucket handles, and mixer frame), 2px magenta edge despill, tight-crop + resize, and dark checkerboard (`#1C1412` / `#2C201C`) contact-sheet QA.

### 4.2 Complete Visual Asset Manifest (`app/src/main/assets/`)
- **6 Widescreen Neighborhood Cutaway Backdrops (`sprites/bg_*.png`, `1024 x 576`, `0.72x` brightness + vignette, cover-aspect scaled):**
  - `bg_street_morning.png` (Tier 1 crisp sunlit suburban street horizon)
  - `bg_street_afternoon.png` (Tier 2 warm golden-hour brownstone skyline)
  - `bg_street_sunset.png` (Tier 3 amber dusk neighborhood)
  - `bg_street_midnight.png` (Tier 4 starlit midnight neighborhood for Dimmer Switch)
  - `bg_street_autumn.png` (Tier 5 slate-indigo twilight roofs)
  - `bg_street_storm.png` (Tier 6 dramatic midnight rain-lit skyline)
- **38 Alpha-Cut Sprites (`sprites/`):**
  - **Pip the Painter (8):** `pip_idle.png`, `pip_walk_1.png`, `pip_walk_2.png`, `pip_climb_1.png`, `pip_climb_2.png`, `pip_jump.png`, `pip_paint.png`, `pip_stun.png` (all `56px` h; runtime shader/tint swaps Pip, Penny, Pablo, Percy cap & overalls colors cleanly)
  - **Enemies (10):** `zippy_pint_1.png`, `zippy_pint_2.png` (`38px`), `snatch_bucket_1.png`, `snatch_bucket_2.png` (`44px`), `betsy_walk_1.png`, `betsy_walk_2.png`, `betsy_pacified.png` (`48px`), `bucket_boss_1.png`, `bucket_boss_2.png`, `bucket_boss_trapped.png` (`56px`)
  - **Interactive Props & Pickups (9):** `prop_paint_mixer_idle.png`, `prop_paint_mixer_spin_1.png`, `prop_paint_mixer_spin_2.png` (`60px`), `pickup_paint_roller.png` (`34px`), `pickup_peppermint_cane.png` (`36px`), `prop_paint_vat.png` (`44px`), `hazard_steam_pipe_idle.png`, `hazard_steam_pipe_hiss.png` (`38px`), `prop_elevator_cab.png` (`64px`)
  - **Architecture, Decals & FX (11):** `tile_ladder_seg.png` (`40px`), `prop_window_frame.png` (`44px`), `prop_door_frame.png` (`52px`), `decal_handprint_1.png`, `decal_handprint_2.png` (`28px`), `fx_paint_splash_1.png`, `fx_paint_splash_2.png` (`26px`), `fx_steam_puff.png` (`32px`), `fx_sparkle_star.png` (`24px`), `hud_brush_icon.png` (`28px`), `hud_roller_badge.png` (`28px`)
- **Branding, Fonts & System Splash:**
  - `fonts/arcade_ui.fnt` + `fonts/arcade_ui.png` (tabular monospace digits + crisp HUD/modal glyph set)
  - `images/happy_puppy_logo.png` (copied from `/Users/guy/dev/android/common/puppy_logo_w_word.png`)
  - `res/drawable-xxxhdpi/splash_branding_happy_puppy.webp` (`800x320`) + `values/styles.xml` `#0B1020` Android 12+ system splash + adaptive vector paintbrush-and-roller launcher icon (`res/mipmap-anydpi-v26/`).

### 4.3 Classical Music & Updated 16-Bit SFX Pipeline (`scripts/generate_audio.py`)
Synthesize all audio as `22050 Hz` 16-bit mono PCM `.wav` files (100% Public Domain compositions, zero licensing risk, instant `SoundPool` load, verified via `ffmpeg -af volumedetect`):
- **6 Classical Music Tracks from Tchaikovsky's *The Nutcracker Suite, Op. 71a* (`-6.0 dB` peak):**
  Each track is rendered cleanly in **two selectable instrumentation styles** (`16-Bit Orchestra` using FM brass, pizzicato strings, glockenspiel/celesta, and crisp snare/timpani percussion; plus `Atari POKEY Classic` using authentic 4-channel pulse/square/buzz chiptune voices reading the exact same note tables):
  1. `music/nutcracker_march.wav` (& `*_pokey.wav`) - *March* (Op. 71a No. 2a): main painting gameplay loop (16 bars, 136 bpm, 28 s; notes follow Tchaikovsky's public-domain score, transcribed from a CC0 MuseScore piano arrangement by Hinci via vivace-music.org and cross-checked against the 1922 Schirmer piano score, archive.org `nutcrackersuiteo00tcha`; no recording sampled)
  2. `music/nutcracker_trepak.wav` (& `*_pokey.wav`) - *Russian Dance / Trepak* (Op. 71a No. 2c): brush-lost stinger & final-30s urgency frenzy
  3. `music/nutcracker_chinese.wav` (& `*_pokey.wav`) - *Chinese Dance / Tea* (Op. 71a No. 2e): Betsy the Imp active wall-smudging cue
  4. `music/nutcracker_overture.wav` (& `*_pokey.wav`) - *Miniature Overture* motif: Title & Tier Select theme
  5. `music/nutcracker_sugarplum.wav` (& `*_pokey.wav`) - *Dance of the Sugar Plum Fairy* celesta motif: Dimmer Switch stealth atmosphere
  6. `music/nutcracker_fanfare.wav` (& `*_pokey.wav`) - *March* triumphant brass coda: House Complete & Motto Reveal
- **24 Updated 16-Bit Sound Effects (`-0.7 dB` peak, cooldown-throttled `>= 45 ms`):**
  - *Painting & Dark Sonar (6):* `brush_wet_swish.wav`, `brush_dry_scrape.wav`, `roller_wide_coat.wav`, `vat_dip_glug.wav`, `room_complete_chord.wav`, `dark_wall_sonar.wav`
  - *Traversal & Hazards (7):* `ladder_clack.wav`, `jump_hop.wav`, `steam_hiss.wav`, `steam_trip.wav`, `elevator_bell.wav`, `shaft_fall_whistle.wav`, `shaft_land_thud.wav`
  - *Enemies, Traps & Pickups (9):* `pint_buzz_bonk.wav`, `bucket_clang_steal.wav`, `roller_pickup.wav`, `betsy_giggle.wav`, `handprint_slap.wav`, `candy_cane_pickup.wav`, `betsy_pacify_chime.wav`, `mixer_activate.wav`, `boss_trapped_bonus.wav`
  - *UI & Urgency (2):* `timer_urgent_tick.wav`, `ui_click.wav`
- **2 Managed Mechanical Loops (`-4.0 dB` peak, stopped cleanly on `PAUSED`, `HOUSE_COMPLETE`, `GAME_OVER`, and `onPause()`):**
  - `sfx/elevator_hum_loop.wav` (soft hydraulic cable hum while an elevator cab is moving nearby)
  - `sfx/mixer_spin_loop.wav` (rhythmic paint-mixer agitating chug while Bucket Boss is trapped spinning)

---

## 5. Mobile Touch Controls, Option A Dark-First UI & Accessibility

### 5.1 Multi-Touch Cutaway Controls (`PaintInputController.kt`)
- **Pointer-Isolated Dual-Zone Layout (all targets `>= 48 u`, `>= 8 u` gaps, `16-24 u` safe edge margin):**
  - **Left Zone:** Responsive 4-way Virtual D-Pad / Stick (`12%` deadzone, smooth horizontal run + vertical ladder climb).
  - **Right Zone:** Large primary `JUMP` button (`68 x 68 u`) + contextual `USE / MIX` button (`56 x 56 u`, highlights bright cyan/emerald whenever Pip stands adjacent to a Paint Mixer lever or Paint Vat).
  - **1-Tap Handedness Swap:** Settings toggle cleanly mirrors Left and Right control zones.
- **Hardware Keyboard & Gamepad Bindings:** `WASD` / Arrow keys move & climb, `Space` / `Z` jump, `E` / `X` activate Paint Mixer or dip at Paint Vat, `P` / `Esc` / Android `BACK` pause cleanly.

### 5.2 Option A Dark-First HUD & Modals (`PaintHudAndModals.kt`)
Follow `/Users/guy/dev/android/games/common_ui/STANDARDS.md`:
- **Shared Palette Tokens:** `bg_canvas = #0B1020`, `surface_hud = #11182C` (95% alpha), `surface_card_elevated = #18223D`, `border_subtle = #2B3A5C`, `scrim_modal = #070B16` (72% alpha), `text_primary = #F8FAFC`, `text_secondary = #94A3B8`, `accent_primary = #22D3EE`, `accent_warn = #F59E0B`, `accent_danger = #FB7185`, `accent_success = #34D399`.
- **Automated WCAG Contrast Verification:** `ThemeContrastTest.kt` asserts `>= 4.5:1` contrast for all text/background pairs and `>= 3.0:1` for UI accents.
- **Top HUD Bar (`52 u` tall, `y = 488..540`, inset clear of cutouts):**
  - Left: Brush lives counter + icon (`10` start, `+2` per house), Stage pill (`T1-H3`), and active Twist badge (`VARNISH` / `DRY` / `DARK`).
  - Center: House `% PAINTED` progress bar + Dry Brush tank gauge (when active) + tabular monospace `TIMER` (`MM:SS`).
  - Right: Tabular `SCORE` + `>= 48 u` `PAUSE` button.
- **Screens & Modals:**
  - **Title (`READY`):** Ruleset selector (`ARCADE 16-BIT` vs `CLASSIC 1983`), Crew Painter colorway cycler (`Pip`, `Penny`, `Pablo`, `Percy`), **`PLAY`**, **`TIER SELECT (48 HOUSES)`**, **`MOTTO GALLERY`**, **`SETTINGS`**, and **`ABOUT`**.
  - **House Complete (`HOUSE_COMPLETE`):** Displays time bonus, brushes earned (`+2`), newly unlocked Motto Word highlighted in context, and **`NEXT HOUSE`**.
  - **Settings (Option A Grouped Cards - Every Toggle Wired):**
    1. **Audio & Classical Music:** Music Style (`16-Bit Orchestra` / `Atari POKEY Classic` / `Off`), Sound Effects (`On/Off`), Haptics (`On/Off`).
    2. **Controls:** Touch Layout (`Left D-Pad / Right Action` vs `Left Action / Right D-Pad`).
    3. **Accessibility:** Reduced Motion (`Off/On`, OR'd with system `ANIMATOR_DURATION_SCALE == 0`).
    4. **Data & About:** Reset Progress (confirmation dialog with **`Cancel`** safe default) and **About Paint Panic** (`versionName (versionCode)`, Happy Puppy badge, `"Offline-first - No data collected"`, Privacy Policy link, MIT License).
  - **Splash & Studio Intro (`StartupSplashController.kt`):** Android 12+ system splash (`#0B1020`, paintbrush emblem, `splash_branding_happy_puppy.webp`), handing over seamlessly into the `~1.1 s` tap-to-skip Happy Puppy Presents + game emblem intro.

---

## 6. Kotlin + libGDX Architecture & Exact File Layout

```text
/Users/guy/dev/android/games/paint-panic/
├── AGENTS.md
├── CLAUDE.md -> AGENTS.md
├── LICENSE                                  # MIT License (Copyright (c) 2026 guyguy2)
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── gradle-daemon-jvm.properties         # Toolchain pinned to JDK 21
├── screenshots/                             # Verified Pixel_10 emulator captures
├── scripts/
│   ├── process_sprites.py                   # Alpha-cut, interior cutout, 2px despill, contact sheet
│   └── generate_audio.py                    # 6 Nutcracker tracks (16-Bit & POKEY) + 24 SFX + 2 loops
└── app/
    ├── build.gradle.kts                     # libGDX 1.14.2, targetSdk = 36, copyAndroidNatives, R8
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # sensorLandscape, exported launcher, zero INTERNET perm
        │   ├── assets/
        │   │   ├── fonts/                   # arcade_ui.fnt + arcade_ui.png
        │   │   ├── images/                  # happy_puppy_logo.png
        │   │   ├── music/                   # 6 Nutcracker Suite WAVs x 2 styles (16-Bit + POKEY)
        │   │   ├── sfx/                     # 24 normalized SFX + 2 loop WAVs
        │   │   └── sprites/                 # 6 neighborhood backdrops + 38 alpha-cut sprites
        │   ├── res/                         # Adaptive launcher icon + #0B1020 splash theme + strings.xml
        │   └── java/com/happypuppy/paintpanic/
        │       ├── AndroidLauncher.kt       # Splash hold, edge-to-edge dark bars, ANIMATOR_DURATION_SCALE
        │       ├── PaintPanicGdxGame.kt     # Thin ApplicationAdapter, ExtendViewport(960, 540), lifecycle
        │       ├── sim/                     # 100% PURE KOTLIN (zero android.* / com.badlogic.gdx.* imports)
        │       │   ├── PaintModels.kt       # Ruleset, CrewMember, WallPanel, HouseSpec, Entities, GamePhase
        │       │   ├── HouseCatalog.kt      # 6 tiers x 8 cutaway houses (48 total) + 6 hidden mottos
        │       │   ├── MovementAndHazards.kt# Walk, ladder snap, jump arc, cyclic elevators, shafts, steam pipes
        │       │   ├── PaintingSystem.kt    # Brush coat, roller boost, clear varnish, dry brush vat, room bonuses
        │       │   ├── EnemyAndTrapAi.kt    # Zippy Pint, Snatch Bucket, Betsy + Cane, Bucket Boss + Mixer
        │       │   ├── PaintEngine.kt       # 60 Hz fixed-step accumulator, adaptive music state, scoring
        │       │   └── PaintSaveCodec.kt    # Corruption-safe high scores, 48 motto words & settings codec
        │       ├── render/
        │       │   ├── PaintSprites.kt      # Texture loader & centralized dispose()
        │       │   ├── NeighborhoodBackdropRenderer.kt # Cover-aspect street horizons + parallax clouds
        │       │   └── HouseAndEntityRenderer.kt # Painter's order, cached walls, dark sonar/headlamp, GL_BLEND
        │       ├── input/
        │       │   └── PaintInputController.kt # Pointer-isolated D-pad + Jump/Use, hand-swap, keyboard
        │       ├── audio/
        │       │   └── PaintAudioController.kt # Adaptive Nutcracker cue switcher (16-Bit/POKEY), SFX pool, loops
        │       ├── ui/
        │       │   ├── GameUiPrimitives.kt  # Option A dark-first HUD bar, modal cards, buttons, hit-testing
        │       │   ├── StartupSplashController.kt # Tap-to-skip Happy Puppy intro controller
        │       │   └── PaintHudAndModals.kt # Top HUD, Title, Tier Grid, Motto Gallery, House Complete, Settings, About
        │       └── data/
        │           └── GameRepository.kt    # Local Preferences (rulesets, unlocked houses, mottos, audio/controls)
        └── test/java/com/happypuppy/paintpanic/sim/
            ├── HouseReachabilityTest.kt     # Verifies all 48 cutaway houses have valid ladders/elevators & >= 1 path to every panel
            ├── MovementAndHazardsTest.kt    # Ladder snap, jump over steam pipes, elevator dwell, open shaft plunge
            ├── PaintingAndTwistsTest.kt     # Coat progress, room bonuses, Roller 2x, Clear Varnish, Dry Brush Vat, Dark sonar
            ├── EnemyAiAndTrapsTest.kt       # Zippy Pint, Snatch Bucket roller steal, Betsy + Peppermint Cane, Boss + Mixer trap
            ├── SaveCodecTest.kt             # Round-trip high scores, 48 motto flags, settings, corrupt-string fallback
            └── ThemeContrastTest.kt         # WCAG >= 4.5:1 text & >= 3.0:1 UI accent contrast assertions
```

---

## 7. Phased Implementation & Verification Plan

### Phase 1: Repository Scaffold, Pure-Kotlin Simulation & 48-House Reachability Proofs
1. Scaffold `/Users/guy/dev/android/games/paint-panic/` (`com.happypuppy.paintpanic`, Gradle `9.9.2`, AGP `9.5.2`, libGDX `1.14.2`, `targetSdk = 36`, `copyAndroidNatives`, `useLegacyPackaging = false`, R8 + `proguard-rules.pro`, `gradle-daemon-jvm.properties` JDK 21, zero `INTERNET` permission, `AGENTS.md`, `CLAUDE.md -> AGENTS.md`, MIT `LICENSE`, synced skills).
2. Implement all `sim/` modules (`PaintModels.kt`, `HouseCatalog.kt`, `MovementAndHazards.kt`, `PaintingSystem.kt`, `EnemyAndTrapAi.kt`, `PaintEngine.kt`, `PaintSaveCodec.kt`) with zero Android or libGDX imports.
3. Write `>= 45` deterministic JVM unit tests covering every simulation rule, including `HouseReachabilityTest.kt` proving all `48` houses across all `6` skill tiers have complete floor connectivity and `100%` reachable wall panels, plus ladder snap, elevator shafts, steam pipes, Betsy + Peppermint Cane (`15 s`), Bucket Boss + Paint Mixer (`12 s`), Clear Varnish, Dry Brush + Paint Vat, Dark House sonar, save codec, and WCAG contrast tests.

### Phase 2: Custom 16-Bit Art, Contact-Sheet QA & *Nutcracker* + Foley Audio
1. Launch parallel `image-generator` subagents using the unified 16-bit SNES/Amiga pixel-art style prefix to generate all `6` neighborhood backdrops and `38` sprites on flat `#FF00FF` magenta (zero pink/magenta on subjects).
2. Run `scripts/process_sprites.py` via `uv` for BFS alpha-cut, enclosed interior cutout pass, 2px magenta despill, tight-crop/resize, and dark checkerboard contact-sheet QA; visually inspect and regenerate any asset with uncut pockets or fringe halos.
3. Copy `/Users/guy/dev/android/common/puppy_logo_w_word.png` to `assets/images/happy_puppy_logo.png` and wire `arcade_ui.fnt/.png`, `#0B1020` system splash, and adaptive vector launcher icon.
4. Run `scripts/generate_audio.py` to synthesize all `6` Tchaikovsky *Nutcracker Suite* music tracks in both `16-Bit Orchestra` and `Atari POKEY Classic` versions (`-6.0 dB` peak), `24` upgraded 16-bit SFX (`-0.7 dB` peak), and `2` mechanical loops (`-4.0 dB` peak), and verify every `.wav` file with `ffmpeg -af volumedetect`.

### Phase 3: Rendering, Multi-Touch Controls, Adaptive Audio & Option A UI
1. Implement `PaintSprites.kt`, `NeighborhoodBackdropRenderer.kt`, and `HouseAndEntityRenderer.kt` (strict painter's order, cached static house architecture, live wall coat/varnish/handprint layer, Dark House headlamp + sonar rings, pooled paint splashes and steam puffs, `GL_BLEND` hygiene, zero per-frame allocations).
2. Implement `PaintInputController.kt` (pointer-isolated D-pad + `JUMP`/`USE`, 1-tap hand swap, hardware keyboard) and `PaintAudioController.kt` (live music style switcher between `16-Bit Orchestra`, `Atari POKEY Classic`, and `Off`; reactive *March* / *Chinese Dance* / *Trepak* transitions; cooldown SFX pool; clean loop lifecycle; haptics; `reducedMotion`).
3. Implement `GameUiPrimitives.kt`, `StartupSplashController.kt`, `PaintHudAndModals.kt`, `GameRepository.kt`, `PaintPanicGdxGame.kt`, and `AndroidLauncher.kt`.

### Phase 4: Full Verification Gate, `Pixel_10` Smoke Test & Local Commit
1. Run full Gradle verification:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
2. Verify `16 KB` ELF page alignment (`align 2**14` or `2**16`) on all `lib/arm64-v8a/*.so` and `x86_64` entries inside `app-release.apk` via `llvm-objdump -p`.
3. Install and smoke-test `app-release.apk` on `Pixel_10` (`-s emulator-5564`) exercising `ARCADE 16-BIT` and `CLASSIC 1983` rulesets, ladders, elevators & open-shaft falls, steam pipe jumps, Betsy + Peppermint Cane, Bucket Boss + Paint Mixer, Clear Varnish, Dry Brush + Paint Vat, Dimmer Switch Dark House, live Music Style switching (`16-Bit Orchestra` <-> `Atari POKEY Classic`), Pause/Resume + `HOME` auto-pause, Motto Gallery, Settings, and About with clean `logcat` and verified screenshots in `screenshots/`.
4. Write `README.md` with screenshot gallery, Atari 8-bit *Bristles* & Tchaikovsky *Nutcracker Suite* heritage, architecture tree, and `[MIT](LICENSE)` link, then initialize local git and commit verified changes cleanly on `main` (never push to remote or publish to Google Play without explicit approval).
