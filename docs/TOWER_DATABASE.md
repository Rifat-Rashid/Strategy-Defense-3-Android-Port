# TOWER DATABASE (15 towers)

Source: `reverse_engineering/actionscript_deobf/scripts/frame_97/DoAction_2.as`. Tags: **VERIFIED** (read in code), **INFERRED**, **UNKNOWN**.

Towers are the build slots whose id is divisible by 4 (ids 4, 8, ..., 60). One tower type is introduced per era (`pasukanKe`): id `4*(e+1)` is available from era `e` (0..14). Functions: player placement `zbuatTower` (2349-2660, picks a slot) + inner `onRelease` closure (places it), `balikTower` (2661-2694, restores tiles), per-frame logic `enterTower` (2695-2878, player towers) and `enterTower2` (2965-3164, enemy towers), enemy placement `qbuatTower` (4797-4986), demo-mode player-side AI placement `qbuatTower22` (6596-6786).

Java implementation (planned): `data/towers.json`; `sim/Battle.buildPlayerTower` (zbuatTower), `Battle.buildEnemyTowers` (qbuatTower, qbuatTower22 via side parameter), `Battle.updateTower` (enterTower/enterTower2).

## 1. Parameters (VERIFIED)

`cost` = `zharga[id]` (index 4,8,...,60). `range` = `towerBaru.jarak` px, `cd` = `towerBaru.delay` frames and the initial `awal` (so a new tower can fire at once). The player-side and enemy-side tables (zbuatTower vs qbuatTower/qbuatTower22) are identical (script-checked). Shot data from `enterTower`/`enterTower2`; **tower shot speed is used raw (no x0.75)**, scale 20 %, hit radius 15 px. DPS = damage*31/cd (INFERRED). Enemy towers multiply `panah.damage` by easy 0.6 / normal 1 / hard 1.4 / extreme 1.8 (VERIFIED, `enterTower2`); player towers (and demo-mode player AI towers) do not.

| id | name | cost | range | cd (frames) | damage | shot speed | dps (INF.) | shot symbol | sound | tower symbol | placed message |
|---:|---|---:|---:|---:|---:|---:|---:|---|---|---|---|
| 4 | WATER TOWER | 500 | 120 | 30 | 4 | 6 | 4.1 | `water_mc` | backAir | `tower1_mc` | `WATER TOWER ADDED` |
| 8 | ICE TOWER | 1000 | 130 | 25 | 8 | 4 | 9.9 | `es_mc` | backSalju | `tower2_mc` | `ICE TOWER ADDED` |
| 12 | ROCK TOWER | 1500 | 140 | 25 | 12 | 4 | 14.9 | `batu_mc` | backBatu | `tower3_mc` | `ROCK TOWER ADDED` |
| 16 | GUN TOWER | 2000 | 150 | 25 | 16 | 12 | 19.8 | `gun_mc` | backGun | `tower4_mc` | `GUN TOWER ADDED` |
| 20 | CANON TOWER | 2500 | 160 | 25 | 20 | 8 | 24.8 | `canon_mc` | backCanon | `tower5_mc` | `CANON TOWER ADDED` |
| 24 | ELECTRIC TOWER | 5000 | 170 | 25 | 24 | 16 | 29.8 | `listrik_mc` | backListrik | `tower6_mc` | `ELECTRIC TOWER ADDED` |
| 28 | GRANADE TOWER | 6000 | 180 | 25 | 28 | 12 | 34.7 | `granat_mc` | backGranat | `tower7_mc` | `GRANADE TOWER ADDED` |
| 32 | BOMB TOWER | 11000 | 190 | 25 | 32 | 14 | 39.7 | `bomb_mc` | backBomb | `tower8_mc` | `BOMB TOWER ADDED` |
| 36 | MISSILE TOWER | 20000 | 200 | 20 | 36 | 20 | 55.8 | `misil_mc` | backMisil | `tower9_mc` | `MISSILE TOWER ADDED` |
| 40 | LASER TOWER | 22500 | 210 | 25 | 60 | 25 | 74.4 | `laser_mc` | backLaser | `tower10_mc` | `LASER TOWER ADDED` |
| 44 | SONIC TOWER | 32500 | 220 | 20 | 64 | 28 | 99.2 | `sonic_mc` | backSonic | `tower11_mc` | `SONIC TOWER ADDED` |
| 48 | BLUE ION TOWER | 45000 | 230 | 15 | 68 | 20 | 140.5 | `ion_mc` | backIon1 | `tower12_mc` | `BLUE ION TOWER ADDED` |
| 52 | TESLA TOWER | 75000 | 250 | 15 | 80 | 20 | 165.3 | `tesla_mc` | backListrik | `tower13_mc` | `TESLA TOWER ADDED` |
| 56 | RED ION TOWER | 125000 | 275 | 15 | 90 | 20 | 186.0 | `ion2_mc` | backIon2 | `tower14_mc` | `RED ION TOWER ADDED` |
| 60 | ATOMIC TOWER | 150000 | 300 | 15 | 100 | 20 | 206.7 | `atom_mc` | backBomb2 | `tower15_mc` | `ATOMIC TOWER ADDED` |

Tooltips (HUD, `RANGE`/`DAMAGE` strings) match the code for all 15 towers (VERIFIED by script). Tooltips show no cost or cooldown.

