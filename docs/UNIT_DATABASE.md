# UNIT DATABASE (45 troops)

Source: `reverse_engineering/actionscript_deobf/scripts/frame_97/DoAction_2.as` (deobfuscated). Classification tags: **VERIFIED** = read directly in code, **INFERRED** = derived/computed from verified data, **UNKNOWN** = not determinable from code.

Stat blocks: `munculChara` (player side, lines 7132-7646) and `munculMusuh` (enemy side, lines 7689-8232). **VERIFIED (by script diff): the 45 stat blocks of both functions are identical** in `nyawa`, `jarak`, `awal`, `delay`, `espeed`. Enemy-only modifiers are listed in section 3. Shot parameters: `enterChara` (lines 10286-11378) - player branch (`jenis == 1`, lines 10290-10777) and enemy branch (`jenis == 2`, 10778-11262); movement execution 11263-11375: identical parameter tables (one cosmetic difference: unit 9 enemy branch calls `backPedang()` twice, VERIFIED, lines 10885 and 10895). Prices: `zharga` array, `mulaiSaja` line 105.

Unit id scheme (VERIFIED): the 60 build slots are numbered 1-60; every id divisible by 4 is a tower (see TOWER_DATABASE.md); the other 45 ids are troops (3 per era-tier). Id `n` unlocks when `pasukanKe >= ceil(n/4) - 1` (HUD paging code in `kurangWaktu`/`nextPage*`, VERIFIED; see GAMEPLAY_SPECIFICATION.md).

Time unit: "frame" = one Flash frame at 31 fps (`onEnterFrame`). Units' `awal` (cooldown counter) is incremented by 1 per frame in `enterChara`; the unit fires when `awal >= delay` and a target is within `jarak` (see COMBAT_AND_PHYSICS.md).

Java implementation (planned, status "planned"): `data/units.json` -> `sim/Battle.spawnUnit` (munculChara/munculMusuh), `Battle.updateSpawnQueue` (enterChara2/3), `Battle.updateUnit` (enterChara), `Battle.updateProjectile` (enterPanah/enterPanah2).

## 1. Core stats (VERIFIED unless noted)

`price` = `zharga[id]` (money deducted when training is clicked, `box<id>_btn.onRelease`). `HP` = `chara.nyawa` (player side; enemy side multiplied by difficulty, section 3). `range` = `chara.jarak` px (distance between the two clip origins `_x,_y`). `cd0` = initial `awal`; `cd` = `delay` (frames between shots). `speed` = `espeed` (tile movement: 2*espeed px/frame in x and 1*espeed px/frame in y, so one 50x25-offset tile (diagonal 55.9 px) takes `25/espeed` frames). DPS and tile time are INFERRED (computed: `damage*31/cd`; `25/espeed/31` s).

