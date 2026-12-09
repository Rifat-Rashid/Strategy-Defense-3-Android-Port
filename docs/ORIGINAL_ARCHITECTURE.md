# ORIGINAL ARCHITECTURE - "Strategy Defense 3: The Final War" (Flash, AS2)

Tags: **VERIFIED** = read directly in the SWF structure or decompiled code; **INFERRED** = reasoned; **UNKNOWN** = not determinable. Paths are relative to the repository root.

## 1. File facts (VERIFIED)
| item | value |
|---|---|
| file | `reverse_engineering/original/strategy-defense-3.swf` (a copy sits at `strategy-defense-3.swf` in the project root) |
| size as stored | 5,883,044 bytes (verified with `ls -l`) |
| size uncompressed | 7,308,826 bytes (`header.txt` `fileSize`) |
| compression | `CWS` = zlib; not encrypted; not GFX |
| SHA-256 (stored file) | `ba33840e24e498688b50eedef8af670d43fc779a7ce3c6135d181be00c317e8a` (re-computed: matches) |
| SWF version | 7 -> **ActionScript 2 / AVM1** |
| stage | 16000 x 12000 twips = 800 x 600 px; **31 fps**; **101 root frames** |
| characters | 2520 (639 sprites, ~1200 shapes, 280 edit texts, 98 buttons, 51 sounds, 79 JPEG3 + 50 lossless bitmaps; `reverse_engineering/reports/inventory.txt`) |
| scripts | 441 script files (identical count for raw and deobfuscated export) |
| external dependencies | none for gameplay. `getURL` to crazymonkeygames.com (menu "more", scores, game pages) and one `LoadVars.sendAndLoad` POST to `scores.crazymonkeygames.com/hs/regscores.php` (highscore, `submitOurScore` in `frame_97/DoAction.as`). Irrelevant offline. |
| reports | `reverse_engineering/reports/header.txt`, `inventory.txt` (symbols + per-frame display lists), `structure.xml` (160 MB tag XML, grep only), `export_script.log`, `export_script_deobf.log`, `export_frames.log` |

## 2. Toolchain and commands
- **JPEXS Free Flash Decompiler 26.6.0** (log banner in `export_script*.log`) for script/frame export; the same library is used by the helper programs `reverse_engineering/tools/SwfInventory.java` (`java SwfInventory <swf> <out.txt>` -> `inventory.txt`; header dump -> `header.txt`), `SwfRender.java`, `RootDump.java`, `DeepFrames.java` (compiled classes in `reverse_engineering/tools/out`).
- Raw script export (log `export_script.log`, output `reverse_engineering/actionscript/scripts/...`): JPEXS CLI `-export script <outdir> <swf>`.
- Deobfuscated export (log `export_script_deobf.log`, output `reverse_engineering/actionscript_deobf/scripts/...`): same command with the configuration (as supplied by the project lead, VERIFIED as the used options):
  `-config autoDeobfuscate=1,simplifyExpressions=1,deobfuscateAs12RemoveInvalidNamesAssignments=1,as12DeobfuscatorExecutionLimit=100000,autoRenameIdentifiers=1 -export script <outdir> <swf>`.
  Exact full command line / executable path were not logged: **UNKNOWN**; the form `ffdec-cli.exe -config "<options>" -export script "reverse_engineering\actionscript_deobf\scripts" "reverse_engineering\original\strategy-defense-3.swf"` is INFERRED from the JPEXS CLI syntax.
- Frame renders: `-export frame ...` (`export_frames.log`, 101 frames), contact sheet `reverse_engineering/screenshots/contact_root.png`.
- Analysis scripts used for this documentation (Python `-I`): regex extraction of the stat/shot tables from `DoAction_2.as` (units, towers, tooltips, AI tables, maps); results are reproduced in the docs.

