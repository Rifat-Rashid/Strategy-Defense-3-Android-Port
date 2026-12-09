package com.tower.defense.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.tower.defense.game.gfx.Assets;
import com.tower.defense.game.gfx.Ui;
import com.tower.defense.game.screens.BattleScreen;
import com.tower.defense.game.screens.MenuScreen;
import com.tower.defense.game.sim.GameData;

/**
 * Strategy Defense 3 - native libGDX port of the original Flash game.
 * Root timeline frames 91..101 map to {@link MenuScreen} states; frame 97 (the battle) is
 * {@link BattleScreen}.
 */
public class StrategyDefenseGame extends Game {
    public Assets assets;
    public Settings settings;
    public AudioManager audio;
    public GameData data;
    public SpriteBatch batch;
    public Ui ui;
    private MenuScreen menu;

    // values carried between root frames (globals of the original)
    public String xlevel = "easy";
    public int jenisLand = 1;
    public int jenisMaping = 1;
    public boolean demo;
    public int lastScore;

    @Override
    public void create() {
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        settings = new Settings();
        assets = new Assets();
        data = new GameData();
        audio = new AudioManager(settings);
        batch = new SpriteBatch(4000);
        ui = new Ui(batch, assets);
        menu = new MenuScreen(this);
        showMenu(91);
    }

    /** gotoAndStop(frame) for the menu frames */
    public void showMenu(int frame) {
        Screen old = getScreen();
        menu.go(frame);
        setScreen(menu);
        if (old instanceof BattleScreen) old.dispose();
    }

    /** gotoAndStop(97) */
    public void startBattle() {
        assets.releaseUi();
        setScreen(new BattleScreen(this));
    }

    @Override
    public void resize(int width, int height) {
        if (ui != null) ui.resize(width, height);
        super.resize(width, height);
    }

    @Override
    public void pause() {
        if (audio != null) audio.suspend();
        if (settings != null) settings.save();
        super.pause();
    }

    @Override
    public void resume() {
        if (audio != null) audio.resume();
        super.resume();
    }

    @Override
    public void dispose() {
        if (getScreen() != null) getScreen().dispose();
        if (audio != null) audio.dispose();
        if (assets != null) assets.dispose();
        if (batch != null) batch.dispose();
    }
}