| id | name | price | HP | range | cd0 | cd | speed | dmg | dps (INF.) | s/tile (INF.) | domain | spawn (player/enemy) |
|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|
| 1 | ARCHER | 100 | 8 | 105 | 20 | 20 | 0.25 | 1 | 1.6 | 3.2 | ground | P[1] / E[2] |
| 2 | SPEEDY ARCHER | 150 | 10 | 110 | 28 | 28 | 0.4 | 1.5 | 1.7 | 2.0 | ground | P[1] / E[2] |
| 3 | FIRE ARCHER | 200 | 12 | 100 | 24 | 24 | 0.3 | 2.5 | 3.2 | 2.7 | ground | P[1] / E[2] |
| 5 | SWORDMAN | 300 | 24 | 55 | 8 | 8 | 0.2 | 3 | 11.6 | 4.0 | ground | P[1] / E[2] |
| 6 | FIRE SWORDMAN | 325 | 26 | 65 | 10 | 10 | 0.35 | 3.5 | 10.8 | 2.3 | ground | P[1] / E[2] |
| 7 | ICE SWORDMAN | 350 | 28 | 45 | 12 | 12 | 0.25 | 4 | 10.3 | 3.2 | ground | P[1] / E[2] |
| 9 | SWORD KNIGHT | 450 | 35 | 40 | 10 | 10 | 0.4 | 4 | 12.4 | 2.0 | ground | P[1] / E[2] |
| 10 | ROCK KNIGHT | 500 | 38 | 60 | 15 | 15 | 0.5 | 4.5 | 9.3 | 1.6 | ground | P[1] / E[2] |
| 11 | METEOR KNIGHT | 550 | 40 | 80 | 20 | 20 | 0.45 | 5 | 7.8 | 1.8 | ground | P[1] / E[2] |
| 13 | RIFLEMAN | 750 | 45 | 130 | 30 | 30 | 0.3 | 14 | 14.5 | 2.7 | ground | P[1] / E[2] |
| 14 | GRANADEMAN | 800 | 50 | 140 | 25 | 25 | 0.35 | 16 | 19.8 | 2.3 | ground | P[1] / E[2] |
| 15 | CANONMAN | 850 | 55 | 120 | 20 | 20 | 0.25 | 18 | 27.9 | 3.2 | ground | P[1] / E[2] |
| 17 | BOMBERMAN | 1000 | 60 | 65 | 15 | 15 | 0.6 | 20 | 41.3 | 1.3 | ground | P[1] / E[2] |
| 18 | DOUBLE BOMBERMEN | 1250 | 65 | 65 | 15 | 15 | 0.6 | 22 | 45.5 | 1.3 | ground | P[1] / E[2] |
| 19 | TRIPLE BOMBERMEN | 1500 | 70 | 65 | 15 | 15 | 0.6 | 25 | 51.7 | 1.3 | ground | P[1] / E[2] |
| 21 | MOTO | 2000 | 85 | 65 | 15 | 15 | 0.5 | 28 | 57.9 | 1.6 | ground | P[1] / E[2] |
| 22 | GUN MOTO | 2500 | 90 | 120 | 120 | 25 | 0.5 | 32 | 39.7 | 1.6 | ground | P[1] / E[2] |
| 23 | BOMB MOTO | 3000 | 100 | 65 | 20 | 20 | 0.4 | 34 | 52.7 | 2.0 | ground | P[1] / E[2] |
| 25 | GUN JEEP | 4000 | 200 | 120 | 20 | 20 | 0.35 | 40 | 62.0 | 2.3 | ground | P[1] / E[2] |
| 26 | GRANADE JEEP | 4500 | 225 | 150 | 25 | 25 | 0.35 | 43 | 53.3 | 2.3 | ground | P[1] / E[2] |
| 27 | ELECTRIC JEEP | 5000 | 250 | 160 | 15 | 15 | 0.35 | 45 | 93.0 | 2.3 | ground | P[1] / E[2] |
| 29 | BOMB TRUCK | 7500 | 350 | 45 | 10 | 10 | 0.35 | 50 | 155.0 | 2.3 | ground | P[1] / E[2] |
| 30 | SMOKE TRUCK | 8000 | 370 | 45 | 10 | 10 | 0.35 | 52 | 161.2 | 2.3 | ground | P[1] / E[2] |
| 31 | SNIPER TRUCK | 9000 | 400 | 170 | 25 | 25 | 0.35 | 52 | 64.5 | 2.3 | ground | P[1] / E[2] |
| 33 | DYNAMITE TANK | 10000 | 460 | 60 | 20 | 20 | 0.35 | 60 | 93.0 | 2.3 | ground | P[1] / E[2] |
| 34 | MISSILE TANK | 12500 | 480 | 200 | 25 | 25 | 0.35 | 65 | 80.6 | 2.3 | ground | P[1] / E[2] |
| 35 | LASER TANK | 15000 | 500 | 210 | 15 | 15 | 0.35 | 70 | 144.7 | 2.3 | ground | P[1] / E[2] |
| 37 | GUN SHIP | 15000 | 525 | 120 | 20 | 20 | 0.35 | 75 | 116.2 | 2.3 | naval | P[3] / E[4] |
| 38 | BOMB SHIP | 17500 | 550 | 80 | 15 | 15 | 0.35 | 80 | 165.3 | 2.3 | naval | P[3] / E[4] |
| 39 | MISSILE SHIP | 20000 | 575 | 200 | 20 | 20 | 0.35 | 85 | 131.8 | 2.3 | naval | P[3] / E[4] |
| 41 | SNIPER DESTROYER | 25000 | 600 | 200 | 20 | 20 | 0.45 | 90 | 139.5 | 1.8 | naval | P[3] / E[4] |
| 42 | DYNAMITE DESTROYER | 27500 | 625 | 100 | 15 | 15 | 0.45 | 95 | 196.3 | 1.8 | naval | P[3] / E[4] |
| 43 | LASER DESTROYER | 30000 | 650 | 210 | 20 | 20 | 0.45 | 100 | 155.0 | 1.8 | naval | P[3] / E[4] |
| 45 | SMOKE SUBMARINE | 35000 | 700 | 60 | 15 | 15 | 0.65 | 105 | 217.0 | 1.2 | naval | P[3] / E[4] |
| 46 | SONIC SUBMARINE | 37500 | 750 | 230 | 20 | 20 | 0.65 | 110 | 170.5 | 1.2 | naval | P[3] / E[4] |
| 47 | BLUE ION SUBMARINE | 40000 | 800 | 250 | 15 | 15 | 0.65 | 120 | 248.0 | 1.2 | naval | P[3] / E[4] |
| 49 | SNIPER HELICOPTER | 50000 | 1000 | 200 | 10 | 10 | 0.6 | 130 | 403.0 | 1.3 | air | P[5] / E[6] |
| 50 | LASER HELICOPTER | 55000 | 1250 | 210 | 10 | 10 | 0.6 | 140 | 434.0 | 1.3 | air | P[5] / E[6] |
| 51 | TESLA HELICOPTER | 60000 | 1500 | 220 | 10 | 10 | 0.6 | 150 | 465.0 | 1.3 | air | P[5] / E[6] |
| 53 | MISSILE AIR STRIKE | 80000 | 1750 | 200 | 10 | 10 | 0.7 | 160 | 496.0 | 1.2 | air | P[5] / E[6] |
| 54 | SONIC AIR STRIKE | 85000 | 2000 | 220 | 10 | 10 | 0.7 | 170 | 527.0 | 1.2 | air | P[5] / E[6] |
| 55 | BLUE ION AIR STRIKE | 90000 | 2250 | 230 | 10 | 10 | 0.7 | 180 | 558.0 | 1.2 | air | P[5] / E[6] |
| 57 | BOMB JET | 170000 | 3000 | 230 | 10 | 10 | 0.9 | 200 | 620.0 | 0.9 | air | P[5] / E[6] |
| 58 | RED ION JET | 200000 | 4000 | 260 | 10 | 10 | 0.9 | 250 | 775.0 | 0.9 | air | P[5] / E[6] |
| 59 | ATOMIC JET | 250000 | 5000 | 310 | 10 | 10 | 0.9 | 300 | 930.0 | 0.9 | air | P[5] / E[6] |

