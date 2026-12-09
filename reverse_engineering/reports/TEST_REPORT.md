# Emulator test report (Pixel 10 emulator, 2424x1080 landscape, debug build)

## Results per area
1. Tower placement - PASS. Tower box enters placement mode with highlighted tiles; tapping a tile builds the tower ("WATER TOWER ADDED", money deducted) and it fires; Back cancels placement mode.
2. Special weapon - PASS. Button per era (Arrow Rain, Sword Blast, Meteor Rain, Bomb Strike, Granade Rain...); fires projectiles/ships, kills enemies, score and money rise, button turns red "SPECIAL USED". Map 4: button top-right, correct.
3. Pause / Back / options - PASS. Pause button and Back open overlay; CONTINUE, QUIT (to main menu, no crash, UI textures reload fine), Back toggles pause, music/SFX sliders, quality and particle toggles persist to shared_prefs. Note: graphic quality (jenisQua) is stored and shown but has no rendering effect (Flash _quality has no GPU equivalent).
4. Era transitions / paging - PASS. Delay 10: NEW countdown reaches 0, boxes unlock 4 per era, ERA_BONUS money added, special changes, PREV/NEXT pages work.
5. Deaths / explosions / blood / projectiles - PASS. Death anims, explosions, blood decals, leaves, ships, tanks render; no "missing anim" log lines.
6. Win / lose - PASS. Lose (castle fell naturally, twice): frame 101 "TRY AGAIN", name entry dialog, SUBMIT saves ("SCORE SAVED", stored in prefs), QUIT returns to menu. Win: frame 100 "CONGRATULATIONS" (reached with a temporary debug hook, removed). Natural wins not achieved: with Delay New = 10 the AI reaches late eras and tanks/boats out-scale spammed units.
7. Maps / lands / difficulties - PASS. Maps 1-6 on grass/rock/snow, easy/normal/hard/extreme all start without crash and render correctly.
8. Lifecycle - PASS. Home mid-battle then relaunch: no crash, battle auto-paused, state kept; background audio muted by system, resumes via AudioManager.suspend/resume.
9. Performance - see below.

## Bugs found and fixed
- Per-frame string allocation in rendering: BattleRenderer.draw() built "u_"+sym+"_"+frame (and t_/o_/w_/p_/e_/d_ names) for every visible clip every frame (~700-1300 clips). Fixed in gfx/BattleRenderer.java (new clipAnim(), around line 78 and the draw() switch) with a per-clip cache; added fields rAnim/rSym/rFrame to sim/Clip.java (renderer cache only, no gameplay effect). Behaviour identical (tower still strips "_mc").
- No crashes found.

## Performance (emulator, software-ish GL, normal map, 12 rounds of unit spam + special, SFX/music 40%)
Measured with a temporary in-app logger (removed). gfxinfo/SurfaceFlinger are not usable (libGDX GLSurfaceView: gfxinfo reports 0 frames).
| | before | after |
|---|---|---|
| fps (avg of 1 s samples) | 38.5 (min 24) | 41.6 |
| CPU time per render() | 24.1 ms | 23.2 ms |
| allocation per frame | 88 KB | 26 KB |
| GC runs over the run | 38 | 13 |
| PSS / Java heap / native heap | 84.4 MB / 10.1 MB / 42.7 MB | 88.1 MB / 9.5 MB / 46.8 MB (variation between runs) |
Graphics PSS reads 0 on the emulator.
Remaining: ~7-12 KB/frame at SFX volume 0; the extra ~15-50 KB/frame in busy battles disappears with volume 0, so it comes from libGDX/Android audio (SoundPool), not our code. World draw is ~20 ms CPU on the emulator for ~750-1300 sprites (16-34 texture-page flushes per frame because 7 atlas pages interleave by depth); step() is only 0.2-1 ms. Improving this needs atlas packing by draw order (asset pipeline - not touched).

## Remaining issues (not fixed)
- Player castle base (map 4) and the enemy castle top are partly under the HUD strip / cut at the top at default zoom; panning reveals them (BattleScreen.layout, fit of y 0..514).
- HUD text still allocates a few KB per frame (string concatenation, GlyphLayout) - small.
- Dev note: Options "default" button resets Delay New to 60 (original behaviour) - an earlier test run lost the delay-10 setting that way.
