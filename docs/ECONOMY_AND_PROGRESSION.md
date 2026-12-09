# ECONOMY AND PROGRESSION

Source: `reverse_engineering/actionscript_deobf/scripts/frame_97/DoAction_2.as`: `winit` (6787; start money 6884-6897), `mulaiSaja` (1; `zharga` price array, era timer start), `kurangWaktu` (164-624), `enterPanah` (8275), `enterPanah2` (9258), `munculChara/munculMusuh`, HUD handlers. Tags: **VERIFIED** (read in code), **INFERRED**, **UNKNOWN**.

Java (planned): `Battle.secondTick` (kurangWaktu), `data/economy.json`, `Battle.spawnUnit`, `Battle.updateProjectile`. Status: planned.

## 1. Variables (VERIFIED)
`zuang` = player money, `zuang2` = enemy money (never shown), `zharga[1..60]` = price table, `delaytime` = era length setting, `awalDelay = delaytime` (copied in `winit`), `kedelay` = seconds left in the current era, `pasukanKe` = era 0..14, `xlevel` = "easy" | "normal" | "hard" | "extreme", `jenisLevel` = 1 | 2 | 4 | 8 (score multiplier only), `jenisMaping` = map 1..6. Indonesian glossary: uang = money, harga = price, nyawa = life/HP, pasukan = troops.

## 2. Starting money (VERIFIED, `winit`)
| map (`jenisMaping`) | player `zuang` = enemy `zuang2` |
|---|---:|
| 1, 2 | 2500 |
| 3, 5, 6 | 3000 |
| 4 | 4000 |
Difficulty does not change the start money (the multipliers below only start at the first era change).

## 3. Era timer (VERIFIED)
- `delaytime` is the era length in seconds: default 60 (set on root frame 1 and by the Options "default" button); editable text field on the options screen; on leaving options or pressing Start, any value `< 10`, `> 180`, empty, non-numeric (`isNaN`), null or undefined is **replaced by 60** (values are *reset*, not clamped).
- `setInterval(kurangWaktu, 1000)` is started in `mulaiSaja`; each tick (while not paused) `kedelay--`. HUD text: `NEW: <kedelay>`; at `pasukanKe >= 14`: `NO MORE NEW`.
- When `kedelay <= 0` the branch for the current `pasukanKe` runs: it clears the interval, adds the era bonus to **both** `zuang` and `zuang2`, resets `buatTower = buatTower2 = false`, increments `pasukanKe`, reveals the next buttons, sets `kedelay = awalDelay` and restarts the interval. The branch for `pasukanKe == 13` (last) **does not restart the interval and does not reset `kedelay`**: the timer stops forever after the era-14 transition (VERIFIED: all other branches contain `idWaktu = setInterval(kurangWaktu,1000)`; the 13 branch does not). Therefore the multipliers below are applied exactly **14 times** (once per era change) and there is **no repeated multiplication after era 14** (the "repeated-multiplier" suspicion was checked and not confirmed).
- After the bonus (whichever branch ran), common code (VERIFIED, lines 575-617): 
```
difficulty:  easy:    zuang *= 1.25 ; zuang2 *= 0.75
             normal:  x1, x1
             hard:    x1, x1                 (hard has NO money change)
             extreme: zuang *= 0.75 ; zuang2 *= 1.25
map:         jenisMaping in {3, 5, 6}: both *= 1.5 ; jenisMaping == 4: both *= 2   (maps 1, 2: x1)
zuang = ceil(zuang) ; zuang2 = ceil(zuang2)
special.enabled = true ; special label = judulSpecial[pasukanKe+1] ; musuhSpecial = jagoanSpecial = true
```
- **Quirk (VERIFIED): the multipliers act on the entire current balance, not just the bonus**, at each of the 14 era changes (leftover money compounds). The order is `balance = ceil((balance + bonus) * difficultyMultiplier * mapMultiplier)`. Example without any spending (INFERRED computation): easy, map 1: player 6,233,154 vs enemy 1,522,545 after era 14; normal: 2,917,500 each (start 2500 + 2,915,000 bonuses).

