package com.tower.defense.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Align;
import com.tower.defense.game.Settings;
import com.tower.defense.game.StrategyDefenseGame;
import com.tower.defense.game.gfx.Anim;
import com.tower.defense.game.gfx.BattleRenderer;
import com.tower.defense.game.gfx.Ui;
import com.tower.defense.game.sim.Battle;
import com.tower.defense.game.sim.Clip;
import java.util.Locale;

/**
 * Root frame 97: the battle. The simulation runs at a fixed 31 Hz (the SWF frame rate).
 * Touch layout (see docs/MOBILE_UI_SPECIFICATION.md):
 * - bottom bar: the original frame_mc art stretched (3-slice) to the screen width with 12 larger
 *   unit/tower boxes, PREV / NEXT page orbs, prices; the message line, level, era countdown and
 *   money sit on a strip just above it, as in the original frame_mc text fields;
 * - SPECIAL button top-left (top-right on map 4, as in the original), pause button top-right;
 * - drag to pan the battlefield, pinch to zoom; tap a highlighted slot to place a tower;
 * - Android Back = cancel tower placement, otherwise pause (the original "P"/space key).
 */
public final class BattleScreen extends ScreenAdapter implements Battle.Listener {
    private static final float STEP = 1f / 31f;
    private static final int[] BOX_SYMBOL = {0, 959, 961, 963, 970, 973, 978, 980, 984, 989, 993, 996, 999, 1004, 1006,
            1007, 1012, 1020, 1023, 1026, 1030, 1035, 1036, 1040, 1045, 1050, 1051, 1055, 1059, 1065, 1069, 1072, 1078,
            1085, 1090, 1093, 1098, 1103, 1107, 1108, 1112, 1117, 1121, 1122, 1127, 1132, 1135, 1138, 1144, 1149, 1150,
            1152, 1157, 1162, 1164, 1167, 1173, 1179, 1182, 1185, 1189};

    private final StrategyDefenseGame g;
    private final Ui ui;
    private final Battle battle;
    private final BattleRenderer renderer;
    private float acc;
    private Integer resultFrame;

    // camera (world units = Flash stage pixels)
    private float cx = 400, cy, zoom;
    private float defaultZoom;

    // HUD geometry (UI units)
    private static final float BAR_K = 1.15f;
    private float barTop, stripTop;
    /** smallest readable size for the status message inside the strip; below it the message gets its own line */
    private static final float MIN_SELECT_SIZE = 18;
    private float boxSize, boxStep, boxX0, boxY;
    private int page;
    private final Rectangle prevR = new Rectangle(), nextR = new Rectangle(), pauseR = new Rectangle(), specialR = new Rectangle();
    private TextureRegion barL, barM, barR;
    private float barCapL, barCapR, barH;

    // input state
    private int downBox = -1;
    private String downHud;
    private boolean dragging;
    private float downX, downY, lastX, lastY;
    private float pinchDist, pinchZoom;
    private int pointers;

    // pause overlay
    private int dragBar;
    private String pausePressed;
    private static final Color DIM = new Color(0, 0, 0, 0.45f);
    private static final Color STRIP = new Color(0, 0, 0, 0.55f);
    private static final Color BTN = new Color(0.16f, 0.16f, 0.16f, 0.95f);
    private static final Color BTN_BORDER = new Color(0.85f, 0.85f, 0.85f, 1f);
    private static final Color GOLD = new Color(1f, 0.87f, 0.2f, 1f);
    private static final Color PRESS = new Color(1, 1, 1, 0.3f);
    private static final Color CASTLE_TEXT = new Color(1, 1, 1, 1);

    public BattleScreen(StrategyDefenseGame g) {
        this.g = g;
        this.ui = g.ui;
        renderer = new BattleRenderer(g.assets, g.batch);
        Settings st = g.settings;
        battle = new Battle(g.data, g.audio, renderer::frames, g.xlevel, g.jenisMaping, g.jenisLand, g.demo,
                Settings.validDelay(st.delaytime), st.adaEfek);
        battle.setListener(this);
        g.audio.playMusic("backMain");
        Anim bar = g.assets.anim(g.demo ? "hud_demo" : "hud_bar");
        TextureRegion r = bar.regions[0];
        int w = r.getRegionWidth();
        barCapL = 150f / w;
        barCapR = 170f / w;
        barL = sub(r, 0, barCapL);
        barM = sub(r, barCapL, 1 - barCapR);
        barR = sub(r, 1 - barCapR, 1);
        barH = r.getRegionHeight() / bar.zoom;
        layout();
    }

