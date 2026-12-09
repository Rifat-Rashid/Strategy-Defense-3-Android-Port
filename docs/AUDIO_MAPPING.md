# Strategy Defense 3 - Audio Mapping

Source: `reverse_engineering/original/strategy-defense-3.swf` (AS2). Scripts in `reverse_engineering/actionscript_deobf/scripts/`.
Machine-readable data: `reverse_engineering/reports/audio_manifest.json`. Raw files: `reverse_engineering/assets/audio/` (51 files); playable copies: `app/src/main/assets/audio/` (the 48 named sounds).

Confidence tags: **VERIFIED** = read directly in code; **INFERRED** = deduced from code structure/AS2 semantics; **UNKNOWN** = could not be determined.
Abbreviations: `D1` = `frame_1/DoAction.as`, `D97` = `frame_97/DoAction_2.as`, `PAUSE` = `DefineSprite_2269_pause_mc/frame_1/DoAction.as`, `F96` = `frame_96/DoAction.as`.

## 1. Export summary (VERIFIED)

- 48 linked DefineSound tags: 43 MP3 (kept byte-exact as extracted by JPEXS, no re-encoding) + 5 ADPCM exported as 16-bit PCM WAV at 5512 Hz mono (`backGun5, backMisil1, backLedak6, backBomb2, klik`).
- 3 extra unlinked sounds (`export=null`, IDs 2311/2312/2316) are timeline `StartSound` sounds inside sprite 2323; exported as `timeline_2311/2312/2316.mp3` in `reverse_engineering/assets/audio/` only (not copied to the app; sprite 2323 is never placed in inventory.txt - UNKNOWN/likely unused).
- MP3 streams: MPEG-2.5 11025 Hz mono (20 files), MPEG-2 22050 Hz mono (6), MPEG-1 44100 Hz stereo (17, incl. backMenu). All files decode as valid frame sequences and are non-empty.
- Durations in the table = SWF sample count / rate (rate index 0=5512.5, 1=11025, 2=22050, 3=44100 Hz). MP3 frame-counted durations differ by up to ~0.06 s because of encoder padding.

## 2. Sound table

Music = looped on clip `xmusic`; everything else is one-shot on `xsound`.

