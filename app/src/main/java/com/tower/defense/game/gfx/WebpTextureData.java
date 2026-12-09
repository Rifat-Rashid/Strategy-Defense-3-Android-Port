package com.tower.defense.game.gfx;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.TextureData;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.StreamUtils;

import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Managed texture data decoded from WebP (lossless atlas pages, lossy menu art) with Android's
 * BitmapFactory, which libGDX's stb_image based Pixmap cannot read. Pixels are decoded
 * un-premultiplied into an RGBA8888 Pixmap, i.e. exactly what the PNG path produced. Being managed,
 * the texture is re-decoded from the file if the GL context is lost.
 */
public final class WebpTextureData implements TextureData {
    private final FileHandle file;
    private Pixmap pixmap;
    private int width, height;

    public WebpTextureData(FileHandle file) {
        this.file = file;
    }

    /** Texture from a .webp file, or the regular libGDX path for any other format. */
    public static Texture texture(FileHandle f) {
        return isWebp(f) ? new Texture(new WebpTextureData(f)) : new Texture(f);
    }

    /** Pixmap from a .webp file (caller disposes), or the regular libGDX path. */
    public static Pixmap pixmap(FileHandle f) {
        return isWebp(f) ? decode(f) : new Pixmap(f);
    }

    static boolean isWebp(FileHandle f) {
        return f.extension().equalsIgnoreCase("webp");
    }

    static Pixmap decode(FileHandle f) {
        InputStream in = null;
        try {
            in = f.read();
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPremultiplied = false;
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            o.inScaled = false;
            Bitmap bmp = BitmapFactory.decodeStream(in, null, o);
            if (bmp == null) throw new GdxRuntimeException("cannot decode " + f);
            Pixmap p = new Pixmap(bmp.getWidth(), bmp.getHeight(), Pixmap.Format.RGBA8888);
            ByteBuffer buf = p.getPixels();
            buf.clear();
            // ARGB_8888 is stored as R,G,B,A bytes in memory: same layout as RGBA8888 pixmaps
            bmp.copyPixelsToBuffer(buf);
            buf.clear();
            bmp.recycle();
            return p;
        } finally {
            StreamUtils.closeQuietly(in);
        }
    }

    @Override
    public TextureDataType getType() {
        return TextureDataType.Pixmap;
    }

    @Override
    public boolean isPrepared() {
        return pixmap != null;
    }

    @Override
    public void prepare() {
        if (pixmap != null) throw new GdxRuntimeException("already prepared");
        long t = System.nanoTime();
        pixmap = decode(file);
        width = pixmap.getWidth();
        height = pixmap.getHeight();
        Gdx.app.debug("Assets", "decoded " + file.name() + " in " + (System.nanoTime() - t) / 1000000 + " ms");
    }

    @Override
    public Pixmap consumePixmap() {
        Pixmap p = pixmap;
        pixmap = null;
        return p;
    }

    @Override
    public boolean disposePixmap() {
        return true;
    }

    @Override
    public void consumeCustomData(int target) {
        throw new GdxRuntimeException("not custom data");
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public Pixmap.Format getFormat() {
        return Pixmap.Format.RGBA8888;
    }

    @Override
    public boolean useMipMaps() {
        return false;
    }

    @Override
    public boolean isManaged() {
        return true;
    }
}