## 3. Obfuscation and deobfuscation (VERIFIED)
- Every script was protected by **control-flow flattening**: a state variable named `§\x01§` driven through `while(true){ if(eval("\x01") == N) { set("\x01", eval("\x01") + K); ... } }` dispatch ladders, with stack pushes (`§§push/§§pop`) for conditions, junk arithmetic functions (`function §\x01\x02§() { return 791 % 511 * 5; }`), garbled constant pools and invalid identifier names. The raw export is enormous (largest file `DefineSprite_2083_api2_mc/frame_1/DoAction.as` = 17,662,765 bytes; `DefineSprite_437/frame_5` 6.4 MB; the battle script `frame_97/DoAction_2.as` raw is 641 KB / 12,176 lines of dispatch code).
- With the options above JPEXS executes the dispatcher symbolically (execution limit 100000 steps), removes the state machine, simplifies expressions, drops invalid-name assignments and renames identifiers. Result: structured readable AS2 (battle logic 12,093 lines in `actionscript_deobf/scripts/frame_97/DoAction_2.as`). Constants are exact; no manual re-interpretation was needed. Obfuscation applied to *all* scripts equally (sound helpers, menus, battle).
- Residual artefacts: the statement `this.finish == true;` (`enterChara` line 10294) appears in the decompiled output as a comparison without effect. It is treated as a genuine source quirk (VERIFIED in the decompiled text; the p-code was **not** independently inspected, `reverse_engineering/pcode` is empty, so a decompiler mistake cannot be excluded - UNKNOWN; the Java port must reproduce the *observable* behaviour either way: `finish` is not set by that pre-check).

## 4. Root timeline / scene flow (VERIFIED from frame scripts; frame numbers = root frames)
| frame | role | script highlights |
|---|---|---|
| 1 | globals, sound helpers, preloader | `fscommand` menu off, `attachMovie("sound","xmusic",0)`, `"xsound"` depth 1, `volum1 = 100`, `volum2 = 70`, `delaytime = 60`, `_quality = "BEST"`, `jenisQua = 3`, `jenisLand = 1`, `adaEfek = true`; 28 sound helpers (`backMain`, `klik`, `over`, `backPanah`, ...); preloader sprite 2307 scales a bar by `getBytesLoaded()/getBytesTotal()`, sprite 2323 is a splash/title graphic with a button linking to crazymonkeygames.com and a random `play()` blink (`random(90) == 1`) |
| 2-89 | intro animation | frame 2: `play(); backMenu();` |
| 90 | `gotoAndStop(91)` | |
| 91 | main menu | Start -> 92 (`jenisMaen = "maen"`), Demo -> 97 (random settings), Options 96, Help 94, Credits 95 |
| 92 | difficulty select | sets `xlevel` |
| 93 | landscape + map select | sets `jenisLand`, `jenisMaping`, -> 97 |
| 94 / 95 | help / credits | back -> 91 |
| 96 | options | quality, effects, volume sliders, `delaytime` text field, music test |
| 97 | **battle** | `frame_97/DoAction.as` = `submitOurScore` only; `frame_97/DoAction_2.as` = all game logic (36 functions + init); ends with `stop(); backMain(); mulaiSaja();` + key listener |
| 98 / 99 | demo win / lose | `backMenu()` |
| 100 / 101 | game win / lose | final score, name field, `submit_btn` |
Details of each screen in GAMEPLAY_SPECIFICATION.md.

## 5. Function index of the battle script (`frame_97/DoAction_2.as`) (VERIFIED line numbers)
mulaiSaja 1, sai 140, sai2 155, kurangWaktu 164, nextPage4 625, nextPage3 963, nextPage2 1312, nextPage 1668, buatFrame 2024, zbuatTower 2349, balikTower 2661, enterTower 2695, ambilDekat1 2879, ambilDekat2 2922 (unused), enterTower2 2965, kompAI 3165, qbuatTower 4797, kompAI2 4987, qbuatTower22 6596, winit 6787, buatKotak 6924, munculChara 7132, enterChara2 7647, enterChara3 7668, munculMusuh 7689, enterAsap 8233, enterSerpih 8254, enterPanah 8275, enterPanah2 9258, sudahSelesai 10260, enterChara 10286, theSpecialOne 11379, theSpecialTwo 11617, cekPause 11864, clearSemua 11912, ubahDalam 12052; top-level init 12073-12093 (`stop(); backMain(); mulaiSaja(); jalanPintas = false; xpaused = false;` + `Key.addListener(myListener)`). Full machine-readable map: `reverse_engineering/function_map.json`.