Spawn column: `P[k]` / `E[k]` = spawn marker index `k` on the map for the player / enemy (MAP_SPECIFICATION.md: [1]/[2] ground, [3]/[4] naval, [5]/[6] air). Domain is decided by id range only: ids 1-35 ground, 37-47 naval, 49-59 air (`zjenis >= 49` air, `>= 37` naval).

Notes (VERIFIED):
- Unit 22 (GUN MOTO) starts with `awal = 120` but `delay = 25` (every other unit starts with `awal == delay`, so it can fire at once). With `awal >= delay` the first shot is not delayed either, so the larger initial value has no observable effect; it is only a data oddity.
- `awal` is incremented every frame whether the unit is walking or standing, and is never capped. A unit that walked for a long time fires immediately (cooldown already elapsed) as soon as a target comes in range.
- Training time (queue head): `speedBar = 24` player -> bar fills 24/300 per frame -> **13 frames (0.42 s)** per unit (`enterChara2`). Units are trained strictly one after another (FIFO by `ke2`).

## 2. Shot parameters (VERIFIED: `enterChara`)

`speed` raw = value assigned to `panah.speed`; **effective speed = raw * 0.75 (px/frame)** (`panah.speed *= 0.75`, executed for all unit shots, not for tower shots). `vis` = projectile clip `_visible` (hidden = melee/instant style; the impact still happens after flight). Projectile start = unit `_x+15, _y+15`; `_xscale/_yscale` = 10 (8 for unit 11). Hit radius `speedPeluru = 15`. Sound = `back*()` helper called at fire time (audio details in AUDIO_MAPPING.md).

