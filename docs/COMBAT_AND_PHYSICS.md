# COMBAT AND PHYSICS

Source: `reverse_engineering/actionscript_deobf/scripts/frame_97/DoAction_2.as` (all line numbers refer to this file). Tags: **VERIFIED** = read directly in code; **INFERRED** = reasoned from verified code; **UNKNOWN** = not determinable from the decompiled scripts.

Frame rate 31 fps; every `onEnterFrame` handler below runs once per frame and does nothing while `xpaused == true`. Timers (`setInterval`) are independent of frames (see ORIGINAL_ARCHITECTURE.md). Isometric screen coordinates and the tile grid are defined in MAP_SPECIFICATION.md; stats in UNIT_DATABASE.md / TOWER_DATABASE.md.

## 1. Entities and global bookkeeping (VERIFIED, `winit` 6787-6923, `munculChara` 7132, `munculMusuh` 7689)

| name | meaning |
|---|---|
| `archer<N>` | every unit clip (both sides); `N = pasKe` counter, shared by player and enemy, incremented per spawn (never reused) |
| `chara.jenis` | 1 = player unit, 2 = enemy unit |
| `ke` / `ke2` | `ke = pasKe2` depth offset (1..199, wraps to 1 at 200); `ke2 = pasKe` unique id (used for queue order and array removal) |
| `jenisSen` | the unit's build id 1..59 (stat/price key), also on projectiles (= shooter id; victim id for specials) |
| `masihHidup` | false while queued for training and after death; true only for trained, living units. Targetable and damageable only when true |
| `jagoanKe[]` / `musuhKe[]` | spawn-order list of player / enemy unit ids (`nextJagoan` / `nextMusuh` entries); never shrinks |
| `arrayJagoan[]` / `arrayMusuh[]` | living (or queued) unit ids; entries are removed on death (`splice`) |
| `ygSerang1` / `ygSerang2` | counters of kills: `ygSerang1++` when a player projectile kills an enemy, `ygSerang2++` when an enemy projectile kills a player unit. Used as an index into `musuhKe` / `jagoanKe` |
| `jmlPasukan1/2` | number of trained (finished queue) living units, player / enemy; used by specials |
| `xjmlPasukan1/2` | units counting against the cap of 50 (queued + trained); incremented at spawn, decremented at death |
| `istana1`, `istana2` | enemy / player castle hit points, both 20000 |
| `panahKe` | projectile depth/name counter 120000..120999 (wraps at 121000) |
| `speedPeluru` | 15 (arrival radius, px) |

## 2. Training queue (`enterChara2` 7647, `enterChara3` 7668) - VERIFIED
- Spawn call creates the clip at the spawn tile with `masihHidup = false`, `awalBar = 0`, `akhirBar = 300`, `speedBar` = 24 (player) / 20, 24, 28, 32 (enemy by difficulty), `onEnterFrame = enterChara2` (player) or `enterChara3` (enemy). Its id is appended to `jagoanKe`/`arrayJagoan` (or `musuhKe`/`arrayMusuh`) **at queue time**.
- Each frame: only the clip whose `ke2 == barJagoan[currentBar1]` (head of queue) progresses: `awalBar += speedBar`, progress bar `_xscale = 100*awalBar/akhirBar`. When `awalBar >= akhirBar`: `jmlPasukan1++` (resp. 2), `currentBar1++`, `masihHidup = true`, hide the bar, `onEnterFrame = enterChara`. Queue is strict FIFO; frames per unit = ceil(300/speedBar) (INFERRED): player 13, enemy easy 15 / normal 13 / hard 11 / extreme 10.
- Spawn location: tile of marker `[1]` (player ground), `[3]` (player naval), `[5]` (player air); enemy `[2]`, `[4]`, `[6]`; position = object clip position + `(awalX, awalY)` where for ground `random(41)+10` each, naval `random(41)+30`, air `random(41)-10`. Unit `_xscale = _yscale = 65`. Initial grid position `posJ,posI` = marker cell.

Java (planned): `Battle.spawnUnit` (munculChara / munculMusuh), `Battle.updateSpawnQueue` (enterChara2/3). Status: planned.

## 3. Per-frame unit logic - `enterChara` (10286-11378) - VERIFIED
Inputs: the unit clip (`this`) and globals. Outputs: movement, projectiles, `finish` flag. Order inside one call:

1. **Player branch only** (lines 10292-10295): `if (posI == posMunculI[2] && posJ == posMunculJ[2]) { this.finish == true; }` - a comparison statement, **not an assignment, so it has no effect (VERIFIED quirk, line 10294)**. Consequence: a player unit never gets `finish = true` from this pre-check; `finish` is set only by the finish-marker tests of steps 5 and 6 (and only on frames in which the unit does not shoot a unit target). The enemy branch has no such pre-check.
2. **Target choice (re-rolled every frame)**: if `finish == true` the target is the enemy castle and `xJarak = 1` (always in range). Otherwise `trand = random(2)`: 1 -> `musuhKe[ygSerang1]` (player unit; enemy uses `jagoanKe[ygSerang2]`), 0 -> `arrayMusuh[random(arrayMusuh.length)]` (enemy uses `arrayJagoan`). Target is valid if `_root["archer"+id] != null && masihHidup == true`; then `xJarak = sqrt((x-tx)^2 + (y-ty)^2)` between clip origins; else `xJarak = 999`.
3. `awal++` (cooldown counter; unbounded).
4. **If `xJarak <= jarak`**: movement flags cleared (`gerakKanan/gerakAtas` for player, `gerakKiri/gerakBawah` for enemy), walking animation stopped. If `awal >= delay`: `awal = 0`, `_rotation = 0`, spawn projectile (section 5), `panahKe++`.
5. **Else** (out of range of the chosen target): compute movement flags: player: `gerakKanan = (mapping[posJ-1][posI] == 0)` (and play frame 1 + foot animations), `gerakAtas = (mapping[posJ][posI-1] == 0)` (frame 2). Enemy: `gerakKiri = (mapping[posJ+1][posI] == 0)` (frame 3), `gerakBawah = (mapping[posJ][posI+1] == 0)` (frame 4). Then set `finish = true` if standing on a finish marker (player: air `[6]`, naval `[4]`, ground `[2]`, plus `[8]` for any domain; enemy: `[5]`, `[3]`, `[1]`, plus `[7]`).
6. **Movement execution (11263-11375)**, one `if / else if` chain, priority `gerakKanan > gerakAtas > gerakKiri > gerakBawah`:
   - gerakKanan: `x += 2*espeed; y -= 1*espeed`; arrival test `x >= T.x + awalX && y <= T.y + awalY` -> `swapDepths(T.getDepth() + ke); posJ--`.
   - gerakAtas: `x -= 2*espeed; y -= 1*espeed`; test `x <= T.x + awalX && y <= T.y + awalY` -> `swapDepths; posI--`.
   - gerakKiri: `x -= 2*espeed; y += 1*espeed`; test `x <= T.x + awalX && y >= T.y + awalY` -> `swapDepths; posJ++`.
   - gerakBawah: `x += 2*espeed; y += 1*espeed`; test `x >= T.x + awalX && y >= T.y + awalY` -> `swapDepths; posI++`.
   `T` = `_root[namaBaru2]` = the object clip of the **last cell evaluated in step 5, which is always the second neighbour**: player `(posJ, posI-1)`, enemy `(posJ, posI+1)`. For the first-priority direction this is not the destination cell, but the y-threshold of that cell equals the destination's y-threshold and the x-condition is always already satisfied (the unit has moved +2 px in x per 1 px in y), so the test fires exactly when the unit has covered one tile step in y: 25 px of y = `25/espeed` frames per tile (INFERRED from the geometry; `namaBaru2` is a shared global, VERIFIED).
   - else (no movement flag): if `istana1 > 0 && istana2 > 0` -> set `finish = true` when standing on the finish markers (player: air `[6]` or `[2]`, naval `[4]`, ground `[2]`, any domain `[8]`; enemy: air `[5]` or `[1]`, naval `[3]`, ground `[1]`, any `[7]`); else (a castle is dead) `finish = false`. Walking animation stopped.
7. `muncul._visible = false` (hide queue bar).

