package com.tower.defense.game.sim;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Checks the enemy AI ({@code kompAI}) and the demo-mode player AI ({@code kompAI2}) against the purchase
 * tables in docs/ENEMY_AI.md section 3, which were read directly from DoAction_2.as.
 *
 * <p>The reference tables below are typed in from that document, independently of the extraction
 * scripts that produce data/ai.json. Two checks:
 * <ol>
 *   <li>ai.json contains exactly these tables (both sides, every era);</li>
 *   <li>{@link Battle#aiTick} behaves like the documented procedure for every era, every possible
 *       roll and every money boundary: the same {@code random(n)} calls in the same order, the same
 *       amount spent, the same unit spawned (or nothing).</li>
 * </ol>
 */
public class EnemyAiTest {

    /** check / deduct / spawn of one option; equal unless the original has the 33/34 quirk. */
    private static int[] o(int id) {
        return new int[]{id, id, id};
    }

    private static final int[] QUIRK_33_34 = {33, 33, 34};

    private static final class EraRef {
        final int tower;
        final boolean towerFirst;
        final int drandRange;
        final int[][][] groups;
        final int[] fallback;

        EraRef(int tower, boolean towerFirst, int drandRange, int[][][] groups, int[] fallback) {
            this.tower = tower;
            this.towerFirst = towerFirst;
            this.drandRange = drandRange;
            this.groups = groups;
            this.fallback = fallback;
        }
    }

    private static int[][] options(int... ids) {
        int[][] r = new int[ids.length][];
        for (int k = 0; k < ids.length; k++) r[k] = o(ids[k]);
        return r;
    }

    private static int[] descending(int[]... groups) {
        TreeSet<Integer> s = new TreeSet<>(Collections.reverseOrder());
        for (int[] g : groups) for (int v : g) s.add(v);
        return s.stream().mapToInt(Integer::intValue).toArray();
    }

    /** docs/ENEMY_AI.md section 3. */
    static EraRef[] reference() {
        EraRef[] r = new EraRef[15];
        r[0] = new EraRef(4, false, 1, new int[][][]{options(3, 2, 1)}, new int[]{3, 2, 1});
        r[1] = new EraRef(8, true, 1, new int[][][]{options(3, 2, 1, 5, 6, 7)}, new int[]{7, 6, 5, 3, 2, 1});
        for (int e = 2; e <= 9; e++) {
            int b = 4 * e;
            int[] ids = {b - 3, b - 2, b - 1, b + 1, b + 2, b + 3};
            r[e] = new EraRef(4 * (e + 1), true, 1, new int[][][]{options(ids)}, descending(ids));
        }
        int[][] ground = {o(35), o(34), QUIRK_33_34};
        r[10] = new EraRef(44, true, 2, new int[][][]{options(35, 34, 33), options(37, 38, 39, 41, 42, 43)},
                new int[]{43, 42, 41, 39, 38, 37});
        r[11] = new EraRef(48, true, 2, new int[][][]{ground, options(41, 42, 43, 45, 46, 47)},
                new int[]{47, 46, 45, 43, 42, 41});
        r[12] = new EraRef(52, true, 3, new int[][][]{ground, options(45, 46, 47), options(49, 50, 51)},
                new int[]{51, 50, 49, 47, 46, 45});
        r[13] = new EraRef(56, true, 3, new int[][][]{ground, options(45, 46, 47), options(53, 54, 55)},
                new int[]{55, 54, 53, 51, 50, 49});
        r[14] = new EraRef(60, true, 3, new int[][][]{ground, options(45, 46, 47), options(57, 58, 59)},
                new int[]{59, 58, 57, 55, 54, 53});
        return r;
    }

    // ------------------------------------------------------------------------------- 1. ai.json tables

    @Test
    public void aiJsonMatchesDocumentedTables() {
        GameData d = TestData.gameData();
        EraRef[] ref = reference();
        for (GameData.Era[] side : new GameData.Era[][]{d.enemyAi, d.demoAi}) {
            for (int e = 0; e < 15; e++) {
                String at = (side == d.enemyAi ? "enemy" : "demo") + " era " + e;
                GameData.Era era = side[e];
                assertEquals(at + " tower", ref[e].tower, era.tower);
                assertEquals(at + " tower before spawn", ref[e].towerFirst, era.towerBeforeSpawn);
                assertEquals(at + " group roll range", ref[e].drandRange, Math.max(1, era.drandRange));
                assertEquals(at + " groups", ref[e].groups.length, era.groups.length);
                for (int g = 0; g < era.groups.length; g++) {
                    int[][] actual = new int[era.groups[g].length][];
                    for (int k = 0; k < actual.length; k++) {
                        GameData.Option opt = era.groups[g][k];
                        actual[k] = new int[]{opt.check, opt.deduct, opt.spawn};
                    }
                    assertArrayEquals(at + " group " + g, ref[e].groups[g], actual);
                }
                int[] fb = new int[era.fallback.length];
                for (int k = 0; k < fb.length; k++) {
                    GameData.Option opt = era.fallback[k];
                    assertEquals(at + " fallback check=deduct", opt.check, opt.deduct);
                    assertEquals(at + " fallback check=spawn", opt.check, opt.spawn);
                    fb[k] = opt.check;
                }
                assertArrayEquals(at + " fallback", ref[e].fallback, fb);
            }
        }
    }

    // ------------------------------------------------------------------------------- 2. behaviour

    /** A Random whose nextInt(n) answers come from a script; records every bound it is asked for. */
    @SuppressWarnings("serial") // test double, never serialized
    private static final class ScriptedRandom extends Random {
        final transient ArrayDeque<Integer> script = new ArrayDeque<>();
        final transient List<Integer> bounds = new ArrayList<>();

        @Override
        public int nextInt(int bound) {
            bounds.add(bound);
            Integer v = script.poll();
            if (v == null) return 0;
            assertTrue("scripted value " + v + " outside random(" + bound + ")", v < bound);
            return v;
        }
    }

    /** Expected outcome of one tick per the documented procedure: {random bounds..., spent, spawned id or 0}. */
    private static int[] expected(EraRef r, int drand, int roll, float money, int[] price) {
        int[][] group = r.groups[drand];
        List<Integer> out = new ArrayList<>();
        if (r.drandRange > 1) out.add(r.drandRange);
        out.add(group.length);
        int[] opt = group[roll];
        int spent = 0, spawned = 0;
        if (money >= price[opt[0]]) {
            spent = price[opt[1]];
            spawned = opt[2];
        } else {
            for (int id : r.fallback) {
                if (money >= price[id]) {
                    spent = price[id];
                    spawned = id;
                    break;
                }
            }
        }
        out.add(spent);
        out.add(spawned);
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    @Test
    public void aiTickFollowsDocumentedProcedureForEveryRollAndMoneyBoundary() {
        GameData d = TestData.gameData();
        EraRef[] ref = reference();
        int cases = 0;
        for (int side = 1; side <= 2; side++) {
            ScriptedRandom rng = new ScriptedRandom();
            Battle b = new Battle(d, SoundSink.SILENT, TestData.animLengths(), "normal", 1, 1, side == 1, 60, true, rng);
            b.buatTower = true;   // isolate unit purchases; tower building is covered by the golden master
            b.buatTower2 = true;
            for (int e = 0; e < 15; e++) {
                EraRef r = ref[e];
                GameData.Era era = side == 2 ? d.enemyAi[e] : d.demoAi[e];
                for (float money : moneyLevels(r, d.zharga)) {
                    for (int drand = 0; drand < r.groups.length; drand++) {
                        for (int roll = 0; roll < r.groups[drand].length; roll++) {
                            rng.script.clear();
                            rng.bounds.clear();
                            if (r.drandRange > 1) rng.script.add(drand);
                            rng.script.add(roll);
                            int[] want = expected(r, drand, roll, money, d.zharga);
                            int[] got = tick(b, era, side, money, rng, want.length - 2);
                            assertArrayEquals((side == 2 ? "enemy" : "demo") + " era " + e + " drand " + drand + " roll " + roll
                                    + " money " + money, want, got);
                            cases++;
                        }
                    }
                }
            }
        }
        System.out.println("AI cases checked: " + cases);
        assertTrue("expected thousands of cases, ran " + cases, cases > 2000);
    }

    /** Runs one aiTick and reports {decision random bounds..., money spent, unit spawned or 0}. */
    private static int[] tick(Battle b, GameData.Era era, int side, float money, ScriptedRandom rng, int decisionCalls) {
        if (side == 2) b.zuang2 = money;
        else b.zuang = money;
        Set<Clip> before = Collections.newSetFromMap(new IdentityHashMap<>());
        before.addAll(b.list.values());
        b.aiTick(era, side);
        float after = side == 2 ? b.zuang2 : b.zuang;
        int spawned = 0;
        for (Map.Entry<Integer, Clip> en : b.list.entrySet()) {
            Clip c = en.getValue();
            if (!before.contains(c) && c.kind == Clip.Kind.UNIT && c.jenis == side) spawned = c.jenisSen;
        }
        int[] out = new int[decisionCalls + 2];
        for (int k = 0; k < decisionCalls; k++) out[k] = k < rng.bounds.size() ? rng.bounds.get(k) : -1;
        out[decisionCalls] = Math.round(money - after);
        out[decisionCalls + 1] = spawned;
        return out;
    }

    /** 0, 10 million, and price-1 / price / price+1 of every unit the era can check. */
    private static float[] moneyLevels(EraRef r, int[] price) {
        TreeSet<Float> s = new TreeSet<>(Arrays.asList(0f, 1e7f));
        List<Integer> ids = new ArrayList<>();
        for (int[][] g : r.groups) for (int[] opt : g) ids.add(opt[0]);
        for (int id : r.fallback) ids.add(id);
        for (int id : ids) {
            s.add(price[id] - 1f);
            s.add((float) price[id]);
            s.add(price[id] + 1f);
        }
        float[] out = new float[s.size()];
        int k = 0;
        for (float v : s) out[k++] = v;
        return out;
    }
}
