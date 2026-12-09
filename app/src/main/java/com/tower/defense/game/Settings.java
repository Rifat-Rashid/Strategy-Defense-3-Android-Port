package com.tower.defense.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.utils.Array;

/**
 * Persistent options. Defaults are the original frame-1 values:
 * volum1 (music) = 100, volum2 (sfx) = 70, delaytime = 60, _quality BEST (jenisQua 3), adaEfek = true.
 */
public final class Settings {
    private final Preferences p;
    public int volum1, volum2, delaytime, jenisQua;
    public boolean adaEfek;

    public static final class Score {
        public final String name, level, map;
        public final int score;
        public final long time;

        Score(String name, String level, int score, String map, long time) {
            this.name = name;
            this.level = level;
            this.score = score;
            this.map = map;
            this.time = time;
        }
    }

    public final Array<Score> scores = new Array<>();

    public Settings() {
        p = Gdx.app.getPreferences("strategy_defense_3");
        volum1 = p.getInteger("volum1", 100);
        volum2 = p.getInteger("volum2", 70);
        delaytime = p.getInteger("delaytime", 60);
        jenisQua = p.getInteger("jenisQua", 3);
        adaEfek = p.getBoolean("adaEfek", true);
        String s = p.getString("scores", "");
        for (String line : s.split("\n")) {
            String[] t = line.split("\\|");
            if (t.length == 5) {
                try {
                    scores.add(new Score(t[0], t[1], Integer.parseInt(t[2]), t[3], Long.parseLong(t[4])));
                } catch (NumberFormatException ignored) {
                }
            }
        }
    }

    /** Same validation as the original start/back buttons: < 10, > 180 or not a number resets to 60. */
    public static int validDelay(int d) {
        return (d < 10 || d > 180) ? 60 : d;
    }

    public void addScore(String name, String level, int score, String map) {
        name = name.replace('|', ' ').replace('\n', ' ').trim();
        if (name.isEmpty()) name = "PLAYER";
        scores.add(new Score(name, level, score, map, System.currentTimeMillis()));
        scores.sort((a, b) -> Integer.compare(b.score, a.score));
        while (scores.size > 10) scores.pop();
        save();
    }

    public void save() {
        p.putInteger("volum1", volum1);
        p.putInteger("volum2", volum2);
        p.putInteger("delaytime", delaytime);
        p.putInteger("jenisQua", jenisQua);
        p.putBoolean("adaEfek", adaEfek);
        StringBuilder sb = new StringBuilder();
        for (Score s : scores) sb.append(s.name).append('|').append(s.level).append('|').append(s.score).append('|').append(s.map).append('|').append(s.time).append('\n');
        p.putString("scores", sb.toString());
        p.flush();
    }
}
