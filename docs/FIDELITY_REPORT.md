# Fidelity Report — Strategy Defense 3 Android port (1.0.0-beta.1)

How closely the native port matches the original SWF (`strategy-defense-3.swf`, AS2, 800x600, 31 fps).
Tags: **VERIFIED** (checked against the decompiled AS and/or on the emulator), **INFERRED**, **UNKNOWN**.

## 1. Verification performed

| Check | Method | Result |
|---|---|---|
| Enemy and demo AI (`kompAI`, `kompAI2`, `sai`, `sai2`, tower building, AI specials) | The AS functions were run in a JS harness next to `Battle.aiTick`: every era, every random roll, money at price-1 / price / price+1 (32,844 cases) — `reverse_engineering/reports/AI_AUDIT.md` | Identical events and `random(n)` calls. One demo-only mismatch (enemy special not armed in era 0) **fixed** |
| Data tables | AS re-extracted with separate parsers and compared with `assets/data/*.json`: 45 unit types for both sides, shots, 15 towers, 15 enemy purchase eras, 6 map grids, 60 tooltips, prices, 15 specials — `reverse_engineering/reports/FEATURE_AUDIT.md` | No differences |
| Economy, era unlocking, specials, castle damage, win/lose, score, results frames | Line-by-line review — FEATURE_AUDIT | MATCH |
| Sounds and effects | Review of every trigger — FEATURE_AUDIT | 3 mismatches **fixed** (section 3) |
| Gameplay flows | Emulator run (Pixel 10, 2424x1080) — `reverse_engineering/reports/TEST_REPORT.md` | No crashes. All 9 areas pass; the win frame was reached only with a temporary debug hook |
| Release build (R8) | Signed test copy on the emulator, extreme battle into era 1 | No crashes; PSS 59 MB |

## 2. Simulation model (VERIFIED)
* Fixed 31 Hz step (at most 5 steps per frame). `setInterval` timers are emulated with ms accumulators. The exact timing of Flash intervals relative to frames is **INFERRED**.
* The display list is emulated with a depth-ordered map. The `attach`/`swapDepths` semantics, the depth layout and the original depth-wrap quirks (including the `derahKe` typo) are kept.
* NaN comparisons, `random(n)` = int 0..n-1, `Math.floor` / `ceil` placement and the crossed castle naming (`istana1` = enemy) all follow the AS.
* `gotoAndStop(0)` is clamped to frame 1 (**UNKNOWN** in Flash, visually identical).

## 3. Fixes made after the audits (beta.1)
| Issue | AS reference | Fix |
|---|---|---|
| Castle-hit smoke, debris, fire/water, big explosion, `backLedak` and the player-side `ledak_mc` ran on every hit, even after destruction | `DoAction_2.as` 8571-8750 / 9554-9725 | Moved into the 1-in-5 roll inside the castle-standing branch; the enemy side's `ledak_mc` still runs on every hit (`Battle.castleHit`) |
| `backLedak` missing when a unit is killed by shot id >= 13 | 9111, 10113 | Added in `Battle.kill`, independent of the effects option |
| Enemy fire shot `backApi` was muted when effects were off | 9751 | Plays before the effects check (`Battle.unitHit`) |
| "SNIPER TRUCK, ADDED" / "LASER DESTROYER, ADDED" / "BLUE ION AIR STRIKE, ADDED" were missing the comma | 1585, 1229, 880 | Special-cased in `Battle` |
| Demo mode: enemy special not armed in era 0 | `sai()` 149 | `musuhSpecial` set unconditionally |
| Graphic quality option had no effect | `cekQua` | LOW → nearest-neighbour atlas sampling, MEDIUM/HIGH → linear (`Assets.applyQuality`); the mapping is **INFERRED** |

## 4. Intentional deviations (owner-approved or platform-required)
| Area | Original | Port |
|---|---|---|
| Main menu | 10 buttons incl. CREDITS, DEMO, HIGH SCORES, MORE GAMES | PLAY / OPTIONS / HELP / HIGH SCORES. Re-laid out so the whole castle shows. BG Games badge and credit line removed. Demo mode remains in code but is unreachable |
| High scores | Online submit | Local top-10 saved on the device from the results screen and shown from HIGH SCORES; no network permission |
| Presentation | 800x600 stage | Full-screen landscape. Menu art extended sideways (`tools/extend_menus.py`); buttons 1.68x; map select fills the width and scrolls; battle camera pans/zooms and initially frames both castles — `docs/MOBILE_UI_SPECIFICATION.md` |
| Input | Mouse, SPACE/P pause, Q quit | Tap, drag, pinch; on-screen pause / CONTINUE / QUIT; Android back = cancel placement / pause / menu back |
| Delay New entry | Free text field, validated (10-180, else 60) when leaving Options | In-game keypad; OK accepts only 10-180; the value is still validated on BACK |
| Tower placement + pause | Pausing keeps the tower cursor | Pausing cancels placement (avoids accidental placement on resume) |
| Selection text | Returns to the prompt on mouse roll-out | Keeps the last message until the next tap (a touch release is a roll-out) |
| Audio | Every call plays | At most 3 instances of one sound and 10 in total per frame, as the port spec requires; music and SFX volumes saved; audio pauses with the app |
| Rendering | Vector rendering at run time | Pre-rendered at 1.3–2.4 px/unit from the SWF with JPEXS, lossless WebP atlas; registration points kept. Flash `_quality` anti-aliasing levels have no direct equivalent (see section 3) |

## 5. Rendering features
The shipped symbols use no filters, blend modes, morph shapes, scale-9 grids, focal gradients or clip masks
(`docs/ASSET_PIPELINE_OPTIMIZATION.md` §4–5). Colour transforms with alpha are reproduced through the
SpriteBatch colour. Effects whose additive colour transforms were baked in at render time are **VERIFIED** visually.

## 6. Known open items
* The win frame (100) was only reached with a debug hook, never in a natural win during automated testing. The code path is the same as for frame 101 (lose), which was reached naturally.
* The 100 ms AI interval phase against the 31 fps frames is **INFERRED** (see section 2).
