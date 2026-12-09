package com.tower.defense.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.tower.defense.game.Settings;
import com.tower.defense.game.StrategyDefenseGame;
import com.tower.defense.game.gfx.Anim;
import com.tower.defense.game.gfx.Ui;

/**
 * Root frames 91-96 and 98-101 of the SWF.
 * <p>
 * Mobile layout: the original frame is rendered without its buttons ("menu_*", the whole 800x600
 * scene fitted to the screen height, sides extended so there are no bars) and every button is drawn
 * as its own sprite ("btn_&lt;id&gt;", up/over states) at {@link #BIG} times its original size,
 * re-arranged into rows that fit the wide screen. The map-select frame (93) instead fills the screen
 * width so the map thumbnails are large, and scrolls vertically.
 * Main menu (owner's layout): backdrop lowered by {@link #MAIN_DY} so the whole castle shows under a
 * smaller title logo, with PLAY / OPTIONS / HELP / HIGH SCORES in the translucent MAIN MENU panel.
 * CREDITS and DEMO are not shown (owner's request). HIGH SCORES opens the local top-10 (the original
 * linked to an online board).
 */
public final class MenuScreen extends ScreenAdapter {
    public static final int SCORES = 200;
    /** enlargement of buttons relative to the original stage scale */
    private static final float BIG = 1.68f;
    /** main menu: backdrop shift down (UI units) so the castle sits below the logo */
    private static final float MAIN_DY = 30;
    /** main menu panel (top, width, height) */
    private static final float PANEL_T = 326, PANEL_H = 274;
    /** options: Delay New input field = the original EditText #2487 at (252.3, 276.7), bounds -2..75.85 x -2..36.8 */
    private static final float DELAY_X = 250.3f, DELAY_Y = 274.7f, DELAY_W = 77.85f, DELAY_H = 38.8f;
    /** main menu buttons (owner's selection) and their spacing; the panel is sized to fit them */
    private static final String[] MAIN_IDS = {"start", "options", "help", "scores"};
    private static final int[] MAIN_SYMBOLS = {2359, 2365, 2369, 2345};
    /** HIGH SCORES has a one-line label (tools/one_line_label.py) ~300 units wide, so a wider step */
    private static final float MAIN_STEP = 245, PANEL_W_MAX = 1080;
    private final StrategyDefenseGame g;
    private final Ui ui;
    private int frame;
    private final Array<Hot> hots = new Array<>();
    private Hot pressed;
    private int dragBar; // 1 or 2 while dragging a volume knob
    private boolean musicStarted;
    private boolean submitted;
    private String wnama = "";
    // frame 93 scrolling (stage units)
    private float scroll;
    private boolean scrolling;
    private float downSY, lastSY;
    private static final Color PRESS = new Color(1, 1, 1, 0.25f);
    private static final Color PRESS_DARK = new Color(0.2f, 0.45f, 0.9f, 0.25f); // "selected" tint of the number
    private static final Color PANEL = new Color(0, 0, 0, 0.6f);
    private static final Color FIELD = new Color(1, 1, 1, 0.9f);
    private static final Color DARK = new Color(0.1f, 0.1f, 0.1f, 1);
    private static final Color GOLD = new Color(1f, 0.85f, 0.2f, 1);
    private static final Color BAR = new Color(1, 1, 1, 0.45f);

    /** A touch target; when {@code anim} is set it is drawn as a button sprite. */
    private static final class Hot {
        final String id;
        final Rectangle r;
        Anim anim;
        float x, y, s;

        Hot(String id, float x, float y, float w, float h) {
            this.id = id;
            r = new Rectangle(x, y, w, h);
        }
    }

    public MenuScreen(StrategyDefenseGame g) {
        this.g = g;
        this.ui = g.ui;
    }

    // ---------------------------------------------------------------- layout helpers (UI units)

