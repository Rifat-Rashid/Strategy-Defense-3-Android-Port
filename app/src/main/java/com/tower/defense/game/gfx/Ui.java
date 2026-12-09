package com.tower.defense.game.gfx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Align;

/**
 * Virtual UI space: height is always 600 (the SWF stage height), width follows the device aspect
 * ratio, so the game fills the whole screen with no stretching. The original 800x600 stage is centred
 * horizontally at x = {@link #ox}; wider screens get extra room at the sides.
 *
 * <p>The game area is limited to aspect ratios between {@link #MIN_ASPECT} (the original 4:3 stage) and
 * {@link #MAX_ASPECT} (the width of the widened menu art). Outside that range, e.g. a tablet in
 * portrait or a free-form window (Android 16+ ignores the landscape lock on large screens), the area is
 * centred with black bars. Screen code must use {@link #screenW()}, {@link #screenH()}, {@link #ux},
 * {@link #uy} and {@link #beginFrame} instead of the raw back-buffer size.
 */
public final class Ui {
    public static final float H = 600;
    /** narrowest game area: the original 800x600 stage */
    public static final float MIN_ASPECT = 800f / 600f;
    /** widest game area: the widened menu backgrounds are 1520 stage units wide */
    public static final float MAX_ASPECT = 1520f / 600f;
    public float w;
    /** x of the original stage's left edge in UI space */
    public float ox;
    /** screen pixels per UI unit */
    public float px;
    /** game area in screen pixels: left, top (from the top edge, like input), width, height */
    private int areaX, areaTop, areaW, areaH;
    /** full back-buffer size */
    private int fullW, fullH;
    public final OrthographicCamera cam = new OrthographicCamera();
    public final SpriteBatch batch;
    public final Assets assets;
    private final GlyphLayout layout = new GlyphLayout();