    private static TextureRegion sub(TextureRegion r, float f0, float f1) {
        float u = r.getU(), u2 = r.getU2();
        return new TextureRegion(r.getTexture(), u + (u2 - u) * f0, r.getV(), u + (u2 - u) * f1, r.getV2());
    }

    private void layout() {
        barTop = Ui.H - 92 * BAR_K;
        stripTop = barTop - 26;
        float avail = ui.w - 2 * 112 * BAR_K;
        boxStep = Math.min(82, avail / 12f);
        boxSize = boxStep - 8;
        boxX0 = (ui.w - boxStep * 12) / 2f + 4;
        boxY = barTop + (84 * BAR_K - boxSize) / 2f + 4;
        prevR.set(8, barTop + 6, 100, 90);
        nextR.set(ui.w - 108, barTop + 6, 100, 90);
        pauseR.set(ui.w - 70, 8, 62, 52);
        if (g.jenisMaping == 4) specialR.set(ui.w - 70 - 210, 10, 200, 80);
        else specialR.set(10, 10, 200, 80);
        // fit the original visible playfield (y 0..514) above the HUD
        defaultZoom = stripTop / 514f;
        zoom = defaultZoom;
        cy = (Ui.H / 2f) / zoom;
        clampCamera();
        fitCastles();
    }

    /**
     * On some maps (e.g. 4) the original 0..514 framing puts a castle under the HUD strip or past the
     * top edge on a wide phone. If either castle (with its HP bar) is cut off, zoom out / recentre so
     * both are fully visible between the top edge and the HUD strip.
     */
    private void fitCastles() {
        if (battle == null) return;
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (Clip c : new Clip[]{battle.namaIstana1, battle.namaIstana2}) {
            if (c == null) continue;
            Anim a = g.assets.animOrNull("c_" + c.sym);
            if (a == null) continue;
            float sx = c.xscale / 100f, sy = c.yscale / 100f;
            float l = c.x - a.ax[0] / a.zoom * sx, t = c.y - a.ay[0] / a.zoom * sy;
            minX = Math.min(minX, l);
            maxX = Math.max(maxX, l + a.width(0) * sx);
            minY = Math.min(minY, t - 30); // HP bar and number above the castle
            maxY = Math.max(maxY, t + a.height(0) * sy);
        }
        if (minX > maxX) return;
        float top = 8, bottom = stripTop - 6;
        if (uy(minY) >= top && uy(maxY) <= bottom && ux(minX) >= 0 && ux(maxX) <= ui.w) return;
        zoom = Math.min(defaultZoom, Math.min((bottom - top) / (maxY - minY), (ui.w - 20) / (maxX - minX)));
        cx = (minX + maxX) / 2f;
        cy = (minY + maxY) / 2f - ((top + bottom) / 2f - Ui.H / 2f) / zoom;
        clampCamera();
    }

