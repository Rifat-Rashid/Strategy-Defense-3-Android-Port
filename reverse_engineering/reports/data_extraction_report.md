# Data extraction report

Source of truth: `reverse_engineering/actionscript_deobf/scripts/frame_97/DoAction_2.as` (12,093 lines),
sounds from `scripts/frame_1/DoAction.as`, menu rules from `scripts/frame_91|93|96/DoAction.as`,
map-select labels from `reports/root_frames_dump.txt` + `reports/structure.xml`.

Outputs are in `app/src/main/assets/data/`. Regenerate with:

    python -I reverse_engineering/tools/data_extract.py     # all JSON files (also runs extract_ai.py)
    python -I reverse_engineering/tools/extract_ai.py       # ai.json only
    python -I reverse_engineering/tools/validate_data.py    # independent re-check (1077 assertions, all pass)

## How each file was produced

| File | Producer | Technique |
|---|---|---|
| units.json | data_extract.py | regex over `mulaiSaja` (prices), `buatFrame`+`nextPage*` (tooltips), `munculChara`/`munculMusuh` (stats, symbols), `enterChara` (shots; player and enemy halves parsed separately and asserted equal), `enterPanah`/`enterPanah2` (death thresholds asserted) |
| towers.json | data_extract.py | `zbuatTower`, `qbuatTower`, `qbuatTower22` (stats, parsed separately and asserted identical), `enterTower` vs `enterTower2` shot tables asserted identical, difficulty factor from `enterTower2` |
| abilities.json | data_extract.py | `theSpecialOne` and `theSpecialTwo` parsed separately, asserted identical; selection/loop rules asserted literally against the source |
| maps.json | data_extract.py | mapping arrays copied by `json.loads` from `winit`; money from `winit`/`kurangWaktu`; landmarks computed by replaying the `buatKotak` scan order; `runtimeMapping` replays the in-place mutations of `buatKotak`; names decoded from font 893 code table + glyph indices of the six DefineText labels, matched to `map1..map6` sprites by x position in root frame 93 |
| difficulty.json | data_extract.py | `mulaiSaja` (jenisLevel), `munculMusuh`, `enterTower2`, `theSpecialTwo`, `enterPanah`/`enterPanah2` (rewards), `kurangWaktu` (money multipliers), AI trigger block from `kompAI` |
| technology.json | data_extract.py | AST walk of `kurangWaktu` (per-transition bonus, UI ops, next-button handler, timer restart) |
| ai.json | extract_ai.py (+ data_asparse.py) | structural parser (line-based AST of if/else-if/while/function blocks); every era of `kompAI`/`kompAI2` is converted to the schema with strict shape assertions (it raises if the source deviates) |
| validate_data.py | - | different technique (line scanner, no shared code with extractors) re-reads the .as file and the JSON |

Status per data group:

| Group | Status |
|---|---|
| prices (61) | VERIFIED |
| unit hp/range/cooldowns/speed, symbols, shot symbol/speed/damage/visibility/sounds/scale | VERIFIED (player table == enemy table, asserted) |
| unit tooltips | VERIFIED (all five page copies identical) |
| deathClass thresholds and death sprite names | VERIFIED |
| towers (stats, shots, symbols, price) | VERIFIED |
| specials (15) and selection/loop rules | VERIFIED |
| map mapping arrays, tile codes, runtimeMapping, landmarks | VERIFIED (walkability rule `== 0` read from enterChara movement code) |
| map display names | VERIFIED (not inferred: decoded glyph text, label sits 1-3 px of the sprite column directly above it) |
| money/difficulty/era tables | VERIFIED |
| enemy and demo AI tables | VERIFIED (extracted + independently re-scanned) |
| Sound asset names behind `back*()` | VERIFIED from frame_1 (random variants listed in `soundFunctions`) |
| Gameplay not extracted (not requested): targeting, movement timing, tower/unit pixel offsets beyond notes, castle death/win handling | UNKNOWN here (see source) |

## Quirks and bugs found (all recorded literally in the JSON)

