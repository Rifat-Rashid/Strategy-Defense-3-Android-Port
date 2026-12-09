# FEATURE AUDIT (player-facing gameplay: Battle, HUD, options, sounds)

Method: AS = `reverse_engineering/actionscript_deobf/scripts/frame_97/DoAction_2.as` (battle, 12093 lines), `frame_1/DoAction.as` (sound helpers, defaults), `frame_91..101/DoAction.as` (menus, results), `DefineSprite_2269_pause_mc`, `DefineSprite_2129/2161_istana*_mc/frame_65`. Port = `app/src/main/java/com/tower/defense/game/...` plus `assets/data/*.json`.
Instead of trusting `docs/*.md`, the data tables were re-extracted from the AS with throw-away parsers and diffed against the JSON: munculChara + munculMusuh stats (45 units x 2 sides), enterChara shot tables (player and enemy halves), enterTower/enterTower2 and tower placement stats, kompAI (15 eras), all 6 map grids, all 60 rollover tooltips, all "X ADDED" messages, zharga, specials 1..15. Everything below not flagged was compared line by line.
Intentional deviations from the task statement (CREDITS/DEMO/HIGH SCORES buttons, local scores, touch UI, bigger menus, WebP, graphic quality no-op) are not counted as bugs.

Result in one line: the simulation, economy, unit/tower data, AI and specials are a faithful transliteration (all data diffs came back empty). The problems found are 1 sound/effect-gating mismatch cluster, 3 text typos, and a few small touch-UI gaps. No rebalancing is needed anywhere.

## 1. Build boxes (60 = 45 units + 15 towers)

| Item | AS | Port | Status |
|---|---|---|---|
| Unit hp/range/awal/delay/espeed, ids 1..59 (player half) | munculChara 7132-7647 | units.json (hp, range, initialCooldown, cooldown, speed) | MATCH (script diff empty) |
| Same for enemy half | munculMusuh 7689-8233 | same table, `Battle.spawn` 666-724 | MATCH |
| Quirk: id 22 GUN MOTO `awal`=120, `delay`=25 | 7300+ | units.json id 22 initialCooldown 120, cooldown 25 | MATCH |
| Quirk: tooltips that disagree with code (e.g. id 22 tooltip speed 0.45 vs code 0.5, id 31 dmg 55 vs 52) | frame.boxN_btn.onRollOver 2105+ | tooltips copied verbatim, code values used | MATCH |
| Shot symbol / speed / damage / `_visible=false` / sounds, player half | enterChara 10286-10781 | units.json `shot`, `Battle.fireUnitShot` 891-948 | MATCH (script diff empty) |
| Shot table, enemy half (id 9 plays backPedang twice) | enterChara 10782-11379 | `enemySounds` in units.json, GameData.java:172 | MATCH |
| `panah.speed *= 0.75` on every unit and special shot, none on tower shots | 10690, 11817, enterTower | fireUnitShot 898, fireSpecial, towerTick 950-985 | MATCH |
| Projectile scale 10 (8 for id 11), tower 20; id 11 accelerates +0.5/frame; id 14 spins | 10692-10699, enterPanah 8275-8300 | fireUnitShot 905, panah() 1177-1190 | MATCH |
| Land / sea / air spawn tiles (1-24 posMuncul 1/2, 37-48 3/4, 49-60 5/6) and finish tiles | munculChara 7132-7155, enterChara 10630-10660, 11230-11330 | spawn 666-690, checkFinishPlayer/Enemy 840-870 | MATCH |
| Sea/air units walk the same `mapping==0` grid, no domain-specific targeting | enterChara | enterChara 765-838 | MATCH |
| Player/enemy symbols (archer_mc/archer2_mc ... jet_mc) | munculChara/munculMusuh attachMovie | units.json playerSymbol/enemySymbol | MATCH |
| Target selection: `trand=random(2)`, 1 = `musuhKe[ygSerang1]`, else random from array, `xJarak=999` if dead/queued | 10294-10320 | enterChara 770-790 | MATCH |
| Healers / splash / multi-shot units | none exist in the AS (single target, one projectile per shot; only specials multi-shot) | n/a | MATCH (nothing to port) |
| Death animation choice by victim id (<=3 mati, <=7 xmati, <=11 mati3, <=15 ymati, >=16 explosion + hidden ymati) and side suffix | enterPanah 8960-9075, enterPanah2 mati1/xmati1/mati3_mc1/ymati1 | kill() 1364-1470 | MATCH |
| Death sound: horse 9-11 backKuda else random backMati (<=24 only) | 9060-9070 | kill() 1380-1384 | MATCH |
| Tower stats (range, awal=delay) 4:120/30 8:130/25 12:140/25 16:150/25 20:160/25 24:170/25 28:180/25 32:190/25 36:200/20 40:210/25 44:220/20 48:230/15 52:250/15 56:275/15 60:300/15 | zbuatTower 2420-2560, qbuatTower 4797-4987 | towers.json | MATCH |
| Tower shot symbol/speed/damage/sound (15 towers) | enterTower 2695-2879, enterTower2 2965-3165 | towers.json shot, towerTick | MATCH |
| Tower targeting: `musuhKe[ygSerang1]` first, if out of range one random enemy, `awal++` before the early return, only one shot per cooldown | enterTower 2695-2740 | towerTick 950-985 | MATCH |
| Enemy tower damage x0.6/1/1.4/1.8 | enterTower2 3120-3135 | towerTick 972 `lvl(...)` | MATCH |
| Prices (zharga[1..60]) | DoAction_2.as:82 | units.json prices, GameData.zharga | MATCH |
| Rollover text (60 strings) | frame.boxN_btn.onRollOver | units.json/towers.json tooltip, BattleScreen.down 200-204 (shown on touch) | MATCH |
| "X ADDED" message after training | frame.boxN_btn.onRelease: ids 31, 43, 55 are literally "SNIPER TRUCK, ADDED", "LASER DESTROYER, ADDED", "BLUE ION AIR STRIKE, ADDED" | Battle.pressBox line 530 builds `name + " ADDED"` | MISMATCH (3 typos, cosmetic) |
| Tower "X ADDED" messages | zbuatTower 2490-2560 | towers.json addedMessage | MATCH |
| "CAN'T TRAIN. TOO MANY SOLDIERS" / "NOT ENOUGH MONEY" / "CAN'T BUILD. NOT ENOUGH MONEY" | box onRelease, zbuatTower | pressBox 517-534, zbuatTower 542-566 | MATCH |