## 6. Global state variables (VERIFIED; all live on `_root`)
| variable | meaning |
|---|---|
| `jenisMaen` | mode: `"maen"` (play; Indonesian *main* = play) / `"demo"` |
| `xlevel` / `jenisLevel` | difficulty string / score multiplier 1, 2, 4, 8 |
| `jenisMaping` (1-6) / `jenisLand` (1-3) | map / landscape |
| `delaytime`, `awalDelay`, `kedelay` | era length setting, copy at battle start, seconds left in current era |
| `pasukanKe` | era 0..14 (`pasukan` = troops/army; `ke` = number/"th") |
| `zuang`, `zuang2` | player / enemy money (`uang` = money) |
| `zharga[0..60]` | price table (`harga` = price) |
| `istana1`, `istana2` | enemy / player castle HP (20000 each); `namaIstana1` / `namaIstana2` clip names (cell 9 / cell 10) |
| `xscore` | score |
| `mapping[row][col]`, `panjang = lebar = 18` | tile grid (`panjang` = length, `lebar` = width) |
| `posMunculJ[1..8]`, `posMunculI[1..8]` | spawn/goal marker cells (`muncul` = appear) |
| `pasKe`, `pasKe2` | unit id counter and depth offset (1..199) |
| `jagoanKe[]`, `musuhKe[]`, `arrayJagoan[]`, `arrayMusuh[]` | spawn-order lists and alive lists (`jagoan` = hero/champion = the player's side; `musuh` = enemy) |
| `ygSerang1`, `ygSerang2` | kill counters used as index into `musuhKe`/`jagoanKe` (`yang serang` = the one attacking/attacked) |
| `jmlPasukan1/2`, `xjmlPasukan1/2` | trained alive units / units incl. queue (`jml` = jumlah = count) |
| `barJagoan[]`, `barMusuh[]`, `currentBar1/2`, `barKe1/2` | training-queue bookkeeping |
| `panahKe`, `serpihKe`, `meledakKe`, `asapKe`, `darahKe`, `darah2Ke` | depth counters for projectiles (`panah` = arrow/projectile), debris (`serpih`), explosions (`meledak`), smoke (`asap`), blood (`darah`) |
| `speedPeluru` | 15, projectile arrival radius (`peluru` = bullet) |
| `musuhSpecial`, `jagoanSpecial` | special-weapon armed flags; `special` = HUD clip, `judulSpecial[]` = names (`judul` = title) |
| `buatTower`, `buatTower2` | "AI built this era's tower" flags (`buat` = build) |
| `xpaused`, `xselesai` | paused flag, "game not yet decided" flag (`selesai` = finished) |
| `adaEfek`, `jenisQua`, `volum1/2/3` | options (`ada` = there is; `efek` = effects) |
| `frame` | HUD clip `frame_mc`; `frame.uang`, `.delay`, `.select`, `.zxlevel`, `.harga<N>`, `.box<N>_btn`, `.prev_mc`, `.next_mc` |
| per-unit: `nyawa`, `jarak`, `awal`, `delay`, `espeed`, `jenisSen`, `jenis`, `masihHidup`, `posJ`, `posI`, `awalX`, `awalY`, `ke`, `ke2`, `finish`, `gerakKanan/Atas/Kiri/Bawah`, `xJarak`, `awalBar`, `akhirBar`, `speedBar` | life/HP, range, cooldown counter, cooldown length, walk speed, unit type id, side (1/2), still alive, grid row/col, spawn jitter, depth offset, id, attack-castle flag, move flags (right/up/left/down), distance to target, queue bar |
| per-projectile: `speed`, `damage`, `jenisSen`, `jenisPasukan` (`"orang"`/`"tower"`), `xtujuX/Y`, `tujuan`, `finish` | speed, damage, shooter id, source class, aim point (`tuju` = aim), target id, castle-shot flag |

### Indonesian -> English glossary
musuh enemy; jagoan hero/champion (here: the player's side); pasukan troops; uang money; harga price; nyawa life/HP; jarak distance/range; panah arrow (projectile); peluru bullet; istana castle/palace; pohon tree; rumput grass; tanah soil; batu rock; es ice; laut sea; jalan road; kuda horse; pedang sword; api fire; salju snow; air water; listrik electricity; kilat lightning; ledak/meledak explode/explosion; asap smoke; serpih splinter/debris; darah blood; mati dead/die; masihHidup still alive; kalah lose; menang win; mulai start; selesai finished; sudah already; muncul appear/spawn; gerak move; kanan right; kiri left; atas up; bawah down; lebar width; panjang length; jenis type; tujuan goal/target; awal initial/start; kurang reduce (kurangWaktu = decrement time); tunggu wait; cek check; ubah change; balik return/restore; bangun build/wake (backBangun = construction sound); bar progress bar; kompAI = computer AI; maen = play; ambil take/pick; dekat near; dalam depth (the "dalam" string is the 4-digit cell suffix).

## 7. Intervals / timers (VERIFIED)
| id variable | function | period | started | cleared |
|---|---|---|---|---|
| `idSementara` | `sai` | 2000 ms (one-shot by self-clear) | `mulaiSaja` | in `sai` when not paused; `clearSemua` |
| `idSementara2` | `sai2` (demo only) | 2000 ms | `mulaiSaja` | in `sai2`; `clearSemua` |
| `idWaktu` | `kurangWaktu` | 1000 ms | `mulaiSaja`, restarted at every era change | at every era change; not restarted after the era-13->14 change |
| `idAI` | `kompAI` | 100 ms | `sai` | `clearSemua` |
| `idAI2` | `kompAI2` (demo only) | 100 ms | `sai2` | `clearSemua` |
All other behaviour is frame-driven (`onEnterFrame`). `clearSemua` also clears ids `idSerang3/4, idKlik, idMove, idBalik, idBalik2, idDelay, xidBalik, idTurn2` that are never set in this SWF (leftovers).

## 8. Depth allocation scheme (VERIFIED)
| range / value | content |
|---|---|
| 0 / 1 | `xmusic` / `xsound` sound objects (root frame 1) |
| 2 .. 362 | floor tiles `rumput_mc<jjii>` (+1 per cell) |
| 424 .. 823 | blood `ydarah<n>` (`darahAwal2 = 424`, wraps at `batasDarah2 = 824`) |
| 1324 + 300*(col*19+row) | object clips `pohon_mc<jjii>` (trees, towers, castles); units live in `[depth+1, depth+199]` |
| 110000..111999 | debris from castle damage (`serpihKe`) |
| 120000..120999 | projectiles `panah_mc<n>` (`panahKe`, wraps at 121000) |
| 130000.. | `darahKe` (blood variant used in some impact branches) |
| 190000..191999 | explosions and debris `meledak_mc` / `serpih_mc` (`meledakKe`) |
| 200000..200999 | smoke / lightning `asap_mc` (`asapKe`) |
| 800009 | `kalah_mc` (dead branch) |
| 900000 / 900001 | HUD `frame_mc` / `special_mc` |
| 990000 | ghost tower `tower_mc` while placing |
| 999000 | `pause_mc` |
Pool wrap-around means more than 1000 simultaneous projectiles would overwrite older ones (INFERRED limit, practically unreachable).

## 9. Undefined / unused code (VERIFIED)
- Undefined functions called (no-ops in AS2): `winit3`, `winit5`, `dataMusuh`, `dataMusuh2`, `dataMusuh3`, `cekKekuatan`, `xmulai`, `cekDialog`, `munculTrans`, `showData`, `cekUbah2`, `peluruMuncul`, `backRumput`, `backPlay`, `backSea`, `backFinal`, `backMap`, `backMagic`.
- Unused/dead: `mapKe` branches (never set), `ambilDekat1/2`, `jenisCom`, `jenisSerang`, `health/ammo/magic`, dialog/trans clips, `shooter_mc`, `kuda_mc`, `temen*_mc`, `adaMusuh[][]` (writes to an undefined array), `kecepatanGame` (set by a slider, never read), `darahKe` pool, `jalanPintas`.
- `removeListener(myListener)` in `clearSemua` is a call to an undefined root function (no-op); the key handler is still disabled by `delete myListener.onKeyDown`.

## 10. Source quirks that affect behaviour (cross-reference)
`this.finish == true;` (`enterChara` 10294, no-op comparison); shared global scratch variables (`i`, `j`, `rand`, `namaBaru2`, `jenisSen`, `dalam`) reused across functions; `buatKotak` tile variant uses the previous cell's `rand`; AI check/spawn mismatch (units 33/34); special-trigger block outside the pause guard; per-era multiplication of the *whole* balance. Details in COMBAT_AND_PHYSICS.md, ENEMY_AI.md, ECONOMY_AND_PROGRESSION.md.