    /** button sprite with its registration point at (x, y) and scale s */
    private Hot button(String id, int symbol, float x, float y, float s) {
        Anim a = g.assets.anim("btn_" + symbol);
        float w = a.width(0) * s, h = a.height(0) * s;
        float left = x - a.ax[0] / a.zoom * s, top = y - a.ay[0] / a.zoom * s;
        Hot hot = new Hot(id, left, top, w, h);
        hot.anim = a;
        hot.x = x;
        hot.y = y;
        hot.s = s;
        hots.add(hot);
        return hot;
    }

    /** a row of equally spaced circle buttons (original scale 0.566, enlarged) centred on the screen */
    private void row(float top, String[] ids, int[] symbols) {
        row(top, ids, symbols, 230);
    }

    private void row(float top, String[] ids, int[] symbols, float maxStep) {
        float step = Math.min(maxStep, (ui.w - 40) / ids.length);
        float x0 = ui.w / 2f - step * (ids.length - 1) / 2f;
        for (int k = 0; k < ids.length; k++) button(ids[k], symbols[k], x0 + k * step, top, 0.566f * BIG);
    }

    /** x for "back" style buttons, parked in the extended area right of the original stage */
    private float sideX() {
        return Math.max(ui.w - 100, ui.ox + 800 - 40);
    }

    /** radio "option" clip (id 2260, scale 1.367) enlarged, at a stage position */
    private void option(String id, float sx, float sy) {
        float r = 11 * 1.367f * BIG + 6;
        hots.add(new Hot(id, ui.ox + sx - r, sy - r, 2 * r, 2 * r));
    }