Fix for the 3 typos: in `Battle.pressBox` (Battle.java:530) either special-case ids 31, 43, 55 (`select = data.units[id].name + ", ADDED"`) or add an optional `addedMessage` field to those three entries in units.json and use it when present.

## 2. Player special weapons

| Item | AS | Port | Status |
|---|---|---|---|
| 15 specials: symbol, speed, damage, effect id (`panah.jenisSen`), sound, sky vs castle origin, scale 10 (20 for 9/13/14/15) | theSpecialOne 11379-11616 | abilities.json, `fireSpecial` 1112-1175 | MATCH (checked all 15) |
| Special 14 picks ion (rand==1) or ion2 (else), with matching sound | 11560-11580 | abilities.json variants, fireSpecial | MATCH |
| Index = `pasukanKe + 1` at the moment of use (era based, 1..15) | 11425 | fireSpecial `Math.min(15, pasukanKe + 1)` | MATCH |
| Target roll: each living-array entry (+1 extra undefined) hit if `random(xrand) <= 5`, xrand 6/7/8/9/10 by `jmlPasukan2` | 11395-11430 | fireSpecial 1115-1130 | MATCH |
| Shots per target: `randKena=random(2)+1`, inner loop inclusive so 2-3 shots per selected target | 11433-11440 | fireSpecial 1135-1140 | MATCH |
| `speed*=0.75`, `damage*=2.5`, jenisPasukan "tower" (kill reward x1.5) | 11587-11590 | fireSpecial 1150-1155 | MATCH |
| Requires `xpaused==false` and `jmlPasukan2 > 0`, plays klik, button -> frame 3 "SPECIAL USED", disabled | 11379-11395 | theSpecialOne 1090-1100, pressSpecial 648 | MATCH |
| Availability: button hidden until `sai` fires 2 s after start; re-enabled and set to frame 1 at every era change; label becomes `judulSpecial[pasukanKe+1]` | sai 140-154, kurangWaktu 600-613 | sai 439-450, kurangWaktu 463-500 | MATCH |
| "New soldier gives a new special" | there is no per-soldier rule: the special advances with the ERA (`pasukanKe`), one use per era, as above | same | MATCH (AS has no other rule) |
| Special spawn point: sky = target x +-50, y random(100)-200; castle = own castle +-15 | 11555-11575 | fireSpecial 1158-1166 | MATCH |
| Paused: button disabled and restored on resume only if it was enabled | cekPause 11864-11910 | cekPause 630-646 | MATCH |
| Enemy special triggers: first player hit on the enemy castle per era; hard/extreme `jmlPasukan1 > 25+rand(10)`; extreme `kedelay <= 5+rand(10)`; `musuhSpecial` re-armed each era; enemy special damage x0.6/1/1.4/1.8, plays the same sounds, no klik | kompAI 3165-3190, enterPanah 8512 | kompAI 1016-1031, castleHit | MATCH |
| Button placed top-right on map 4, top-left otherwise | mulaiSaja 95-102 | BattleScreen.layout 118-119 | MATCH |