| File | Fmt / rate / ch | Dur (s) | Role | Triggered by |
|---|---|---|---|---|
| backMenu.mp3 | MP3 44.1k st | 93.78 | music (loop) | menu/result screens (see sec. 4) |
| backMain.mp3 | MP3 11k mono | 88.84 | music (loop) | gameplay; options button pmusik0 |
| klik.wav | WAV 5.5k mono | 0.15 | ui | every button release |
| over.mp3 | MP3 11k mono | 0.13 | ui | every button rollover |
| backBangun.mp3 | MP3 44.1k st | 0.91 | ui | tower slot confirm (D97:2453) |
| backPanah.mp3 | MP3 44.1k st | 0.42 | sfx | ARCHER shot (D97:10346/10830); archer attack sprites |
| backPanah2.mp3 | MP3 44.1k st | 0.55 | sfx | SPEEDY ARCHER shot (D97:10353/10837) |
| backApi.mp3 | MP3 44.1k st | 1.02 | sfx | FIRE ARCHER (3), FIRE SWORDMAN (6), METEOR KNIGHT (11) shots; fire-arrow impact on enemy-side only (D97:9753) |
| backPedang.mp3 | MP3 44.1k st | 0.55 | sfx | SWORDMAN (5), FIRE SW. (6), KNIGHTs (9,10,11), special tier 2 |
| backPedang2.mp3 | MP3 44.1k st | 0.57 | sfx | ICE SWORDMAN (7), FIRE SW. (6), ROCK/METEOR KNIGHT (10,11) |
| backBatu.mp3 | MP3 11k mono | 1.15 | sfx | ROCK KNIGHT (10), METEOR KNIGHT (11), rock tower (12), special tier 3 |
| backKuda.mp3 | MP3 44.1k st | 1.67 | sfx | death of horse units (target jenisSen 9..11) |
| backMati1..5 | MP3 (1: 44.1k st; 2-5: 11k mono) | 0.52-0.68 | sfx | random death (see sec. 5) |
| backDarah.mp3 / backDarah2.mp3 | MP3 44.1k st / 22k mono | 0.78 / 0.60 | sfx | blood hit on infantry/cavalry (sec. 5) |
| backGun1..5 | 1: 22k mono, 2,3: 44.1k st, 4: 11k mono, 5: WAV 5.5k | 0.5-2.2 | sfx | rifle/gun shots (random) |
| backGranat.mp3 | MP3 11k mono | 1.78 | sfx | grenade shots (14, 26, 30, 45, 28 tower), special tiers 6 & 8 |
| backCanon1..3 | 1: 11k, 2: 44.1k st, 3: 22k | 1.5-2.2 | sfx | canon shots (15, tower 20), random |
| backBomb.mp3 | MP3 11k mono | 2.35 | sfx | bomb shots (23, 29, 38, 57, tower 32), special tier 5 |
| backBomb2.wav | WAV 5.5k mono | 1.76 | sfx | bomber/dynamite/atomic shots (17-19, 21, 33, 42, 59, tower 60), special tiers 9 & 15 |
| backMisil1.wav / backMisil2.mp3 | WAV 5.5k / MP3 11k | 4.11 / 2.19 | sfx | missile shots (34, 39, 53, tower 36), random |
| backLaser.mp3 | MP3 44.1k st | 1.25 | sfx | laser shots (35, 43, 50, tower 40), special tier 11 |
| backListrik.mp3 | MP3 11k mono | 1.67 | sfx | electric/tesla (27, 51, towers 24 & 52), special tiers 7 & 13 |
| backSonic.mp3 | MP3 44.1k st | 0.47 | sfx | sonic (46, 54, tower 44), special tier 12 |
| backIon1.mp3 / backIon2.mp3 | MP3 22k mono | 2.32 / 1.83 | sfx | blue ion (47, 55, tower 48) / red ion (58, tower 56), special tier 14 |
| backLedak1..7 | 1-5,7: 11k mono (6: WAV 5.5k) | 0.9-3.1 | sfx | explosion on impact (random of 7) |
| backAir.mp3 | MP3 44.1k st | 0.44 | sfx | water tower (jenisSen 4) |
| backSalju.mp3 | MP3 44.1k st | 0.84 | sfx | ice tower (8); options music button pmusik3 (bug-like) |
| backJalan1/2.mp3 | MP3 11k/22k mono | 0.73 / 0.52 | - | UNUSED (VERIFIED: no reference anywhere) |

Exact per-file durations, sample counts and trigger lists are in the JSON manifest.

## 3. Volume model (VERIFIED)

- `D1:218-225`: two clips `xmusic` (depth 0) and `xsound` (depth 1) are created from the `sound` linkage; `volum1 = 100` (music), `volum2 = 70` (effects).
- Music: `myMusic.start(0,999)` then `setVolume(volum1)`. Effects: `mySound.start(0,1)` then `setVolume(volum2)`.
- Sliders (msgBoxes, F96, PAUSE): value = `int(0.43478260869565216 * (bar._x + 115))`, bar._x in [-115,115] -> 0..100 (verified numerically: -115 -> 0, 115 -> 100, 70 round-trips to 70). Inverse: `bar._x = ceil(vol/0.43478... - 115)`.
- "Default" button (F96:80-81, PAUSE:80-81): `volum1 = 100; volum2 = 75`.
- Slider handlers call `_root.myMusic.setVolume` (music) and `_root.mySound.setVolume(volum2)` (only the most recent effect object). `myMusic2/3` do not exist (no-op). INFERRED: in AS2 a Sound created with a target shares the clip's volume, so changing `volum2` live affects all currently playing effects; every new effect re-applies `volum2` anyway.
- Volume is linear 0-100 mapped to gain 0.0-1.0 (INFERRED; Flash volume is linear gain).
- Timeline StartSound sounds (2311/2312/2316) do not go through these volumes (INFERRED).
- Pause (`cekPause`, D97:11864) contains no Sound calls: music and any playing effects keep going while paused (VERIFIED). Effects are not stopped by anything.