Notes
- Because the target is re-rolled each frame, a unit alternates between "in range -> stand/shoot" and "out of range -> walk" on a frame-by-frame basis: with probability 1/2 it uses the oldest-index target `musuhKe[ygSerang1]`, otherwise a uniformly random enemy. Net effect (INFERRED): a unit stops advancing only on frames where its draw happens to be within range, so walking speed is reduced while enemies are within range of *any* possible draw.
- Flags `gerak*` are re-evaluated every frame; mid-tile the same direction is recomputed, so a unit keeps its tile step. It never reverses.
- All three domains use the same walkable cells (MAP_SPECIFICATION.md). Units do not collide or block each other.
- The player-side `diSerang1 = _root[namaIstana2]` (the *player's own* castle clip) when `finish` is true is assigned to `panah.tujuan` but unused since castle shots take the castle branch (VERIFIED, harmless).

Java (planned): `Battle.updateUnit` (enterChara). Status: planned.

## 4. Depth sorting
Each tile `(row, col)` has an object clip at depth `1324 + 300*(col*19 + row)`; units use depth `tileDepth + ke` (`ke` in 1..199). On every tile step the unit swaps to `depth(T) + ke` (T as in step 6, so for the player the neighbour `(posJ, posI-1)` regardless of the direction of travel). Draw order is therefore by `col*19 + row` and not by `col + row` (VERIFIED formula; original isometric ordering approximation). Projectiles are at depths 120000-120999, debris 190000+, smoke 200000+, HUD 900000+.

## 5. Projectile creation (VERIFIED: `enterChara` 10450-10717 player branch, `enterTower` 2695)
```
panah = attachMovie(symbol, "panah_mc"+panahKe, panahKe)
speed  = table[id].speed ; damage = table[id].damage
unit shots: speed *= 0.75        // towers: not applied
panah.finish = (shooter.finish)  // castle shot
panah.jenisPasukan = "orang" | "tower"
panah.jenisSen = shooter id
panah._x = shooter._x + 15 ; panah._y = shooter._y + 15
panah._xscale = _yscale = 10 (unit 11: 8; towers: 20)
aim point (unit target): (target._x + 15, target._y + random(31))
aim point (castle, player shot):  (castle9._x + 50 + random(30) - 15, castle9._y + 50 + random(30) - 15)
aim point (castle, enemy shot):   (castle10._x + 100 + random(30) - 15, castle10._y + random(30) - 15)
panah.tujuan = target id
x1 = tx - panah._x ; y1 = ty - panah._y
sudutPel = 57.29577951308232 * atan(y1 / x1)
rot = (sudutPel >= -90 && sudutPel <= 90 && x1 >= 0) ? sudutPel : sudutPel - 180
panah._rotation = rot + random(21) - 10        // +-10 degrees, visual only
panah.onEnterFrame = enterPanah (player & player towers) | enterPanah2 (enemy & enemy towers)
```
`random(n)` = integer in [0, n-1]. The aim point is **fixed at fire time** (no homing).

## 6. Projectile flight - `enterPanah` (8275) / `enterPanah2` (9258) - VERIFIED
Every frame (not paused):
```
x1 = xtujuX - _x ; y1 = xtujuY - _y
sudutPel = 57.29577951308232 * atan(y1/x1)
rot = (-90 <= sudutPel <= 90 && x1 >= 0) ? sudutPel : sudutPel - 180
if (sqrt(x1^2 + y1^2) > speedPeluru /* 15 */) {
    if (jenisSen == 11) speed += 0.5      // meteor accelerates
    if (jenisSen == 14) _rotation += 2    // grenade spins
    _x += speed * cos(-rot * 0.017453)
    _y -= speed * sin(-rot * 0.017453)
} else { impact(); removeMovieClip(this) }
```
- `0.017453` is a truncated degrees-to-radians constant (exact: 0.0174532925). The direction is re-derived from the *current* position each frame, so the path is a straight line to the aim point with a negligible bias (relative error 1.8e-5). Flash's y axis points down; `-sin(-rot) = sin(rot)`, so the motion is `(cos rot, sin rot)` toward the target (INFERRED algebra).
- **Arrival**: the distance is tested *before* moving; when `dist <= 15` the shot impacts on that frame (without moving further). Steps can exceed 15 px (shot speeds up to 22.5 for units, 28 for towers), so a projectile may overshoot and hit one frame later; there is no tunnelling because it is re-aimed each frame (INFERRED).
- Projectiles ignore other units on the way; **hits cannot miss** if the target is still `masihHidup` when the projectile arrives, regardless of how far the target has moved (damage is applied to the target id, not to a position). If the target died meanwhile the damage is lost and no re-targeting occurs.
- Flight time (INFERRED) = ceil((dist - 15) / speed) frames (+1).

## 7. Impact - damage application (VERIFIED)
On arrival, side-effect visuals first (debris/smoke/lightning clips chosen by `jenisSen`, only when `adaEfek == true`; **no game state is changed by them**, so the "area" looking explosions are cosmetic: **damage is single-target**), then one of:

**A. Castle shot** (`this.finish == true`)
- Player shot (`enterPanah`, 8505-8755): `istana1 -= damage; zuang += floor(damage); xscore += ceil(damage * jenisLevel); HUD update;` if `musuhSpecial == true` -> `musuhSpecial = false; theSpecialTwo()` (the enemy special fires the first time the player hits its castle in each era). If `istana1 <= 0`: 6 large explosions + 26 debris (visual), and if `xselesai` is true (set once): `xselesai = false; castle9clip.gotoAndPlay(15)`; else castle clip `gotoAndStop(floor(10 * istana1/20000))` and `bar.bar_mc._xscale = 100 * istana1/20000`; with probability 1/5 smoke (if `istana1 <= 10000`; second smoke if `<= 5000`) and debris.
- Enemy shot (`enterPanah2`, 9488-9740): `istana2 -= damage; zuang2 += floor(damage);` (no score); in demo mode `if (jagoanSpecial) {jagoanSpecial = false; theSpecialOne();}`; same destruction/animation logic on `namaIstana2` clip.
- Castle clip frames: starts on frame 10 (`gotoAndStop(10)` in `buatKotak`), shows frame `floor(10*hp/20000)` (10 at full HP; `gotoAndStop(0)` when hp < 2000 -> behaviour UNKNOWN (likely clamps to frame 1)). On destruction the clip plays from frame 15; at **frame 65** the sprite script calls `_root.sudahSelesai("menang")` (clip of cell 9, `istana2_mc`) or `sudahSelesai("kalah")` (clip of cell 10, `istana1_mc`) - a delay of 50 frames (about 1.6 s) between destruction and the result screen (frame numbers VERIFIED; the clip content between frames is not analysed). `xselesai` makes the **first** castle that reaches 0 decide the outcome even if the other falls during the animation. Combat continues during the animation (INFERRED: no code stops it).
- Castle HP is not scaled by difficulty, and shots are not reduced by distance or armour.

**B. Unit shot** (`finish` not set)
- Player shot (`enterPanah`): if `target.masihHidup == true`: `target._rotation += random(11) - 5` (visual), `target.nyawa -= damage`, `xscore += ceil(target.jenisSen * jenisLevel)` (**score uses the victim's id, not the damage**), score label updated. Then if `target.nyawa <= 0 && target.masihHidup == true`: kill handling.
- Enemy shot (`enterPanah2`): same without score.

**Kill handling** (8927-9085 / 9903-10088): remove the victim id from `arrayMusuh` (resp. `arrayJagoan`) by searching for `ke2`; reward; death effects (UNIT_DATABASE.md section 3); `masihHidup = false`; delete the victim's `onEnterFrame`; `ygSerang1++` (resp. 2); `jmlPasukan2--`, `xjmlPasukan2--` (resp. 1). Since `masihHidup` is cleared, the same unit cannot be killed twice by simultaneous projectiles (a second projectile arriving later finds `masihHidup == false` and does nothing; two projectiles arriving in different frames: the second sees `nyawa <= 0` but `masihHidup == false` -> no double reward; INFERRED order).

Rewards on kill (VERIFIED; `zharga` = price table):
| killer | player kills enemy unit (`zuang`) | enemy kills player unit (`zuang2`) |
|---|---|---|
| unit shot (`jenisPasukan == "orang"`) | `floor(price * 0.8)` | easy `1.0`, normal `0.8`, hard `1.0`, extreme `1.0` times price (floored) |
| tower shot or special-weapon shot (`"tower"`) | `floor(price * 1.5)` | easy `1.0`, normal `1.5`, hard `2.0`, extreme `2.5` times price (floored) |
Castle hits pay `floor(damage)` to the shooter's side per hit.

Java (planned): `Battle.updateProjectile` (enterPanah/enterPanah2) with `Battle.finish` (sudahSelesai) and `sim/Effects` (cosmetics only). Status: planned.

## 8. Specials (theSpecialOne 11379 / theSpecialTwo 11617) - VERIFIED
- Era `e = pasukanKe`: weapon index `s = e + 1` (1..15), names: ARROW RAIN, SWORD BLAST, METEOR RAIN, GUN BLAST, BOMB STRIKE, GRANADE RAIN, ELECTRIC SMASH, SMOKE RAIN, DYNAMITE BLAST, MISILE LAUNCHER, LASER BEAM, SONIC SPLASH, TESLA CANON, BLUE RED ION, ATOMIC BOMB (`judulSpecial`).
- Preconditions: not paused and at least one *trained* enemy (resp. player) unit alive (`jmlPasukan2 > 0` / `jmlPasukan1 > 0`); otherwise nothing happens and the player's button is not consumed.
- Target selection: for every entry of `arrayMusuh` (including queued ones and one extra `undefined` slot; `zi <= length`) include it with probability `6/xrand`, where `xrand` = 6 if living count `<= 5`, 7 if `<= 15`, 8 if `<= 25`, 9 if `<= 35`, else 10 (i.e. 100 %, 85.7 %, 75 %, 66.7 %, 60 %).
- For each selected unit **2 or 3 projectiles** are launched (`randKena = random(2)+1`, loop `j = 0..randKena` inclusive), each only if that unit is `masihHidup`.
- Projectile table (damage and speed are *before* the x2.5 / x0.75 multipliers, `s` = weapon index):

| s | weapon | symbol | speed | damage | impact id |
|---:|---|---|---:|---:|---:|
| 1 | ARROW RAIN | panah_mc | 10 | 1.5 | 1 |
| 2 | SWORD BLAST | pedang_mc3 | 12 | 3 | 7 |
| 3 | METEOR RAIN | meteor_mc | 20 | 5 | 11 |
| 4 | GUN BLAST | gun_mc | 15 | 10 | 13 |
| 5 | BOMB STRIKE | bomb_mc | 12 | 15 | 23 |
| 6 | GRANADE RAIN | granat_mc | 10 | 20 | 26 |
| 7 | ELECTRIC SMASH | listrik_mc | 15 | 25 | 24 |
| 8 | SMOKE RAIN | granat2_mc | 10 | 35 | 30 |
| 9 | DYNAMITE BLAST | dinamit_mc | 15 | 50 | 33 |
| 10 | MISILE LAUNCHER | misil_mc | 25 | 65 | 34 |
| 11 | LASER BEAM | laser_mc | 25 | 80 | 43 |
| 12 | SONIC SPLASH | sonic_mc | 25 | 100 | 46 |
| 13 | TESLA CANON | tesla_mc | 25 | 125 | 51 |
| 14 | BLUE RED ION | ion_mc or ion2_mc (random 50/50) | 20 | 150 | 55 / 58 |
| 15 | ATOMIC BOMB | atom_mc | 10 | 200 | 59 |

- Then `speed *= 0.75`, `damage *= 2.5` (and for the enemy special additionally `damage *= 0.6 / 1 / 1.4 / 1.8` by difficulty, applied before the 2.5), `jenisPasukan = "tower"` (kills pay the tower rate). Effective damage per projectile: 3.75, 7.5, 12.5, 25, 37.5, 50, 62.5, 87.5, 125, 162.5, 200, 250, 312.5, 375, 500 (x difficulty for enemy).
- Start point: for `s` in {1, 3, 5, 6, 8, 9, 12, 14, 15} (sky strikes): `(target._x + random(100) - 50, random(100) - 200)` i.e. above the screen at y in [-200, -101]; otherwise at the firing castle clip `(castle._x + random(30) - 15, castle._y + random(30) - 15)` (player special: cell-10 clip = player castle; enemy special: cell-9 clip). Scale 20 % for `s` in {9, 13, 14, 15}, else 10 %. Aim `(target._x + 15, target._y + random(31))`, handler `enterPanah` (player) / `enterPanah2` (enemy). The shot hits only the single unit it targets.
- Player side use: HUD button `special` (visible only in "maen" mode, shown after the 2 s start delay `sai`); on use the button is disabled with text `SPECIAL USED`; it is re-enabled (`special.enabled = true`) at every era change. Once per era. Enemy: once per era via `musuhSpecial` (triggers in ENEMY_AI.md). Demo mode: the player AI uses `jagoanSpecial` triggered when the enemy hits the player castle.

Java (planned): `Battle.fireSpecial(side)`. Status: planned.

## 9. Pause (`cekPause` 11864) - VERIFIED
Space (32) or P (80) toggles `xpaused`. Pausing attaches `pause_mc` (depth 999000), disables all 60 `box<N>_btn` and prev/next buttons, stops the walking animation of units `archer0..archer<pasKe>`, remembers whether the special button was enabled. Every logic handler checks `xpaused`, and intervals still tick but their bodies are guarded - except the first block of `kompAI` (see ENEMY_AI.md). Q (81) while paused quits to the menu (`backMenu(); clearSemua(); gotoAndStop(91)`).

## 10. Execution order within a frame and across timers
- Frame handlers are separate `onEnterFrame` per clip (units, projectiles, towers, queue bars); the SWF does not define an order between clips (Flash Player runs them in its own display-list order): **UNKNOWN**. A Java port can use: (1) timers/AI, (2) queue heads, (3) towers, (4) units in spawn order, (5) projectiles in creation order - results are statistically equivalent because behaviour is randomised each frame.
- `setInterval` callbacks (`kurangWaktu` 1000 ms, `kompAI`/`kompAI2` 100 ms, `sai`/`sai2` 2000 ms one-shot) fire between frames.
- Within `enterChara` the order is the numbered list in section 3.