    public void go(int f) {
        keypad = false;
        frame = f;
        hots.clear();
        pressed = null;
        dragBar = 0;
        scrolling = false;
        scroll = 0;
        if (!musicStarted || f >= 98 && f <= 101) {
            g.audio.playMusic("backMenu");
            musicStarted = true;
        }
        float ox = ui.ox;
        switch (f) {
            case 91:
                row(PANEL_T + 38, MAIN_IDS, MAIN_SYMBOLS, MAIN_STEP);
                break;
            case 92:
                row(330, new String[]{"easy", "normal", "hard", "extreme", "back"},
                        new int[]{2384, 2387, 2390, 2393, 2396});
                break;
            case 93: {
                // stage coordinates (frame 93 fills the screen width and scrolls)
                float[] mx = {49.9f, 299.9f, 548.9f};
                float[] my = {155.2f, 339.2f};
                for (int k = 0; k < 6; k++) hots.add(new Hot("map" + (k + 1), mx[k % 3], my[k / 3], 200, 128.1f));
                hots.add(new Hot("land1", 337.1f - 28, 103.1f - 20, 56, 40));
                hots.add(new Hot("land2", 437.1f - 28, 103.1f - 20, 56, 40));
                hots.add(new Hot("land3", 531.1f - 28, 103.1f - 20, 56, 40));
                hots.add(new Hot("back", 400 - 46, 487.3f - 4, 92, 112));
                g.jenisLand = 1;
                break;
            }
            case 94:
            case 95:
            case SCORES:
                button("back", 2396, sideX(), 395, 0.518f * BIG);
                break;
            case 96:
                option("q1", 367.6f, 413.6f);
                option("q2", 467.6f, 413.6f);
                option("q3", 567.6f, 413.6f);
                option("e1", 367.6f, 488.6f);
                option("e2", 467.6f, 488.6f);
                button("default", 2268, sideX() - 150, 395, 0.518f * BIG);
                button("back", 2396, sideX(), 395, 0.518f * BIG);
                hots.add(new Hot("delay", ox + DELAY_X - 8, DELAY_Y - 8, DELAY_W + 16, DELAY_H + 16));
                hots.add(new Hot("bar1", ox + 444.2f - 140, 102.3f - 30, 280, 60));
                hots.add(new Hot("bar2", ox + 444.2f - 140, 192.7f - 30, 280, 60));
                break;
            case 98:
            case 99:
                button("back", 2498, ox + 400, 460.8f, 2f * BIG);
                break;
            case 100:
            case 101:
                button("submit", 2518, sideX() - 40, 380, 2f * BIG);
                button("back", 2498, sideX() - 40, 500, 2f * BIG);
                hots.add(new Hot("name", ox + 180, 466, 330, 44));
                submitted = false;
                wnama = "";
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- input

    private boolean stageFrame() {
        return frame == 93;
    }

    private float tx(float sx) {
        return stageFrame() ? sx * 800f / Gdx.graphics.getWidth() : ui.ux(sx);
    }

    private float ty(float sy) {
        return stageFrame() ? sy * 800f / Gdx.graphics.getWidth() + scroll : ui.uy(sy);
    }

    private float maxScroll() {
        return Math.max(0, 600 - ui.stageViewH());
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                if (pointer > 0) return false;
                if (keypad) {
                    keyPressed = keyHit(ui.ux(sx), ui.uy(sy));
                    if (keyPressed != null) g.audio.over();
                    return true;
                }
                float x = tx(sx), y = ty(sy);
                downSY = lastSY = sy;
                scrolling = false;
                pressed = hit(x, y);
                if (pressed != null && pressed.id.startsWith("bar")) {
                    dragBar = pressed.id.equals("bar1") ? 1 : 2;
                    g.audio.klik();
                    setBar(x - ui.ox);
                } else if (pressed != null && pressed.anim != null) {
                    g.audio.over();
                }
                return true;
            }

            @Override
            public boolean touchDragged(int sx, int sy, int pointer) {
                if (pointer > 0) return false;
                if (keypad) {
                    if (keyPressed != null && !keyPressed.equals(keyHit(ui.ux(sx), ui.uy(sy)))) keyPressed = null;
                    return true;
                }
                float x = tx(sx);
                if (dragBar != 0) {
                    setBar(x - ui.ox);
                    return true;
                }
                if (stageFrame()) {
                    if (!scrolling && Math.abs(sy - downSY) > Gdx.graphics.getHeight() * 0.02f) {
                        scrolling = true;
                        pressed = null;
                    }
                    if (scrolling) {
                        scroll = MathUtils.clamp(scroll - (sy - lastSY) * 800f / Gdx.graphics.getWidth(), 0, maxScroll());
                    }
                    lastSY = sy;
                } else if (pressed != null && !pressed.r.contains(x, ty(sy))) {
                    pressed = null;
                }
                return true;
            }

            @Override
            public boolean touchUp(int sx, int sy, int pointer, int button) {
                if (pointer > 0) return false;
                if (keypad) {
                    String k = keyHit(ui.ux(sx), ui.uy(sy));
                    if (k != null && k.equals(keyPressed)) pressKey(k);
                    else if (k == null && keyPressed == null && !keyPanel.contains(ui.ux(sx), ui.uy(sy))) closeKeypad();
                    keyPressed = null;
                    return true;
                }
                float x = tx(sx), y = ty(sy);
                if (dragBar != 0) {
                    dragBar = 0;
                    pressed = null;
                    g.settings.save();
                    return true;
                }
                Hot h = hit(x, y);
                if (!scrolling && h != null && h == pressed) activate(h.id);
                scrolling = false;
                pressed = null;
                return true;
            }

            @Override
            public boolean keyDown(int keycode) {
                if (keypad && (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE)) {
                    closeKeypad();
                    return true;
                }
                if (keypad && keycode >= Input.Keys.NUM_0 && keycode <= Input.Keys.NUM_9) {
                    pressKey(String.valueOf(keycode - Input.Keys.NUM_0));
                    return true;
                }
                if (keypad && keycode == Input.Keys.ENTER) {
                    pressKey("OK");
                    return true;
                }
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
                    if (frame == 91) Gdx.app.exit();
                    else activate("back");
                    return true;
                }
                return false;
            }
        });
    }

    private Hot hit(float x, float y) {
        for (Hot h : hots) if (h.r.contains(x, y)) return h;
        return null;
    }

    /** bar_mc._x in [-115, 115]; volume = int(0.43478 * (x + 115)) */
    private void setBar(float stageX) {
        float bx = MathUtils.clamp(stageX - 444.2f, -115, 115);
        int v = (int) (0.43478260869565216 * (bx + 115));
        if (dragBar == 1) g.audio.setMusicVolume(v);
        else g.audio.setSfxVolume(v);
    }

    private static float knobX(int vol) {
        return (float) Math.ceil(vol / 0.43478260869565216 - 115);
    }

    private void activate(String id) {
        Settings st = g.settings;
        if (!id.startsWith("bar")) g.audio.klik();
        switch (frame) {
            case 91:
                switch (id) {
                    case "start":
                        g.demo = false;
                        st.delaytime = Settings.validDelay(st.delaytime);
                        go(92);
                        break;
                    case "options": go(96); break;
                    case "help": go(94); break;
                    case "scores": go(SCORES); break;
                    default: break;
                }
                break;
            case 92:
                if (id.equals("back")) go(91);
                else {
                    g.xlevel = id;
                    go(93);
                }
                break;
            case 93:
                if (id.equals("back")) go(92);
                else if (id.startsWith("land")) g.jenisLand = id.charAt(4) - '0';
                else if (id.startsWith("map")) {
                    g.jenisMaping = id.charAt(3) - '0';
                    g.startBattle();
                }
                break;
            case 96:
                switch (id) {
                    case "q1": st.jenisQua = 1; break;
                    case "q2": st.jenisQua = 2; break;
                    case "q3": st.jenisQua = 3; break;
                    case "e1": st.adaEfek = true; break;
                    case "e2": st.adaEfek = false; break;
                    case "default":
                        g.audio.setMusicVolume(100);
                        g.audio.setSfxVolume(75);
                        st.delaytime = 60;
                        st.jenisQua = 3;
                        st.adaEfek = true;
                        break;
                    case "delay":
                        openKeypad();
                        break;
                    case "back":
                        st.delaytime = Settings.validDelay(st.delaytime);
                        st.save();
                        go(91);
                        break;
                    default: break;
                }
                st.save();
                break;
            case 100:
            case 101:
                if (id.equals("back")) go(91);
                else if (id.equals("name") && !submitted) {
                    Gdx.input.getTextInput(new Input.TextInputListener() {
                        @Override
                        public void input(String text) {
                            Gdx.app.postRunnable(() -> wnama = text.length() > 20 ? text.substring(0, 20) : text);
                        }

                        @Override
                        public void canceled() {
                        }
                    }, "YOUR NAME", wnama, "");
                } else if (id.equals("submit") && !submitted) {
                    submitted = true;
                    st.addScore(wnama, g.xlevel.toUpperCase(), g.lastScore, g.data.maps[g.jenisMaping].name);
                }
                break;
            default:
                if (id.equals("back")) go(91);
                break;
        }
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void render(float delta) {
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        g.assets.applyQuality(g.settings.jenisQua); // Flash _quality is global
        if (stageFrame()) {
            renderMapSelect();
            return;
        }
        ui.begin();
        String bg = frame == SCORES ? "menu_91" : "menu_" + frame;
        ui.drawStageImage(bg, frame == 91 || frame == SCORES ? MAIN_DY : 0);
        if (frame == 91) drawMainTitle();
        float ox = ui.ox;
        switch (frame) {
            case 96:
                drawOptions(ox);
                break;
            case 100:
            case 101:
                ui.text("FINAL SCORE: " + g.lastScore, ox + 126, 420, 30, Color.WHITE, Align.left);
                ui.rect(ox + 180, 466, 330, 44, FIELD);
                ui.text(wnama.isEmpty() && !submitted ? "TAP TO ENTER YOUR NAME" : wnama, ox + 190, 474, 24,
                        wnama.isEmpty() ? Color.GRAY : DARK, Align.left);
                if (submitted) ui.text("SCORE SAVED", ox + 520, 474, 24, GOLD, Align.left);
                break;
            case SCORES:
                drawScores(ox);
                break;
            default:
                break;
        }
        for (Hot h : hots) {
            if (h.anim == null) continue;
            h.anim.draw(ui.batch, h == pressed ? 1 : 0, h.x, h.y, h.s, h.s, 0);
        }
        if (keypad) drawKeypad();
        ui.end();
    }

    /** Draws an atlas piece so its image's top-left lands at (left, top). */
    private void drawAt(String name, float left, float top, float sx, float sy) {
        Anim a = g.assets.anim(name);
        a.draw(ui.batch, 0, left + a.ax[0] / a.zoom * sx, top + a.ay[0] / a.zoom * sy, sx, sy, 0);
    }

    private void drawMainTitle() {
        float cx = ui.w / 2f;
        Anim logo = g.assets.anim("title_logo");
        float ls = 0.58f;
        drawAt("title_logo", cx - logo.width(0) * ls / 2f, 2, ls, ls);
        Anim copy = g.assets.anim("title_copy");
        drawAt("title_copy", ui.w - copy.width(0) * 0.8f - 12, 8, 0.8f, 0.8f);
        Anim panel = g.assets.anim("title_panel");
        float pw = Math.min(PANEL_W_MAX, ui.w - 10);
        drawAt("title_panel", cx - pw / 2f, PANEL_T, pw / panel.width(0), PANEL_H / panel.height(0));
        Anim head = g.assets.anim("title_mainmenu");
        drawAt("title_mainmenu", cx - head.width(0) * 1.1f / 2f, PANEL_T + 4, 1.1f, 1.1f);
    }

    private void renderMapSelect() {
        ui.beginStage(scroll);
        ui.drawStageImageFull("menu_93#" + (g.jenisLand - 1));
        ui.text("LEVEL: " + g.xlevel.toUpperCase(), 243, 55, 24, Color.WHITE, Align.left);
        for (int k = 1; k <= 3; k++) drawOption(k == 1 ? 337.1f : k == 2 ? 437.1f : 531.1f, 103.1f, g.jenisLand == k, 1.367f);
        if (pressed != null) ui.rect(pressed.r.x, pressed.r.y, pressed.r.width, pressed.r.height, PRESS);
        float mx = maxScroll();
        if (mx > 0) {
            float vh = ui.stageViewH();
            float h = vh * vh / 600f;
            ui.rect(792, scroll + (vh - h) * (scroll / mx), 5, h, BAR);
        }
        ui.end();
    }

    private void drawOption(float x, float y, boolean on, float s) {
        Anim a = g.assets.anim("ui_option");
        a.draw(ui.batch, on ? 1 : 0, x, y, s, s, 0);
    }

    private void drawOptions(float ox) {
        Settings st = g.settings;
        Anim track = g.assets.anim("ui_slider_track");
        Anim knob = g.assets.anim("ui_slider_knob");
        float[] by = {102.3f, 192.7f};
        int[] vols = {st.volum1, st.volum2};
        for (int k = 0; k < 2; k++) {
            track.draw(ui.batch, 0, ox + 444.2f, by[k], 1, 1, 0);
            knob.draw(ui.batch, 0, ox + 444.2f + knobX(vols[k]), by[k], BIG, BIG, 0);
            ui.text(vols[k] + " %", ox + 605, by[k] - 14, 26, Color.WHITE, Align.left);
        }
        ui.rect(ox + DELAY_X, DELAY_Y, DELAY_W, DELAY_H, FIELD);
        ui.text(String.valueOf(st.delaytime), ox + DELAY_X + DELAY_W / 2f, DELAY_Y + 5, 28, DARK, Align.center);
        float s = 1.367f * BIG;
        drawOption(ox + 367.6f, 413.6f, st.jenisQua == 1, s);
        drawOption(ox + 467.6f, 413.6f, st.jenisQua == 2, s);
        drawOption(ox + 567.6f, 413.6f, st.jenisQua == 3, s);
        drawOption(ox + 367.6f, 488.6f, st.adaEfek, s);
        drawOption(ox + 467.6f, 488.6f, !st.adaEfek, s);
    }

    // ---------------------------------------------------------------- Delay New keypad
    // Replaces the original's text field (EditText #2487) with an in-game number pad in the game's style:
    // MAIN MENU panel, the stencil "DELAY NEW" label from the SWF (shape #2489), the Options number box and
    // pause-menu style keys. Like the original field, the value is validated (10-180, else 60) on BACK.

    private static final String[] KEYS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "DEL", "0", "OK"};
    private static final Color KEY = new Color(0.16f, 0.16f, 0.16f, 0.95f);
    private static final Color KEY_BORDER = new Color(0.85f, 0.85f, 0.85f, 1f);
    private static final Color DIM = new Color(0, 0, 0, 0.7f);
    private static final Color WARN = new Color(1f, 0.45f, 0.35f, 1f);
    private boolean keypad, keyFresh;
    private String keyEntry = "", keyPressed;
    private final Rectangle keyPanel = new Rectangle(), keyField = new Rectangle(), keyCancel = new Rectangle();
    private final Rectangle[] keyRects = new Rectangle[KEYS.length];

    private void openKeypad() {
        keypad = true;
        keyFresh = true; // the first digit replaces the current value
        keyEntry = String.valueOf(g.settings.delaytime);
        keyPressed = null;
        pressed = null;
        float cx = ui.w / 2f, kw = 120, kh = 58, gap = 12;
        keyPanel.set(cx - 230, 36, 460, 548);
        keyField.set(cx - 100, 160, 200, 58);
        float x0 = cx - (3 * kw + 2 * gap) / 2f, y0 = 232;
        for (int k = 0; k < KEYS.length; k++) {
            if (keyRects[k] == null) keyRects[k] = new Rectangle();
            keyRects[k].set(x0 + (k % 3) * (kw + gap), y0 + (k / 3) * (kh + gap), kw, kh);
        }
        keyCancel.set(x0, y0 + 4 * (kh + gap), 3 * kw + 2 * gap, kh - 6);
    }

    private void closeKeypad() {
        keypad = false;
        keyPressed = null;
        g.audio.klik();
    }

    private String keyHit(float x, float y) {
        for (int k = 0; k < KEYS.length; k++) if (keyRects[k].contains(x, y)) return KEYS[k];
        if (keyCancel.contains(x, y)) return "CANCEL";
        return null;
    }

    private static boolean validEntry(String e) {
        if (e.isEmpty()) return false;
        int v = Integer.parseInt(e);
        return v >= 10 && v <= 180;
    }

    private void pressKey(String k) {
        g.audio.klik();
        switch (k) {
            case "CANCEL":
                closeKeypad();
                break;
            case "DEL":
                keyFresh = false;
                if (!keyEntry.isEmpty()) keyEntry = keyEntry.substring(0, keyEntry.length() - 1);
                break;
            case "OK":
                if (!validEntry(keyEntry)) break;
                g.settings.delaytime = Integer.parseInt(keyEntry);
                g.settings.save();
                keypad = false;
                break;
            default:
                if (keyFresh) keyEntry = "";
                keyFresh = false;
                if (keyEntry.length() < 3 && !(keyEntry.isEmpty() && k.equals("0"))) keyEntry += k;
                break;
        }
    }

    private void drawKeypad() {
        float cx = ui.w / 2f;
        ui.rect(0, 0, ui.w, Ui.H, DIM);
        Anim panel = g.assets.anim("title_panel");
        float psx = keyPanel.width / panel.width(0), psy = keyPanel.height / panel.height(0);
        // the panel art is translucent: draw it twice so the screen behind does not show through the keys
        drawAt("title_panel", keyPanel.x, keyPanel.y, psx, psy);
        drawAt("title_panel", keyPanel.x, keyPanel.y, psx, psy);
        Anim title = g.assets.anim("dlg_delay_title");
        float ts = 1.5f;
        drawAt("dlg_delay_title", cx - title.width(0) * ts / 2f, 50, ts, ts);
        boolean ok = validEntry(keyEntry);
        ui.text(keyEntry.isEmpty() || ok ? "10 - 180 SECONDS" : "ENTER 10 - 180", cx, 128, 20,
                keyEntry.isEmpty() || ok ? Color.WHITE : WARN, Align.center);
        ui.rect(keyField.x, keyField.y, keyField.width, keyField.height, FIELD);
        if (keyFresh) ui.rect(keyField.x + 4, keyField.y + 4, keyField.width - 8, keyField.height - 8, PRESS_DARK);
        ui.text(keyEntry, cx, keyField.y + 6, 42, DARK, Align.center);
        for (int k = 0; k < KEYS.length; k++) drawKey(KEYS[k], keyRects[k], k == 11 && !ok);
        drawKey("CANCEL", keyCancel, false);
    }

    private void drawKey(String label, Rectangle r, boolean disabled) {
        ui.button(r, KEY, KEY_BORDER);
        float size = label.length() > 1 ? 26 : 34;
        ui.text(label, r.x + r.width / 2f, r.y + (r.height - size) / 2f - 2, size, disabled ? Color.GRAY : Color.WHITE, Align.center);
        if (label.equals(keyPressed)) ui.rect(r.x, r.y, r.width, r.height, PRESS);
    }

    /** Local top-10: main-menu backdrop, logo, and the list in a MAIN MENU style panel. */
    private void drawScores(float ox) {
        float cx = ui.w / 2f;
        Anim logo = g.assets.anim("title_logo");
        float ls = 0.58f;
        drawAt("title_logo", cx - logo.width(0) * ls / 2f, 2, ls, ls);
        Anim panel = g.assets.anim("title_panel");
        float pw = 820, pt = 170, ph = 425;
        drawAt("title_panel", cx - pw / 2f, pt, pw / panel.width(0), ph / panel.height(0));
        ui.text("HIGH SCORES", cx, pt + 10, 40, GOLD, Align.center);
        float l = cx - pw / 2f;
        ui.text("NAME", l + 80, pt + 62, 20, Color.LIGHT_GRAY, Align.left);
        ui.text("LEVEL", l + 380, pt + 62, 20, Color.LIGHT_GRAY, Align.left);
        ui.text("MAP", l + 530, pt + 62, 20, Color.LIGHT_GRAY, Align.left);
        ui.text("SCORE", l + pw - 40, pt + 62, 20, Color.LIGHT_GRAY, Align.right);
        Array<Settings.Score> s = g.settings.scores;
        if (s.size == 0) ui.text("NO SCORES YET", cx, pt + 190, 30, Color.WHITE, Align.center);
        for (int i = 0; i < s.size && i < 10; i++) {
            Settings.Score sc = s.get(i);
            float y = pt + 92 + i * 32;
            ui.text((i + 1) + ".", l + 70, y, 24, Color.WHITE, Align.right);
            ui.text(sc.name, l + 80, y, 24, Color.WHITE, Align.left);
            ui.text(sc.level, l + 380, y, 24, Color.WHITE, Align.left);
            ui.text(sc.map, l + 530, y, 24, Color.WHITE, Align.left);
            ui.text(String.valueOf(sc.score), l + pw - 40, y, 24, GOLD, Align.right);
        }
    }

    @Override
    public void resize(int width, int height) {
        ui.resize(width, height);
        go(frame);
    }
}