## 4. Music selection and looping

| Screen | Code | Music |
|---|---|---|
| Intro/preloader end, frame 2 | `frame_2: play(); backMenu();` | backMenu (VERIFIED) |
| Frames 98, 99, 100, 101 (result screens: demo-win, demo-lose, play-win, play-lose; `sudahSelesai` D97:10260-10282) | `backMenu()` first line | backMenu (VERIFIED) |
| Main menu frames 91-95, options frame 96 | no music call | whatever is already playing (VERIFIED: grep) |
| Game frame 97 | `stop(); backMain();` D97:12072 | backMain |
| Quit from pause (Q key while paused, D97:12081-12087) | `backMenu(); clearSemua(); gotoAndStop(91);` | backMenu |

- Every music function does `myMusic.stop()` then creates a new Sound, so it always *restarts from 0* (re-entering frames 98-101 restarts backMenu) (VERIFIED). Loop count 999 (effectively infinite) (VERIFIED).
- Options (F96 and PAUSE) music buttons `pmusik0..6`: pmusik0 -> `backMain()` (really switches music); pmusik1 `backRumput`, pmusik2 `backPlay`, pmusik4 `backSea`, pmusik5 `backFinal`, pmusik6 `backMap` are NOT defined anywhere -> silent no-ops (VERIFIED by grep; AS2 calling an undefined function does nothing); pmusik3 -> `backSalju()` plays the ice-tower SFX once (not music). All first call `klik()`. `mainMusik` only selects which button is highlighted. `backMagic` (sprites 652, 677, 698) is also undefined -> no sound (VERIFIED).
- Pressing pmusik0 in the menu starts backMain (the in-game track) over backMenu; then `backMenu` restarts on the next result/quit screen. Starting a game always starts backMain (restart).

## 5. Random variant rules (VERIFIED, D1)

| Function | Rule | Plays |
|---|---|---|
| backMati | `random(5)+1` uniform | backMati1..5 (D1:80-87) |
| backGun | `random(5)+1` | backGun1..5 (D1:95-102) |
| backCanon | `random(3)+1` | backCanon1..3 (D1:110-117) |
| backLedak | `random(7)+1` | backLedak1..7 (D1:118-125) |
| backMisil | `random(2)+1` | backMisil1..2 (D1:140-147) |
| backDarah | `random(6)` -> 0..5; ==3 -> backDarah (1/6); <=2 (0,1,2) -> backDarah2 (3/6); 4,5 -> silence (2/6) | D1:183-200 |

`random(n)` returns integer 0..n-1. Mix of formats within a family (e.g. backGun5 WAV 5.5 kHz, backLedak6 WAV) is original.

## 6. Gameplay triggers (D97, VERIFIED unless noted)

jenisSen IDs: soldiers 1-3 archers, 5-7 swordmen, 9-11 knights (9-11 = horse units), 13-15 gun infantry, 17-19 bombermen, 21-23 motos, 25-27 jeeps, 29-31 trucks, 33-35 tanks, 37-39 ships, 41-43 destroyers, 45-47 submarines, 49-51 helicopters, 53-55 air strikes, 57-59 jets; towers are the multiples of 4 (4..60). Names come from the menu text (`frame.select = ...`), mapping is INFERRED from menu order but consistent with the sounds.

**Tower fire** - `enterTower` (D97:2695, player side lines 2747-2845) and `enterTower2` (D97:2965, enemy side, +270 lines: 3017-3115), one sound per shot:
4 Air; 8 Salju; 12 Batu; 16 Gun(rand); 20 Canon(rand); 24 Listrik; 28 Granat; 32 Bomb; 36 Misil(rand); 40 Laser; 44 Sonic; 48 Ion1; 52 Listrik (tesla); 56 Ion2; 60 Bomb2.

