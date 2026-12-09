package com.tower.defense.game.gfx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Loads the packed sprite atlas (rendered from the original SWF), the anchor manifest
 * (data/sprites.json), full-screen menu art and the HUD font.
 */
public final class Assets implements Disposable {
    public final TextureAtlas atlas;
    private final ObjectMap<String, Anim> anims = new ObjectMap<>();
    private final ObjectMap<String, String> uiFiles = new ObjectMap<>();
    private final ObjectMap<String, float[]> uiAnchors = new ObjectMap<>();
    private final ObjectMap<String, TextureRegion> uiCache = new ObjectMap<>();
    private final ObjectMap<String, TextureRegion> uiBlurCache = new ObjectMap<>();
    private final ObjectMap<Integer, BitmapFont> fonts = new ObjectMap<>();
    private FreeTypeFontGenerator hudGen;
    public final TextureRegion white;
    private final Texture whiteTex;

    public Assets() {
        long t0 = System.nanoTime();
        FileHandle atlasFile = Gdx.files.internal("atlas/game.atlas");
        TextureAtlas.TextureAtlasData data = new TextureAtlas.TextureAtlasData(atlasFile, atlasFile.parent(), false);
        // pages are lossless WebP (see tools/pack_assets.py); decode them via Android's BitmapFactory
        for (TextureAtlas.TextureAtlasData.Page page : data.getPages()) {
            if (WebpTextureData.isWebp(page.textureFile)) {
                page.texture = new Texture(new WebpTextureData(page.textureFile));
                page.texture.setFilter(page.minFilter, page.magFilter);
                page.texture.setWrap(page.uWrap, page.vWrap);
            }
        }
        atlas = new TextureAtlas(data);
        Gdx.app.log("Assets", "atlas loaded in " + (System.nanoTime() - t0) / 1000000 + " ms");
        JsonValue root = new JsonReader().parse(Gdx.files.internal("data/sprites.json"));
        for (JsonValue a = root.child; a != null; a = a.next) {
            JsonValue frames = a.get("frames");
            float zoom = a.getFloat("zoom");
            if (frames.child != null && frames.child.has("file")) {
                JsonValue f = frames.child;
                uiFiles.put(a.name, f.getString("file"));
                uiAnchors.put(a.name, new float[]{f.getFloat("ax"), f.getFloat("ay"), zoom, f.getFloat("w"), f.getFloat("h")});
                // multi-frame UI images (menu_93 landscapes) are addressed as name#index
                int idx = 0;
                for (JsonValue g = frames.child; g != null; g = g.next, idx++) {
                    uiFiles.put(a.name + "#" + idx, g.getString("file"));
                    uiAnchors.put(a.name + "#" + idx, new float[]{g.getFloat("ax"), g.getFloat("ay"), zoom, g.getFloat("w"), g.getFloat("h")});
                }
                continue;
            }
            int n = frames.size;
            TextureRegion[] regs = new TextureRegion[n];
            float[] ax = new float[n], ay = new float[n];
            int i = 0;
            for (JsonValue f = frames.child; f != null; f = f.next, i++) {
                TextureAtlas.AtlasRegion r = atlas.findRegion(f.getString("r"));
                if (r == null) throw new IllegalStateException("missing region " + f.getString("r"));
                TextureRegion tr = new TextureRegion(r);
                tr.flip(false, true);
                regs[i] = tr;
                ax[i] = f.getFloat("ax");
                ay[i] = f.getFloat("ay");
            }
            anims.put(a.name, new Anim(a.name, zoom, regs, ax, ay));
        }
        Pixmap p = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
        p.setColor(Color.WHITE);
        p.fill();
        whiteTex = new Texture(p);
        p.dispose();
        white = new TextureRegion(whiteTex, 1, 1, 2, 2);
        hudGen = new FreeTypeFontGenerator(Gdx.files.internal("fonts/hud.ttf"));
    }

    private int appliedQuality = -1;

    /**
     * Graphic quality option (jenisQua 1 LOW / 2 MEDIUM / 3 HIGH). Flash's LOW _quality disables bitmap
     * smoothing; the art here is pre-rendered anti-aliased, so LOW maps to nearest-neighbour sampling of the
     * game atlas and MEDIUM/HIGH to linear (INFERRED mapping, see docs/FIDELITY_REPORT.md).
     */
    public void applyQuality(int jenisQua) {
        if (jenisQua == appliedQuality) return;
        appliedQuality = jenisQua;
        Texture.TextureFilter f = jenisQua <= 1 ? Texture.TextureFilter.Nearest : Texture.TextureFilter.Linear;
        for (Texture t : atlas.getTextures()) t.setFilter(f, f);
    }

    public Anim anim(String name) {
        Anim a = anims.get(name);
        if (a == null) throw new IllegalArgumentException("no anim " + name);
        return a;
    }

    public Anim animOrNull(String name) {
        return anims.get(name);
    }

    /** Full-screen menu art (800x600 stage rendered at 1.8x), loaded on demand. */
    public TextureRegion ui(String key) {
        TextureRegion r = uiCache.get(key);
        if (r == null) {
            String file = uiFiles.get(key);
            if (file == null) throw new IllegalArgumentException("no ui image " + key);
            Texture t = WebpTextureData.texture(Gdx.files.internal(file));
            t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            r = new TextureRegion(t);
            r.flip(false, true);
            uiCache.put(key, r);
        }
        return r;
    }

    public float[] uiAnchor(String key) {
        return uiAnchors.get(key);
    }

    /** Low-resolution copy of a menu image; drawn stretched it gives a soft blurred side fill. */
    public TextureRegion uiBlur(String key) {
        TextureRegion r = uiBlurCache.get(key);
        if (r == null) {
            Pixmap src = WebpTextureData.pixmap(Gdx.files.internal(uiFiles.get(key)));
            Pixmap small = new Pixmap(40, 30, Pixmap.Format.RGBA8888);
            small.setFilter(Pixmap.Filter.BiLinear);
            small.drawPixmap(src, 0, 0, src.getWidth(), src.getHeight(), 0, 0, 40, 30);
            Texture t = new Texture(small);
            t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            src.dispose();
            small.dispose();
            r = new TextureRegion(t);
            r.flip(false, true);
            uiBlurCache.put(key, r);
        }
        return r;
    }

    /** Unloads per-screen menu textures to keep memory low. */
    public void releaseUi() {
        for (TextureRegion r : uiCache.values()) r.getTexture().dispose();
        for (TextureRegion r : uiBlurCache.values()) r.getTexture().dispose();
        uiCache.clear();
        uiBlurCache.clear();
    }

    /** HUD font (the SWF's embedded Trebuchet MS) at a pixel size, y-down. */
    public BitmapFont font(int px) {
        BitmapFont f = fonts.get(px);
        if (f == null) {
            FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
            p.size = px;
            p.flip = true;
            p.minFilter = Texture.TextureFilter.Linear;
            p.magFilter = Texture.TextureFilter.Linear;
            p.borderWidth = Math.max(1f, px / 14f);
            p.borderColor = new Color(0, 0, 0, 0.85f);
            p.characters = FreeTypeFontGenerator.DEFAULT_CHARS;
            f = hudGen.generateFont(p);
            f.setUseIntegerPositions(false);
            fonts.put(px, f);
        }
        return f;
    }

    @Override
    public void dispose() {
        releaseUi();
        atlas.dispose();
        for (BitmapFont f : fonts.values()) f.dispose();
        hudGen.dispose();
        whiteTex.dispose();
    }
}
