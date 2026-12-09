# Mobile UI Specification

How the 800x600 Flash stage is presented on landscape phones. Gameplay, prices and timings are
unchanged; only presentation and input are adapted. Status tags: **VERIFIED** (checked on the Pixel 10
emulator, 2424x1080), **INFERRED**, **UNKNOWN**.

## 1. Coordinate spaces

| Space | Definition | Used by |
|---|---|---|
| Stage | Original Flash units, 800x600, y down | SWF data, menu hit areas, AS ports |
| UI | Height fixed at 600, width = 600 x screen aspect (1346.7 on 2424x1080); `px` = screen px per UI unit (1.8); stage origin at `ox = (w - 800) / 2` | Menus, battle HUD (`gfx/Ui`) |
| Stage-fit | 800 units across the screen width, height `800 * H / W` (356.4), vertical scroll | Map select (frame 93) only (`Ui.beginStage`) |
| World | Battle map units; camera zoom = UI units per world unit, default `stripTop / 514` | `BattleRenderer` |

Text uses `Ui.text(size)` where `size` is the em height in units of the active camera. FreeType fonts
are generated at the quantised pixel size: even numbers below 40 px, otherwise multiples of 4. **VERIFIED**

## 2. Menu art

* Every menu frame is rendered from the SWF **without its buttons** at 1.8 px per unit (native on a
  1080-px-tall screen) with the render rect widened to stage x -360..1160 (1520 units, enough for
  aspect ratios up to 2.53). **VERIFIED**
* `reverse_engineering/tools/extend_menus.py` fills the transparent margins outside the original art.
  Each row continues the outermost fully covered column: the wall bands on the left, the sky on the right.
  Rows above the art's top continue the first covered row. Dark outline pixels are never streaked. The
  original art is composited on top, so SWF content past the stage edge (silhouettes, dome) is kept.
  Frames with a ragged edge (99/101) follow each row's own edge. The original SWF is not modified. **VERIFIED**
* If a screen is wider than the extended art, `Ui.drawStageImage` falls back to a darkened, blurred
  copy behind it. **VERIFIED** (code path); not reachable on 2424x1080.
* Buttons are separate sprites (`btn_<symbol>`, up/over frames rendered at 2.4 px/unit) drawn at
  **1.68x** their original stage scale (`MenuScreen.BIG`), laid out in rows that fit the wide screen.
  Hit rectangles come from the sprite bounds. **VERIFIED**

### Main menu (frame 91) — owner's layout
* Backdrop lowered by 30 UI units so the whole castle on the rock is visible.
* Title logo (#2330) at 0.58x, centred at the top above the castle. BG Games badge (#2325) top-left.
  Title line "Strategy Defense 3 The Final War" (#2332, cropped before the credit, with the #2326 underline) top-right; the "(c) by BelugerinGames 2007" part is not shown (owner request).
* Translucent MAIN MENU panel (#2327, up to 1080x274) at y 326 with the header text (#2331) and
  four buttons, 245 units apart: PLAY, OPTIONS, HELP, HIGH SCORES. The HIGH SCORES label (two lines in the
  original art) is re-flowed onto one line at the same glyph size and baseline by
  `tools/one_line_label.py` (run on `rendered_menu2.txt` after re-rendering `jobs_menu2.txt`).
* CREDITS and DEMO are not shown, at the owner's request (demo mode remains in the source).
* HIGH SCORES screen: main-menu backdrop and logo, local top-10 (name, level, map, score) in a
  MAIN MENU style panel, BACK on the right.

### Other frames
| Frame | Layout |
|---|---|
| 92 Difficulty | Original title and panel in the backdrop; EASY / NORMAL / HARD / EXTREME / BACK in one row at y 330 |
| 93 Map select | Fills the screen width (map thumbnails at 1.68x on screen), scrolls vertically by drag (2 % threshold), scroll indicator at the right edge; starts at the top |
| 94 Help, 95 | BACK parked right of the stage area |
| 96 Options | Sliders and radios at original positions, knobs and radios enlarged 1.68x. The Delay New box sits at the original EditText #2487 position; tapping it opens an in-game keypad (MAIN MENU panel, stencil "DELAY NEW" art from shape #2489, keys 0-9 / DEL / OK / CANCEL, OK enabled only for 10-180; back or tapping outside cancels). DEFAULT and BACK on the right |
| 98/99 Results | BACK (#2498) at 2x original scale |
| 100/101 Results + name | Name field opens the text keyboard; SUBMIT saves to the local top-10 (no network) |

Android back: goes back one menu level. On the main menu it exits.

## 3. Battle HUD
* Bottom bar: the original `hud_bar` / `hud_demo` art 3-slice-stretched to the screen width (caps 150 /
  170 px) at 1.15x. 12 boxes, `boxStep = min(82, (w - 2*112*1.15) / 12)`, prices under each box,
  PREV/NEXT orbs at the ends.
* A 26-unit strip above the bar shows the selection tooltip (auto-shrinks), plus LEVEL, NEW countdown and MONEY,
  right-aligned.
* SPECIAL button top-left (top-right, left of pause, on map 4 where the original moves it). Pause button
  top-right.
* Pause overlay: `pause_bg` with touch CONTINUE / QUIT, volume sliders, quality and particle radios, DEFAULT.

## 4. Touch input (battle)
| Gesture | Action |
|---|---|
| Tap box | Tooltip on touch down; buy or train on release inside the box |
| Tower box | Enters placement mode; highlighted tiles accept a tap (diamond hit test); Android back cancels |
| One-finger drag | Pan the map |
| Pinch / mouse wheel | Zoom 0.75x - 2.2x of default |
| Android back | Cancel placement, otherwise pause |
| App to background | Battle pauses (`cekPause`), audio suspends, settings save |

## 5. Known deviations from the original presentation
* Menu art is extended sideways; the main menu is re-laid out (sections 2 and 3). **VERIFIED**
* Buttons are 1.68x larger than the original. **VERIFIED**
* HIGH SCORES is local-only (no online board). **VERIFIED**