    public Ui(SpriteBatch batch, Assets assets) {
        this.batch = batch;
        this.assets = assets;
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    public void resize(int sw, int sh) {
        if (sh <= 0 || sw <= 0) return;
        fullW = sw;
        fullH = sh;
        float aspect = (float) sw / sh;
        if (aspect < MIN_ASPECT) {          // too tall: bars above and below
            areaW = sw;
            areaH = Math.round(sw / MIN_ASPECT);
        } else if (aspect > MAX_ASPECT) {   // too wide: bars left and right
            areaH = sh;
            areaW = Math.round(sh * MAX_ASPECT);
        } else {
            areaW = sw;
            areaH = sh;
        }
        areaX = (sw - areaW) / 2;
        areaTop = (sh - areaH) / 2;
        px = areaH / H;
        w = areaW / px;
        ox = (w - 800) / 2f;
        cam.setToOrtho(true, w, H);
        cam.update();
    }

    /** Width of the game area in screen pixels. */
    public int screenW() {
        return areaW;
    }

    /** Height of the game area in screen pixels. */
    public int screenH() {
        return areaH;
    }

    /** True when the game area does not cover the whole screen. */
    public boolean boxed() {
        return areaW != fullW || areaH != fullH;
    }

    /**
     * Starts a frame: clears the bars (if any) to black, clears the game area to the given colour and
     * restricts drawing to the game area.
     */
    public void beginFrame(float r, float g, float b) {
        int glY = fullH - areaTop - areaH;
        if (boxed()) {
            Gdx.gl.glViewport(0, 0, fullW, fullH);
            Gdx.gl.glClearColor(0, 0, 0, 1);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
            Gdx.gl.glScissor(areaX, glY, areaW, areaH);
        }
        Gdx.gl.glClearColor(r, g, b, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        if (boxed()) Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glViewport(areaX, glY, areaW, areaH);
    }

    public void begin() {
        batch.setProjectionMatrix(cam.combined);
        batch.setColor(Color.WHITE);
        batch.begin();
    }

    public void end() {
        batch.end();
        if (stageMode) {
            stageMode = false;
            px = savedPx;
        }
    }

    // ---- full-width "stage" mode used by the menus ----
    private final OrthographicCamera stageCam = new OrthographicCamera();
    private boolean stageMode;
    private float savedPx;

    /** stage units (800 wide) per screen... scale of the 800x600 stage when it fills the screen width */
    public float stageScale() {
        return areaW / 800f / px;
    }

    /** visible stage height (in stage units) when the stage fills the screen width */
    public float stageViewH() {
        return 800f * areaH / areaW;
    }

    /**
     * Begins drawing in original stage coordinates (0..800 x 0..600), scaled so the stage fills
     * the whole screen width; {@code scroll} is the stage y shown at the top of the screen.
     */
    public void beginStage(float scroll) {
        float vh = stageViewH();
        stageCam.setToOrtho(true, 800, vh);
        stageCam.position.set(400, scroll + vh / 2f, 0);
        stageCam.update();
        savedPx = px;
        px = areaW / 800f;
        stageMode = true;
        batch.setProjectionMatrix(stageCam.combined);
        batch.setColor(Color.WHITE);
        batch.begin();
    }

    /** Draws an 800x600 menu image at the stage origin (stage mode). */
    public void drawStageImageFull(String key) {
        TextureRegion r = assets.ui(key);
        float[] a = assets.uiAnchor(key);
        float zoom = a[2];
        batch.draw(r, -a[0] / zoom, -a[1] / zoom, a[3] / zoom, a[4] / zoom);
    }

    /** screen pixel x (input coordinates) -> UI x */
    public float ux(float sx) {
        return (sx - areaX) / px;
    }

    /** screen pixel y (input coordinates, from the top) -> UI y */
    public float uy(float sy) {
        return (sy - areaTop) / px;
    }

    /** screen pixel x -> x relative to the game area's left edge, in screen pixels */
    public float areaX(float sx) {
        return sx - areaX;
    }

    /** screen pixel y -> y relative to the game area's top edge, in screen pixels */
    public float areaY(float sy) {
        return sy - areaTop;
    }

    /**
     * Draws an 800x600 menu image with the stage centred; the side areas on wide screens are filled
     * with a blurred, enlarged copy of the same art so there are no black bars.
     */
    public void drawStageImage(String key) {
        drawStageImage(key, 0);
    }

    /**
     * Draws a full-frame menu image with the stage origin at (ox, dy). Menu images are rendered
     * wider than the stage (sides extended); a blurred backdrop is only used if the screen is
     * wider still.
     */
    public void drawStageImage(String key, float dy) {
        TextureRegion r = assets.ui(key);
        float[] a = assets.uiAnchor(key);
        float zoom = a[2];
        // anchor = stage origin in image pixels
        float left = ox - a[0] / zoom, iw = a[3] / zoom;
        if (left > 0.5f || left + iw < w - 0.5f) {
            float bw = w, bh = w * 0.75f;
            batch.setColor(0.55f, 0.55f, 0.55f, 1f);
            batch.draw(assets.uiBlur(key), 0, (H - bh) / 2f, bw, bh);
            batch.setColor(Color.WHITE);
        }
        batch.draw(r, left, dy - a[1] / zoom, iw, a[4] / zoom);
    }

    public void rect(float x, float y, float w, float h, Color c) {
        batch.setColor(c);
        batch.draw(assets.white, x, y, w, h);
        batch.setColor(Color.WHITE);
    }

    /** Rounded button background drawn from the white pixel. */
    public void button(Rectangle r, Color fill, Color border) {
        float b = 3;
        rect(r.x, r.y, r.width, r.height, border);
        rect(r.x + b, r.y + b, r.width - 2 * b, r.height - 2 * b, fill);
    }

    /** Draws text with an em size of {@code size} units of the current camera. */
    public void text(String s, float x, float y, float size, Color color, int align) {
        BitmapFont f = font(size);
        f.setColor(color);
        layout.setText(f, s);
        float tx = x;
        if ((align & Align.center) != 0 && (align & (Align.left | Align.right)) == 0) tx = x - layout.width / 2f;
        else if ((align & Align.right) != 0) tx = x - layout.width;
        f.draw(batch, layout, tx, y);
        f.setColor(Color.WHITE);
    }

    public float textWidth(String s, float size) {
        BitmapFont f = font(size);
        layout.setText(f, s);
        return layout.width;
    }

    private BitmapFont font(float size) {
        int pixels = Math.max(8, Math.round(size * px));
        // quantise to limit the number of generated fonts
        pixels = pixels < 40 ? (pixels + 1) / 2 * 2 : (pixels + 3) / 4 * 4;
        BitmapFont f = assets.font(pixels);
        f.getData().setScale(size / pixels);
        return f;
    }
}
