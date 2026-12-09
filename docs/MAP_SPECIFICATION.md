# MAP SPECIFICATION

Source: `reverse_engineering/actionscript_deobf/scripts/frame_97/DoAction_2.as` - `winit()` (6787-6923, the six `mapping` literals and start money) and `buatKotak()` (6924-7131, tile/object creation), movement code in `enterChara()` (10286-11378), selection UI in `frame_93/DoAction.as`. Tags: **VERIFIED** (read in code/data), **INFERRED**, **UNKNOWN**.

Java implementation (planned): `data/maps.json` (the six raw grids below), `sim/Battle.initMap` (winit + buatKotak), `screens/MapSelectScreen` (frame 93).

## 1. Selection and global parameters (VERIFIED)
- `jenisMaping` 1-6 = the map (buttons `map1..map6` on frame 93); `jenisLand` 1-3 = landscape theme (buttons `option1..3`, frame 93 resets it to 1 on entry). Demo mode picks `jenisMaping = random(6)+1`, `jenisLand = random(3)+1`, random difficulty.
- Grid: `panjang = lebar = 18` -> 19 x 19 cells. `mapping[j][i]`: **first index `j` = row (0-18), second index `i` = column (0-18)**. Loops use `i` as outer/column loop and `j` as inner/row loop.
- Screen position of a cell (VERIFIED, `buatKotak`): `posX = 50*i; posY = 50*j; rumput._x = 50 + (300 + posX - posY) = 350 + 50*(i - j); rumput._y = -100 + (-100 + (posX + posY)/2) = -200 + 25*(i + j)`; floor tile clips (`rumput_mc<jjii>`) `_xscale = _yscale = 165`. Object clips (`pohon_mc<jjii>`: trees/rocks/ice, towers, castles) `_xscale = _yscale = 145` at `(rumput._x + 10, rumput._y - 55)`, except castle cell 10 at `(rumput._x, rumput._y + 40)` (castle cell 9 uses the default `+10,-55`). `<jjii>` is the 4-digit string row(2 digits)+column(2 digits) produced by `ubahDalam`. The stage is 800x600; large parts of the 19x19 diamond lie outside the visible area (INFERRED from the formulas).
- Start money (both sides, `winit`): maps 1 and 2: **2500**; maps 3, 5, 6: **3000**; map 4: **4000**. Army cap, castles: 20000 HP each (`istana1`, `istana2`).
- Depth scheme: tile `rumput_mc` depth `dalam1` starts at 2 and +1 per cell (loop order column-major: `i` outer, `j` inner); object `pohon_mc` depth `dalam2` starts at `panjang*lebar+1000 = 1324` and +300 per cell, giving each cell a block of 300 depths for the units standing in it.

## 2. Tile codes (VERIFIED, `buatKotak` order of tests)

| code | meaning | tile clip | object clip | after init |
|---:|---|---|---|---|
| 0 | walkable path (landscape ground) | land tile | hidden object | stays 0 (walkable) |
| 1 | blocked ground with decoration | land tile | tree/rock/ice visible | 1 |
| 4 | **player tower slot** | land tile | object visible, flagged `jenis = "pohon"` | 4 |
| 5 | blocked open ground | land tile | hidden | **1** |
| 6 | **enemy tower slot** | land tile | object visible | 6 |
| 7 | walkable **sea** path | `laut_mc` | hidden | **0** |
| 8 | water (blocked) | `laut_mc` | hidden | **1** |
| 15 | walkable **road** path | `jalan_mc` | hidden | **0** |
| 16 | blocked road decoration | `jalan_mc` | hidden | 16 |
| 9 | **enemy castle** (HP variable `istana1`; sprite `istana2_mc`; stored as `namaIstana1`) | land tile | `istana2_mc` | 9 |
| 10 | **player castle** (HP variable `istana2`; sprite `istana1_mc`; `namaIstana2`) | land tile | `istana1_mc` | 10 |
| 2 | spawn/goal marker `[1]` (player land spawn) | land tile | hidden | 0 |
| 3 | marker `[2]` (enemy land spawn = player land goal) | land | hidden | 0 |
| 11 | marker `[3]` (player naval spawn) | `laut_mc` | hidden | 0 |
| 12 | marker `[4]` (enemy naval spawn / player naval goal) | `laut_mc` | hidden | 0 |
| 13 | marker `[5]` (player air spawn) | `jalan_mc` | hidden | 0 |
| 14 | marker `[6]` (enemy air spawn / player air goal) | `jalan_mc` | hidden | 0 |
| -2 | extra marker `[7]` (maps 4, 6) | land | hidden | 0 |
| -3 | extra marker `[8]` (maps 4, 6) | land | hidden | 0 |

