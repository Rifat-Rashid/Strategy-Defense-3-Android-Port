# GAMEPLAY SPECIFICATION

Sources: root frame scripts `reverse_engineering/actionscript_deobf/scripts/frame_1`, `frame_91`..`frame_101` (`DoAction.as`), battle `frame_97/DoAction_2.as` (line numbers below refer to it), castle sprite scripts `DefineSprite_2129_istana2_mc/frame_65`, `DefineSprite_2161_istana1_mc/frame_65`. Tags: **VERIFIED** (read in code), **INFERRED**, **UNKNOWN**. Combat maths: COMBAT_AND_PHYSICS.md; economy: ECONOMY_AND_PROGRESSION.md; AI: ENEMY_AI.md.

Java (planned): `screens/MenuScreen` (frame 91), `LevelScreen` (92), `MapSelectScreen` (93), `HelpScreen` (94), `CreditsScreen` (95), `OptionsScreen` (96), `BattleScreen` (97 HUD + input), `ResultScreen` (98-101), `sim/Battle`. Status: planned.

## 1. Screen flow (VERIFIED)
```
preloader (frame 1, bar = bytesLoaded/bytesTotal) -> intro frames 2-89 (frame 2: play(); backMenu()) -> 90 -> 91 MAIN MENU
91 start_btn : jenisMaen = "maen"; delaytime validated (10..180 else 60); -> 92
91 demo_btn  : jenisMaen = "demo"; xlevel = random of the 4; jenisLand = random(3)+1; jenisMaping = random(6)+1; -> 97
91 options -> 96 ; help -> 94 ; team (credits) -> 95 ; more / scores / strategy1 / strategy2 -> getURL (external web, irrelevant offline)
92 DIFFICULTY : easy | normal | hard | extreme (sets xlevel) -> 93 ; back -> 91
93 LANDSCAPE + MAP : option1..3 set jenisLand (default 1 on entry; resets each time), map1..map6 set jenisMaping and -> 97 ; back -> 92
94 help, 95 credits : back -> 91
96 OPTIONS : quality, effects, volumes, era delay, music test ; back -> 91 (delaytime validated)
97 BATTLE (stop(); backMain(); mulaiSaja();)
98 demo win, 99 demo lose : back -> 91 (backMenu() music)
100 game win, 101 game lose : FINAL SCORE + name field + submit (HTTP POST, offline irrelevant) ; back -> 91
Q while paused in battle: backMenu(); clearSemua(); -> 91
```
`backMain()` is the battle music call at frame 97 (music symbol `backMain`), `backMenu()` the menu/result music; per-map music helpers (`backRumput`, `backPlay`, `backSea`, `backFinal`, `backMap`) are called only from the options music buttons and are **undefined** in this SWF (no-ops).

Modes: `jenisMaen == "maen"` (play) and `"demo"` (both sides AI-controlled; the player-side AI is `kompAI2`; no HUD special button; end screens 98/99).

## 2. Options (frame 96) (VERIFIED)
| setting | variable | values / default |
|---|---|---|
| Quality | `jenisQua`, `_quality` | 1 LOW, 2 MEDIUM, 3 BEST (default 3) |
| Effects | `adaEfek` | true (default) / false. **Only suppresses cosmetic particles (debris, smoke, blood, explosions); no game state depends on it** |
| Music volume | `volum1` | 0-100 slider (default 100) |
| Sound volume | `volum2` | 0-100 slider (default 70 at start; the "default" button sets 75) |
| Third slider | `volum3` -> `kecepatanGame` ("fast" >= 75, "normal" 25-75, "slow") | **never read by game logic** (VERIFIED by grep): no speed setting is implemented |
| Era length | `delaytime` (text input) | default 60; valid 10..180; otherwise reset to 60 on leaving the screen / pressing Start |
| Default button | resets `volum1 = 100`, `volum2 = 75`, `delaytime = 60`, quality BEST, effects on | |
| Music test buttons | `pmusik0..6` | call `backMain` (0) and the undefined helpers (1-6) |
The same quality/effects/volume controls exist inside the in-battle pause overlay (`pause_mc`, depth 999000).

## 3. Battle initialisation (`mulaiSaja` 1-139, `winit` 6787) (VERIFIED)
1. `winit()`: pools and counters reset (`pasKe = pasKe2 = 1`, `pasukanKe = 0`, castles 20000 each, `xscore = 0`, `speedPeluru = 15`, arrays), start money by map (ECONOMY), the map grid (MAP_SPECIFICATION), `awalDelay = delaytime`.
2. `buatKotak()` builds the 19x19 tile/object clips, records spawn markers and castle clips.
3. `munculTrans()` / `winit3` / `dataMusuh*` etc. are undefined leftovers (no-ops).
4. Price table `zharga`, HUD clip `frame_mc` (depth 900000) at `(0, 514)`, special clip `special_mc` (depth 900001) at `(10, 10)` (map 4: `(650, 10)`), `judulSpecial` list; timers: `sai` after 2000 ms, `kurangWaktu` every 1000 ms; `buatFrame()` builds page 1.
5. Demo: HUD timeline frame 10 and `sai2` timer. Difficulty sets `jenisLevel` (1/2/4/8) and `frame.zxlevel` = uppercase level name.
6. Key listener: Space/P pause toggle, Q quit (only when paused).

