# Asset pipeline optimization study (vector-first vs PNG atlas)

Scope: reduce the initial Google Play download of the native Android (Java + libGDX) port to < 20 MB without losing fidelity.
Scripts and raw measurement outputs are in `reverse_engineering/vector_study/` (set `VECTOR_STUDY_WORK` for their scratch directory). Sample SVG exports and other intermediates are derived from the original art and are not published.

Labels: **MEASURED** = produced by a script/command in this study (reproducible); **ESTIMATED** = derived from measured numbers with an explicit assumption. No emulator/device, gradle, or app file was touched; the timing runs were taken on a 16-core Windows desktop while another agent was building, so absolute times are noisy (+-20%).

---------------------------------------------------------------------------------------------------

## 1. Executive summary

* The original SWF (5.9 MB, 7.3 MB uncompressed) contains only **1.45 MB of bitmaps** (147 images, of which 127 are used by gameplay art) and **3.09 MB of shape data** (1199 shapes, 1.0 M edges, but only 0.71 MB raw belongs to the 389 shapes our sprites actually use). The shipped atlas (18.3 MB) is a ~10x inflation of what the SWF stores, caused by (a) rasterizing every animation frame of every symbol, (b) mirrored left/right variants stored twice, (c) PNG being a poor container for this content.
* **Most game art is NOT vector.** Units, death animations, projectiles, effects, build boxes and the title are *bitmap fills* (small JPEG3/Lossless2 images, 40x55..130x120 px) placed with matrices and alpha color transforms. Only castles, towers, tiles, decor, big buttons and the pause screen are true vector paths. A vector-first (SVG) pipeline would therefore mostly re-embed bitmaps; the real win is "bitmap parts + transform timeline".
* **Enemy units are NOT color-transformed copies** of player units (`archer_mc` vs `archer2_mc` are separate symbols using different bitmaps with different drawings/poses; no ColorTransform involved). Tinting saves **0 regions**. What *is* shared: every left-facing frame (`_2`, `_4`) is a pure `scaleX=-1` matrix mirror of the right-facing frame in the SWF -> **427 of 1454 regions (29 %) / 21 % of atlas bytes can be dropped with a draw-time flip**.
* **A < 20 MB download is reachable with cheap, low-risk changes alone** (no vector renderer): single-ABI delivery via AAB, R8 release build, lossless WebP atlas (or oxipng-class PNG), mirror-by-flip, WebP/JPEG menus, audio re-encode -> **~12 MB (WebP path) / ~17 MB (PNG-only path)**, both ESTIMATED from measured components. A hybrid "original bitmaps + transform timeline" for units/deaths/projectiles brings it to ~10.5 MB and cuts GPU texture memory by roughly 4 Mpx; a vector castle/button path (needs a rasterizer) is optional and only worth ~1.5-2.5 MB.
* No Flash feature that blocks the hybrid was found: **0 filters, 0 blend modes, 0 morph shapes, 0 DefineShape4/scale-9, 0 focal gradients, 0 hairline strokes, 0 clip-depth masks in the shipped symbols.** The risky items are additive color transforms (explosions/projectiles), radial gradients with alpha, and bitmap-fill smoothing; see section 7.

---------------------------------------------------------------------------------------------------

## 2. Baseline (current pipeline)

### 2.1 Sizes by category (MEASURED: `baseline.py`, APK unzip)

| Part | Raw bytes | Deflate-9 (what Play serves, approx.) | Notes |
|---|---:|---:|---|
| `assets/atlas` (game.atlas + game..game7.png, 7 pages: 6x 2048^2 + 1x 2048x1024) | 18,268,625 | 17,814,305 | PNG pages barely compress (-2.5 %). 1454 regions, 25.27 Mpx used of 29.4 Mpx |
| `assets/ui` (12 menu JPG 2736x1080/1440x1080 + pause_bg.png) | 2,944,030 | 2,524,576 | JPG, upscaled 1.8x from ~800x512 source JPEGs plus composited text/icons |
| `assets/audio` (43 mp3 + 5 wav) | 2,120,449 | 2,056,208 | `backMenu.mp3` alone = 1,500,474 B (128 kbps, ~94 s) |
| `assets/data` (json) | 370,886 | 32,910 | negligible after deflate |
| `assets/fonts` (2 ttf) | 28,512 | 14,471 | |
| `lib/` 4 ABIs (arm64-v8a, armeabi-v7a, x86, x86_64; libgdx + libgdx-freetype) | 4,069,944 | 1,983,093 | stored uncompressed in the debug APK; no `abiFilters`/splits in `app/build.gradle.kts` |
| dex (debug, 8 files) | 9,092,000 | 3,158,000 | debug build, no R8 |
| other (res, arsc, manifest, META-INF, kotlin) | ~0.2 MB | ~0.11 MB | |
| **Debug APK** | **33,809,303** | **27,695,301** (deflate-9 of every entry) | |

Roughly: atlas = 64 % of the estimated download, UI JPG 9 %, audio 7.4 %, native libs 7 %, dex 11 %.

GPU memory: 7 pages as RGBA8888 = 6 x 16.78 MB + 8.39 MB = **109.1 MB** resident at startup (MEASURED arithmetic; `Assets` loads all pages eagerly) plus 11.8 MB per 2736x1080 menu texture.

### 2.2 Atlas regions per category (MEASURED: `baseline.py`, `region_study.py`)

`sprites.json` has 305 anims / 2757 frames; `pack_assets.py` already dedupes identical frames to **1454 unique regions**. Zoom = px per Flash unit.