1. **Era timer does NOT keep running after era 14.** Contrary to the brief, the `pasukanKe == 13` branch of `kurangWaktu` calls `clearInterval(idWaktu)` and never restarts it (all other branches restart it). So the multiplier block runs exactly once per transition, 14 times in total; `kedelay` stays <= 0 afterwards (the HUD shows NO MORE NEW). Consequence: the extreme-level `kedelay <= 5 + wrandom` special trigger is immediately true in era 14.
2. **Era money multipliers hit the whole bank, not just the bonus.** After `bank += bonus`, `bank *= difficulty (easy 1.25/0.75, extreme 0.75/1.25 player/enemy)`, then `*= 1.5` (maps 3,5,6) or `*= 2` (map 4), then `ceil`. This happens at every transition. Hard and normal are 1.0.
3. **Enemy AI pays 10000 (zharga[33], DYNAMITE TANK) but spawns unit 34 MISSILE TANK (price 12500)** in `kompAI` and `kompAI2` for eras 11-14, group 0, option 2: `if(zuang2 >= zharga[33]) { zuang2 -= zharga[33]; munculMusuh(34); }`. The check and deduction use index 33 while the spawn is 34 (copy/paste bug). Recorded literally in ai.json (`check 33, deduct 33, spawn 34`) and listed under `anomalies`. Everywhere else check == deduct == spawn. Same bug in the demo-player AI.
4. **Army cap 50 is a simultaneous cap** (alive + still training), not lifetime: `xjmlPasukanN++` on spawn, `--` on death.
5. **Special weapon loops run one extra iteration** (`while(zi <= arr.length)`, `while(i <= masukKena.length)`, `while(j <= randKena)`): a selected target gets randKena+1 = 2 or 3 projectiles; the extra outer iterations only handle `undefined` entries (no effect). Selection probability by active army size is 6/xrand with xrand 6/7/8/9/10 (thresholds 5/15/25/35). Special index = pasukanKe + 1. Special projectiles are tagged `jenisPasukan = "tower"` so kills pay the 1.5x/tower rewards; damage x2.5, speed x0.75.
6. **Enemy unit id 9 (SWORD KNIGHT, horse sprite) calls `backPedang()` twice** in the enemy half of `enterChara` (player half calls it once). Stored as `shot.enemySounds` on unit 9.
7. **Tooltip vs code mismatches**: id 22 GUN MOTO tooltip SPEED 0.45 but code `espeed` 0.5; id 31 SNIPER TRUCK tooltip DAMAGE 55 but code damage 52. No other mismatch in LIVE/SPEED/RANGE/DAMAGE for the 45 troops (tower tooltips match). Code values are authoritative and are what the JSON stores.
8. **Id 22 GUN MOTO initial cooldown (`awal`) = 120 vs `delay` = 25**: it needs 120 frames before its first shot. All other units have awal == delay.
9. **`this.finish == true;` (comparison, not assignment)** at the top of the player branch of `enterChara` is a no-op; finish is only set by the position checks. The player castle target there (`namaIstana2`) is dead code, because finished units always shoot the enemy castle `namaIstana1`.
10. **Spawn-frame asymmetry**: player units use sprite frame 2 on maps 3,4,6 else 1; enemy units use frame 4 on maps 4,6 else 3 (so on map 3 the two sides use different facing frames; kept as `playerSpawnFrame`/`enemySpawnFrame`).
11. **Tile 16 (road decor) stays 16 and is not walkable**; tile 15 (road) is converted to 0 (walkable); tile 7 (water) becomes walkable 0 while tile 8 (water) becomes blocked 1; tile 5 becomes 1. Only `mapping == 0` is walkable. Tile 4 (player tower slot) and 6 (enemy tower slot) remain 4/6 at runtime.
12. **Grid is 19x19** although `panjang = lebar = 18` (all loops use `<=`).
13. **Hard/extreme enemy special triggers sit before the `xpaused` check** in `kompAI`, so they keep evaluating (and can fire) while paused. Trigger 1 (hard+extreme): `jmlPasukan1 > 25 + random(10)`; trigger 2 (extreme): `kedelay <= 5 + random(10)`. All difficulties additionally fire the enemy special the first time a player shot hits the enemy castle per era; in demo mode the player special fires on the first enemy castle hit per era (`jagoanSpecial`).
14. **Special-weapon selection of the effect** uses `panah.jenisSen` (e.g. SWORD BLAST uses effectId 7, METEOR 11, DYNAMITE BLAST 33...) not the special index; index 14 randomly picks ION (55) vs ION2 (58) 50/50.
15. **Enemy tower/special damage is scaled by the difficulty factor but enemy unit shots are not** (only hp is scaled for units).
16. Castle damage pays money: floor(damage) per hit to the attacking side; score for the player: hit on unit `ceil(victimId * jenisLevel)`, hit on castle `ceil(damage * jenisLevel)`.
17. The era-transition UI code is internally redundant (e.g. transition 1->2 and 2->3 both re-show boxes 9-12; page buttons for ids 13+ become visible only through `nextPage*` by `pasukanKe`). The logical result (unlock ids 1..4*(era+1)) is stored in `technology.json` as `unlockedMaxBoxId`; the raw UI ops are stored in `uiOps`.
18. Player and enemy shot damage tables, tower tables and unit hp/range/cooldown tables are identical on both sides (asserted); the difficulty effects are exactly those in difficulty.json.
19. `delaytime` validation: values < 10 or > 180 (or empty/NaN) reset to 60, so valid range is 10..180 inclusive.
20. Era-14 enemy AI exists, and demo AI is a copy of the enemy AI with swapped money/spawn function; no special trigger block in demo AI.

## Values not determined

* None of the requested values is unknown. Not extracted because not requested: exact pixel/timing of unit movement, target selection details (`trand = random(2)` choose queue head vs random live enemy), castle death/win-lose flow, and the `jenisMaping`-dependent sprite offsets.
* `playerSpawnFrame`/`enemySpawnFrame` semantics (sprite facing frame) is inferred from usage (`chara.gotoAndStop`), value itself is VERIFIED.
