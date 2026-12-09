# AI AUDIT (enemy kompAI / demo kompAI2)

Scope: DoAction_2.as (frame_97) vs `sim/Battle.java`, `sim/GameData.java`, `data/ai.json`, `units.json`, `towers.json`, `abilities.json`, `maps.json`.
AS = `reverse_engineering/actionscript_deobf/scripts/frame_97/DoAction_2.as`. B = `app/src/main/java/com/tower/defense/game/sim/Battle.java`.

Method: besides reading, the AS functions `kompAI` (3165-4796) and `kompAI2` (4987-6595) were executed as JavaScript in a harness (random() driven
by every sequence of 2 draws, money at price-1 / price / price+1 for every zharga value + 1e7, every era 0-14). Events (tower id, spawned id, money deducted) and
the exact `random(n)` call arguments were compared with a re-implementation of `Battle.aiTick` reading `ai.json`: 32,844 cases, 0 differences, for both enemy and demo tables.
So the unit tables, random ranges, fallbacks, deduct/spawn quirks and tower order in ai.json are correct. Unit/tower/special/map data was also diffed against the AS by script.

## Result summary
One real MISMATCH (demo mode, first era enemy special), one MISSING (demo not reachable from menu, by owner's request), a few doc notes. Everything else MATCH.

## Checked behaviours

| # | Behaviour | AS | Java | Status |
|---|---|---|---|---|
| 1 | `sai`: starts after 2000 ms interval, only when `!xpaused`, clears itself, retries every 2 s while paused, starts `kompAI` at 100 ms | 83, 140-154 | B 361-366, 439-451 | MATCH |
| 2 | `sai` sets `musuhSpecial = true` in **every** mode (also demo) | 149 | B 442-447 (set only inside `if (!demo)`) | **MISMATCH** (see fix) |
| 3 | `sai2` (demo only): 2 s, `jagoanSpecial = true`, starts kompAI2 100 ms | 119, 155-162 | B 213, 367-372, 453-460 | MATCH |
| 4 | kompAI / kompAI2 interval 100 ms, run also while paused (bodies guarded) | 3165, 4987 | B 378-393 (timers run each step even when paused) | MATCH |
| 5 | Timers never reset on era change; AI timers stop only at `clearSemua` (win/lose) | 11912-11930, 10260 | B 1568-1572 | MATCH |
| 6 | Special trigger block (hard/extreme) is before the pause check; `musuhSpecial` consumed even while paused or when `jmlPasukan1 == 0`; `wrandom = random(10)` shared by both tests | 3167-3190, 11617-11621 | B 1017-1029, 1106-1109 | MATCH |
| 7 | easy/normal: special only from enemy-castle hit (`enterPanah` finish branch) | 8512-8516 | B 1236-1239 | MATCH |
| 8 | hard: `jmlPasukan1 > 25+rand`, extreme additionally `kedelay <= 5+rand`; `kedelay` stays 0 in era 14 (timer not restarted at era 13->14) | 3167-3190, 479-560 | B 1018-1027, 473-478 | MATCH |
| 9 | `musuhSpecial`/`jagoanSpecial` set true at each era change (not on cooldown, one per era) | 611-612 | B 496-497 | MATCH |
| 10 | Cap `xjmlPasukan2 < 50` (resp. `xjmlPasukan1`) gates spawn AND tower build; counters ++ on spawn, -- on death only | 3185-3194, 4989-4992, 7641, 8227, 9085, 10087 | B 1029-1035, 715-720, 1427-1432 | MATCH |
| 11 | Unit choice per era: group/drand ranges (`random(3)` era 0, `random(6)` eras 1-9, `random(2)`/`random(3)` drand in 10-14), roll->unit, fallback order, check/deduct/spawn (incl. 33/34 quirk eras 11-14), call order of random() | 3194-4795, 4993-6594 | B 1038-1060 + ai.json | MATCH (harness) |
| 12 | Money check on `zuang2`/`zuang`, deduction at `zharga[deduct]`, no other conditions; AI has no passive income | same | B 1041-1056, ERA bonuses B 462-500 | MATCH |
| 13 | `zharga` table (61 entries) vs units.json/towers.json prices | 82 | GameData 79-117 | MATCH |
| 14 | Tower id per era 4*(era+1) (era 0: 4); era 0 builds AFTER unit, all others BEFORE; once per era via `buatTower`/`buatTower2` flag (set before building, reset at era change); flag set even if nothing affordable | 3194.., 4739-4794, 175-176 | B 1039-1062, 1064-1074, 474-475 | MATCH |
| 15 | `qbuatTower`: all `mapping==6` tiles (demo: `==4`), i outer / j inner, affordability re-tested per tile, +40/+40 offset for id 4, replaces existing tower on slot, new tower pos taken from the current clip at slot (so re-buy keeps the +40 shift), jarak/awal/delay/symbol per id, pays `zharga[id]` | 4797-4985, 6596-6786 | B 987-1011, makeTower 591-603 | MATCH (symbols, range, cooldowns diffed vs towers.json for all 15) |
| 16 | Enemy spawn point: ground `posMunculJ/I[2]`, naval (37-48) `[4]`, air (49-60) `[6]`; demo player `[1]/[3]/[5]`; offsets random(41)+10 / +30 / -10 | 7132-7150, 7689-7706, 7786-7799 | B 662-690 | MATCH |
| 17 | Enemy unit stats (hp/jarak/awal/delay/espeed) per jenisSen; hp x0.6/1/1.4/1.8; speedBar 20/24/28/32 (player 24); unit damage not scaled | 7819-8147, 8178-8218, 7630 | B 695-707, units.json | MATCH (45 ids diffed) |
| 18 | Enemy tower shot damage x0.6/1/1.4/1.8 | 3117-3133 | B 970 | MATCH |
| 19 | Enemy special: `xrand` by `jmlPasukan1` (6/7/8/9/10), pick if `random(xrand)<=5`, `random(2)+1` shots (loop `<=` so 2-3 per target), speed*0.75, damage*2.5*difficulty, sky vs castle origin (`namaIstana1`), scale, rotation `+random(21)-10`, `pasukanKe+1` index, variant `random(2)` at 14 | 11617-11863 | B 1113-1170, abilities.json | MATCH (speed/damage/effect id/origin/scale per index diffed) |
| 20 | Special availability = once per era (`musuhSpecial`), no cooldown timer, no per-difficulty cap | 3172, 8512, 611 | B 1018-1027, 1236, 496 | MATCH |
| 21 | Money/era bonus: 2500..1,000,000 per era; easy zuang x1.25 / zuang2 x0.75; extreme zuang x0.75 / zuang2 x1.25; map 3/5/6 x1.5, map 4 x2; `ceil`; start money 3000/4000/2500 | 164-620, 6786-6860 | B 214-231, 462-500 | MATCH |
| 22 | Kill rewards for enemy (`zuang2`): tower/special x1/1.5/2/2.5, units x1/0.8/1/1; castle hit pays `floor(damage)` | 9900-9955, 9490 | B 1379-1380, 1241 | MATCH |
| 23 | Enemy castle-HP / upgrades / sell / retreat / lane choice / targeting in AI | none in kompAI (tokens used: zuang2, zharga, rand, drand, xadaUang, buatTower, qbuatTower, munculMusuh, pasukanKe, xlevel, wrandom, musuhSpecial, kedelay, jmlPasukan1, xjmlPasukan2, xpaused) | n/a | MATCH (nothing omitted) |
| 24 | Demo: kompAI2 = mirror, no special block; player special from `enterPanah2` castle hit only when `jenisMaen=="demo"` and `jagoanSpecial`; player AI gets no hp/damage multiplier but does get money multipliers; demo difficulty/map/land random | 4987-6595, 9488-9498, frame_91 DoAction 31-52 | B 1033-1036, 1243-1249 | MATCH |
| 25 | Map data (6 maps incl. mapping==6 / ==4 slots) | 6860-7010 | maps.json | MATCH |
| 26 | Demo mode reachable from main menu (frame 91 demo_btn: random level/land/map -> frame 97, `jenisMaen="demo"`) | frame_91 DoAction 31-52 | MenuScreen 27-28 (button intentionally hidden), only `g.demo = false` set (MenuScreen 290); nothing sets `g.demo = true` | MISSING (by owner's request; sim supports it) |

## MISMATCH 1 (only functional one): demo mode, enemy special never armed in era 0

AS `sai()` (line 149) executes `musuhSpecial = true;` unconditionally; only `special._visible = true` is guarded by `jenisMaen == "maen"` (lines 145-148).
Java `sai()` (B 439-451) puts `musuhSpecial = true;` inside `if (!demo) { ... }`, so in demo mode `musuhSpecial` stays false until the first era change (B 496).
Effect in demo: during era 0 the enemy never fires its special on a castle hit, and (hard/extreme) the `jmlPasukan1 > 25+r` / `kedelay <= 5+r` triggers never fire in era 0. From era 1 on it behaves like the AS.

Fix (B ~442-447):
```java
private void sai() {
    if (!xpaused) {
        idSementara = false;
        musuhSpecial = true;            // AS line 149: unconditional
        if (!demo) {
            specialVisible = true;      // AS 145-148: only in "maen"
        }
        specialInfo = data.judulSpecial[pasukanKe + 1];       // AS 150-151 (harmless in demo)
        specialMenuFrame = pasukanKe + 1;
        idAI = true;
        tAI = 0;
    }
}
```

## Notes (no code change required)
* `docs/ENEMY_AI.md` is correct for all numbers I re-verified (tables, quirks, triggers). Stale line: "Java (planned): sim/AiController ... Status: planned" - the implementation is `Battle.kompAI/kompAI2/aiTick/qbuatTower/fireSpecial`, data-driven by `ai.json`. Section 5 table says "last 5-14 seconds of an era" - correct; at era 14 `kedelay` remains 0 so the extreme trigger fires immediately (also correct).
* ai.json (extract_ai.py): no wrong numbers found (all 15 eras x 2 sides, every roll, fallback and drand range reproduced by executing the AS). The "anomalies" entries (check 33 / deduct 33 / spawn 34 in eras 11-14) are real AS behaviour, keep them.
* Timer granularity: Flash `setInterval(…,100)` is approximated by an accumulator in `timers()` (B 378-393), up to 1 catch-up call per 100 ms; Flash's exact scheduling relative to frames cannot be derived from the code, so this is INFERRED, not verifiable.
* HUD-only differences (`frame.uang = zuang` after demo tower purchase, `special.info` text in demo) are irrelevant: the HUD reads `zuang` directly.
* `Math.random` is not used by the AS AI; only `random(n)` (integer 0..n-1), which `Battle.random(n)` implements (`rng.nextInt(n)`).