| cat | meaning | anims | frames | regions | Mpx | zoom | per-region optimized RGBA PNG (MB) | % of atlas bytes |
|---|---|---:|---:|---:|---:|---|---:|---:|
| d | death animations | 32 | 1010 | 625 | 2.54 | 1.3 | 3.56 | 23.1 |
| c | castles (2x65 frames) | 2 | 130 | 75 | 6.33 | 2.9 | 3.34 | 21.7 |
| u | units (walk/shoot, 4 variants each) | 76 | 832 | 244 | 2.28 | 1.3 | 2.98 | 19.4 |
| e | effects | 32 | 455 | 219 | 3.79 | 0.3-2.0 | 1.57 | 10.2 |
| btn | large menu buttons | 14 | 28 | 28 | 5.17 | 2.4 | 1.49 | 9.7 |
| box | build/train boxes | 60 | 120 | 120 | 0.85 | 2.0 | 0.70 | 4.5 |
| p | projectiles | 26 | 90 | 70 | 0.91 | 1.0 | 0.58 | 3.8 |
| w | towers | 15 | 15 | 15 | 0.38 | 4.0 | 0.36 | 2.3 |
| title | title art | 5 | 5 | 5 | 1.20 | 1.8 | 0.35 | 2.3 |
| special | special-weapon icons | 2 | 18 | 18 | 0.21 | 2.0 | 0.14 | 0.9 |
| ui / hud / t / o / castlebar / muncul | misc | | | 6/6/10/6/3/4 | 0.26/0.80/0.34/0.17/0.02/0 | | 0.12/0.08/0.07/0.06/~0/~0 | 2.3 |
| **total** | | 305 | 2757 | **1454** | 25.27 | | 15.39 | 100 |

Dominant categories: **d + c + u = 64 % of bytes**, d+u+e+p+box = 62 % are bitmap-based art (see 5.2).

---------------------------------------------------------------------------------------------------

## 3. Cheap wins on the current raster pipeline (all MEASURED unless noted)

Scripts: `atlas_study.py`, `atlas_study2.py`, `region_study.py`, `region_webp.py`, `webp_study.py`, `menu_study.py`, `mirror_study*.py`, `neardup.py`. No pngquant/oxipng/cwebp/ffmpeg are installed; Pillow 12.2 (with WebP, no libimagequant) and a numpy/scipy median-cut quantizer (`quant.py`) were used.

### 3.1 Atlas page compression (7 pages, 18,113,643 B of PNG)

| Variant | Total bytes | vs current | Fidelity (premult. RGBA, vs current) | Loadable by libGDX `Pixmap` on Android? |
|---|---:|---:|---|---|
| Current (Java ImageIO PNG) | 18,113,643 | - | - | yes |
| PNG re-encode (Pillow optimize, level 9) + zero RGB of alpha=0 pixels | 14,783,617 | **-18 %** | lossless (PSNR inf) | yes. oxipng/zopfli would give a further ~3-8 % (ESTIMATED, not installed) |
| **WebP lossless (method 6)** | **9,801,582** | **-46 %** | lossless (PSNR 99/inf, maxdiff 0) | **no**: gdx2d/stb has no WebP; needs `BitmapFactory` -> `Pixmap`/`GLUtils` loader (Android-only) |
| WebP lossy q95/q90/q80 + alpha | 6.80 / 5.82 / 4.79 MB | -62..-74 % | PSNR 33-41 dB, maxdiff 140-240 at alpha edges | same loader; **rejected**, alpha fringes |
| 256-color palette per page (median cut, premult. space) | 3,338,971 | -82 % | PSNR 33.2-38.5 dB, maxdiff 67-102 (banding on gradients, AA edges) | yes (P8 expands to RGBA on load) |
| 256-color palette per *sprite* (region) | 6,727,575 (vs 15,394,239 per-region RGBA PNG) | -56 % | mean PSNR by cat: u 40.7, d 47.2, c 49.0, btn 48.2, e 85 (flat) | needs runtime packing (palette per sprite cannot share an atlas page) |
| Posterize RGBA to 6 / 5 / 4 bits + PNG | 11.2 / 9.1 / 6.3 MB | -38 / -50 / -65 % | PSNR 50 / 45 / 39 dB (4444 = 37.6-41.9 dB) | yes; 4444 also halves GPU memory but bands gradients |

Decode time (desktop Pillow, all pages, 29 Mpx): PNG 0.20 s, WebP lossless 0.44 s (2.2x). On a phone expect roughly 5-8x desktop: PNG ~1-1.5 s, WebP-lossless ~2.5-3.5 s total for 7 pages (ESTIMATED); mitigate by loading pages lazily/asynchronously per screen.

### 3.2 Structural trims