Walkability rule (VERIFIED, `enterChara`): a unit may step into a cell only if `mapping[row][col] == 0` after initialisation. **All unit domains (ground, naval, air) walk over the same cells** - only spawn and goal markers differ per domain (this is why each map has separate sea/road marker cells on the shared path network). Out-of-range indices (`mapping[-1]`) evaluate to undefined, i.e. not walkable (INFERRED AS2 semantics).

Spawn markers (VERIFIED, `buatKotak`, array `posMunculJ[k]` (row), `posMunculI[k]` (col)): `[1]` player ground spawn, `[2]` enemy ground spawn, `[3]` player naval spawn (ids 37-48), `[4]` enemy naval spawn, `[5]` player air spawn (ids 49-60), `[6]` enemy air spawn, `[7]`/`[8]` extra finish points: a player unit that stands on `[8]` or an enemy unit on `[7]` sets `finish = true` (attacks the castle at any distance), whatever its domain. Units are created at the object clip position of the spawn cell plus a random offset: ground `random(41)+10` in x and y, naval `random(41)+30`, air `random(41)-10`.

Landscape theme (VERIFIED, `buatKotak`): the land tile and decoration depend on `jenisLand`:

| jenisLand | land tile symbols (variant chosen by previous cell's `rand`: `>= 1` -> first, else second) | decoration objects (`random(2)` per cell) |
|---:|---|---|
| 1 | `rumput5_mc` / `rumput2_mc` (grass) | `pohon3_mc` / `pohon4_mc` (trees) |
| 2 | `tanah2_mc` / `tanah4_mc` (dirt) | `batu3_mc` / `batu4_mc` (rocks) |
| 3 | `es0_mc` for both (ice) | `es3_mc` / `es5_mc` (ice blocks) |

(`rand >= 1` uses the value left from the previous loop iteration; for the very first cell `rand` is undefined, so the second variant is used - VERIFIED reading, effect cosmetic.) Sea (`laut_mc`) and road (`jalan_mc`) tiles ignore the landscape.

Map symbol legend for the ASCII renderings below: `.` path 0, `#` blocked 1, `_` blocked open ground 5, `~` sea path 7, `w` water 8, `=` road path 15, `:` road decoration 16, `T` player tower slot 4, `E` enemy tower slot 6, `A` enemy castle (9), `B` player castle (10), digits `1`-`8` = spawn marker `[k]` (codes 2,3,11,12,13,14,-2,-3 -> `[1]..[8]`). Rows are listed top to bottom (row index `j`), columns left to right (column index `i`).

## Map 1

Start money (both sides): 2500. Slots: 2 player (`T`), 2 enemy (`E`). Enemy castle cell `A` at row 4, col 6; player castle `B` at row 16, col 10.

```
       0  1  2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18
 0    #  .  .  #  =  =  #  #  #  ~  ~  ~  .  .  .  .  .  .  .
 1    .  #  .  #  =  =  #  #  #  ~  ~  ~  .  .  .  .  .  .  .
 2    .  .  #  #  =  =  #  #  #  ~  ~  ~  .  .  .  .  .  .  .
 3    .  .  .  #  =  =  .  .  _  ~  ~  ~  .  .  .  .  .  .  .
 4    .  .  .  #  :  :  A  _  _  ~  ~  ~  #  .  .  .  .  .  .
 5    .  .  #  #  :  :  _  _  _  w  w  ~  #  #  .  .  .  .  .
 6    .  .  #  #  :  6  E  2  E  4  w  ~  ~  #  #  .  .  .  .
 7    .  .  #  #  :  =  #  .  #  ~  w  w  w  w  w  #  .  .  .
 8    .  .  #  #  :  =  #  .  #  ~  ~  ~  ~  ~  w  #  #  .  .
 9    .  .  #  #  :  =  #  .  #  #  #  #  #  ~  w  ~  #  #  .
10    .  .  #  #  :  =  #  .  .  .  .  .  #  ~  w  ~  ~  #  #
11    .  .  #  #  :  =  #  #  #  #  #  .  #  ~  w  ~  ~  #  #
12    .  .  #  #  :  =  =  =  =  =  #  .  #  ~  w  ~  #  #  .
13    .  .  #  #  :  :  :  :  :  =  #  .  #  ~  w  ~  #  .  .
14    .  .  #  #  #  #  #  #  :  5  T  1  T  3  w  ~  #  .  .
15    .  .  #  #  #  #  #  #  :  :  _  _  _  w  w  ~  #  .  .
16    .  .  .  .  .  .  #  #  =  =  B  _  _  ~  ~  ~  #  .  .
17    .  .  .  .  .  .  #  #  =  =  _  _  _  ~  ~  ~  .  #  .
18    .  .  .  .  .  .  #  #  =  =  #  #  #  ~  ~  ~  .  .  #
```

| marker | row | col | tile origin px (x,y) = (350+50*(col-row), -200+25*(col+row)) |
|---|---:|---:|---|
| [1] | 14 | 11 | (200,425) |
| [2] | 6 | 7 | (400,125) |
| [3] | 14 | 13 | (300,475) |
| [4] | 6 | 9 | (500,175) |
| [5] | 14 | 9 | (100,375) |
| [6] | 6 | 5 | (300,75) |

Tower slots (row,col): player `T` = (14, 10), (14, 12); enemy `E` = (6, 6), (6, 8).

Simulated tile routes (INFERRED: greedy stepping rule below applied to the VERIFIED grid; "tiles" = number of tile steps from spawn to the cell where `finish` can first be set):

| side/domain | from | route end | tiles | end reason |
|---|---|---|---:|---|
| player ground | [1] (14, 11) | (6, 7) | 12 | reached finish marker |
| player naval | [3] (14, 13) | (6, 9) | 12 | reached finish marker |
| player air | [5] (14, 9) | (6, 5) | 12 | reached finish marker |
| enemy ground | [2] (6, 7) | (14, 11) | 12 | reached finish marker |
| enemy naval | [4] (6, 9) | (14, 13) | 12 | reached finish marker |
| enemy air | [6] (6, 5) | (14, 9) | 12 | reached finish marker |

## Map 2

Start money (both sides): 2500. Slots: 2 player (`T`), 2 enemy (`E`). Enemy castle cell `A` at row 3, col 8; player castle `B` at row 15, col 8.

```
       0  1  2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18
 0    .  .  #  #  #  =  :  =  _  _  _  w  w  ~  #  #  #  #  #
 1    .  .  #  #  #  =  :  =  _  _  _  w  w  ~  #  #  #  #  #
 2    .  .  #  #  #  =  :  =  _  _  _  w  w  ~  #  #  #  #  #
 3    .  .  #  #  #  =  :  =  A  _  _  w  w  ~  #  #  #  #  #
 4    .  .  #  #  #  =  :  :  _  _  _  w  w  ~  #  #  #  #  #
 5    .  .  #  #  #  =  :  6  E  2  E  4  w  ~  #  #  #  #  #
 6    .  .  #  #  #  =  :  =  #  .  #  ~  w  ~  #  #  #  #  #
 7    .  .  #  #  #  =  :  =  #  .  #  ~  w  ~  #  #  #  #  #
 8    .  .  #  #  #  =  :  =  #  .  #  ~  w  ~  #  #  #  #  #
 9    .  .  #  #  #  =  :  =  #  .  #  ~  w  ~  #  #  #  #  #
10    .  .  #  #  #  =  :  =  #  .  #  ~  w  ~  #  #  #  #  #
11    .  .  #  #  #  =  :  =  #  .  #  ~  w  ~  #  #  #  #  #
12    .  .  #  #  #  =  :  =  #  .  #  ~  w  ~  #  #  #  #  #
13    .  .  #  #  #  =  :  5  T  1  T  3  w  ~  #  #  #  #  #
14    .  .  #  #  #  =  :  :  _  _  _  w  w  ~  #  #  #  #  #
15    .  .  #  #  #  =  :  :  B  _  _  w  w  ~  #  #  #  #  #
16    .  .  #  #  #  =  :  :  _  _  _  w  w  ~  #  #  #  #  #
17    .  .  #  #  #  =  :  :  _  _  _  w  w  ~  #  #  #  #  #
18    .  .  #  #  #  =  :  :  _  _  _  w  w  ~  #  #  #  #  #
```

| marker | row | col | tile origin px (x,y) = (350+50*(col-row), -200+25*(col+row)) |
|---|---:|---:|---|
| [1] | 13 | 9 | (150,350) |
| [2] | 5 | 9 | (550,150) |
| [3] | 13 | 11 | (250,400) |
| [4] | 5 | 11 | (650,200) |
| [5] | 13 | 7 | (50,300) |
| [6] | 5 | 7 | (450,100) |

Tower slots (row,col): player `T` = (13, 8), (13, 10); enemy `E` = (5, 8), (5, 10).

Simulated tile routes (INFERRED: greedy stepping rule below applied to the VERIFIED grid; "tiles" = number of tile steps from spawn to the cell where `finish` can first be set):

| side/domain | from | route end | tiles | end reason |
|---|---|---|---:|---|
| player ground | [1] (13, 9) | (5, 9) | 8 | reached finish marker |
| player naval | [3] (13, 11) | (5, 11) | 8 | reached finish marker |
| player air | [5] (13, 7) | (5, 7) | 8 | reached finish marker |
| enemy ground | [2] (5, 9) | (13, 9) | 8 | reached finish marker |
| enemy naval | [4] (5, 11) | (13, 11) | 8 | reached finish marker |
| enemy air | [6] (5, 7) | (13, 7) | 8 | reached finish marker |

## Map 3

Start money (both sides): 3000. Slots: 3 player (`T`), 3 enemy (`E`). Enemy castle cell `A` at row 5, col 5; player castle `B` at row 13, col 14.

```
       0  1  2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18
 0    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 1    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 2    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 3    #  #  #  #  #  #  #  :  :  #  #  #  #  #  #  #  #  #  #
 4    #  #  #  #  _  _  _  6  :  #  #  #  #  #  #  #  #  #  #
 5    #  #  #  #  _  A  _  =  =  :  :  :  :  :  :  :  #  #  #
 6    #  #  #  _  _  _  4  :  =  =  =  =  =  =  :  :  #  #  #
 7    #  #  #  E  2  E  ~  w  E  #  #  #  #  =  :  :  #  #  #
 8    #  #  #  #  .  #  ~  w  w  w  w  w  #  =  :  :  #  #  #
 9    #  #  #  #  .  #  ~  ~  ~  ~  ~  w  #  =  :  :  #  #  #
10    #  #  #  #  .  #  #  #  #  #  ~  w  T  =  =  5  #  #  #
11    #  #  #  #  .  .  .  .  #  #  ~  w  w  w  w  w  w  w  w
12    #  #  #  #  #  #  #  .  #  #  ~  ~  ~  3  w  w  w  w  w
13    #  #  #  #  #  #  #  .  #  #  #  #  T  _  B  _  _  #  #
14    #  #  #  #  #  #  #  .  .  .  .  .  1  _  _  _  _  #  #
15    #  #  #  #  #  #  #  #  #  #  #  #  T  _  _  #  #  #  #
16    #  #  #  #  #  #  #  #  #  #  #  #  #  _  _  #  #  #  #
17    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
18    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
```

| marker | row | col | tile origin px (x,y) = (350+50*(col-row), -200+25*(col+row)) |
|---|---:|---:|---|
| [1] | 14 | 12 | (250,450) |
| [2] | 7 | 4 | (200,75) |
| [3] | 12 | 13 | (400,425) |
| [4] | 6 | 6 | (350,100) |
| [5] | 10 | 15 | (600,425) |
| [6] | 4 | 7 | (500,75) |

Tower slots (row,col): player `T` = (10, 12), (13, 12), (15, 12); enemy `E` = (7, 3), (7, 5), (7, 8).

Simulated tile routes (INFERRED: greedy stepping rule below applied to the VERIFIED grid; "tiles" = number of tile steps from spawn to the cell where `finish` can first be set):

| side/domain | from | route end | tiles | end reason |
|---|---|---|---:|---|
| player ground | [1] (14, 12) | (7, 4) | 15 | reached finish marker |
| player naval | [3] (12, 13) | (6, 6) | 13 | reached finish marker |
| player air | [5] (10, 15) | (4, 7) | 14 | reached finish marker |
| enemy ground | [2] (7, 4) | (14, 12) | 15 | reached finish marker |
| enemy naval | [4] (6, 6) | (12, 13) | 13 | reached finish marker |
| enemy air | [6] (4, 7) | (10, 15) | 14 | reached finish marker |

## Map 4

Start money (both sides): 4000. Slots: 4 player (`T`), 4 enemy (`E`). Enemy castle cell `A` at row 8, col 2; player castle `B` at row 12, col 14.

```
       0  1  2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18
 0    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 1    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 2    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 3    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 4    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 5    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 6    #  #  #  #  #  #  #  #  #  T  T  #  #  #  #  #  #  #  #
 7    _  _  _  _  _  _  _  _  _  _  _  _  T  _  #  #  #  #  #
 8    _  _  A  _  2  .  .  .  .  .  .  7  T  _  #  #  #  #  #
 9    w  w  w  w  w  w  w  w  w  w  w  w  w  w  w  w  w  w  w
10    ~  ~  ~  ~  6  4  ~  ~  ~  ~  ~  ~  ~  3  5  ~  ~  ~  ~
11    w  w  w  w  w  w  w  w  w  w  w  w  w  w  w  w  w  w  w
12    #  #  #  #  #  E  _  _  _  _  _  _  _  _  B  _  _  _  #
13    #  #  #  #  #  E  8  .  .  .  .  .  .  1  _  _  _  _  #
14    #  #  #  #  #  #  #  E  E  #  #  #  #  #  #  #  #  #  #
15    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
16    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
17    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
18    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
```

| marker | row | col | tile origin px (x,y) = (350+50*(col-row), -200+25*(col+row)) |
|---|---:|---:|---|
| [1] | 13 | 13 | (350,450) |
| [2] | 8 | 4 | (150,100) |
| [3] | 10 | 13 | (500,375) |
| [4] | 10 | 5 | (100,175) |
| [5] | 10 | 14 | (550,400) |
| [6] | 10 | 4 | (50,150) |
| [7] | 8 | 11 | (500,275) |
| [8] | 13 | 6 | (0,275) |

Tower slots (row,col): player `T` = (6, 9), (6, 10), (7, 12), (8, 12); enemy `E` = (12, 5), (13, 5), (14, 7), (14, 8).

Simulated tile routes (INFERRED: greedy stepping rule below applied to the VERIFIED grid; "tiles" = number of tile steps from spawn to the cell where `finish` can first be set):

| side/domain | from | route end | tiles | end reason |
|---|---|---|---:|---|
| player ground | [1] (13, 13) | (13, 6) | 7 | reached finish marker |
| player naval | [3] (10, 13) | (10, 5) | 8 | reached finish marker |
| player air | [5] (10, 14) | (10, 4) | 10 | reached finish marker |
| enemy ground | [2] (8, 4) | (8, 11) | 7 | reached finish marker |
| enemy naval | [4] (10, 5) | (10, 13) | 8 | reached finish marker |
| enemy air | [6] (10, 4) | (10, 14) | 10 | reached finish marker |

## Map 5

Start money (both sides): 3000. Slots: 3 player (`T`), 3 enemy (`E`). Enemy castle cell `A` at row 4, col 8; player castle `B` at row 14, col 7.

```
       0  1  2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18
 0    #  #  #  #  #  #  #  #  #  #  #  w  w  #  #  #  #  #  #
 1    #  #  #  #  #  #  #  #  #  #  #  w  w  #  #  #  #  #  #
 2    #  #  #  #  #  #  #  #  #  #  #  w  w  #  #  #  #  #  #
 3    #  #  #  #  #  #  _  _  _  _  _  w  w  #  #  #  #  #  #
 4    #  #  #  #  #  #  _  _  A  _  _  w  w  #  #  #  #  #  #
 5    #  #  #  #  #  #  _  _  _  _  _  w  w  #  #  #  #  #  #
 6    #  #  #  #  #  #  _  _  6  _  _  w  w  4  #  #  #  #  #
 7    #  #  #  #  #  #  _  E  2  E  _  E  w  ~  w  #  #  #  #
 8    #  #  #  #  #  #  #  #  .  #  #  w  w  ~  w  #  #  #  #
 9    #  #  #  #  #  #  #  #  .  #  #  w  w  ~  w  w  #  #  #
10    #  #  #  #  #  #  #  #  .  #  #  w  w  ~  w  w  w  #  #
11    #  #  #  #  #  #  _  T  1  T  _  T  w  ~  w  w  w  #  #
12    #  #  #  #  #  #  _  _  5  _  _  w  w  3  w  w  w  #  #
13    #  #  #  #  #  #  _  _  _  _  _  #  #  #  w  w  w  #  #
14    #  #  #  #  #  #  _  B  _  _  _  #  #  #  #  w  w  #  #
15    #  #  #  #  #  #  #  _  _  _  _  #  #  #  #  w  w  #  #
16    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  w  w  #  #
17    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  w  w  #  #
18    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  w  w  #  #
```

| marker | row | col | tile origin px (x,y) = (350+50*(col-row), -200+25*(col+row)) |
|---|---:|---:|---|
| [1] | 11 | 8 | (200,275) |
| [2] | 7 | 8 | (400,175) |
| [3] | 12 | 13 | (400,425) |
| [4] | 6 | 13 | (700,275) |
| [5] | 12 | 8 | (150,300) |
| [6] | 6 | 8 | (450,150) |

Tower slots (row,col): player `T` = (11, 7), (11, 9), (11, 11); enemy `E` = (7, 7), (7, 9), (7, 11).

Simulated tile routes (INFERRED: greedy stepping rule below applied to the VERIFIED grid; "tiles" = number of tile steps from spawn to the cell where `finish` can first be set):

| side/domain | from | route end | tiles | end reason |
|---|---|---|---:|---|
| player ground | [1] (11, 8) | (7, 8) | 4 | reached finish marker |
| player naval | [3] (12, 13) | (6, 13) | 6 | reached finish marker |
| player air | [5] (12, 8) | (6, 8) | 6 | reached finish marker |
| enemy ground | [2] (7, 8) | (11, 8) | 4 | reached finish marker |
| enemy naval | [4] (6, 13) | (12, 13) | 6 | reached finish marker |
| enemy air | [6] (6, 8) | (12, 8) | 6 | reached finish marker |

## Map 6

Start money (both sides): 3000. Slots: 4 player (`T`), 4 enemy (`E`). Enemy castle cell `A` at row 6, col 4; player castle `B` at row 13, col 13.

```
       0  1  2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18
 0    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 1    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 2    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
 3    #  #  #  #  #  #  #  #  E  E  #  #  #  #  #  #  #  #  #
 4    #  #  #  #  #  #  2  .  .  .  .  .  #  #  #  #  #  #  #
 5    #  #  #  _  _  _  w  w  w  w  #  .  #  #  #  #  #  #  #
 6    #  #  #  _  A  _  4  ~  ~  ~  #  .  #  #  #  #  #  #  #
 7    #  #  #  _  _  _  w  w  w  ~  #  .  #  #  #  #  #  #  #
 8    #  #  #  #  #  6  8  .  w  ~  #  .  #  T  _  #  #  #  #
 9    #  #  #  #  #  #  #  .  w  ~  #  .  .  7  T  _  #  #  #
10    #  #  #  #  #  #  E  .  w  ~  #  #  #  .  5  _  #  #  #
11    #  #  #  #  #  #  E  .  w  ~  w  w  w  w  w  w  #  #  #
12    #  #  #  #  #  #  #  .  w  ~  ~  3  w  w  w  w  #  #  #
13    #  #  #  #  #  #  #  .  w  w  w  w  _  B  _  _  #  #  #
14    #  #  #  #  #  #  #  .  _  _  _  _  _  _  _  _  #  #  #
15    #  #  #  #  #  #  #  .  .  .  .  .  1  #  #  #  #  #  #
16    #  #  #  #  #  #  #  #  #  #  T  T  #  #  #  #  #  #  #
17    #  #  #  #  #  #  #  #  _  _  _  _  _  #  #  #  #  #  #
18    #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #  #
```

| marker | row | col | tile origin px (x,y) = (350+50*(col-row), -200+25*(col+row)) |
|---|---:|---:|---|
| [1] | 15 | 12 | (200,475) |
| [2] | 4 | 6 | (450,50) |
| [3] | 12 | 11 | (300,375) |
| [4] | 6 | 6 | (350,100) |
| [5] | 10 | 14 | (550,400) |
| [6] | 8 | 5 | (200,125) |
| [7] | 9 | 13 | (550,350) |
| [8] | 8 | 6 | (250,150) |

Tower slots (row,col): player `T` = (8, 13), (9, 14), (16, 10), (16, 11); enemy `E` = (3, 8), (3, 9), (10, 6), (11, 6).

Simulated tile routes (INFERRED: greedy stepping rule below applied to the VERIFIED grid; "tiles" = number of tile steps from spawn to the cell where `finish` can first be set):

| side/domain | from | route end | tiles | end reason |
|---|---|---|---:|---|
| player ground | [1] (15, 12) | (8, 6) | 13 | reached finish marker |
| player naval | [3] (12, 11) | (6, 6) | 11 | reached finish marker |
| player air | [5] (10, 14) | (4, 6) | 14 | no free neighbour: stationary branch sets `finish` (air also accepts the ground goal) |
| enemy ground | [2] (4, 6) | (9, 13) | 12 | reached finish marker |
| enemy naval | [4] (6, 6) | (12, 11) | 11 | reached finish marker |
| enemy air | [6] (8, 5) | (15, 12) | 14 | no free neighbour: stationary branch sets `finish` (air also accepts the ground goal) |

## 3. Path rules (VERIFIED, `enterChara`)
- Player units move towards decreasing row/column: first try `(row-1, col)` ("gerakKanan": screen +2*espeed x, -1*espeed y); if that is not 0 (blocked) and `(row, col-1)` is 0, move there ("gerakAtas": -2*espeed x, -1*espeed y). Both flags are re-evaluated every frame while the unit is out of range of its chosen target; priority order is `gerakKanan` > `gerakAtas`.
- Enemy units mirror this: `(row+1, col)` ("gerakKiri": -2*espeed x, +1*espeed y) before `(row, col+1)` ("gerakBawah": +2*espeed x, +1*espeed y).
- Hence units can never move backwards (monotone staircase) and take a fixed tile route determined only by the grid; they cannot be blocked by other units (no unit-unit collision code exists).
- A unit finishes a tile step when the arrival test passes (see COMBAT_AND_PHYSICS.md); `posJ`/`posI` are then decremented/incremented and `swapDepths` re-sorts it.
- Finish rule (when `finish = true` the unit stops choosing unit targets and shoots the castle from wherever it is; `xJarak` forced to 1): at the domain's goal marker (player ground `[2]`, naval `[4]`, air `[6]`; enemy `[1]`, `[3]`, `[5]`), at `[8]` (player) / `[7]` (enemy) on every map that defines them, and, in the "no free neighbour" branch, air units also accept the ground goal.
- Maps 4 and 6 have **two corridors** (markers `[7]`/`[8]`): the player route ends at `[8]` and the enemy route ends at `[7]`, which are earlier on the lane than the ground goal markers; the castles are then attacked from long range (shots fly straight to the castle regardless of distance).

## 4. Castle placement and hit points (VERIFIED)
- Both castles: 20000 HP (`istana1` enemy, `istana2` player), independent of difficulty.
- Aim points for castle shots: player shots -> `(namaIstana1._x + 50 + random(30) - 15, namaIstana1._y + 50 + random(30) - 15)`; enemy shots -> `(namaIstana2._x + 100 + random(30) - 15, namaIstana2._y + random(30) - 15)`.
- Naming quirk: `namaIstana1` is the clip created at the cell coded **9** (symbol `istana2_mc`, HP variable `istana1`), `namaIstana2` the clip at cell **10** (symbol `istana1_mc`, HP `istana2`). When the clip at cell 9 plays frame 65 (`_root.sudahSelesai("menang")`) the player wins; the clip at cell 10 calls `sudahSelesai("kalah")` at frame 65 (VERIFIED in the sprite scripts `DefineSprite_2129_istana2_mc/frame_65` and `DefineSprite_2161_istana1_mc/frame_65`).
- The map-select thumbnails `map1..map6` follow the landscape (`gotoAndStop(jenisLand)`).

## 5. Unused map code
`mapKe` (25/26 branches in `mulaiSaja`, `kalah_mc`, dialogs `xmulai`/`cekDialog`) belongs to a different game of the same engine; `mapKe` is never set in this SWF (VERIFIED by grep), so those branches never run.

