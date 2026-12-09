package com.tower.defense.game.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Golden-master tests for the battle simulation.
 *
 * <p>Each scenario replays a battle from a fixed seed with a scripted sequence of player commands and
 * records a SHA-256 digest of the complete simulation state (every clip on the display list plus the
 * economy, castle and era counters) at regular checkpoints. The digests are compared with
 * {@code src/test/resources/golden/battle.txt}, so any change in behaviour, however small, fails the test
 * and reports the first checkpoint where the run diverged.
 *
 * <p>Refactors must keep these digests identical. When a behaviour change is intended (and approved),
 * regenerate the file with {@code ./gradlew testDebugUnitTest -Pgolden.update=true} and review the diff.
 */
public class BattleGoldenTest {
    private static final String[] LEVELS = {"easy", "normal", "hard", "extreme"};
    private static final int TICKS = 3000;        // about 97 s of game time at 31 fps
    private static final int CHECKPOINT = 250;
    private static final int DELAY = 10;          // shortest Delay New, so a run crosses many eras
    private static final File GOLDEN = new File("src/test/resources/golden/battle.txt");

    // ------------------------------------------------------------------------------------- scenarios

    /** One run: returns "name tick digest castleEnemy castlePlayer score" lines. */
    static List<String> run(String name, int map, int land, String level, boolean demo, long seed) {
        Battle b = new Battle(TestData.gameData(), SoundSink.SILENT, TestData.animLengths(), level, map, land, demo,
                DELAY, true, new Random(seed));
        List<String> out = new ArrayList<>();
        int troop = 0;
        for (int t = 1; t <= TICKS; t++) {
            if (!demo) troop = play(b, t, troop);
            b.step();
            if (t % CHECKPOINT == 0 || b.ended) {
                out.add(name + " " + t + " " + digest(b) + " " + (int) b.istana1 + " " + (int) b.istana2 + " " + b.xscore);
                if (b.ended) break;
            }
        }
        return out;
    }

    /** Scripted player: trains a troop every second, builds a tower every 10 s, fires the special once. */
    private static int play(Battle b, int t, int troop) {
        if (t % 31 == 0) {
            int unlocked = b.unlockedBoxes();
            for (int tries = 0; tries < unlocked; tries++) {
                troop = troop % unlocked + 1;
                if (troop % 4 != 0) break;
            }
            b.pressBox(troop);
        }
        if (t % 310 == 155) {
            b.pressBox(4 * (b.unlockedBoxes() / 4));
            placeOnFirstTile(b);
        }
        if (t == 700) b.pressSpecial();
        return troop;
    }

    private static void placeOnFirstTile(Battle b) {
        if (b.towerMode == 0) return;
        for (int j = 0; j < b.highlight.length; j++) {
            for (int i = 0; i < b.highlight[j].length; i++) {
                if (b.highlight[j][i] && b.placeTower(j, i)) return;
            }
        }
        b.cancelTower();
    }

    static String digest(Battle b) {
        StringBuilder sb = new StringBuilder(4096);
        sb.append(b.pasukanKe).append(',').append(b.kedelay).append(',').append(bits(b.zuang)).append(',')
                .append(bits(b.zuang2)).append(',').append(bits(b.istana1)).append(',').append(bits(b.istana2)).append(',')
                .append(b.xscore).append(',').append(b.jmlPasukan1).append(',').append(b.jmlPasukan2).append(',')
                .append(b.xjmlPasukan1).append(',').append(b.xjmlPasukan2).append(',').append(b.ended).append(',')
                .append(b.specialEnabled).append(',').append(b.specialFrame).append(',').append(b.select).append('\n');
        for (Clip c : b.list.values()) {
            sb.append(c.depth).append(c.kind).append(c.sym).append(c.removed).append(c.visible)
                    .append(bits(c.x)).append(',').append(bits(c.y)).append(',').append(c.frame).append(',')
                    .append(c.jenis).append(',').append(c.jenisSen).append(',').append(bits(c.nyawa)).append(',')
                    .append(bits(c.alpha)).append(',').append(bits(c.rotation)).append('\n');
        }
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int k = 0; k < 8; k++) hex.append(String.format("%02x", h[k]));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int bits(float f) {
        return Float.floatToIntBits(f);
    }

    static List<String> allScenarios() {
        List<String> lines = new ArrayList<>();
        for (int map = 1; map <= 6; map++) {
            for (int l = 0; l < LEVELS.length; l++) {
                int land = 1 + (map + l) % 3; // cover grass, rock and snow across the matrix
                lines.addAll(run("map" + map + "_" + LEVELS[l] + "_land" + land, map, land, LEVELS[l], false, 1000L * map + l));
            }
            lines.addAll(run("map" + map + "_demo", map, 1, "normal", true, 7000L + map));
        }
        return lines;
    }

    // ------------------------------------------------------------------------------------- tests

    @Test
    public void matchesGoldenMaster() throws IOException {
        TestData.assumeAvailable();
        List<String> actual = allScenarios();
        if (Boolean.getBoolean("golden.update")) {
            GOLDEN.getParentFile().mkdirs();
            List<String> file = new ArrayList<>();
            file.add("# scenario tick state-digest enemy-castle-hp player-castle-hp score");
            file.add("# generated by BattleGoldenTest; regenerate only for an intended behaviour change");
            file.addAll(actual);
            Files.write(GOLDEN.toPath(), file, StandardCharsets.UTF_8);
            return;
        }
        if (!GOLDEN.isFile()) fail("missing " + GOLDEN + "; create it with ./gradlew testDebugUnitTest -Pgolden.update=true");
        List<String> expected = new ArrayList<>();
        for (String line : Files.readAllLines(GOLDEN.toPath(), StandardCharsets.UTF_8)) {
            if (!line.startsWith("#") && !line.isEmpty()) expected.add(line);
        }
        for (int k = 0; k < Math.min(expected.size(), actual.size()); k++) {
            if (!expected.get(k).equals(actual.get(k))) {
                fail("simulation diverged from the golden master\n  expected: " + expected.get(k) + "\n  actual:   " + actual.get(k));
            }
        }
        assertEquals("number of checkpoints", expected.size(), actual.size());
    }

    @Test
    public void sameSeedReplaysIdentically() {
        TestData.assumeAvailable();
        assertEquals(run("a", 2, 1, "hard", false, 42), run("a", 2, 1, "hard", false, 42));
    }

    @Test
    public void differentSeedsDiverge() {
        TestData.assumeAvailable();
        assertNotEquals(run("a", 2, 1, "hard", false, 42), run("a", 2, 1, "hard", false, 43));
    }

    @Test
    public void scriptedPlayerActuallyPlays() {
        TestData.assumeAvailable();
        List<String> lines = run("probe", 1, 1, "easy", false, 5);
        String last = lines.get(lines.size() - 1);
        int score = Integer.parseInt(last.substring(last.lastIndexOf(' ') + 1));
        assertTrue("the scripted player should score points, got " + last, score > 0);
    }
}