## 3. Economy and progression

| Item | AS | Port | Status |
|---|---|---|---|
| Start money 2500 (maps 1,2), 3000 (maps 3,5,6), 4000 (map 4), identical for enemy | winit 6870-6885 | Battle.winit 216-232 | MATCH |
| Income sources: era bonus, castle damage (`+floor(damage)`), kills. No passive income, no selling/refund/buyback | enterPanah, kurangWaktu | castleHit, kill, kurangWaktu | MATCH |
| Era bonus table 2500, 5000, 7500, 10000, 15000, 25000, 50000, 75000, 125000, 150000, 200000, 500000, 750000, 1000000 (both sides) | kurangWaktu 177-540 | ERA_BONUS Battle.java:461 | MATCH |
| Multipliers applied to the whole balance after the bonus: easy player x1.25 / enemy x0.75, extreme x0.75 / x1.25, maps 3,5,6 x1.5, map 4 x2, then `ceil` | 543-575 | kurangWaktu 477-492 | MATCH |
| Timer stops after the 14th transition (`pasukanKe==13` branch has no `setInterval`), HUD "NO MORE NEW" | 524-535, 614-620 | `idWaktu=false`, delayText | MATCH |
| Delay New countdown (1 s ticks, skipped while paused, restarts each era) | kurangWaktu 164-170 | kurangWaktu 463-466, timers 316-328 | MATCH |
| unlockedBoxes: 4 boxes at era 0, ids 1..4(pasukanKe+1) afterwards (page flips: 13-16 visible at pasukanKe 3, 25-28 at 6, 37-40 at 9, 49-52 at 12) | kurangWaktu, buatFrame 2024-2090, nextPage..nextPage4 | unlockedBoxes 508-510, hasNext/boxAt in BattleScreen | MATCH |
| Player kill reward: unit shot floor(price*0.8), tower/special shot floor(price*1.5) | 9035-9045 | kill 1376-1380 | MATCH |
| Enemy kill reward: tower/special easy 1, normal 1.5, hard 2, extreme 2.5; unit easy 1, normal 0.8, hard 1, extreme 1 | enterPanah2 9985-10010 | kill 1381-1384 | MATCH |
| Enemy hp x0.6/1/1.4/1.8, enemy spawn-bar speed 20/24/28/32, player 24 | munculMusuh 8160-8190 | spawn 696-712 | MATCH |
| Max 50 soldiers (counts queued units, `xjmlPasukan1 >= 50`); same cap for the AI | box onRelease, kompAI | pressBox 523, kompAI 1022 | MATCH |
| Tower placement: only tiles with map code 4 where the occupant is a tree, or a tower of a different type (replaces it, no refund); requires money to start; no money re-check on drop (money may go negative as in the original); cancel by pressing a box again | zbuatTower 2349-2660 | zbuatTower 542-566, placeTower 568-585, balikTower 612 | MATCH |
| Enemy towers: tiles with code 6, buys on every free slot while it has money, once per era (`buatTower` flag), tower1 offset +40,+40 | qbuatTower 4797-4987 | qbuatTower 987-1010 | MATCH |
| Enemy AI purchase table (15 eras, tower-before/after spawn, drand groups, fallback chain) | kompAI 3165-4795 | ai.json + aiTick 1037-1080 | MATCH (script diff empty) |
| Era change while paused is impossible | xpaused guards | same | MATCH |

## 4. Castle, win/lose, score, result frames