    // =====================================================================================

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                return down(ui.ux(sx), ui.uy(sy), pointer);
            }

            @Override
            public boolean touchDragged(int sx, int sy, int pointer) {
                return drag(ui.ux(sx), ui.uy(sy), pointer);
            }

            @Override
            public boolean touchUp(int sx, int sy, int pointer, int button) {
                return up(ui.ux(sx), ui.uy(sy), pointer);
            }

            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE || keycode == Input.Keys.P || keycode == Input.Keys.SPACE) {
                    if (battle.towerMode != 0 && keycode == Input.Keys.BACK) battle.cancelTower();
                    else battle.cekPause();
                    return true;
                }
                if (keycode == Input.Keys.Q && battle.xpaused) {
                    quit();
                    return true;
                }
                return false;
            }

            @Override
            public boolean scrolled(float amountX, float amountY) {
                setZoom(zoom * (amountY > 0 ? 0.9f : 1.1f));
                return true;
            }
        });
    }

    private boolean down(float x, float y, int pointer) {
        pointers++;
        if (pointer == 1 && dragging || pointer == 1 && downHud == null && downBox < 0) {
            pinchDist = 0;
            return true;
        }
        if (pointer > 0) return true;
        downX = lastX = x;
        downY = lastY = y;
        dragging = false;
        downBox = -1;
        downHud = null;
        if (battle.xpaused) {
            pausePressed = pauseHit(x, y);
            if ("bar1".equals(pausePressed) || "bar2".equals(pausePressed)) {
                dragBar = pausePressed.equals("bar1") ? 1 : 2;
                g.audio.klik();
                setBar(x - ui.ox);
            }
            return true;
        }
        if (pauseR.contains(x, y)) {
            downHud = "pause";
        } else if (battle.specialVisible && !battle.demo && specialR.contains(x, y)) {
            downHud = "special";
        } else if (y >= stripTop && !battle.demo) {
            if (prevR.contains(x, y) && page > 0) downHud = "prev";
            else if (nextR.contains(x, y) && hasNext()) downHud = "next";
            else {
                int k = boxAt(x, y);
                if (k > 0) {
                    downBox = k;
                    g.audio.over();
                    battle.select = battle.tooltip(k);
                }
            }
            if (downHud == null && downBox < 0) downHud = "bar";
        } else if (y >= stripTop) {
            downHud = "bar";
        }
        return true;
    }

    private boolean drag(float x, float y, int pointer) {
        if (battle.xpaused) {
            if (dragBar != 0 && pointer == 0) setBar(x - ui.ox);
            return true;
        }
        if (Gdx.input.isTouched(0) && Gdx.input.isTouched(1)) {
            float x0 = ui.ux(Gdx.input.getX(0)), y0 = ui.uy(Gdx.input.getY(0));
            float x1 = ui.ux(Gdx.input.getX(1)), y1 = ui.uy(Gdx.input.getY(1));
            float d = (float) Math.hypot(x1 - x0, y1 - y0);
            if (pinchDist <= 0) {
                pinchDist = d;
                pinchZoom = zoom;
            } else if (d > 1) {
                setZoom(pinchZoom * d / pinchDist);
            }
            dragging = true;
            downBox = -1;
            return true;
        }
        if (pointer != 0) return true;
        if (downHud == null && downBox < 0) {
            if (!dragging && Math.hypot(x - downX, y - downY) > 10) dragging = true;
            if (dragging) {
                cx -= (x - lastX) / zoom;
                cy -= (y - lastY) / zoom;
                clampCamera();
            }
        } else if (downBox > 0 && boxAt(x, y) != downBox) {
            downBox = -1;
        }
        lastX = x;
        lastY = y;
        return true;
    }

    private boolean up(float x, float y, int pointer) {
        pointers = Math.max(0, pointers - 1);
        if (pointer > 0) {
            pinchDist = 0;
            return true;
        }
        if (battle.xpaused) {
            if (dragBar != 0) {
                dragBar = 0;
                g.settings.save();
            } else if (pausePressed != null && pausePressed.equals(pauseHit(x, y))) {
                pauseAction(pausePressed);
            }
            pausePressed = null;
            return true;
        }
        if (downBox > 0) {
            if (boxAt(x, y) == downBox) battle.pressBox(downBox);
        } else if (downHud != null) {
            switch (downHud) {
                case "pause":
                    if (pauseR.contains(x, y)) battle.cekPause();
                    break;
                case "special":
                    if (specialR.contains(x, y)) battle.pressSpecial();
                    break;
                case "prev":
                    if (prevR.contains(x, y)) {
                        g.audio.klik();
                        page--;
                    }
                    break;
                case "next":
                    if (nextR.contains(x, y)) {
                        g.audio.klik();
                        page++;
                    }
                    break;
                default:
                    break;
            }
        } else if (!dragging) {
            worldTap(x, y);
        }
        downBox = -1;
        downHud = null;
        dragging = false;
        return true;
    }

    private boolean hasNext() {
        return battle.unlockedBoxes() > (page + 1) * 12;
    }

    private int boxAt(float x, float y) {
        if (y < boxY - 6 || y > boxY + boxSize + 6) return -1;
        int k = (int) Math.floor((x - boxX0 + 4) / boxStep);
        if (k < 0 || k > 11) return -1;
        int id = page * 12 + k + 1;
        return id <= battle.unlockedBoxes() ? id : -1;
    }

    private float wx(float ux) {
        return (ux - ui.w / 2f) / zoom + cx;
    }

    private float wy(float uy) {
        return (uy - Ui.H / 2f) / zoom + cy;
    }

    private float ux(float wx) {
        return (wx - cx) * zoom + ui.w / 2f;
    }

    private float uy(float wy) {
        return (wy - cy) * zoom + Ui.H / 2f;
    }

    /** rumput_mc.onRelease of the highlighted tower slots */
    private void worldTap(float x, float y) {
        if (battle.towerMode == 0) return;
        float px = wx(x), py = wy(y);
        Anim t = null;
        int bj = -1, bi = -1;
        float best = Float.MAX_VALUE;
        for (int i = 0; i <= Battle.panjang; i++) {
            for (int j = 0; j <= Battle.lebar; j++) {
                if (!battle.highlight[j][i]) continue;
                Clip r = battle.rumput[j][i];
                if (t == null) t = g.assets.anim("t_" + r.sym);
                float s = r.xscale / 100f;
                float tcx = r.x + (t.width(0) / 2f - t.ax[0] / t.zoom) * s;
                float tcy = r.y + (t.height(0) / 2f - t.ay[0] / t.zoom) * s;
                float d = Math.abs(px - tcx) / 50f + Math.abs(py - tcy) / 25f;
                // the slot's tree/tower stands above the tile: accept taps on it too
                float d2 = Math.abs(px - tcx) / 45f + Math.abs(py - (tcy - 45)) / 50f;
                float dd = Math.min(d, d2);
                if (dd < best) {
                    best = dd;
                    bj = j;
                    bi = i;
                }
            }
        }
        if (bj >= 0 && best <= 1.6f) battle.placeTower(bj, bi);
    }

    private void setZoom(float z) {
        zoom = MathUtils.clamp(z, defaultZoom * 0.75f, defaultZoom * 2.2f);
        clampCamera();
    }

    private void clampCamera() {
        float hw = ui.w / 2f / zoom, hh = Ui.H / 2f / zoom;
        float minX = -560, maxX = 1300, minY = -230, maxY = 720 + (Ui.H - stripTop) / zoom;
        cx = (maxX - minX <= 2 * hw) ? (minX + maxX) / 2f : MathUtils.clamp(cx, minX + hw, maxX - hw);
        cy = (maxY - minY <= 2 * hh) ? (minY + maxY) / 2f : MathUtils.clamp(cy, minY + hh, maxY - hh);
    }

    // =====================================================================================
    // pause overlay (pause_mc)
    // =====================================================================================

    private static final float PB1Y = 211.4f, PB2Y = 301.8f, PBX = 428.6f;

    private String pauseHit(float x, float y) {
        float sx = x - ui.ox;
        if (y >= 86 && y <= 140) {
            if (sx >= PAUSE_C_X && sx <= PAUSE_C_X + PAUSE_BTN_W) return "continue";
            if (sx >= PAUSE_Q_X && sx <= PAUSE_Q_X + PAUSE_BTN_W) return "quit";
        }
        if (Math.abs(y - PB1Y) < 24 && sx > PBX - 135 && sx < PBX + 135) return "bar1";
        if (Math.abs(y - PB2Y) < 24 && sx > PBX - 135 && sx < PBX + 135) return "bar2";
        if (Math.abs(y - 461) < 24) {
            if (Math.abs(sx - 367.6f) < 30) return "q1";
            if (Math.abs(sx - 467.6f) < 30) return "q2";
            if (Math.abs(sx - 567.6f) < 30) return "q3";
        }
        if (Math.abs(y - 536) < 24) {
            if (Math.abs(sx - 367.6f) < 30) return "e1";
            if (Math.abs(sx - 467.6f) < 30) return "e2";
        }
        float s = 0.518f;
        if (sx >= 717.6f - 89.7f * s && sx <= 717.6f + 89.75f * s && y >= 478.5f - 7.95f * s && y <= 478.5f + 215 * s) return "default";
        return null;
    }

    private void setBar(float stageX) {
        float bx = MathUtils.clamp(stageX - PBX, -115, 115);
        int v = (int) (0.43478260869565216 * (bx + 115));
        if (dragBar == 1) g.audio.setMusicVolume(v);
        else g.audio.setSfxVolume(v);
    }

    private void pauseAction(String id) {
        Settings st = g.settings;
        g.audio.klik();
        switch (id) {
            case "continue": battle.cekPause(); break;
            case "quit": quit(); return;
            case "q1": st.jenisQua = 1; break;
            case "q2": st.jenisQua = 2; break;
            case "q3": st.jenisQua = 3; break;
            case "e1": st.adaEfek = true; battle.adaEfek = true; break;
            case "e2": st.adaEfek = false; battle.adaEfek = false; break;
            case "default":
                g.audio.setMusicVolume(100);
                g.audio.setSfxVolume(75);
                st.jenisQua = 3;
                st.adaEfek = true;
                battle.adaEfek = true;
                break;
            default: break;
        }
        st.save();
    }

    /** "Q" while paused: backMenu(); clearSemua(); gotoAndStop(91) */
    private void quit() {
        g.audio.playMusic("backMenu");
        g.showMenu(91);
    }

    @Override
    public void finished(boolean win) {
        g.lastScore = battle.xscore;
        resultFrame = battle.demo ? (win ? 98 : 99) : (win ? 100 : 101);
    }

    // =====================================================================================
    // frame
    // =====================================================================================

    @Override
    public void render(float delta) {
        acc += Math.min(delta, 0.25f);
        int steps = 0;
        while (acc >= STEP && steps < 5) {
            battle.step();
            acc -= STEP;
            steps++;
            if (resultFrame != null) break;
        }
        if (steps == 5) acc = 0;
        if (resultFrame != null) {
            int f = resultFrame;
            resultFrame = null;
            g.showMenu(f);
            return;
        }
        if (battle.eraChanged) battle.eraChanged = false;

        ui.beginFrame(0.8f, 1f, 1f); // stage colour #CCFFFF
        g.assets.applyQuality(g.settings.jenisQua);
        renderer.setView(ui.w, cx, cy, zoom);
        renderer.render(battle);

        ui.begin();
        drawCastleTexts();
        drawHud();
        if (battle.xpaused) drawPause();
        ui.end();
    }

    private void drawCastleTexts() {
        Clip[] cs = {battle.namaIstana1, battle.namaIstana2};
        for (Clip c : cs) {
            if (c == null || !c.visible || c.frame >= 15) continue;
            float x = ux(renderer.castleTextX(c)), y = uy(renderer.castleTextY(c));
            ui.text(String.valueOf((int) c.nyawa), x, y, 23f * zoom, CASTLE_TEXT, Align.left);
        }
    }

    private void drawHud() {
        // ---- bottom bar (frame_mc art, 3-slice) ----
        float k = BAR_K;
        float capL = barL.getRegionWidth() / 2f * k, capR = barR.getRegionWidth() / 2f * k;
        float h = barH * k;
        float top = barTop - 4 * k;
        ui.batch.draw(barL, 0, top, capL, h);
        ui.batch.draw(barM, capL, top, ui.w - capL - capR, h);
        ui.batch.draw(barR, ui.w - capR, top, capR, h);

        // ---- text strip (frame.select / level / delay / money) ----
        ui.rect(0, stripTop, ui.w, 26, STRIP);
        float ty = stripTop + 1;
        String level = "LEVEL: " + battle.xlevel.toUpperCase(Locale.ROOT);
        ui.text("$ " + battle.money(), ui.w - 12, ty, 27, GOLD, Align.right);
        float mw = ui.textWidth("$ 0000000000", 27);
        ui.text(battle.delayText, ui.w - 24 - mw, ty, 27, Color.WHITE, Align.right);
        float dw = ui.textWidth("NO MORE NEW", 27);
        float lx = ui.w - 44 - mw - dw;
        ui.text(level, lx, ty, 27, Color.WHITE, Align.right);
        if (!battle.demo) {
            float avail = lx - ui.textWidth("LEVEL: EXTREME", 27) - 36;
            float size = 27, tw = ui.textWidth(battle.select, size);
            if (tw > avail) size = size * avail / tw;
            if (size >= MIN_SELECT_SIZE) {
                ui.text(battle.select, 12, ty + (27 - size) / 2f, size, Color.WHITE, Align.left);
            } else {
                // narrow (4:3) screens: the message gets its own line above the strip instead of shrinking away
                size = Math.min(24, 24 * (ui.w - 24) / ui.textWidth(battle.select, 24));
                ui.rect(0, stripTop - 26, ui.textWidth(battle.select, size) + 24, 26, STRIP);
                ui.text(battle.select, 12, stripTop - 25 + (24 - size) / 2f, size, Color.WHITE, Align.left);
            }
        }

        if (!battle.demo) {
            // ---- boxes ----
            int unlocked = battle.unlockedBoxes();
            for (int k2 = 0; k2 < 12; k2++) {
                int id = page * 12 + k2 + 1;
                if (id > unlocked) continue;
                float bx = boxX0 + k2 * boxStep;
                Anim a = g.assets.anim("box_" + BOX_SYMBOL[id]);
                float s = boxSize / 42f;
                a.draw(ui.batch, id == downBox ? 1 : 0, bx + 2 * s, boxY + 2 * s, s, s, 0);
                if (battle.towerMode == id) ui.rect(bx, boxY, boxSize, boxSize, PRESS);
                String price = String.valueOf(g.data.zharga[id]);
                float ps = Math.min(22, 22 * (boxStep - 4) / ui.textWidth(price, 22)); // fit narrow boxes
                ui.text(price, bx + boxSize / 2f, boxY + boxSize - 21 + (22 - ps), ps, Color.WHITE, Align.center);
            }
            // ---- prev / next orbs ----
            if (page > 0) drawOrb("hud_prev", prevR, "prev".equals(downHud));
            if (hasNext()) drawOrb("hud_next", nextR, "next".equals(downHud));
            // ---- special_mc ----
            if (battle.specialVisible) {
                Anim sp = g.assets.anim("special");
                Anim menu = g.assets.anim("special_menu");
                float sx = specialR.x, sy = specialR.y;
                int f = battle.specialFrame == 3 ? 2 : ("special".equals(downHud) ? 1 : 0);
                menu.draw(ui.batch, battle.specialMenuFrame - 1, sx + 94, sy - 11.2f + 12, 1, 1, 0);
                sp.draw(ui.batch, f, sx, sy + 12, 1, 1, 0);
                // info lines go below the button and the weapon icon (which ends at y + 0.8 + 56)
                // so the larger mobile text neither overlaps them nor each other
                float infoY = sy + 0.8f + menu.height(0) + 4;
                ui.text(battle.specialInfo, sx + 4.1f, infoY, 20, Color.WHITE, Align.left);
                ui.text("SCORES: " + battle.xscore, sx + 4.1f, infoY + 25, 20, Color.WHITE, Align.left);
            }
        }
        // ---- pause button ----
        ui.button(pauseR, BTN, BTN_BORDER);
        float pcx = pauseR.x + pauseR.width / 2f, pcy = pauseR.y + pauseR.height / 2f;
        ui.rect(pcx - 11, pcy - 13, 7, 26, Color.WHITE);
        ui.rect(pcx + 4, pcy - 13, 7, 26, Color.WHITE);
        if ("pause".equals(downHud)) ui.rect(pauseR.x, pauseR.y, pauseR.width, pauseR.height, PRESS);
    }

    private void drawOrb(String anim, Rectangle r, boolean pressed) {
        Anim a = g.assets.anim(anim);
        float s = BAR_K;
        // hud_prev/hud_next registration is the orb's button origin; centre them on the bar orbs
        float w = a.width(0) * s, h = a.height(0) * s;
        float x = r.x + r.width / 2f - w / 2f + a.ax[0] / a.zoom * s;
        float y = r.y + r.height / 2f - h / 2f + a.ay[0] / a.zoom * s;
        a.draw(ui.batch, pressed ? 1 : 0, x, y, s, s, 0);
    }

    /** pause buttons (stage x) inside the grey strip ox+120..ox+680 */
    private static final float PAUSE_C_X = 140, PAUSE_Q_X = 410, PAUSE_BTN_W = 250;
    private final Rectangle pauseC = new Rectangle(), pauseQ = new Rectangle();

    /** centred label shrunk if needed so it always fits inside its button */
    private void pauseLabel(String s, Rectangle r) {
        float size = 32, w = ui.textWidth(s, size), max = r.width - 24;
        if (w > max) size *= max / w;
        ui.text(s, r.x + r.width / 2f, r.y + (r.height - size) / 2f - 2, size, Color.WHITE, Align.center);
    }

    private void drawPause() {
        ui.rect(0, 0, ui.w, Ui.H, DIM);
        float ox = ui.ox;
        float[] a = g.assets.uiAnchor("pause_bg");
        TextureRegion bg = g.assets.ui("pause_bg");
        ui.batch.draw(bg, ox - a[0] / a[2], -a[1] / a[2], a[3] / a[2], a[4] / a[2]);
        // touch buttons replace the keyboard hints ("SPACE"/"P" to continue, "Q" to quit)
        Rectangle c = pauseC.set(ox + PAUSE_C_X, 86, PAUSE_BTN_W, 54), q = pauseQ.set(ox + PAUSE_Q_X, 86, PAUSE_BTN_W, 54);
        ui.rect(ox + 120, 84, 560, 58, new Color(0.5f, 0.5f, 0.5f, 1f));
        ui.button(c, BTN, BTN_BORDER);
        ui.button(q, BTN, BTN_BORDER);
        pauseLabel("CONTINUE", c);
        pauseLabel("QUIT", q);
        if ("continue".equals(pausePressed)) ui.rect(c.x, c.y, c.width, c.height, PRESS);
        if ("quit".equals(pausePressed)) ui.rect(q.x, q.y, q.width, q.height, PRESS);
        Settings st = g.settings;
        Anim track = g.assets.anim("ui_slider_track");
        Anim knob = g.assets.anim("ui_slider_knob");
        float[] by = {PB1Y, PB2Y};
        int[] vols = {st.volum1, st.volum2};
        for (int k = 0; k < 2; k++) {
            track.draw(ui.batch, 0, ox + PBX, by[k], 1, 1, 0);
            knob.draw(ui.batch, 0, ox + PBX + (float) Math.ceil(vols[k] / 0.43478260869565216 - 115), by[k], 1, 1, 0);
        }
        Anim opt = g.assets.anim("ui_option");
        opt.draw(ui.batch, st.jenisQua == 1 ? 1 : 0, ox + 367.6f, 461, 1.367f, 1.368f, 0);
        opt.draw(ui.batch, st.jenisQua == 2 ? 1 : 0, ox + 467.6f, 461, 1.367f, 1.368f, 0);
        opt.draw(ui.batch, st.jenisQua == 3 ? 1 : 0, ox + 567.6f, 461, 1.367f, 1.368f, 0);
        opt.draw(ui.batch, st.adaEfek ? 1 : 0, ox + 367.6f, 536, 1.367f, 1.368f, 0);
        opt.draw(ui.batch, !st.adaEfek ? 1 : 0, ox + 467.6f, 536, 1.367f, 1.368f, 0);
        Anim def = g.assets.anim("ui_default_btn");
        def.draw(ui.batch, "default".equals(pausePressed) ? 1 : 0, ox + 717.6f, 478.5f, 0.518f, 0.517f, 0);
    }

    @Override
    public void resize(int width, int height) {
        ui.resize(width, height);
        layout();
    }

    /** Activity paused (home button, call...): pause the battle like the original pause key. */
    @Override
    public void pause() {
        if (!battle.xpaused && !battle.ended) battle.cekPause();
    }

    @Override
    public void dispose() {
        g.assets.releaseUi();
    }
}