| Item | Result |
|---|---|
| **Mirror-by-flip** (left-facing `_2`/`_4` variants of `u_` and `d_`) | Verified in the SWF XML: all 19 player and all enemy unit symbols, and all death symbols, build frame 2 / 4 as a `scaleX=-1.0` PlaceObject move of frame 1 / 3 (translate 40 px mirror axis). **427 regions (29 %), 3.27 MB of the 15.39 MB per-region PNG (21 %)** are mirror-only (u: 122 regions / 1.49 MB; d: 305 / 1.78 MB). Pixel comparison of the stored regions (second variant vs flipped first variant, best +-3 px shift, mean abs premultiplied error): <0.5 for 5 % (d) / 14 % (u) of frames, <3 for 48 % (d) / 62 % (u) cumulatively, the rest higher. The SWF defines the left variant purely as a mirror matrix, so the residual is attributed to sub-pixel registration/AA of the separately rendered second variant at zoom 1.3 (plausible but not proven per frame); the flip must be validated visually before adopting. Needs `Anim.draw` to support a flip with axis offset (ax' = w - ax plus the 40 px axis). |
| Near-duplicate (non-identical) hold frames | Only 35 extra regions / 0.56 MB (3.6 %) have mean abs diff < 0.3 inside the same anim after the existing exact-hash dedupe (c 3, d 10, e 2, u 20). Not worth special handling beyond `pack_assets.py`'s current exact dedupe. |
| Lower zoom (resampled from existing regions, WebP lossless bytes at scale 1.0 / 0.75 / 0.62 / 0.5) | d 3.06/2.25/1.68/1.19 MB, u 2.32/1.64/1.24/0.90, c 2.02/2.28/1.73/1.28, btn 0.94/1.25/0.96/0.72, e 1.06/1.23/0.91/0.66. Savings are real for u/d (bitmap art shrinks cleanly) but poor for castle/buttons at 0.75 (resampling adds AA noise; a true re-render at the lower zoom would be needed). Units are already at ~1.1x the 1080p device density (zoom 1.3 vs 0.65 x 1.8), so little headroom without visible softening. Treat as a per-device-tier option, not a default. |
| Menu backgrounds -> WebP | 12 JPG = 2,750,636 B. WebP q80 = 972,056 B (mean PSNR 42.7 dB, min 37.5); q70 785,564 (41.1/35.8); q60 715,774 (40.3/34.8); JPEG q70 = 1,519,477 (40.4/34.1); WebP q75 at 0.75 scale = 565,322 (36.5/30.9). **Recommended: WebP q80, -1.78 MB.** libGDX cannot decode WebP, so use `BitmapFactory`; or JPEG q70 (-1.2 MB) with no code change. The SWF's own source backgrounds are 18 JPEG2 images of ~800x512 (924,238 B total); the existing 2736x1080 JPGs are 1.8x upscales with text/icons composited on top. |
| ETC2 (GLES 3.0, minSdk 24 is fine) | Not measurable here (no etc2comp). ETC2 RGBA8 EAC = 8 bpp: 29.4 Mpx pages -> 29.4 MB GPU (-73 % vs 109 MB), but files compress badly (ESTIMATED ~60-70 % of 29 MB, i.e. **larger than WebP-lossless 9.8 MB**) and block artifacts on hard cartoon outlines/alpha edges are likely. Use only as a memory option on weak devices, not for download size. RGBA4444 (-50 % GPU memory) measured at 37.6-41.9 dB PSNR. |
| Audio | 2,120,449 B; `backMenu.mp3` is 71 % (1.5 MB, 128 kbps, ~94 s). ESTIMATED re-encode (no encoder installed): 64 kbps -> -0.75 MB, 48 kbps -> -1.0 MB; effects total only ~0.6 MB. SWF source audio is the same MP3 data (2,048,209 B of DefineSound), so there is no higher-quality source to lose. |
| Native libs / ABI | `app/build.gradle.kts` has no `abiFilters` or splits; `lib/` holds 4 ABIs (arm64 976,624 B, v7a 927,608, x86 1,061,712, x86_64 1,103,960 raw; 481 / 462 / 517 / 522 KB deflated). Shipping an **AAB** makes Play deliver one ABI: -1.50 MB deflated (27.7 -> 26.2 MB) MEASURED sizes. `libgdx-freetype.so` is 0.4 MB of each ABI (+0.3 MB of dex); dropping FreeType by pre-generating the HUD `BitmapFont`s would save a further ~0.4 MB per ABI (ESTIMATED, only if the HUD font sizes are fixed). |
| Dex / R8 | Debug dex is 9.1 MB raw / 3.16 MB deflated. `release` already has `optimization { enable = true }` (R8). ESTIMATED release dex 1.2-2.0 MB deflated (libGDX + androidx + kotlin stdlib are most of it) -> about -1.6 MB. No release build exists in the repo, so this is not measured. |

---------------------------------------------------------------------------------------------------

## 4. What the SWF actually contains (MEASURED: `swf_tags.py`, `parse_swf_xml.py`, `analyze_features.py`)

| Tag type | Count | Bytes (in SWF, uncompressed) |
|---|---:|---:|
| DefineSound (MP3) | 51 | 2,048,209 |
| DefineShape / 2 / 3 (no Shape4, no morph) | 543 / 182 / 474 = 1199 | 654,027 + 656,121 + 1,784,854 = 3,092,604 (zlib: 2,356,592; edge data is bit-packed and barely compresses) |
| DefineBitsJPEG2 / JPEG3 / Lossless2 | 18 / 79 / 50 | 924,274 / 406,511 / 118,122 = **1,448,907** (9.77 Mpx) |
| DefineSprite | 639 | 363,863 (zlib 112,917) - **all timelines/matrices/color transforms of all animations** |
| Other (fonts, text, buttons, scripts, tag 253 x18 = 210 KB unknown) | | ~0.4 MB |

* Shape geometry: 1,004,812 edges (147,679 curved), 14,371 solid / 275 linear-gradient / 55 radial-gradient / 715 smoothed-clipped-bitmap (0x41) / 14 repeating-bitmap (0x40) fill styles. 219 shapes are bitmap-filled, 179 contain a gradient. 978 unique geometries among 1199 shapes (221 duplicates, 48 of those are recolors).
* Closure of the shipped symbols (all jobs_*.txt targets): 389 shapes, 312 sprites/buttons, 231,123 edges, **127 bitmaps (480,879 B in the SWF; 1,394,177 B as optimized RGBA PNG; 980,460 B as WebP lossless)**.

Per category (closure of the render jobs; `analyze_closure.py`):

| cat | shapes | edges | bitmaps (SWF bytes) | gradient shapes | nature |
|---|---:|---:|---|---:|---|
| u | 107 | 1,077 | 97 (352,108) | 6 | **bitmap parts**, ~3.2 parts per frame |
| d | 10 | 40 | 10 (32,543) | 0 | **one bitmap per death + a matrix/alpha tween** (1.0 part per frame) |
| e | 63 | 7,221 | 28 (80,139) | 6 radial | mixed bitmap + gradient vector, alpha and additive color transforms |
| p | 38 | 4,254 | 11 (58,265) | 5 | mixed |
| box / hud | 57 / 67 | 13,297 / 13,766 | 14 (63,182) | 8 / 12 | mixed (shared) |
| c | 59 | **130,653** | 1 (1,193) | 0 | **pure vector**, 53 leaf shapes/frame, 135 timeline frames (55 holds) |
| btn | 30 | 21,783 | 1 | 11 | vector with gradients |
| w | 15 | 9,465 | 0 | 2 | vector |
| t / o / pause / ui | 19 / 6 / 15 / 9 | 4,325 / 6,987 / 28,954 / 2,251 | 0 | | vector |
| title | 2 | 7,045 | 1 (47,439) | 0 | bitmap + vector |

---------------------------------------------------------------------------------------------------

## 5. Vector study results

### 5.1 SVG export (JPEXS ffdec 26.6.0 CLI; `ffdec.jar -format shape:svg -export shape ...` and `-format sprite:svg -selectid ... -export sprite ...`)

* `shape:svg` works for all 1199 shapes in 5.8 s. `sprite:svg` writes **one flat SVG per frame of the sprite itself, with nested sprites frozen at their first frame** (so `archer_mc` = 2 SVGs, not the 8-frame walk). A custom display-list walker is required to export nested animation; JPEXS SVG is only suitable for static shapes.
* Bitmap fills are exported as `<pattern>` + base64 **PNG** (re-encoded losslessly): 219 bitmap-filled shapes = 19.7 MB of SVG for 1.45 MB of original JPEG/zlib data. They must be excluded from SVG and reference the original bitmap instead.

Whole-library SVG size (MEASURED, `svg_measure.py`; minify = strip whitespace/comments, round to 2 decimals):

| Set | n | Raw SVG | Minified | Minified + deflate-9 |
|---|---:|---:|---:|---:|
| Pure-vector shapes | 980 | 22,670,953 | 22,520,528 | 6,849,067 (6.97 B per edge) |
| Bitmap-filled shapes, bitmaps stripped (paths only) | 219 | 19,708,808 incl. base64 | 721,846 | 227,304 |
| Everything, concatenated, base64 stripped | 1199 | | 23,242,374 | 6,371,415 |
| Same data in the SWF (binary) | 1199 | 3,092,604 | | 2,356,592 |

=> **SVG is ~2.7x larger than the SWF's own bit-packed shapes even after deflate.** If a vector path is built it should use a compact binary (delta-coded edges, quantized to 1/20 unit = twips, as in the SWF) and not SVG: for the shipped closure: 713,620 B raw SWF shape records vs 1,454,730 B SVG min+deflate (pure-vector shapes only).

Sample symbols, all frames exported by JPEXS vs atlas (`sprite_svg_measure.py`, bytes):

| Symbol | SVG frames | SVG raw | min+deflate | min+deflate w/o base64 bitmaps | Atlas frames | Atlas RGBA PNG | Atlas WebP-lossless | Atlas per-region P8 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| archer_mc (unit, 2 of 8 walk frames only in SVG) | 2 | 9,418 | 2,743 | 777 | 16 | 23,924 | 19,000 | 16,213 |
| sword_mc (unit) | 2 | 10,448 | 3,142 | 774 | 32 | 19,423 | 18,148 | 11,795 |
| mati1_mc1 (death, 80 atlas frames!) | 2 | 7,115 | 2,458 | 523 | 80 | 159,875 | 131,212 | 106,504 |
| tower1_mc | 1 | 20,155 | 5,881 | 5,881 | 1 | 18,206 | 11,454 | 6,309 |
| tower5_mc | 1 | 19,222 | 5,779 | 5,779 | 1 | 19,128 | 10,496 | 6,672 |
| istana1_mc (castle, 65 frames) | 65 | 3,914,352 | 1,050,960 | 1,029,781 | 65 | 1,532,125 | 1,014,242 | 480,106 |
| istana2_mc (castle) | 65 | 3,791,154 | 964,634 | 943,309 | 65 | 1,810,059 | 1,007,578 | 468,550 |
| ledakion_mc (explosion, bitmap+radial gradient) | 15 | 297,145 | 82,537 | 2,416 | 15 | 383,552 | 307,130 | 139,137 |
| ledakion2 | 10 | 12,200 | 728 | 728 | 10 | 99,682 | 62,456 | 52,853 |
| kilat_mc (lightning) | 22 | 220,684 | 73,009 | 1,667 | 22 | 26,689 | 19,456 | 17,915 |

Findings: per-frame SVG is **not** smaller than the lossless WebP atlas for the complex castle (1.05 MB vs 1.01 MB), and nested animations are not covered. It only wins for simple one-frame vector (towers: 5.8 KB vs 10.5 KB) and when bitmaps are shared. The real win is *shape library + timeline*, below.

### 5.2 Timeline analysis: transform-only vs distinct shapes (`analyze_timeline.py`, `parts_estimate.py`)

Simulated display lists over the closure of each category (PlaceObject2 only: no PlaceObject3):

| cat | timeline frames | ops placing a (new) character | ops that only move/transform | % transform-only ops | frames whose display list equals the previous one | leaf parts per atlas frame | Verdict for "shapes + transform timeline" |
|---|---:|---:|---:|---:|---:|---:|---|
| d (deaths) | 1,106 | 72 | 642 | **90 %** | 1,018 / 1,106 | **1.0** | 625 regions = 10 bitmaps + ~1,010 matrix/alpha records. ~99 % saving |
| e (effects) | 541 | 164 | 338 | 67 % | 409 | | mostly tweens of few bitmaps/gradients; large saving |
| p (projectiles) | 124 | 78 | 85 | 52 % | 73 | 4.0 | good |
| u (units) | 1,212 | 646 | 106 | 14 % | 696 | 3.2 | walk cycles swap parts per frame (frame-by-frame), but all parts come from 97 small bitmaps; 244 regions (2.98 MB) -> 0.73 MB of bitmaps (+ ~12 KB of per-frame part lists, ESTIMATED 3.2 parts x ~14 B x 832 frames) |
| c (castles) | 136 | 167 | 1 | 1 % | 55 | 53 | frame-by-frame destruction; shape library (427 KB raw) is shared across 81 distinct display lists |
| box/btn/hud/w/t/o/ui | single frames | | | 0 % | | | nothing to reuse across frames; static |

Estimated timeline file for all 2,757 atlas frames: <= 150 KB uncompressed, ~60 KB deflated (ESTIMATED: ~4,000 part instances for u/d/p x 14 B + castle display lists).

### 5.3 Reproduction-hard Flash features present in the SWF

MEASURED over the whole SWF (`analyze_features.py`) and over the shipped closure (`risk_features.py`):

| Feature | Whole SWF | Shipped art | Impact |
|---|---|---|---|
| Filters (blur/glow/drop shadow), PlaceObject3 | **0** | 0 | none |
| Blend modes | **0** | 0 | none (but see additive color transform) |
| Morph shapes / DefineShape4 / scale-9 grids | **0 / 0 / 0** | 0 | none |
| Clip-depth masks | 34 placements in 12 sprites | **0** in shipped closure | none for the current job set (needed only if menu/root content is ever vectorized) |
| Focal gradients | 0 | 0 | none |
| Gradients | 275 linear + 55 radial (spread=pad, RGB interpolation); 179 shapes | e: 6 radial, p: 5, btn 11, box/hud 8-12, pause 5 | straightforward in a rasterizer; alpha stops common |
| Hairline strokes | 0 (min stroke 0.5 px = 10 twips; shipped widths 0.5/1/2/3/4/5 px, 319 line styles in 258 shapes) | 62 strokes | strokes scale with the symbol (DefineShape<=3 semantic: always scaled, round caps/joins); mapping to ShapeRenderer/Path needs round joins and non-hairline min width |
| Bitmap fills | 715 smoothed-clipped (0x41) + 14 repeating (0x40); no non-smoothed | u 103, d 10, e 28, p 12, box/hud 19+6 repeat | bilinear smoothing with a fill matrix; repeating fills only in box/hud |
| Color transforms | 1,535 placements: 1,113 alpha-multiply only, 61 with additive RGB terms | alpha-mult: d 163, e 210, p 10; **rgb-mult**: c 33, t 16, e 8; **additive RGB**: e 16, p 16, special 5, t 2, u 2 (e.g. `bomb_mc`, `laser_mc`, `listesla_mc`, `pedang_mc3`, `jalan_mc`, `laut_mc`) | alpha-mult = `batch.setColor`; RGB-mult = `setColor`; **additive terms need a custom shader** (`out = in*mult + add`) or a pre-baked variant; SpriteBatch color is multiply-only |
| Translucent solid fills | 465 shapes | e 9, p 10, c 55 | fine in vector; in raster they bake into the PNG |
| Nested timelines / ActionScript driven frames (`foot`, `muncul`, `gotoAndStop(2)` for left facing) | 639 sprites, 434 DoAction | all | timeline playback must be baked by the exporter, not interpreted |
| Text / fonts | 280 EditText, 101 Text, 5 DefineFont2 | menu composites | already handled by baked menu images and `hud.ttf` |
| Sub-pixel registration | | all | `ax`,`ay` are measured in the trimmed image; a part-based format keeps exact matrices |

---------------------------------------------------------------------------------------------------

## 6. Rasterization prototype / load-time cost (MEASURED: `SwfRender` on this desktop; `resvg_bench.py`)

Command: `java -cp tools/out;ffdec/lib/* SwfRender sd3.swf jobs_all.txt <scratch>` (does not touch the repo outputs).

| Run | Frames | Wall time | Notes |
|---|---:|---:|---|
| Empty job file (JVM + SWF parse) | 0 | 1.10 s | |
| **Entire `jobs_all.txt` (286 jobs)** | **2,724** | **12.0 s** | ~10.9 s net = **4.0 ms/frame** incl. PNG encode |
| u (units) | 832 | 3.95 s | 3.4 ms/frame net |
| d (deaths) | 1,010 | 3.58 s | 2.5 ms/frame |
| e (effects) | 455 | 3.10 s | 4.4 ms/frame |
| c (castles) | 130 | 2.82 s | **13 ms/frame** (130 k edges) |
| box 120 / p 90 / w 15 | | 2.02 / 2.02 / 1.55 s | dominated by 1.1 s startup |

Lightweight SVG renderer: no JVM SVG library is on this machine apart from AndroidSVG 1.4 (found in the Gradle cache, `com.caverock.androidsvg`, not a dependency of this project; Android-only, uses `android.graphics`, supports gradients/patterns). The only native offline renderer available was the Python wheel `resvg_py` 0.5 (Rust resvg), used as a proxy for a native rasterizer: castle frames 15.7-21 ms each (first frame 50 ms), towers 5-6 ms, effects with embedded bitmap patterns 77-79 ms (slower than JPEXS) -> **no speed advantage over JPEXS' Java2D renderer** (castle ~13 ms). Output sanity check against JPEXS PNGs: PSNR 30-40 dB when aligned within 1 px, lower where JPEXS hides layers via `hide=` lists; gradients, alpha and bitmap smoothing render equivalently. Not a fidelity oracle.

Estimates for a phone (ESTIMATED, assumes 5-8x slower than this desktop for Skia/`android.graphics.Path` or a JPEXS-style renderer):

| Scenario | First-launch cost |
|---|---|
| Rasterize *all* 2,724 frames from vectors at today's zooms | 55-90 s -> unacceptable as a blocking first launch |
| Castles only, all 130 frames | 9-14 s; or lazily per destruction state (~65-105 ms the first time a state appears, then cached) |
| Bitmap parts only (127 bitmaps, 1.4 Mpx): decode + high-quality downscale to device density + `PixmapPacker` | <0.5-1 s |
| Decode lossless-WebP atlas instead (no rasterization) | ~2.5-3.5 s at every launch (vs PNG 1-1.5 s) |

Cache size if rasterized output is persisted in app storage: raw RGBA = 25.27 Mpx x 4 = **101 MB** (never store raw); as lossless WebP 9.8 MB; as PNG 14.8 MB (in `getFilesDir()`/`getCacheDir()`, keyed by device density tier + asset version).

---------------------------------------------------------------------------------------------------

## 7. Faction sharing (MEASURED: `analyze_faction.py`, `faction_bitmaps*.py`, SWF XML + AS docs)

* `docs/UNIT_DATABASE.md` section 3: enemy units use separate export symbols (`archer2_mc`, `sword2_mc`, ...); the AS (`munculChara`/`munculMusuh`) just picks the other symbol.
* In the SWF, each of the 19 pairs (player `X_mc`, enemy `X2_mc`) has its own leaf shapes with **different bitmaps**: shared bitmaps = 1 of 2..7 per pair (only the `muncul` overlay shape); player and enemy art differ in pose and facing (player = green armor seen from behind, enemy = red armor facing front; mean alpha difference 19-53 per pixel between best-matching player/enemy bitmaps, mean RGB e.g. player (34,124,27) vs enemy (125,56,25)); **0 ColorTransforms on any unit placement** (`ct` = 0 in all 19 pairs except `sword_mc3` pair: 1 each).
* "Red / blue" in names (e.g. `BLUE ION AIR STRIKE`, `RED ION JET`) are unit names, not faction recolors.
* Consequence: **tinting at draw time saves 0 atlas regions** for units/deaths. A hue shader cannot recreate a different drawing. The only faction-independent saving is the left/right mirror (section 3.2): 122 `u_` regions and 305 `d_` regions. Tinting remains useful for the 16 additive/RGB-mult color-transform placements in effects and for damage flashes, via a color-add shader.
* If a vector/skeletal format is built, the player and enemy symbols are simply two rigs sharing the same renderer; no geometry sharing is possible beyond the 1-2 common shapes per pair (`muncul`).

---------------------------------------------------------------------------------------------------

## 8. Options table

Download = approximate Play download (deflate of APK entries, MB). "Impact" columns are directional: + better, - worse, 0 neutral.

| # | Option | Download saved | Fidelity risk | Startup | GPU/RAM | Render perf | Effort | Status |
|---|---|---:|---|---|---|---|---|---|
| 1 | AAB with per-ABI delivery (and `abiFilters arm64-v8a, armeabi-v7a` for APK sideload builds) | -1.50 MB | none | 0 | 0 | 0 | trivial (build config) | MEASURED sizes |
| 2 | Release/R8 build (already enabled in `release`) | ~ -1.6 MB | low (keep rules for libGDX reflection) | slightly + | 0 | 0 | trivial | ESTIMATED |
| 3 | PNG re-encode (optimize + zero transparent RGB; or oxipng/zopfli) | -3.0 MB (-3.5..-4 MB w/ oxipng) | none | 0 | 0 | 0 | trivial (post-step in `pack_assets.py`) | MEASURED / ESTIMATED |
| 4 | **Lossless WebP atlas pages** | **-8.0 MB** (vs current deflate) | none (bit-exact) | - (+1..2 s decode, ESTIMATED; can be async/lazy) | 0 | 0 | medium (Android `BitmapFactory` -> Pixmap/GL upload, `inPremultiplied=false`) | MEASURED |
| 5 | Mirror-by-flip for `_2`/`_4` unit & death variants | ~ -2.1 MB on top of #4 (21 % of region bytes; -427 regions) | none (SWF itself mirrors by matrix); small anchor-math risk | + (less to load) | + (-2.4 Mpx) | 0 | low-medium (`Anim` flip + registration axis; `pack_assets.py` skips `_2/_4`) | ESTIMATED from MEASURED shares |
| 6 | Menus: WebP q80 (or JPEG q70) | -1.55 MB (WebP) / -1.0 MB (JPEG) | low (PSNR 42.7 / 40.4 dB; text edges) | +/0 | 0 | 0 | low | MEASURED |
| 7 | backMenu.mp3 128 -> 64 kbps (or 48) | -0.75 (-1.0) MB | low-medium (music quality) | 0 | 0 | 0 | trivial (offline encode) | ESTIMATED |
| 8 | 256-color per-sprite palettes + runtime packing | up to -8.7 MB vs per-region PNG (-56 %) | medium (gradient banding, mean PSNR 40-49 dB) | - (runtime pack seconds) | 0 | 0 | medium-high | MEASURED sizes |
| 9 | RGBA4444 / ETC2 textures | 0 (larger than WebP) | medium-high | + | **-50 % / -73 %** GPU memory | + | low-medium | ETC2 ESTIMATED |
| 10 | Lower zoom for bitmap art (u/d 1.3 -> ~1.0) | -0.5..-1.5 MB | medium (softer) | + | + | 0 | low (re-run `SwfRender` + `jobs_*.txt` zoom) | MEASURED (resampled) |
| 11 | **Hybrid: original bitmaps + exported transform timelines** for u / d / p (and e later), runtime-packed at device density | -1.7 MB on top of #4+#5 (u+d+p: 5.8 MB WebP -> ~0.94 MB incl. 0.1 MB timelines); -4.3 Mpx GPU; resolution independent | low-medium: needs exact matrix composition of nested tweens, alpha/ColorTransform, bitmap smoothing; JPEG3 source has its own artifacts (lossless store = no extra loss) | + / neutral (no raster, small decode) | + | 0 / - (3.2 SpriteBatch draws per unit instead of 1; fine) | high (exporter + runtime player + per-frame validation vs current atlas) | MEASURED inputs, ESTIMATED total |
| 12 | Vector path (compact binary shapes) for castle/btn/w/t/o/pause rasterized at load/lazily | -1.5..-2.0 MB on top | medium-high (gradients, strokes, AA parity with JPEXS; rasterizer on device ~9-14 s for castles or lazy) | - (secs on first launch, cached) | neutral | 0 | very high | ESTIMATED |
| 13 | SVG as storage format | negative (SVG min+deflate 2.7x the SWF shape bytes; castle SVG 1.0 MB vs WebP 1.0 MB) | n/a | - | n/a | - | | MEASURED - not recommended |
| 14 | Tint-by-color for enemy factions | 0 regions | n/a | | | | | MEASURED: enemy art is separate |

---------------------------------------------------------------------------------------------------

## 9. Recommendation: staged hybrid plan

Principle: raster atlas stays for complex pre-lit vector art (castles, buttons, towers, tiles, decor, pause); bitmap-based animation (units, deaths, projectiles) moves to "original bitmaps + transform timeline" only if the extra ~1.7 MB / GPU memory / resolution independence is wanted. The 20 MB goal does **not** require any vector renderer.

Running totals (download MB; baseline = 27.70 MB deflated debug APK; every row subtracts the saving of its step):

| Step | Action | Saving | Running total | Label |
|---|---|---:|---:|---|
| 0 | Current debug APK (deflate of all entries) | | 27.70 | MEASURED |
| 1 | Publish an AAB (one ABI per device) | -1.50 | 26.20 | MEASURED sizes |
| 2 | Release build with R8 (dex 3.16 -> ~1.6 MB) | -1.6 | 24.6 | ESTIMATED |
| 3 | Lossless WebP atlas pages (17.81 -> 9.80 MB) | -8.01 | 16.6 | MEASURED |
| 4 | Menus to WebP q80 (2.52 -> 0.97 MB deflated; pause_bg kept lossless ~0.12) | -1.4 | 15.2 | MEASURED |
| 5 | Mirror-by-flip (u/d `_2`/`_4`, -21 % region bytes) | -2.1 | 13.1 | ESTIMATED |
| 6 | backMenu 128 -> 64 kbps | -0.75 | 12.4 | ESTIMATED |
| **=> Cheap path total** | steps 1-6 | | **~12.4 MB (< 20 MB, 38 % margin)** | |
| 7 | (optional) u/d/p as original bitmaps + timelines, runtime-packed at device density | -1.7 | 10.7 | ESTIMATED |
| 8 | (optional) castle/button vector path | -1.5..-2.0 | ~9 | ESTIMATED, high risk |

Fallback path **without WebP** (no Android decoder work): steps 1, 2, PNG optimize (-3.0), mirror-by-flip (-3.1 = 21 % of 14.8 MB), menus as JPEG q70 (-1.2), audio (-0.75): 27.70 -1.50 -1.6 -3.0 -3.1 -1.2 -0.75 = **~16.5 MB (ESTIMATED, still < 20 MB)**. Adding oxipng/zopfli (ESTIMATED -0.5..-1 MB) gives ~15.5 MB.

Order of implementation (highest value / lowest risk first):

1. **Build config**: release AAB, no code changes. Verify `lib/` and dex sizes in the produced bundle with `bundletool get-size total`. (1-2 steps, -3.1 MB.)
2. **`pack_assets.py` post-pass** (do not edit the original inputs): lossless PNG re-encode now; then switch atlas pages to WebP lossless. On Android add a small `TextureData` implementation that decodes with `BitmapFactory.Options{inPremultiplied=false, inPreferredConfig=ARGB_8888}` and uploads via `GLUtils.texImage2D`/`Pixmap.setPixels`. Keep atlas filter Linear/Linear and region names unchanged, so `Assets.java` and `sprites.json` are untouched. Gate: pixel-exact comparison against the current PNGs (PSNR inf) plus a screenshot diff of the battle and menus.
3. **Mirror-by-flip**: in `pack_assets.py` skip regions of `_2`/`_4` anims whose `_1`/`_3` exists and write in `sprites.json` `"mirror":"<base anim>"`; in `Anim.draw` flip with `sx = -sx` about the registration point shifted by the mirror axis (40 px for the unit/death symbols: translateX -18 -> +58 px). Validate every frame by diffing the flipped render against the existing `_2/_4` PNGs (this study found <3 mean abs error after +-3 px alignment for only 48 % (d) / 62 % (u) of frames, so review the rest visually; if some frames are unacceptable keep them as explicit regions).
4. **Menus**: WebP q80 (or JPEG q70 if the decoder work in step 2 is deferred); load per screen as today (`releaseUi` already frees them). Optionally drop the 2736-wide side padding in favor of the 1440x1080 area plus the existing blurred stretch (`uiBlur`), since the side areas are flat (ESTIMATED additional -0.2..-0.4 MB).
5. **Audio**: re-encode `backMenu.mp3` (and `backMain.mp3`) at 64 kbps joint stereo / OGG or AAC; keep SFX.
6. **Memory**: load atlas pages lazily by category (battle vs menu) and consider RGBA4444 for `d_`/`e_` pages on low-RAM devices (PSNR 37.6-41.9 dB); with mirror-by-flip the atlas should repack to ~6 pages (~92 MB RGBA8888) from 7 (109 MB).
7. **Optional skeletal bitmaps (u/d/p, later e)**: extend `SwfRender`-style tooling to emit (a) the used bitmaps (127; 0.98 MB WebP lossless) and (b) per-frame part lists with composed matrices and alpha/ColorTransform (d: 1 part/frame; u: 3.2). Runtime: downscale parts to device density on first launch (<1 s ESTIMATED), pack with `PixmapPacker`, cache in app storage (<= 1-2 MB WebP), draw parts with `SpriteBatch` (+ additive-color shader for the 16 effect/projectile cases). Validate each frame against the current atlas regions (PSNR >= 40 dB expected).
8. **Do not** pursue SVG storage or a full vector renderer for the whole game; revisit only castles/buttons if a binary vector format and rasterizer are justified by a further size target.

Fidelity safeguards for every step: keep the old atlas build reproducible; add a regression script that renders N representative frames (units in all 4 variants, deaths, castle states 1/30/65, tower 5, explosion `ledakion_mc`, `kilat_mc`, `listesla_mc`) from both pipelines and reports PSNR/max-diff; require lossless (steps 1-3) or >= 40 dB (menus, skeletal).

---------------------------------------------------------------------------------------------------

## 10. Files produced (all under `reverse_engineering/vector_study/`)

`baseline.py`, `atlas_study*.py`, `region_study.py`, `region_webp.py`, `webp_study.py`, `menu_study.py`, `mirror_study*.py`, `neardup.py`, `quant.py` (premult. median-cut palette quantizer); `swf_tags.py`, `parse_swf_xml.py`, `bitmaps_info.py`, `analyze_{features,closure,timeline,faction}.py`, `risk_features.py`, `parts_estimate.py`, `bitmap_cost.py`, `faction_bitmaps*.py`; `svg_measure.py`, `sprite_svg_measure.py`, `resvg_bench.py`; `*_out.txt` / `*.json` raw measurements; `jobs/` (per-category slices of `jobs_all.txt` used for timing); `samples/` (5 JPEXS SVG exports: archer_mc, mati1_mc1, tower5_mc, ledakion2, kilat_mc; proprietary art, keep private).

Caveats: timings are from a busy desktop; SWF `UnknownTag` 253 (18 blobs, 210 KB) was not decoded; the faction pixel comparison used the best-matching bitmap with flips, enough to show different artwork but not an exhaustive per-frame pairing; ETC2, oxipng/zopfli, R8 dex size and audio re-encode were not run (tools absent / no release build) and are labelled ESTIMATED.

## 11. Implemented (2026-12-08)

| Step | Change | Result |
|---|---|---|
| Atlas pages → lossless WebP | `tools/webp_atlas.py` runs after TexturePacker, verifies every page decodes bit-identical (RGB under alpha 0 kept with `exact`), rewrites `game.atlas` | 18.11 MB → 10.90 MB (MEASURED) |
| Menu art → WebP q80 | `tools/pack_assets.py` writes opaque UI art as lossy WebP q80, transparent UI art as lossless WebP | `assets/ui` 2.9 MB → 1.1 MB (MEASURED) |
| Runtime decoder | `gfx/WebpTextureData` (managed `TextureData`, Android `BitmapFactory`, un-premultiplied ARGB_8888 copied into an RGBA8888 `Pixmap`) used for atlas pages, menu images and the blur backdrop | Atlas load 837 ms on the Pixel 10 emulator, cold start `am start -W` TotalTime 1024 ms (MEASURED). The PNG load time was not measured on the device |
| Debug APK | | 33.81 MB → 25.74 MB (MEASURED) |

Visual check on the emulator: menus, map select and battle sprites look identical to the PNG build, with no
alpha fringes (MEASURED by screenshot). Not done yet: mirror-by-flip (needs per-frame visual validation),
audio re-encode, App Bundle / release + R8 (publishing needs the owner's authorization).

Pipeline order: `SwfRender` jobs → `extend_menus.py` (menu PNGs) and `one_line_label.py` (btn_2345) →
`pack_assets.py` → TexturePacker → `webp_atlas.py`.