## 2. Placement rules - player (VERIFIED, `zbuatTower` + inner closure)
1. Clicking tower button `box<id>_btn` calls `zbuatTower(id)`. If a tower is already being dragged (`tower_mc != undefined`) the pick is **cancelled** (`balikTower(); removeMovieClip(tower_mc)`) - the button toggles.
2. If `zuang < zharga[id]` -> message `CAN'T BUILD. NOT ENOUGH MONEY`, no state change. (No army-size check.)
3. Else `klik()` sound; a ghost `tower<N>_mc` is attached at depth 990000 with `_xscale = _yscale = 120`, placed at (-500,-500) and `startDrag(tower, 1)` (lock mouse to centre). Money is **not** deducted yet.
4. Every cell with `mapping == 4` (player slot) is scanned. A slot is clickable (`rumput_mc<jjii>` switched to frame 2 = highlight, `onRollOver = over`, `onRelease = place`) if its object clip is a tree/rock/ice object (`jenis == "pohon"`) **or** holds a tower of a *different* type (`jenisSen != id`). A slot already holding the same type is not clickable. Slots holding another tower can therefore be **overwritten** (old tower clip is replaced by `attachMovie` at the same name/depth; no refund, full new cost).
5. On click: `backBangun()` sound, ghost removed, new tower `tower<N>_mc` attached in place of the object clip at position `(cell._x + 50, cell._y)` with `_xscale = _yscale = 200`; `jarak`, `awal = delay` set from the table; `jenisSen = id`, `jenis = "tower"`, `onEnterFrame = enterTower`; `balikTower()` restores the other slots; **`zuang -= zharga[id]`** (money is checked at pick time, deducted at placement; not re-checked); message `<NAME> TOWER ADDED`.
6. No cancel-on-empty-click handler exists in the code (none found); the ghost stays until a slot is chosen, the tower button is clicked again, or a unit-training button is clicked (`balikTower(); removeMovieClip(tower_mc)`).
7. No selling, no upgrading, no repair, and **no limit** on the number of towers except the slot count. Towers have no hit points: enemy projectiles only ever target `archer<N>` unit clips or the castle, so **towers cannot be damaged or destroyed (VERIFIED by absence of any code path)**. A tower is only ever replaced by building over it (player) or by the AI re-building (enemy).

## 3. Placement rules - enemy and demo player AI (VERIFIED, `qbuatTower` / `qbuatTower22`)
- Slots: enemy uses all cells with `mapping == 6`; demo player AI uses all cells with `mapping == 4` (same cells as the human player).
- `qbuatTower(id)` iterates **every** slot (loop `i` outer 0..18, `j` inner 0..18, order by column then row) and for each slot builds if `zuang2 >= zharga[id]`, subtracting the cost per slot. So one call builds the same tower on every affordable slot and **re-buys/replaces any tower already standing there** (e.g. repeated calls in different eras always replace the previous era's tower by the newer type, paying full cost each time).
- Position: `(pohon_mc._x, pohon_mc._y)` of the slot, i.e. `(rumput._x + 10, rumput._y - 55)`; water tower (id 4) uses `(+40,+40)` offset, i.e. `(rumput._x + 50, rumput._y - 15)`. (The human player's towers sit at `(rumput._x + 50, rumput._y)`.) Scale 200 %. `onEnterFrame = enterTower2` (enemy) / `enterTower` (demo player AI).
- Trigger: AI builds the era's tower once per era (flag `buatTower`/`buatTower2` reset in `kurangWaktu`), see ENEMY_AI.md.

## 4. Per-frame behaviour (VERIFIED, `enterTower`)
```
if (!xpaused) {
  d = musuhKe[ygSerang1]            // oldest-spawn-order enemy index (see COMBAT_AND_PHYSICS)
  awal++
  if (d != undefined) {
     dist = alive(archer<d>) ? hypot(tower.x - e.x, tower.y - e.y) : 999
     if (dist > jarak) {            // fallback: random living-or-queued enemy
         d = arrayMusuh[random(arrayMusuh.length)]
         dist = alive(archer<d>) ? hypot(...) : 999
     }
     if (dist <= jarak && awal >= delay) { awal = 0; spawn projectile }
  }
}
```
- The towers act only if `musuhKe[ygSerang1]` exists, which is equivalent to "at least one enemy exists" (INFERRED: `ygSerang1` counts kills, `musuhKe` has one entry per spawn, so the index is defined iff spawned - killed > 0). It tries the designated target first, then **one** random pick per frame; there is no "nearest" or "strongest" choice.
- `alive` = clip exists and `masihHidup == true` (units still in the training queue are not targetable and give distance 999).
- Projectile: start `(tower._x+15, tower._y+15)`, aim point `(target._x+15, target._y+random(31))` (fixed at fire time), initial `_rotation = angle + random(21) - 10`, `jenisPasukan = "tower"` (kills pay 1.5x price, see ECONOMY_AND_PROGRESSION.md), `onEnterFrame = enterPanah`. Targets are single units; **no area damage**.
- Towers shoot **all domains** (ground, naval, air): target selection ignores unit domain (VERIFIED).
- Enemy tower (`enterTower2`): mirror image using `jagoanKe[ygSerang2]`/`arrayJagoan`, projectile handler `enterPanah2`, damage x difficulty factor.

## 5. Special-weapon projectiles flagged as "tower"
Special weapons (theSpecialOne/Two) also set `jenisPasukan = "tower"` so kills by them pay 1.5x. See COMBAT_AND_PHYSICS.md section on specials.