**Unit fire** - `enterChara` (D97:10286), side 1 lines 10346-10666, side 2 lines 10830-11151 (+484):
1 Panah; 2 Panah2; 3 Api; 5 Pedang; **6 Api+Pedang+Pedang2 simultaneously**; 7 Pedang2; 9 Pedang; 10 Batu+Pedang+Pedang2; 11 Batu+Api+Pedang+Pedang2; 13 Gun; 14 Granat; 15 Canon; 17,18,19,21 Bomb2; 22 Gun; 23 Bomb; 25 Gun; 26 Granat; 27 Listrik; 29 Bomb; 30 Granat; 33 Bomb2; 34 Misil; 35 Laser; 37 Gun; 38 Bomb; 39 Misil; 42 Bomb2; 43 Laser; 45 Granat; 46 Sonic; 47 Ion1; 50 Laser; 51 Listrik; 53 Misil; 54 Sonic; 55 Ion1; 57 Bomb; 58 Ion2; 59 Bomb2.
Silent shooters (no sound call): **31 SNIPER TRUCK, 41 SNIPER DESTROYER, 49 SNIPER HELICOPTER** (all `gun2_mc` projectile) (VERIFIED).
Sprites 601, 606, 653, 678, 699, 724, 727, 746, 750 (15-frame archer-shoot animations) call `_root.backPanah()` on frame 1 (and 652/677/698 call undefined `backMagic`); frame 15 calls undefined `_root.peluruMuncul` (no-op). Whether these animations actually play in addition to the enterChara sound is INFERRED/UNKNOWN - if they do, archer shots play backPanah twice.

**Impacts** - `enterPanah` (D97:8275, player-side projectiles: towers, units, specials) and `enterPanah2` (D97:9258, enemy-side):
- Hit on the enemy castle (`finish==true`): damage always applied, but the sound `backLedak` (only if projectile jenisSen >= 13) plays only on `random(5)==1` (1/5 of hits) (D97:8572, 8689; enterPanah2 9670) (indentation-based, INFERRED nesting). No blood sound on castle.
- Hit on a unit: `backDarah()` if target jenisSen <= 24 (D97:8775, 9749) - then `backLedak()` if projectile jenisSen >= 13 (D97:8822, 10113 / 9800).
- Kill of a unit: if target <= 24: horses (9..11) -> `backKuda`, others -> `backMati`; targets > 24 (vehicles/ships/air) have no death sound (D97:8948-8956, 9954-9958). A second `backLedak` plays on a kill for projectiles >= 13 (D97:9111) (INFERRED nesting) - kills of heavy-weapon shots are louder/overlapped.
- Asymmetry (surprise): `enterPanah2` (enemy shots) adds `backApi` on impact of fire projectiles (3, 6, 11) at D97:9753; `enterPanah` has no such call.
- Blood/explosion sounds happen regardless of the `adaEfek` (effects toggle); only particles depend on it (VERIFIED: calls are outside `if(adaEfek == true)`; D97:8775/8822).

**Specials** - `theSpecialOne` (D97:11379, player; lines 11441-11563) and `theSpecialTwo` (D97:11617, +231: 11672-11794): per spawned projectile, tier = `pasukanKe+1`: 1 Panah; 2 Pedang; 3 Batu; 4 Gun; 5 Bomb; 6 Granat; 7 Listrik; 8 Granat; 9 Bomb2; 10 Misil; 11 Laser; 12 Sonic; 13 Listrik; 14 Ion1 or Ion2 (50/50 on `rand`); 15 Bomb2. Each affected enemy (~6/10 chance each) receives 1-3 projectiles, each with its own sound call plus impact sounds: dozens of overlapping instances per special (VERIFIED structure, magnitude INFERRED). `klik()` plays on activation (D97:11385).

**UI**: `klik()` on every button release (menu frames, pause menu, nextPage x4, tower buy `zbuatTower` D97:2355, `munculChara` D97:7134); `over()` on every rollover (menus, buy buttons, tower slots); `backBangun` on tower slot click at D97:2453.

No sound exists for: castle destruction, victory/defeat, wave start, unit spawn, unit footsteps (`backJalan*` unused), pause, gold.

## 7. Overlap behaviour (VERIFIED / INFERRED)