## 4. HUD behaviour (VERIFIED)
- Clip `frame` (`frame_mc`) shows: `uang` (player money, updated at each change), `delay` (`NEW: <seconds>` countdown to the next era; `NO MORE NEW` from era 14), `select` (one message line), `zxlevel` (difficulty), 12 buttons `box<N>_btn` with price labels `harga<N>` per page (`frame_mc` timeline frames 1-5 = pages), `prev_mc` / `next_mc` page arrows.
- Tooltips (rollover `over()` sound + text in `select`): units `NAME, LIVE: hp, SPEED: s, RANGE: r, DAMAGE: d`; towers `NAME, RANGE: r, DAMAGE: d`; default text `SELECT SOLDIER TO TRAIN OR TOWER TO BUILD:` (rollout resets it). Tooltips differ from the code only for ids 22 (speed) and 31 (damage), see UNIT_DATABASE.md.
- Pages: page `k` (1..5) shows ids `12(k-1)+1 .. 12k`. A button is visible when its id `<= 4*(pasukanKe+1)`. The `next_mc` arrow appears when the next page has at least one unlocked button: page 1 -> 2 when `pasukanKe >= 3`, 2 -> 3 when `>= 6`, 3 -> 4 when `>= 9`, 4 -> 5 when `>= 12` (set in `kurangWaktu` era branches 2, 5, 8, 11 and in `buatFrame`/`nextPage*`). `prev_mc` on pages 2-5 returns to the previous page. `nextPage`, `nextPage2`, `nextPage3`, `nextPage4` rebuild the button visibility and rebind handlers (`klik()` click sound).
- (INFERRED from AS2 semantics) Era change reveals the new tier's buttons on the currently displayed page only if that page holds them (the hide/show loops address `box<N>_btn` clips which exist only on their own page timeline frame; others are silently ignored).
- Special weapon button (maen mode only): label = current weapon name; after use text `SPECIAL USED`; reappears enabled at the next era; shows `SCORES: n`.
- Messages in `select` (exact text): `<UNIT NAME> ADDED`, `CAN'T TRAIN. TOO MANY SOLDIERS`, `CAN'T TRAIN. NOT ENOUGH MONEY`, `CAN'T BUILD. NOT ENOUGH MONEY`, `<TOWER NAME> TOWER ADDED` (e.g. `WATER TOWER ADDED`).

## 5. Training and building rules (VERIFIED; details in UNIT_DATABASE.md section 5 and TOWER_DATABASE.md section 2)
- Training: unit cap 50 per side counting queued units (`xjmlPasukan1 >= 50` -> refuse); money deducted at click; trained one at a time (13 frames each for the player) at the player's spawn tile of the unit's domain (ground, naval, air). There is no rally point, formation, or control after training: **units are fully autonomous**.
- Tower building: money checked at pick, deducted at placement, slots = map cells coded 4, replaceable by a different tower type, no sale/upgrade, indestructible.
- Selection feedback: while placing, valid slots are highlighted (tile frame 2) and the ghost tower follows the mouse (`startDrag(tower, 1)`, scale 120 %); `backBangun()` sound on placement.

## 6. Eras and unlocks (VERIFIED)
Every `delaytime` seconds `pasukanKe` increases (0 -> 14; timer stops after the last). On each change: bonus money and multipliers (ECONOMY), new tier unlocked, `buatTower`/`buatTower2` flags reset (AI builds the new tower), special weapons re-armed (`special.enabled`, `musuhSpecial`, `jagoanSpecial` set true), special label/index `pasukanKe + 1`.

## 7. Pause / quit (VERIFIED, `cekPause` 11864)
Space (key code 32) or P (80): toggle pause. While paused all frame logic and timer bodies are frozen (guarded by `xpaused`), buttons disabled, `pause_mc` overlay (volume/quality/effects). Q (81): only when paused: `backMenu(); clearSemua(); gotoAndStop(91)`. There is no confirmation dialog; no mid-game save; no restart button.

## 8. Win / lose flow (VERIFIED)
1. A castle's HP reaches `<= 0` -> `xselesai` guard (first one wins) -> the castle clip plays from frame 15; at its frame 65 the sprite script calls `_root.sudahSelesai("menang")` (enemy castle, clip `istana2_mc` at map cell 9) or `("kalah")` (player castle, clip `istana1_mc` at cell 10).
2. `sudahSelesai(result)`: `clearSemua()` (clears all intervals, removes tiles, units, projectiles, effects and HUD clips; removes the key listener) then `gotoAndStop`: menang -> 98 (demo) or 100 (play); kalah -> 99 (demo) or 101 (play).
3. Frames 100/101: show `FINAL SCORE: <xscore>`, a name field (`wnama`), submit button (POST to the original highscore server; not reproducible offline - INFERRED irrelevant), back to menu.
There is no time limit and no draw: the game continues until a castle falls. Because both HUD castles have 20000 HP regardless of difficulty, victory requires 20000 total damage on a castle.

## 9. Landscape choice `jenisLand` and visuals (VERIFIED)
`jenisLand` 1 grass/trees, 2 dirt/rocks, 3 ice (MAP_SPECIFICATION.md section 2). It affects only tile and decoration symbols (tower slot objects, tiles); **no gameplay parameter depends on it** (VERIFIED: used only in `buatKotak` and map-select previews). The map choice `jenisMaping` also selects the initial facing frames of units (maps 3, 4, 6 vs 1, 2, 5), start money and the money multiplier (maps 3, 5, 6 x1.5; map 4 x2), and the HUD special position (map 4).

## 10. Unused / dead content (VERIFIED)
`mapKe` branches (25/26), `kalah_mc`, trans/dialog system, hero/shooter/horse scripts, `ambilDekat1/2`, `jenisCom`, `jenisSerang`, `health/ammo/magic`, `winit3/5`, `dataMusuh*`, `cekKekuatan`, `xmulai`, `cekDialog`, `munculTrans`, `showData`, `cekUbah2`, `peluruMuncul` are leftovers of a shared engine and have no effect (undefined calls are no-ops in AS2).