| id | name | shot symbol | speed raw | speed x0.75 | damage | visible | sound call(s) |
|---:|---|---|---:|---:|---:|---|---|
| 1 | ARCHER | `panah_mc` | 7.5 | 5.625 | 1 | yes | backPanah |
| 2 | SPEEDY ARCHER | `panah3_mc` | 10 | 7.5 | 1.5 | yes | backPanah2 |
| 3 | FIRE ARCHER | `panah2_mc` | 5 | 3.75 | 2.5 | yes | backApi |
| 5 | SWORDMAN | `pedang_mc` | 5 | 3.75 | 3 | no | backPedang |
| 6 | FIRE SWORDMAN | `pedang_mc2` | 3 | 2.25 | 3.5 | yes | backApi, backPedang, backPedang2 |
| 7 | ICE SWORDMAN | `pedang_mc3` | 4 | 3 | 4 | yes | backPedang2 |
| 9 | SWORD KNIGHT | `pedang_mc` | 4 | 3 | 4 | no | backPedang |
| 10 | ROCK KNIGHT | `batu_mc` | 8 | 6 | 4.5 | yes | backBatu, backPedang, backPedang2 |
| 11 | METEOR KNIGHT | `meteor_mc` | 2 | 1.5 | 5 | yes | backBatu, backApi, backPedang, backPedang2 |
| 13 | RIFLEMAN | `gun_mc` | 12 | 9 | 14 | yes | backGun |
| 14 | GRANADEMAN | `granat_mc` | 6 | 4.5 | 16 | yes | backGranat |
| 15 | CANONMAN | `canon_mc` | 8 | 6 | 18 | yes | backCanon |
| 17 | BOMBERMAN | `panah_mc` | 20 | 15 | 20 | no | backBomb2 |
| 18 | DOUBLE BOMBERMEN | `panah_mc` | 20 | 15 | 22 | no | backBomb2 |
| 19 | TRIPLE BOMBERMEN | `panah_mc` | 20 | 15 | 25 | no | backBomb2 |
| 21 | MOTO | `panah_mc` | 20 | 15 | 28 | no | backBomb2 |
| 22 | GUN MOTO | `gun_mc` | 12 | 9 | 32 | yes | backGun |
| 23 | BOMB MOTO | `bomb_mc` | 10 | 7.5 | 34 | yes | backBomb |
| 25 | GUN JEEP | `gun_mc` | 12 | 9 | 40 | yes | backGun |
| 26 | GRANADE JEEP | `granat_mc` | 8 | 6 | 43 | yes | backGranat |
| 27 | ELECTRIC JEEP | `listrik_mc` | 16 | 12 | 45 | yes | backListrik |
| 29 | BOMB TRUCK | `bomb_mc` | 10 | 7.5 | 50 | yes | backBomb |
| 30 | SMOKE TRUCK | `granat2_mc` | 6 | 4.5 | 52 | yes | backGranat |
| 31 | SNIPER TRUCK | `gun2_mc` | 25 | 18.75 | 52 | yes | (none) |
| 33 | DYNAMITE TANK | `panah_mc` | 20 | 15 | 60 | no | backBomb2 |
| 34 | MISSILE TANK | `misil_mc` | 27 | 20.25 | 65 | yes | backMisil |
| 35 | LASER TANK | `laser_mc` | 30 | 22.5 | 70 | yes | backLaser |
| 37 | GUN SHIP | `gun_mc` | 12 | 9 | 75 | yes | backGun |
| 38 | BOMB SHIP | `bomb_mc` | 6 | 4.5 | 80 | yes | backBomb |
| 39 | MISSILE SHIP | `misil_mc` | 27 | 20.25 | 85 | yes | backMisil |
| 41 | SNIPER DESTROYER | `gun2_mc` | 25 | 18.75 | 90 | yes | (none) |
| 42 | DYNAMITE DESTROYER | `panah_mc` | 20 | 15 | 95 | no | backBomb2 |
| 43 | LASER DESTROYER | `laser_mc` | 30 | 22.5 | 100 | yes | backLaser |
| 45 | SMOKE SUBMARINE | `granat_mc` | 8 | 6 | 105 | yes | backGranat |
| 46 | SONIC SUBMARINE | `sonic_mc` | 30 | 22.5 | 110 | yes | backSonic |
| 47 | BLUE ION SUBMARINE | `ion_mc` | 20 | 15 | 120 | yes | backIon1 |
| 49 | SNIPER HELICOPTER | `gun2_mc` | 25 | 18.75 | 130 | yes | (none) |
| 50 | LASER HELICOPTER | `laser_mc` | 30 | 22.5 | 140 | yes | backLaser |
| 51 | TESLA HELICOPTER | `tesla_mc` | 30 | 22.5 | 150 | yes | backListrik |
| 53 | MISSILE AIR STRIKE | `misil_mc` | 27 | 20.25 | 160 | yes | backMisil |
| 54 | SONIC AIR STRIKE | `sonic_mc` | 30 | 22.5 | 170 | yes | backSonic |
| 55 | BLUE ION AIR STRIKE | `ion_mc` | 20 | 15 | 180 | yes | backIon1 |
| 57 | BOMB JET | `bomb_mc` | 6 | 4.5 | 200 | yes | backBomb |
| 58 | RED ION JET | `ion2_mc` | 20 | 15 | 250 | yes | backIon2 |
| 59 | ATOMIC JET | `atom_mc` | 10 | 7.5 | 300 | yes | backBomb2 |