## 4. Era bonus table (VERIFIED; before multipliers)
| transition `pasukanKe` | bonus (both sides) | newly unlocked ids |
|---|---:|---|
| 0 -> 1 | 2500 | 5-8 |
| 1 -> 2 | 5000 | 9-12 |
| 2 -> 3 | 7500 | 13-16 |
| 3 -> 4 | 10000 | 17-20 |
| 4 -> 5 | 15000 | 21-24 |
| 5 -> 6 | 25000 | 25-28 |
| 6 -> 7 | 50000 | 29-32 |
| 7 -> 8 | 75000 | 33-36 |
| 8 -> 9 | 125000 | 37-40 |
| 9 -> 10 | 150000 | 41-44 |
| 10 -> 11 | 200000 | 45-48 |
| 11 -> 12 | 500000 | 49-52 |
| 12 -> 13 | 750000 | 53-56 |
| 13 -> 14 | 1000000 | 57-60 |

Era 0 unlocks ids 1-4 from the start; transition `e -> e+1` unlocks ids `4(e+1)+1 .. 4(e+2)` (3 troops + 1 tower); at era 14 all 60 are available. Total of all bonuses = 2,915,000.
Unlock details (VERIFIED in `kurangWaktu`/`nextPage*`): the HUD shows buttons up to id `4*(pasukanKe+1)`; the paging code reveals the buttons of the new tier on whichever page is currently displayed (details in GAMEPLAY_SPECIFICATION.md section on HUD).

## 5. Price table (`zharga`, VERIFIED)
Index 0 is 0. Towers are every id divisible by 4.

| id, name | price | id, name | price |
|---|---:|---|---:|
| 1 ARCHER | 100 | 31 SNIPER TRUCK | 9000 |
| 2 SPEEDY ARCHER | 150 | 32 BOMB TOWER | 11000 |
| 3 FIRE ARCHER | 200 | 33 DYNAMITE TANK | 10000 |
| 4 WATER TOWER | 500 | 34 MISSILE TANK | 12500 |
| 5 SWORDMAN | 300 | 35 LASER TANK | 15000 |
| 6 FIRE SWORDMAN | 325 | 36 MISSILE TOWER | 20000 |
| 7 ICE SWORDMAN | 350 | 37 GUN SHIP | 15000 |
| 8 ICE TOWER | 1000 | 38 BOMB SHIP | 17500 |
| 9 SWORD KNIGHT | 450 | 39 MISSILE SHIP | 20000 |
| 10 ROCK KNIGHT | 500 | 40 LASER TOWER | 22500 |
| 11 METEOR KNIGHT | 550 | 41 SNIPER DESTROYER | 25000 |
| 12 ROCK TOWER | 1500 | 42 DYNAMITE DESTROYER | 27500 |
| 13 RIFLEMAN | 750 | 43 LASER DESTROYER | 30000 |
| 14 GRANADEMAN | 800 | 44 SONIC TOWER | 32500 |
| 15 CANONMAN | 850 | 45 SMOKE SUBMARINE | 35000 |
| 16 GUN TOWER | 2000 | 46 SONIC SUBMARINE | 37500 |
| 17 BOMBERMAN | 1000 | 47 BLUE ION SUBMARINE | 40000 |
| 18 DOUBLE BOMBERMEN | 1250 | 48 BLUE ION TOWER | 45000 |
| 19 TRIPLE BOMBERMEN | 1500 | 49 SNIPER HELICOPTER | 50000 |
| 20 CANON TOWER | 2500 | 50 LASER HELICOPTER | 55000 |
| 21 MOTO | 2000 | 51 TESLA HELICOPTER | 60000 |
| 22 GUN MOTO | 2500 | 52 TESLA TOWER | 75000 |
| 23 BOMB MOTO | 3000 | 53 MISSILE AIR STRIKE | 80000 |
| 24 ELECTRIC TOWER | 5000 | 54 SONIC AIR STRIKE | 85000 |
| 25 GUN JEEP | 4000 | 55 BLUE ION AIR STRIKE | 90000 |
| 26 GRANADE JEEP | 4500 | 56 RED ION TOWER | 125000 |
| 27 ELECTRIC JEEP | 5000 | 57 BOMB JET | 170000 |
| 28 GRANADE TOWER | 6000 | 58 RED ION JET | 200000 |
| 29 BOMB TRUCK | 7500 | 59 ATOMIC JET | 250000 |
| 30 SMOKE TRUCK | 8000 | 60 ATOMIC TOWER | 150000 |

