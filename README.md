<div align="center">

# Strategy Defense 3 — Native Android Port

**A 2007 Flash game, rebuilt from its decompiled bytecode as a native Android app.**
<br>
No emulator, no WebView, no Ruffle, no ActionScript runtime: just Java, libGDX and OpenGL ES.

[![CI](https://github.com/Rifat-Rashid/Strategy-Defense-3-Android-Port/actions/workflows/ci.yml/badge.svg)](https://github.com/Rifat-Rashid/Strategy-Defense-3-Android-Port/actions/workflows/ci.yml)
![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![libGDX](https://img.shields.io/badge/libGDX-1.14.2-E74A45)
![Status](https://img.shields.io/badge/status-beta-blue)
![Offline](https://img.shields.io/badge/permissions-none-lightgrey)

<img src="docs/images/flash_vs_android.jpg" alt="The original 800x600 Flash level-select screen next to the same screen running full-screen on a 20:9 Android phone" width="100%">

</div>

---

## Why this project is interesting

Flash Player reached end-of-life in 2020, and with it thousands of browser games became unplayable.
The usual fix is to *emulate* Flash. This project does something different: it treats the original `.swf`
file as the **only specification** and turns it into a real Android game.

- **The game logic is not emulated, it is re-implemented.** 441 ActionScript 2 scripts were decompiled
  and deobfuscated. The 12,000-line battle script was ported to Java line by line, down to the order of
  every `random()` call and the original's harmless quirks, and runs on the same fixed 31 fps clock as the Flash movie.
- **Every number comes out of the bytecode.** Unit stats, tower stats, prices, specials, maps and the
  enemy AI decision tables are *parsed* from the decompiled code by scripts, never retyped by hand, then
  checked a second time by an independent validator that reads the code with a different technique.
- **The enemy AI is proven identical.** The original AI functions were executed in a test harness against
  the Java port across **32,844 situations** (every era, every price boundary, every random draw):
  **0 differences**.
- **The vector art keeps its Flash fidelity.** A custom renderer built on the JPEXS decompiler rasterizes
  every symbol and animation frame at phone resolution, records each frame's Flash registration point, and
  packs everything into texture atlases stored as **bit-exact lossless WebP** (18.8 MB of PNG down to 11.0 MB).
- **It was redesigned for a phone, not stretched.** The 800×600 (4:3) stage becomes a full-screen 20:9
  layout: menu backgrounds are widened beyond their original edges, touch targets are enlarged, the battle camera
  frames both castles, and desktop-only widgets (text fields, hover states) became touch UI that matches the game's art.

## Screenshots

<table>
  <tr>
    <td width="50%"><img src="docs/images/main_menu.jpg" alt="Main menu"><br><sub><b>Main menu.</b> The original 800×600 scene is widened to fill a 20:9 screen and the buttons are scaled up for touch.</sub></td>
    <td width="50%"><img src="docs/images/battle.jpg" alt="Battle"><br><sub><b>Battle.</b> Units, towers, projectiles and the HUD are driven by the ported simulation at 31 ticks per second.</sub></td>
  </tr>
  <tr>
    <td><img src="docs/images/map_select.jpg" alt="Map select"><br><sub><b>Map and landscape select.</b> 6 maps × 3 landscapes × 4 difficulties.</sub></td>
    <td><img src="docs/images/pause.jpg" alt="Pause menu"><br><sub><b>Pause menu.</b> Live audio and graphics settings over the frozen battle.</sub></td>
  </tr>
  <tr>
    <td><img src="docs/images/level_select.jpg" alt="Level select"><br><sub><b>Difficulty select.</b> The same symbols as the SWF, rendered at phone resolution.</sub></td>
    <td><img src="docs/images/delay_keypad.jpg" alt="Delay New keypad"><br><sub><b>Touch-first options.</b> The original desktop text field became an in-game keypad drawn with the game's own art.</sub></td>
  </tr>
</table>

<sub>Screenshots: debug build on a Pixel 10 emulator (2424×1080).</sub>

## From SWF to APK

```mermaid
flowchart LR
    SWF[("strategy-defense-3.swf<br/>(your copy)")]
    subgraph RE["Reverse engineering (reverse_engineering/tools)"]
        AS["Decompile + deobfuscate<br/>ActionScript 2<br/><i>JPEXS</i>"]
        DATA["Parse game data + AI tables<br/><i>data_extract.py, extract_ai.py</i>"]
        VAL["Independent validator<br/><i>validate_data.py</i>"]
        REN["Render symbols at target scale<br/>+ registration points<br/><i>SwfRender.java</i>"]
        UI["Widen menus, split buttons<br/><i>extend_menus.py</i>"]
        PACK["Atlas pack → lossless WebP<br/><i>TexturePacker, webp_atlas.py</i>"]
        SND["Sounds + HUD font"]
    end
    subgraph APP["Android app (app/)"]
        SIM["sim/ — Battle, AI, economy<br/>fixed 31 Hz step"]
        GFX["gfx/ — sprite timelines,<br/>atlas, WebP decoding"]
        SCR["screens/ — menus, battle,<br/>touch UI"]
    end
    SWF --> AS --> DATA --> VAL
    SWF --> REN --> UI --> PACK
    SWF --> SND
    DATA --> SIM
    PACK --> GFX
    SND --> SCR
    SIM --> SCR
    GFX --> SCR
```

| Stage | What happens | Where |
|---|---|---|
| **Decompile** | JPEXS FFDec exports all scripts with deobfuscation and identifier renaming. The root timeline and every symbol placement are dumped for layout work. | `tools/build_assets.sh` steps 3–4, `RootDump.java`, `SwfInventory.java` |
| **Extract data** | Regex + a small AS2 AST parser pull units, towers, specials, eras, maps, map modifiers and both AI decision tables into JSON. | `data_extract.py`, `data_asparse.py`, `extract_ai.py` |
| **Validate** | A line-based scanner re-reads the same source and asserts the JSON matches, so a parsing mistake cannot slip through silently. | `validate_data.py` |
| **Port the simulation** | `Battle.java` is a transliteration of the battle script: movement, targeting, projectiles, splash, castle damage, era progression, scoring and both AIs. | `app/.../sim/` |
| **Render the art** | `SwfRender` drives the JPEXS renderer job by job: individual symbols, nested animations, child clips with hidden depths, fixed rectangles for menus. Each frame is trimmed and its Flash origin is recorded so the game can place it exactly. | `SwfRender.java`, `jobs_*.txt` |
| **Adapt for phones** | Menu frames are rendered without their buttons and extended past their original edges; buttons become separate sprites so they can be enlarged without blurring the scene. | `extend_menus.py`, `one_line_label.py` |
| **Pack** | 1,455 unique regions in 306 animations are packed into 2048² pages and converted to lossless WebP. Each page is verified to decode bit-identical to the PNG before it is kept. | `pack_assets.py`, `webp_atlas.py` |
| **Play** | libGDX loads the atlas through a custom `TextureData` that decodes WebP with Android's `BitmapFactory`, replays the Flash timelines and draws the battle with a camera fitted to the device. | `app/.../gfx/`, `app/.../screens/` |

## By the numbers

| | |
|---|---|
| Original | SWF version 7 / ActionScript 2, 800×600 @ 31 fps, 5.9 MB |
| Port | 14 Java classes, ~4,200 lines, plus a Python/Java asset pipeline |
| Decompiled source analysed | 441 scripts; main battle script 12,093 lines |
| Enemy AI equivalence | 32,844 harness cases, 0 differences |
| Sprite atlas | 306 animations, 1,455 regions; 18.8 MB PNG → 11.0 MB lossless WebP |
| Release bundle | ~17.5 MB AAB, ~16 MB download on arm64 (R8 enabled) |
| Requirements | Android 7.0+ (API 24), landscape, fully offline, **no permissions** |

## What changed for mobile (and what deliberately did not)

**Kept exactly as in the original:** unit and tower stats, prices, damage, ranges, era timings, map
modifiers, scoring, AI behaviour and random distributions, sounds, and all art. Balance changes would need the rights holder's approval, so there are none.

**Adapted for touch and wide screens:**
- Full-screen 20:9 layout; menu art extended sideways; main-menu buttons scaled 1.68× for fingers.
- The battle camera zooms so both castles are always visible on any aspect ratio.
- Hover-only feedback became press states; the Delay New text field became a themed in-game keypad.
- The Android back button, app pausing and resuming, and local high scores stored on the device.
- Publisher and portal links (credits, "more games", sponsor badges) were removed.

Each difference is recorded in [`docs/FIDELITY_REPORT.md`](docs/FIDELITY_REPORT.md).

## Building it yourself

This repository contains **no original game material**: no SWF, decompiled code, art, audio, fonts or
extracted data. You generate all of it locally from your own copy of the game.

**Requirements:** JDK 17+, Android SDK, Python 3.9+ with `Pillow` and `numpy`,
[JPEXS Free Flash Decompiler](https://github.com/jindrapetrik/jpexs-decompiler) 26.x, and the libGDX
`gdx` and `gdx-tools` 1.14.2 jars (for TexturePacker).

```bash
# 1. Generate assets from your SWF (Linux, macOS, or Git Bash on Windows)
SWF=/path/to/strategy-defense-3.swf \
FFDEC_HOME=/path/to/ffdec \
GDX_JARS="/path/to/gdx-1.14.2.jar,/path/to/gdx-tools-1.14.2.jar" \
reverse_engineering/tools/build_assets.sh

# 2. Build and install
./gradlew installDebug
```

The pipeline was built against the SWF with SHA-256
`ba33840e24e498688b50eedef8af670d43fc779a7ce3c6135d181be00c317e8a`. Other versions produce a warning,
and data extraction stops if the code it parses differs.

## Tests

```bash
./gradlew testDebugUnitTest     # JVM unit tests, about 2 seconds
./gradlew lintDebug             # Android lint (warnings fail the build)
```

- **Golden master** (`BattleGoldenTest`): 30 seeded battles with a scripted player on every map and
  difficulty, plus demo mode. The full simulation state is fingerprinted every 250 ticks and compared with
  `app/src/test/resources/golden/battle.txt`, so any change in game behaviour fails the build. Regenerate
  with `-Pgolden.update=true` only for an intended change.
- **Enemy AI** (`EnemyAiTest`): `ai.json` and the AI decision code checked against the purchase tables in
  [`docs/ENEMY_AI.md`](docs/ENEMY_AI.md) for every era, every random roll and every money boundary (5,070 cases).
- Tests that need the generated game data are skipped on a clone without it, which is what CI runs.

## Repository layout

```
app/                         Android app (libGDX)
  src/main/java/.../game/
    sim/                     Battle simulation, AI, game data (pure logic, no rendering)
    gfx/                     Atlas + WebP loading, Flash timeline playback, battle renderer, UI helpers
    screens/                 Menu screens (frames 89–101 of the original) and the battle screen
reverse_engineering/
  tools/                     The SWF → assets pipeline (build_assets.sh is the entry point)
  reports/                   AI audit, feature audit, emulator test report, data extraction report
  vector_study/              Measurements behind the asset-size decisions
  function_map.json          Every original ActionScript function → its Java counterpart
docs/                        Specifications reconstructed from the original
```

## Documentation

| Document | Contents |
|---|---|
| [Original architecture](docs/ORIGINAL_ARCHITECTURE.md) | How the SWF is put together: timeline, frames, symbols, scripts |
| [Gameplay specification](docs/GAMEPLAY_SPECIFICATION.md) | Rules of a battle, eras, specials, win and lose conditions |
| [Combat and physics](docs/COMBAT_AND_PHYSICS.md) | Movement, targeting, projectiles, splash and castle damage |
| [Enemy AI](docs/ENEMY_AI.md) | The decision tables and how the port reproduces them |
| [Economy and progression](docs/ECONOMY_AND_PROGRESSION.md) | Income, prices, era bonuses, scoring |
| [Unit database](docs/UNIT_DATABASE.md) · [Tower database](docs/TOWER_DATABASE.md) · [Maps](docs/MAP_SPECIFICATION.md) | Extracted data, documented |
| [Audio mapping](docs/AUDIO_MAPPING.md) | Every sound and what triggers it |
| [Mobile UI specification](docs/MOBILE_UI_SPECIFICATION.md) | How each 800×600 screen maps to a phone |
| [Asset pipeline and size study](docs/ASSET_PIPELINE_OPTIMIZATION.md) | Vector vs raster, atlas formats, measured trade-offs |
| [Fidelity report](docs/FIDELITY_REPORT.md) | Every known difference from the original, with the reason for it |
| [Beta release notes](docs/release/BETA_RELEASE_NOTES.md) | What is in 1.0.0-beta.1 |

## Status

**1.0.0-beta.1.** The game is fully playable on all maps, landscapes and difficulties. The enemy AI and game data match the original, and audio, effects, options, pause and high scores all work. Known gaps are listed in the
[fidelity report](docs/FIDELITY_REPORT.md) and the [test report](reverse_engineering/reports/TEST_REPORT.md).

## Legal

This is an unofficial, non-commercial preservation and engineering project. It is not affiliated with or
endorsed by the original authors or publishers of *Strategy Defense 3*. All rights to the original game,
including its art, audio, code and name, belong to their respective owners. This repository contains only
original code and documentation; it does not distribute the game or any material extracted from it.
