package com.tower.defense.game.sim;

/**
 * Minimal stand-in for an AS2 MovieClip living on the battle's _root display list.
 * Only the properties used by the original battle script are modelled; the union of all
 * "custom" properties (units, towers, projectiles, effects) is kept in one class, exactly like
 * the original attached ad-hoc fields to movie clips.
 */
public final class Clip {
    public enum Kind { TILE, DECOR, CASTLE, TOWER, UNIT, DEATH, PROJECTILE, EFFECT }

    public Kind kind;
    /** export name of the attached symbol, e.g. "archer_mc", "meledak_mc" */
    public String sym;
    public int depth;
    public boolean removed;

    public float x, y;
    public float xscale = 100, yscale = 100, rotation, alpha = 100;
    public boolean visible = true;

    // ---- timeline ----
    /** current outer frame (1-based), like _currentframe */
    public int frame = 1;
    public boolean playing;
    /** frame count of the timeline (outer) */
    public int totalFrames = 1;
    /** nested animation time for units ("foot") and death clips */
    public int footTime;
    public boolean footPlaying;
    /** death clips: nested length; the nested clip removes itself and _parent on its last frame */
    public int deathLength;

    // ---- behaviour ----
    public Behavior onEnterFrame;

    public interface Behavior {
        void run(Clip c);
    }

    // ---- unit fields (chara) ----
    public int jenis;          // 1 = player (jagoan), 2 = enemy (musuh)
    public int jenisSen;       // unit / tower / shot id
    public float nyawa;        // hp
    public float jarak;        // range
    public float awal, delay;  // cooldown counter / cooldown
    public float espeed;
    public int posJ, posI;
    public float awalX, awalY;
    public int ke, ke2;        // depth offset (pasKe2) / global unit index (pasKe)
    public float awalBar, akhirBar, speedBar;
    public boolean finish, masihHidup;
    public boolean gerakKanan, gerakAtas, gerakKiri, gerakBawah;
    public float xJarak;
    /** spawn bar ("muncul") visible */
    public boolean munculVisible = true;
    /** tower-slot marker: "pohon" (tree) or "tower" */
    public String jenisTag;

    // ---- projectile fields (panah) ----
    public float speed, damage;
    public String jenisPasukan;   // "orang" (unit shot) or "tower"
    public int tujuan = -1;       // target unit index (archer<tujuan>)
    public float xtujuX, xtujuY;
    /** projectile aimed at a castle; null = undefined in the original (specials) */
    public Boolean panahFinish;

    // ---- effect fields (asap / serpih) ----
    public float rand, speedY;

    // ---- renderer cache (not part of the simulation): resolved anim for (sym, frame) ----
    public Object rAnim;
    public String rSym;
    public int rFrame = -1;

    public void gotoAndStop(int f) {
        frame = Math.max(1, Math.min(f, totalFrames));
        playing = false;
    }

    public void gotoAndPlay(int f) {
        frame = Math.max(1, Math.min(f, totalFrames));
        playing = true;
    }
}