| Item | AS | Port | Status |
|---|---|---|---|
| Both castles 20000 HP; castle damage `-= panah.damage` only from shots that carry `finish==true`; units at the enemy spawn tile, or `finish` tiles, shoot the castle at xJarak=1 | winit 6806, enterChara | winit, castleHit 1227 | MATCH |
| Castle frame `floor(10*hp/20000)`, hp bar scale, smoke at <=10000/<=5000 | 8567-8610, 9550-9590 | castleHit 1262-1275 | MATCH (but see MISMATCH A for the random gating) |
| Destruction: 6 big explosions + 26 debris, `gotoAndPlay(15)` once (`xselesai`), frame 65 calls `sudahSelesai("menang"/"kalah")` | enterPanah 8517-8566, istana2_mc/istana1_mc frame_65 | castleHit, advanceTimelines 414-427 | MATCH |
| enemy castle destroyed = menang = frame 100, player castle destroyed = kalah = frame 101 (demo 98/99) | sudahSelesai 10260-10285 | BattleScreen.finished 456-459 | MATCH |
| Name entry offered on BOTH 100 (win) and 101 (lose): `wnama` field, "FINAL SCORE: n", SUBMIT once, BACK to frame 91 | frame_100/101 DoAction | MenuScreen case 100/101 (go 175-180, activate 354-372, render 410-418) | MATCH (local save per owner decision) |
| Result music: backMenu on 98-101 | frame_98..101 | MenuScreen.go 119-121 | MATCH |
| Score: castle hit `ceil(damage*jenisLevel)`; unit hit by player shot `ceil(victim.jenisSen*jenisLevel)` only if victim alive; enemy hits never score; jenisLevel 1/2/4/8; no win/time/money bonus | 8510, 8864-8868 | castleHit 1231, unitHit 1352-1354, Battle ctor | MATCH |
| HUD: SCORES text in special_mc (visible only after the 2 s `sai`), money, level, "NEW: n" | mulaiSaja, kurangWaktu | drawHud | MATCH |

## 5. Keyboard features of the original and touch equivalents