Special per-frame shot behaviour (VERIFIED, `enterPanah` 8284-8296, same in `enterPanah2` 9267-9279): shots with `jenisSen == 11` (METEOR KNIGHT, and special-weapon meteor) accelerate: `speed += 0.5` every frame; shots with `jenisSen == 14` (GRANADEMAN grenade) spin `_rotation += 2` per frame. Impact visuals depend on `jenisSen` (smoke for 30/45, lightning for 34/35/36/39/40/43, sonic for 44/46/54, ion for 47/48/55, ion2 for 56/58, atomic for 59/60, debris for 10/11/12) - **purely visual (VERIFIED: no damage code in these branches)**; damage is applied to exactly one target (see COMBAT_AND_PHYSICS.md).

## 3. Symbols, death animations, enemy modifiers

| id | player symbol | enemy symbol | death animation class (victim) | blood/smoke (victim) |
|---:|---|---|---|---|
| 1 | `archer_mc` | `archer2_mc` | enemy victim `mati2_mc1..3` / player victim `mati1_mc1..3` (random 1-3) | blood (`darah2_mc`) + death sound |
| 2 | `archer_mc` | `archer2_mc` | enemy victim `mati2_mc1..3` / player victim `mati1_mc1..3` (random 1-3) | blood (`darah2_mc`) + death sound |
| 3 | `archer_mc` | `archer2_mc` | enemy victim `mati2_mc1..3` / player victim `mati1_mc1..3` (random 1-3) | blood (`darah2_mc`) + death sound |
| 5 | `sword_mc` | `sword2_mc` | enemy victim `xmati2_mc1..3` / player victim `xmati1_mc1..3` (random 1-3) | blood (`darah2_mc`) + death sound |
| 6 | `sword_mc2` | `sword2_mc2` | enemy victim `xmati2_mc1..3` / player victim `xmati1_mc1..3` (random 1-3) | blood (`darah2_mc`) + death sound |
| 7 | `sword_mc3` | `sword2_mc3` | enemy victim `xmati2_mc1..3` / player victim `xmati1_mc1..3` (random 1-3) | blood (`darah2_mc`) + death sound |
| 9 | `horse_mc` | `horse2_mc` | enemy victim `mati3_mc2` / player victim `mati3_mc1` | blood (`darah2_mc`) + death sound |
| 10 | `horse_mc` | `horse2_mc` | enemy victim `mati3_mc2` / player victim `mati3_mc1` | blood (`darah2_mc`) + death sound |
| 11 | `horse_mc` | `horse2_mc` | enemy victim `mati3_mc2` / player victim `mati3_mc1` | blood (`darah2_mc`) + death sound |
| 13 | `rifle_mc` | `rifle2_mc` | enemy victim `ymati2_mc` / player victim `ymati1_mc` | blood (`darah2_mc`) + death sound |
| 14 | `rifle_mc` | `rifle2_mc` | enemy victim `ymati2_mc` / player victim `ymati1_mc` | blood (`darah2_mc`) + death sound |
| 15 | `rifle_mc` | `rifle2_mc` | enemy victim `ymati2_mc` / player victim `ymati1_mc` | blood (`darah2_mc`) + death sound |
| 17 | `bomberman_mc` | `bomberman2_mc` | clip removed + meledak_mc explosion | blood (`darah2_mc`) + death sound |
| 18 | `bomberman_mc2` | `bomberman2_mc2` | clip removed + meledak_mc explosion | blood (`darah2_mc`) + death sound |
| 19 | `bomberman_mc3` | `bomberman2_mc3` | clip removed + meledak_mc explosion | blood (`darah2_mc`) + death sound |
| 21 | `motor_mc` | `motor2_mc` | clip removed + meledak_mc explosion | blood (`darah2_mc`) + death sound |
| 22 | `motor_mc` | `motor2_mc` | clip removed + meledak_mc explosion | blood (`darah2_mc`) + death sound |
| 23 | `motor_mc` | `motor2_mc` | clip removed + meledak_mc explosion | blood (`darah2_mc`) + death sound |
| 25 | `jip_mc` | `jip2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 26 | `jip_mc` | `jip2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 27 | `jip_mc` | `jip2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 29 | `truk_mc` | `truk2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 30 | `truk_mc` | `truk2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 31 | `truk_mc` | `truk2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 33 | `tank_mc` | `tank2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 34 | `tank_mc` | `tank2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 35 | `tank_mc` | `tank2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 37 | `ship_mc` | `ship2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 38 | `ship_mc` | `ship2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 39 | `ship_mc` | `ship2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 41 | `destroyer_mc` | `destroyer2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 42 | `destroyer_mc` | `destroyer2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 43 | `destroyer_mc` | `destroyer2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 45 | `selam_mc` | `selam2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 46 | `selam_mc` | `selam2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 47 | `selam_mc` | `selam2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 49 | `heli_mc` | `heli2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 50 | `heli_mc` | `heli2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 51 | `heli_mc` | `heli2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 53 | `pesawat_mc` | `pesawat2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 54 | `pesawat_mc` | `pesawat2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 55 | `pesawat_mc` | `pesawat2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 57 | `jet_mc` | `jet2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 58 | `jet_mc` | `jet2_mc` | clip removed + meledak_mc explosion | smoke particles |
| 59 | `jet_mc` | `jet2_mc` | clip removed + meledak_mc explosion | smoke particles |

Death handling (VERIFIED, `enterPanah` lines 8927-9085, enemy-shot version `enterPanah2` 9903-10088): on lethal damage the unit is removed from `arrayMusuh`/`arrayJagoan`, `masihHidup = false`, its `onEnterFrame` is deleted; for ids <= 15 a death clip (`mati*`) is attached at the unit's own depth, which replaces the unit clip (attachMovie on an occupied depth), copying position, frame and a random +-10 degree rotation; for ids >= 16 the unit clip is explicitly removed and a hidden `ymati*` is attached. `jmlPasukan*` and `xjmlPasukan*` are decremented and `ygSerang*` is incremented. Death sound: ids <= 24 -> `backKuda()` for ids 9-11 else `backMati()` (random 1-5).

Symbol defaults: ids 1, 2, 3 use the `else` branch -> `archer_mc` (player) / `archer2_mc` (enemy); ids 5/6/7 use `sword_mc`, `sword_mc2`, `sword_mc3` (player) and `sword2_mc*` (enemy); bombermen 17/18/19 use `bomberman_mc/mc2/mc3`; all other groups use one symbol per tier (horse, rifle, motor, jip, truk, tank, ship, destroyer, selam, heli, pesawat, jet) with `2` inserted before `_mc` for the enemy (e.g. `horse2_mc`). Orientation frames: player units show frame 1 (moving +x,-y), 2 (moving -x,-y); enemy 3, 4. Initial frame at spawn: player 2 on maps 3,4,6 else 1; enemy 4 on maps 4,6 else 3 (VERIFIED).

### Enemy-side modifiers (VERIFIED, `munculMusuh` lines 8178-8222)
- `nyawa *=` easy 0.6 / normal 1 / hard 1.4 / extreme 1.8 (no rounding).
- `speedBar` (training progress per frame, `akhirBar = 300`): easy 20 (15 frames), normal 24 (13 frames), hard 28 (11 frames), extreme 32 (10 frames) (frame counts INFERRED: ceil(300/speedBar)).
- Enemy projectile damage from units is **not** scaled (VERIFIED: no multiplier in the `jenis == 2` branch of `enterChara`); only enemy *towers* and the enemy *special weapon* scale (x0.6/1/1.4/1.8).

## 4. Tooltip (HUD text) versus code differences (VERIFIED by script comparison of all 45 tooltips: LIVE/SPEED/RANGE/DAMAGE strings in `buatFrame`/`nextPage*` vs the stat blocks)

| id | tooltip | code |
|---:|---|---|
| 22 GUN MOTO | SPEED: 0.45 | `espeed = 0.5` |
| 31 SNIPER TRUCK | DAMAGE: 55 | `panah.damage = 52` |

All other 43 troop tooltips match the code exactly. Tooltips do not show price or cooldown.

## 5. Training rules (VERIFIED, `box<id>_btn.onRelease` handlers in `nextPage*`/`buatFrame`)
1. Any pending tower pick is cancelled first (`balikTower(); removeMovieClip(tower_mc)`).
2. If `xjmlPasukan1 >= 50` -> message `CAN'T TRAIN. TOO MANY SOLDIERS` (no cost).
3. else if `zuang >= zharga[id]` -> `zuang -= zharga[id]`; `munculChara(id)`; HUD money updated; message `<NAME> ADDED` (two names carry a stray comma in the text: `SNIPER TRUCK, ADDED`, `LASER DESTROYER, ADDED`, `BLUE ION AIR STRIKE, ADDED`).
4. else message `CAN'T TRAIN. NOT ENOUGH MONEY`.

`xjmlPasukan1` counts units that were trained *including those still in the training queue*, and is decremented when a unit dies.

