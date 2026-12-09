package com.tower.defense.game;

import com.tower.defense.game.sim.SoundSink;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectIntMap;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Audio port of the frame-1 sound helpers. Music (backMenu, backMain) streams and loops; every
 * other linked sound is a one-shot effect. Music volume = volum1, effect volume = volum2 (0..100),
 * exactly like Sound.setVolume() on the xmusic / xsound holder clips.
 * Polyphony: the SoundPool is capped at 16 streams (AndroidLauncher) and this class allows at most
 * {@link #PER_SOUND_PER_TICK} starts of one sound and {@link #TOTAL_PER_TICK} starts in total per
 * simulation frame, so special weapons do not flood the mixer.
 */
public final class AudioManager implements SoundSink, Disposable {
    private static final int PER_SOUND_PER_TICK = 3;
    private static final int TOTAL_PER_TICK = 10;

    private final ObjectMap<String, Sound> sounds = new ObjectMap<>();
    private final ObjectMap<String, FileHandle> musicFiles = new ObjectMap<>();
    private final ObjectIntMap<String> tickCounts = new ObjectIntMap<>();
    private int tickTotal;
    private Music music;
    private String musicName;
    private final Settings settings;
    private boolean suspended;

    public AudioManager(Settings settings) {
        this.settings = settings;
        for (FileHandle f : Gdx.files.internal("audio").list()) {
            String n = f.nameWithoutExtension();
            if (n.equals("backMenu") || n.equals("backMain")) {
                musicFiles.put(n, f);
                continue;
            }
            try {
                sounds.put(n, Gdx.audio.newSound(f));
            } catch (Exception e) {
                Gdx.app.error("Audio", "cannot load " + f.name(), e);
            }
        }
    }

    /** backMenu()/backMain(): stop the current track and restart the requested one from 0, looped. */
    public void playMusic(String name) {
        if (music != null) {
            music.stop();
            music.dispose();
            music = null;
        }
        FileHandle f = musicFiles.get(name);
        if (f == null) return;
        music = Gdx.audio.newMusic(f);
        music.setLooping(true);
        music.setVolume(settings.volum1 / 100f);
        musicName = name;
        if (!suspended) music.play();
    }

    public void setMusicVolume(int v) {
        settings.volum1 = v;
        if (music != null) music.setVolume(v / 100f);
    }

    public void setSfxVolume(int v) {
        settings.volum2 = v;
    }

    /** Plays a linked sound by its linkage name (e.g. "backPanah", "klik"). */
    @Override
    public void play(String name) {
        if (suspended || settings.volum2 <= 0) return;
        Sound s = sounds.get(name);
        if (s == null) return;
        int c = tickCounts.get(name, 0);
        if (c >= PER_SOUND_PER_TICK || tickTotal >= TOTAL_PER_TICK) return;
        tickCounts.put(name, c + 1);
        tickTotal++;
        s.play(settings.volum2 / 100f);
    }

    // ---- frame-1 helper functions with their random variants ----
    @Override
    public void backMati() { play("backMati" + (MathUtils.random(4) + 1)); }
    public void backGun() { play("backGun" + (MathUtils.random(4) + 1)); }
    public void backCanon() { play("backCanon" + (MathUtils.random(2) + 1)); }
    @Override
    public void backLedak() { play("backLedak" + (MathUtils.random(6) + 1)); }
    public void backMisil() { play("backMisil" + (MathUtils.random(1) + 1)); }

    @Override
    public void backDarah() {
        int rand = MathUtils.random(5);
        if (rand == 3) play("backDarah");
        else if (rand <= 2) play("backDarah2");
    }

    /** Dispatches a sound helper by its ActionScript function name. */
    @Override
    public void call(String fn) {
        switch (fn) {
            case "backMati": backMati(); break;
            case "backGun": backGun(); break;
            case "backCanon": backCanon(); break;
            case "backLedak": backLedak(); break;
            case "backMisil": backMisil(); break;
            case "backDarah": backDarah(); break;
            default: play(fn);
        }
    }

    @Override
    public void klik() { play("klik"); }
    public void over() { play("over"); }

    /** Called once per simulation frame to reset the polyphony window. */
    @Override
    public void tick() {
        tickCounts.clear();
        tickTotal = 0;
    }

    /** App lifecycle: pause everything when the activity goes to the background. */
    public void suspend() {
        suspended = true;
        if (music != null) music.pause();
        for (Sound s : sounds.values()) s.stop();
    }

    public void resume() {
        suspended = false;
        if (music != null) music.play();
    }

    @Override
    public void dispose() {
        if (music != null) music.dispose();
        for (Sound s : sounds.values()) s.dispose();
    }
}