Derived (INFERRED): prices are not scaled by difficulty or map; towers 4 and 8 cost 500 / 1000, and the era-14 tower 60 costs 150000 (cheaper than jets 57-59).

## 6. Money flows (VERIFIED)
| event | player `zuang` | enemy `zuang2` |
|---|---|---|
| training click (human) | `-= price` immediately (rejected if `xjmlPasukan1 >= 50` or `zuang < price`) | AI: `-= price` at purchase |
| tower pick (human) | check only | `qbuatTower`: pays per slot |
| tower placement (human) | `-= price` at the slot click | - |
| player shot hits **enemy castle** | `+= floor(damage)` | - |
| enemy shot hits **player castle** | - | `+= floor(damage)` |
| player kills enemy unit with a unit shot | `+= floor(0.8 * victim price)` | - |
| player kills enemy unit with a tower / special shot | `+= floor(1.5 * victim price)` | - |
| enemy kills player unit (unit shot) | - | `+= floor(price * m)`; m = easy 1, normal 0.8, hard 1, extreme 1 |
| enemy kills player unit (tower / special shot) | - | `+= floor(price * m)`; m = easy 1, normal 1.5, hard 2, extreme 2.5 |
| era change | `+ bonus` then multipliers | `+ bonus` then multipliers |
No refunds, no selling, no interest, no income over time other than era bonuses.

Because a castle hit pays `floor(damage)` and a unit shot's damage is small (1-300) while 20000 HP castles need 20000 damage total, castle income is bounded by 20000 per side per castle (INFERRED: 20000 total plus overkill after zero).

## 7. Score (VERIFIED, `xscore` only changes at 8510 and 8924)
- Castle hit by a player shot: `xscore += ceil(damage * jenisLevel)`.
- Unit hit by a player shot (unit, tower, or special): `xscore += ceil(victim.jenisSen * jenisLevel)` per hit (victim id 1..59, not its damage or price).
- Enemy hits never score; kills, win time, remaining HP and money give **no** bonus. `jenisLevel` = easy 1, normal 2, hard 4, extreme 8. Score is displayed as `SCORES: n` in the special HUD and `FINAL SCORE: n` on result screens 100/101 (both win and lose allow submitting; demo results 98/99 show no score).

## 8. Difficulty summary (VERIFIED)
| | easy | normal | hard | extreme |
|---|---|---|---|---|
| enemy unit HP x | 0.6 | 1 | 1.4 | 1.8 |
| enemy training `speedBar` (player = 24) | 20 | 24 | 28 | 32 |
| enemy tower and special damage x | 0.6 | 1 | 1.4 | 1.8 |
| player balance x per era | 1.25 | 1 | 1 | 0.75 |
| enemy balance x per era | 0.75 | 1 | 1 | 1.25 |
| enemy kill reward (units / towers) | 1.0 / 1.0 | 0.8 / 1.5 | 1.0 / 2.0 | 1.0 / 2.5 |
| enemy special triggers | castle hit | castle hit | + player army > 25..34 | + last 5..14 s of an era |
| score multiplier | 1 | 2 | 4 | 8 |
