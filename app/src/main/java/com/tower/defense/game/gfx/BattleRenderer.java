package com.tower.defense.game.gfx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectSet;
import com.tower.defense.game.sim.Battle;
import com.tower.defense.game.sim.Clip;

/**
 * Draws the battle display list in depth order, exactly like the Flash player would: every clip
 * uses its symbol's registration point, position, scale and rotation.
 */
public final class BattleRenderer {
    private final Assets assets;
    private final SpriteBatch batch;
    public final OrthographicCamera cam = new OrthographicCamera();
    private final ObjectMap<String, Anim> cache = new ObjectMap<>();
    private final ObjectSet<String> missing = new ObjectSet<>();
    private final Color tmp = new Color();

    public BattleRenderer(Assets assets, SpriteBatch batch) {
        this.assets = assets;
        this.batch = batch;
    }

    private Anim anim(String name) {
        Anim a = cache.get(name);
        if (a == null) {
            if (missing.contains(name)) return null;
            a = assets.animOrNull(name);
            if (a == null) {
                missing.add(name);
                Gdx.app.error("Render", "missing anim " + name);
                return null;
            }
            cache.put(name, a);
        }
        return a;
    }

    public int frames(String name) {
        Anim a = anim(name);
        return a == null ? 0 : a.size();
    }

    /** UI viewport (uiW x 600) showing the world centred on (cx, cy); zoom = UI units per world unit */
    public void setView(float uiW, float cx, float cy, float zoom) {
        cam.setToOrtho(true, uiW, Ui.H);
        cam.zoom = 1f / zoom;
        cam.position.set(cx, cy, 0);
        cam.update();
    }

    public void render(Battle b) {
        batch.setProjectionMatrix(cam.combined);
        batch.begin();
        float left = cam.position.x - cam.viewportWidth * cam.zoom / 2f - 150, right = cam.position.x + cam.viewportWidth * cam.zoom / 2f + 150;
        for (Clip c : b.list.values()) {
            if (!c.visible || c.removed) continue;
            if (c.x < left || c.x > right) continue;
            draw(c);
        }
        batch.setColor(Color.WHITE);
        batch.end();
    }

    /** anim for (prefix + sym [+ "_" + frame]) cached on the clip so no string is built per frame */
    private Anim clipAnim(Clip c, String prefix, boolean withFrame) {
        int fk = withFrame ? c.frame : 0;
        if (c.rAnim != null && c.rSym == c.sym && c.rFrame == fk) return (Anim) c.rAnim;
        Anim a = anim(withFrame ? prefix + c.sym + "_" + c.frame : c.kind == Clip.Kind.TOWER ? prefix + c.sym.replace("_mc", "") : prefix + c.sym);
        c.rAnim = a;
        c.rSym = c.sym;
        c.rFrame = fk;
        return a;
    }

    private void draw(Clip c) {
        float sx = c.xscale / 100f, sy = c.yscale / 100f;
        Anim a;
        switch (c.kind) {
            case TILE:
                a = clipAnim(c, "t_", false);
                if (a != null) a.draw(batch, c.frame - 1, c.x, c.y, sx, sy, c.rotation);
                break;
            case DECOR:
                a = clipAnim(c, "o_", false);
                if (a != null) a.draw(batch, 0, c.x, c.y, sx, sy, c.rotation);
                break;
            case TOWER:
                a = clipAnim(c, "w_", false);
                if (a != null) a.draw(batch, 0, c.x, c.y, sx, sy, c.rotation);
                break;
            case CASTLE:
                drawCastle(c, sx, sy);
                break;
            case UNIT:
                a = clipAnim(c, "u_", true);
                if (a != null) a.draw(batch, c.footTime % a.size(), c.x, c.y, sx, sy, c.rotation);
                if (c.munculVisible) drawMuncul(c, sx);
                break;
            case DEATH:
                a = clipAnim(c, "d_", true);
                if (a != null) a.draw(batch, Math.min(c.footTime, a.size() - 1), c.x, c.y, sx, sy, c.rotation);
                break;
            case PROJECTILE:
                a = clipAnim(c, "p_", false);
                if (a != null) a.draw(batch, c.footTime % a.size(), c.x, c.y, sx, sy, c.rotation);
                break;
            case EFFECT:
                a = clipAnim(c, "e_", false);
                if (a != null) {
                    if (c.alpha < 100) batch.setColor(1, 1, 1, Math.max(0, c.alpha / 100f));
                    a.draw(batch, Math.min(c.frame - 1, a.size() - 1), c.x, c.y, sx, sy, c.rotation);
                    if (c.alpha < 100) batch.setColor(Color.WHITE);
                }
                break;
            default:
                break;
        }
    }

    /** spawn/training bar: child "muncul" at (15,-4) (player symbols) or (24,-4) (enemy symbols) */
    private void drawMuncul(Clip c, float s) {
        boolean enemy = c.jenis == 2;
        float mx = c.x + (enemy ? 24 : 15) * s, my = c.y - 4 * s;
        Anim frame = anim(enemy ? "muncul_e" : "muncul_frame");
        Anim bar = anim(enemy ? "muncul_bar_e" : "muncul_bar");
        float fill = c.akhirBar > 0 ? c.awalBar / c.akhirBar : 0;
        if (bar != null && fill > 0) bar.draw(batch, 0, mx - 20.5f * s, my, s * fill, s, 0);
        if (frame != null) frame.draw(batch, 0, mx, my, s, s, 0);
    }

    private void drawCastle(Clip c, float sx, float sy) {
        boolean player = c.sym.equals("istana1_mc");
        Anim a = anim("c_" + c.sym);
        if (a != null) a.draw(batch, c.frame - 1, c.x, c.y, sx, sy, 0);
        if (c.frame >= 15) return; // destruction sequence: the bar is part of the intact frames only
        float bx = c.x + (player ? 6f : 16.4f) * sx, by = c.y + (player ? -18.1f : 18f) * sy;
        Anim fr = anim(player ? "castlebar_p_frame" : "castlebar_e_frame");
        Anim fill = anim(player ? "castlebar_p_fill" : "castlebar_e_fill");
        float f = Math.max(0, c.awalBar);
        if (fill != null && f > 0) fill.draw(batch, 0, bx, by + 3.5f * sy, sx * f, sy, 0);
        if (fr != null) fr.draw(batch, 0, bx, by, sx, sy, 0);
    }

    /** castle "nyawa" text anchor in world coordinates */
    public float castleTextX(Clip c) {
        boolean player = c.sym.equals("istana1_mc");
        return c.x + (player ? 95.3f : -22.3f) * c.xscale / 100f;
    }

    public float castleTextY(Clip c) {
        boolean player = c.sym.equals("istana1_mc");
        return c.y + (player ? -20.9f : 15f) * c.yscale / 100f;
    }

    public Color tmp() {
        return tmp;
    }
}