Each effect call creates a new `Sound` on the shared clip `xsound` and never stops previous ones (no `stop()` on effects anywhere): effects overlap without limit (VERIFIED). Flash itself limits mixing to 32 sound channels (INFERRED, known Flash Player limit); beyond that new sounds are dropped.

## 8. Unused / undefined

- Unused linked sounds: `backJalan1`, `backJalan2` (VERIFIED: no references).
- Called but undefined (no-op): `backRumput`, `backPlay`, `backSea`, `backFinal`, `backMap` (options music buttons 1,2,4,5,6), `backMagic` (sprites 652/677/698), `_root.peluruMuncul`.
- Unlinked timeline sounds 2311/2312/2316 in sprite 2323 (never placed): unused (UNKNOWN).

## 9. Android format notes

- No ffmpeg installed; nothing was transcoded. Original MP3/WAV used as-is.
- 20 MP3s are MPEG-2.5 Layer III at 11025 Hz mono (e.g. all backLedak, backMain, backMati2-5, over). Android's MP3 decoder supports 8-48 kHz including MPEG-2.5 11.025 kHz; considered low risk but **test on device** (SoundPool/MediaPlayer on some OEMs). Fallback: transcode to OGG/WAV offline.
- 5 WAVs are 16-bit mono at 5512 Hz (original ADPCM rate 5512.5). Very low rate; SoundPool generally resamples fine, but if any device misbehaves convert to 11025/22050 Hz PCM. They are tiny (<45 KB).
- No MPEG-2.5 at 5512 Hz exists (the 5 kHz sounds are ADPCM, not MP3).
- Music `backMenu.mp3` is 1.5 MB (44.1 kHz stereo, ~94 s), `backMain.mp3` 177 KB (11 kHz mono). MP3 loops are not gapless because of encoder padding (SWF values: 979488 samples vs 982080 in frames for backMain); the original had the same behaviour.

## 10. Port recommendations

- **Music** (libGDX `Music`, streamed): `backMenu`, `backMain`. `setLooping(true)`, volume = `volum1/100`. Stop+recreate (restart from 0) on each `backMenu()`/`backMain()` call to mimic the original; keep the same Music instance when the same track is requested only if you intentionally deviate.
- **Sound** (SoundPool, preloaded): all other files (all < 4.2 s, < 50 KB each except ~27 KB MP3 for backIon1/Canon3 - fine). Volume = `volum2/100` (default 0.70; options default 0.75). `Sound.play(vol)` returns an id; do not stop earlier instances (matches original).
- Variants: load all variants; pick with `random.nextInt(n)+1`; implement `backDarah` as `r=nextInt(6); r==3 -> backDarah; r<=2 -> backDarah2; else none`. Castle impacts: play backLedak only when `nextInt(5)==1`. Keep multi-sound shots (e.g. FIRE SWORDMAN = Api+Pedang+Pedang2).
- **Polyphony cap**: suggested at most 4 concurrent instances per sound file for impacts/fire (backLedak1-7 count as one family: max 6) and ~16 total effect instances; when exceeded, drop the new request (not the oldest) for the same family if the previous one started less than ~60 ms ago, otherwise drop the oldest. Rationale: Flash itself capped at ~32 channels and identical sounds at the same instant are perceptually merged; specials in big armies generate dozens of calls per frame. Do not cap `klik`/`over`/music.
- Rate-limit UI `over`: it plays on every rollover; on touch there is no rollover - consider mapping to touch-down feedback or omit (UNKNOWN original intent on mobile).
- **Lifecycle**: on `pause()` of the Android activity pause all `Music` and call `Sound.pause()`/SoundPool `autoPause()`; on `resume()` resume music if it was playing (and `autoResume()`). In-game pause (`xpaused`) keeps audio running in the original; recommended to keep it unchanged (or duck music) - a deliberate deviation if muted. Dispose all sounds/music on `dispose()`.
- Volume sliders: store integer 0-100 for `volum1`/`volum2`; changes to music volume apply live; effect volume applies to subsequently started effects (plus currently playing if desired).
- Options music buttons: only pmusik0 (backMain) and pmusik3 (backSalju SFX) do anything; the rest are intentionally no-ops for faithfulness (or remove).
