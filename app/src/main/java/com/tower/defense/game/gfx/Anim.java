package com.tower.defense.game.gfx;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

/**
 * A rendered SWF symbol: one or more frames, each with the Flash registration point
 * (symbol origin) expressed in pixels of the trimmed image (see reverse_engineering/tools/SwfRender.java).
 * One symbol unit = {@code zoom} pixels.
 */
public final class Anim {
    public final String name;
    public final float zoom;
    public final TextureRegion[] regions;
    /** registration point in image pixels, measured from the image's top-left corner */
    public final float[] ax, ay;

    public Anim(String name, float zoom, TextureRegion[] regions, float[] ax, float[] ay) {
        this.name = name;
        this.zoom = zoom;
        this.regions = regions;
        this.ax = ax;
        this.ay = ay;
    }

    public int size() {
        return regions.length;
    }

    /**
     * Draws a frame like a Flash clip placed at (x, y) in a y-down space.
     * The batch is expected to use a y-down projection (see {@link Gfx#yDown}).
     *
     * @param sx  x scale (1 = 100%)
     * @param sy  y scale
     * @param rot rotation in degrees, clockwise (Flash convention)
     */
    public void draw(Batch b, int frame, float x, float y, float sx, float sy, float rot) {
        if (regions.length == 0) return;
        if (frame < 0) frame = 0;
        if (frame >= regions.length) frame = regions.length - 1;
        TextureRegion r = regions[frame];
        float w = r.getRegionWidth() / zoom, h = r.getRegionHeight() / zoom;
        float ox = ax[frame] / zoom, oy = ay[frame] / zoom;
        // Regions are flipped vertically at load time, so in the y-down projection the image's top
        // row is drawn at the smallest y. Origin (ox, oy) is the registration point.
        b.draw(r, x - ox, y - oy, ox, oy, w, h, sx, sy, rot);
    }

    public float width(int frame) {
        return regions[Math.min(frame, regions.length - 1)].getRegionWidth() / zoom;
    }

    public float height(int frame) {
        return regions[Math.min(frame, regions.length - 1)].getRegionHeight() / zoom;
    }
}
