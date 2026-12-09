package com.tower.defense.game.sim;

/**
 * The sounds the battle simulation triggers. {@link com.tower.defense.game.AudioManager} plays them;
 * tests use a recording or silent implementation so the simulation runs without libGDX audio.
 * Names follow the original sound functions in frame_1/DoAction.as.
 */
public interface SoundSink {
    /** Play a sound by its linkage name, e.g. "backBangun". */
    void play(String name);

    /** Call one of the original sound functions by name, e.g. "backGun" (see the sounds in abilities.json). */
    void call(String function);

    /** Button click. */
    void klik();

    /** Called once per simulation step (sound throttling bookkeeping). */
    void tick();

    /** Random explosion sound. */
    void backLedak();

    /** Random blood/hit sound. */
    void backDarah();

    /** Random death scream. */
    void backMati();

    /** Plays nothing. */
    SoundSink SILENT = new SoundSink() {
        @Override public void play(String name) { }
        @Override public void call(String function) { }
        @Override public void klik() { }
        @Override public void tick() { }
        @Override public void backLedak() { }
        @Override public void backDarah() { }
        @Override public void backMati() { }
    };
}