| Key (AS myListener 12077-12093) | Action | Touch/port | Status |
|---|---|---|---|
| SPACE (32) or P (80) | `cekPause`: toggle pause, disable boxes and special, freeze unit feet | pause button top-right, Android Back, also keyboard SPACE/P/ESC (BattleScreen.keyDown 173-185); CONTINUE button in the overlay | MATCH |
| Q (81) while paused | `backMenu(); clearSemua(); gotoAndStop(91)` (quit to menu) | QUIT button in the overlay, keyboard Q (BattleScreen.quit 450-453) | MATCH |
| No other hotkeys exist (no unit hotkeys, no camera keys) | n/a | n/a | MATCH |
| Pause while a tower is being placed: AS keeps the tower cursor and tile callbacks alive | cekPause does not call balikTower | Battle.cekPause 632 cancels placement | MISMATCH (benign; AS behaviour is a bug, recommend keeping the port's safer behaviour) |
| Rollout resets `frame.select` to "SELECT SOLDIER TO TRAIN OR TOWER TO BUILD:" | boxN_btn.onRollOut | Battle.select stays at the last tooltip/message until the next one; `up()` never resets it | MISMATCH (low). Fix: in `BattleScreen.up()` and when a drag leaves the box (`downBox=-1` at drag 262) call `battle.select = "SELECT SOLDIER TO TRAIN OR TOWER TO BUILD:"` unless `pressBox`/tower placement just set a message. |

## 6. Options

| Option | Original behaviour | Port | Status |
|---|---|---|---|
| Music volume (bar1, `volum1` default 100, `int(0.4348*(x+115))`) applied to music holders | frame_96 / pause_mc | AudioManager.setMusicVolume, MenuScreen.setBar, BattleScreen.setBar; persisted | MATCH |
| SFX volume (bar2, `volum2` default 70) applied to every `Sound.setVolume(volum2)` | same | AudioManager.play uses settings.volum2 | MATCH |
| DEFAULT button: volum1=100, volum2=75, quality BEST, effects on (+ delaytime 60 only on frame 96, not in pause_mc) | frame_96 70-90, pause_mc | MenuScreen 322-330, BattleScreen.pauseAction 438-443 | MATCH |
| Delay New (`delaytime` text field, valid 10..180 else 60, validated at START and BACK) copied to `awalDelay` at winit | frame_91/96, winit 6823 | Settings.validDelay, MenuScreen 291/348, BattleScreen ctor 83 | MATCH |
| Particle effects `adaEfek` (ON/OFF): gates every explosion, debris, smoke, blood and decal clip (sounds are mostly NOT gated) | enterPanah/enterPanah2/enterAsap | Battle `adaEfek` flag, live-toggle from pause overlay | MATCH for the visual gating; see MISMATCH C for one sound that the port wrongly gates |
| Graphic quality (LOW/MEDIUM/BEST -> `_quality`) | Flash anti-aliasing / bitmap smoothing | stored in Settings.jenisQua, never read by rendering | MISMATCH (known no-op). Faithful, cheap fix: LOW = `Texture.TextureFilter.Nearest` on all atlas pages, MEDIUM/BEST = Linear (Assets.java:41 and 150-151 set `Linear`; add `Assets.setFilter(jenisQua)` called from BattleRenderer constructor and from `pauseAction` q1/q2/q3). No simulation impact. |
| bar3 "game speed" (`kecepatanGame`), music-track picker (pmusik0..6, `mainMusik`) | exist only in unused msgBox sprites and in pause_mc script text; `kecepatanGame` is never read; `backRumput/backPlay/backSea/backFinal/backMap` are undefined | not present | MATCH (dead code in the original) |

## 7. Sounds (every trigger in frame_97 and frame_1)

Sound helpers (frame_1): backMain/backMenu loop at volum1; backMati random(5)+1, backGun random(5)+1, backCanon random(3)+1, backLedak random(7)+1, backMisil random(2)+1, backDarah (rand 3 -> backDarah, rand<=2 -> backDarah2, otherwise silent), klik, over. All in AudioManager.java:77-91 (note `MathUtils.random(n)` is inclusive, so the +1 offsets are correct). All 47 audio files referenced exist in `assets/audio` (`backJalan1/2` are shipped but never referenced by the AS).

| Trigger | AS | Port | Status |
|---|---|---|---|
| Unit shot sounds (incl. multi sounds ids 6, 10, 11 and silent ids 31, 41, 49) | enterChara | fireUnitShot 896-898 via units.json sounds | MATCH |
| Tower shot sounds | enterTower/enterTower2 | towerTick | MATCH |
| Special sounds, both sides | theSpecialOne/Two | fireSpecial | MATCH |
| klik on train, tower select, special, page flip, menu buttons, options | many | audio.klik() 9 call sites | MATCH |
| over() on hover | rollover handlers | touch-down on boxes / menu buttons (BattleScreen 202, MenuScreen 218) | MATCH (touch equivalent) |
| backBangun on tower placement | zbuatTower 2455 | placeTower 572 | MATCH |
| backDarah on unit hit with victim id <=24 (not gated by adaEfek) | 8799, 9749 | unitHit 1327 | MATCH |
| backKuda / backMati on kill | 9055-9065 | kill 1382-1383 | MATCH |
| backLedak on unit hit (js>=13) | 8822, 9800 | explosionTail 1291 via unitHit | MATCH |
| backLedak on castle hit (js>=13) happens only when `random(5)==1` | 8691 (player), 9670 (enemy) | castleHit 1285 calls explosionTail unconditionally | MISMATCH A (see below) |
| backLedak on kill (js>=13) | 9111 (player), 10113 (enemy) | kill() 1435-1440 draws the explosion but never calls `audio.backLedak()` | MISMATCH B |
| backApi when an ENEMY fire shot (ids 3, 6, 11) hits a player unit, NOT gated by adaEfek | 9753 | unitHit 1332 sits inside `if (adaEfek)` | MISMATCH C |
| Voice polyphony cap: <=3 starts per sound and <=10 per frame | none (every call plays) | AudioManager 22-23, 63-69 | MISMATCH (deliberate engineering cap; accepted unless the owner wants exact loudness of mass special strikes. Optional: raise `PER_SOUND_PER_TICK` to 6 and `TOTAL_PER_TICK` to 24 since SoundPool is already capped at 16 streams) |

### MISMATCH A: castle-hit effect gating (castleHit, Battle.java:1269-1285)
AS, player shot on enemy castle (8571-8750): `rand=random(5); if(rand==1){ smoke(<=10000 / <=5000); if(adaEfek){ 4 serpih(serpihKe layer), api2 for ids 3/6/11, air2 for 4/7, xpanah for id 1 } if(js>=13){ backLedak(); if(adaEfek){ 4 meledak + 11 serpih12 } } if(adaEfek && ledak-list ids){ 4 ledak_mc } }` - everything is inside the 1-in-5 branch.
AS, enemy shot on player castle (9554-9725): `if(adaEfek){ rand=random(5); if(rand==1){ same block as above incl. backLedak } if(ledak-list ids){ 4 ledak_mc } }` - only the ledak_mc list runs on every hit.
Port: only the smoke is under `random(5)==1`; the 4 serpih, api/air/xpanah, `explosionTail` (which includes `audio.backLedak()` and the 4 meledak + 11 serpih12) run on every castle hit. Effect: explosion sound and particle density on castle hits are 5x too frequent for units id >= 13 (loud, and costs frames).
Exact fix in `castleHit` after the `castle.awalBar = ...` line: 
```
int r5 = random(5);                       // player side: drawn unconditionally; enemy side: only when adaEfek
boolean hitRoll = (side == 1) ? (r5 == 1) : (adaEfek && r5 == 1);
if (hitRoll) {
    if (adaEfek) { smoke at <=10000 / <=5000 (existing code) }   // smoke is already under adaEfek in AS
    if (adaEfek) { 4 serpih(false), api2/air2/xpanah (existing code) }
    if (js >= 13) { audio.backLedak(); if (adaEfek) { 4 meledak + 11 serpih12 } }
    if (side == 1 && adaEfek && isLedak(js)) { 4 ledak_mc }
}
if (side == 2 && adaEfek && isLedak(js)) { 4 ledak_mc }
```
i.e. split `explosionTail` into `bigExplosion(js)` (backLedak + meledak + serpih12) and `ledakList(js)` and call them as above. Unit-hit and kill paths keep their current calls.

### MISMATCH B: backLedak missing on kills (kill(), Battle.java:1435)
Add `audio.backLedak();` as the first statement inside `if (js >= 13) {` at line 1435 (before the `if (adaEfek)` visuals, as AS 9111 / 10113: the sound is outside the adaEfek test).

### MISMATCH C: enemy backApi gated by adaEfek (unitHit, Battle.java:1330-1333)
Move `if (side == 2) audio.play("backApi");` out of `if (adaEfek) {` (AS 9751-9754: `backApi()` precedes `if(adaEfek==true)`). Keep it only for side 2 and js 3/6/11.

## 8. AS features with no counterpart / not ported

- Functions defined in frame_97 not used or not needed: `ambilDekat1/2` (never called, dead), `kompAI2/qbuatTower22` (demo AI, ported but unreachable from the menu by owner's request), `submitOurScore` (online score upload, replaced by local save).
- Functions that are CALLED but never defined anywhere in the SWF (no-ops in Flash, so nothing to port): `dataMusuh, dataMusuh2, dataMusuh3, cekKekuatan, winit3, winit5, xmulai, cekDialog, munculTrans, showData, cekUbah2, peluruMuncul, mulaiWater, backRumput, backPlay, backSea, backFinal, backMap`. Branches that depend on `mapKe` 25/26 and the campaign (`kalah_mc`, `jenisCom`, `health/ammo/magic`) are dead in the shipped SWF.
- Main-menu external links (more games, strategy1/2 sites, scores URL): removed/not applicable (CREDITS/HIGH SCORES owner decision; links out of scope).
- Nothing else found: every other AS function in `function_map.json` (72 entries) has a counterpart. Housekeeping only: every entry in `function_map.json` still says `"status": "planned"` and `"javaImplementation": "... (planned)"`; recommend one pass setting `status` to `ported` and pointing to `Battle.<method>` (this file lists the line numbers).
- Pause: AS also pauses by freezing timers; both keep the real-time `setInterval`s running while paused (Battle.timers 316-345) - MATCH.

## 9. Docs sanity
`docs/ECONOMY_AND_PROGRESSION.md` multiplier/bonus/reward tables, `docs/UNIT_DATABASE.md` and `docs/TOWER_DATABASE.md` stat tables agree with the AS values re-extracted here (spot-compared against the parse results). The one doc-level imprecision: "era e->e+1 unlocks ids 4(e+1)+1..4(e+2)" is right for the count of ids, but ids 13-16 only appear after the page flip (visible effect identical to the port's `unlockedBoxes`).

## Prioritised problem list

1. MISMATCH A - castle-hit effects/sound not gated by `random(5)==1` (Battle.java:1269-1285). Frequent audible difference (backLedak on every castle hit) and extra particles. Fix above.
2. MISMATCH B - backLedak not played when a unit with id >= 13 is killed (Battle.java:1435). One-line fix.
3. MISMATCH C - enemy fire-arrow hit sound (backApi) disappears with effects off (Battle.java:1332). Move out of `if (adaEfek)`.
4. 3 text typos: ids 31/43/55 "X, ADDED" (Battle.java:530).
5. Graphic quality has no effect (known): optional Nearest/Linear atlas filter mapping.
6. Low: `select` text never returns to the default prompt (touch rollout equivalent); sound polyphony cap deviates from "every call plays"; pause cancels tower placement (safer than AS).
