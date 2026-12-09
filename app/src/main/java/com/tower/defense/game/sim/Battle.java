package com.tower.defense.game.sim;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.IntMap;

import java.util.ArrayList;
import java.util.Random;
import java.util.TreeMap;

/**
 * Port of the frame-97 battle script (DoAction_2.as). Every function keeps the original name in its
 * comment; the logic, constants, random calls and even harmless quirks are transliterated so that
 * gameplay, balance and AI match the Flash game. Runs at the SWF frame rate (31 fps); setInterval
 * timers are emulated with millisecond accumulators.
 *
 * Side naming follows the original: "jagoan" / index 1 = player, "musuh" / index 2 = enemy.
 * Castle naming is crossed as in the original: istana1 = ENEMY castle HP (clip namaIstana1, symbol
 * istana2_mc on map code 9), istana2 = PLAYER castle HP (namaIstana2, symbol istana1_mc, code 10).
 */
public final class Battle {
    public static final float FRAME_MS = 1000f / 31f;

    /** Frame count of a rendered animation (death clips remove themselves on their last frame). */
    public interface AnimLengths {
        int frames(String anim);
    }

    public interface Listener {
        /** sudahSelesai: "menang" (win) or "kalah" (lose) */
        void finished(boolean win);
    }

    private final GameData data;
    private final SoundSink audio;
    private final Random rng;
    private Listener listener;
    private final AnimLengths lengths;

    // ---- options / mode ----
    public final String xlevel;        // easy, normal, hard, extreme
    public final int jenisLevel;       // score multiplier 1, 2, 4, 8
    public final int jenisMaping;      // map 1..6
    public final int jenisLand;        // 1 grass, 2 desert, 3 snow
    public final boolean demo;         // jenisMaen == "demo"
    public boolean adaEfek;

    // ---- display list ----
    public final TreeMap<Integer, Clip> list = new TreeMap<>();
    private final IntMap<Clip> archers = new IntMap<>();
    private final ArrayList<Clip> snapshot = new ArrayList<>();

    // ---- map ----
    public static final int panjang = 18, lebar = 18;
    public final int[][] mapping = new int[19][19];
    public final Clip[][] rumput = new Clip[19][19];
    private final int[][] pohonDepth = new int[19][19];
    private final int[] posMunculJ = new int[9], posMunculI = new int[9];
    public Clip namaIstana1, namaIstana2;

    // ---- battle state (winit) ----
    private int pasKe, pasKe2;
    private int serpihKe, panahKe, darahKe, meledakKe, asapKe, darah2Ke;
    private static final int darahAwal2 = 424, batasDarah2 = 824;
    public int jmlPasukan1, jmlPasukan2, xjmlPasukan1, xjmlPasukan2;
    public int xscore;
    private final IntArray musuhKe = new IntArray(), jagoanKe = new IntArray();
    private final IntArray arrayMusuh = new IntArray(), arrayJagoan = new IntArray();
    private final IntArray barJagoan = new IntArray(), barMusuh = new IntArray();
    private int currentBar1, currentBar2;
    public int awalDelay, kedelay;
    private static final float speedPeluru = 15;
    private int ygSerang1, ygSerang2;
    public int pasukanKe;
    public float istana1 = 20000, istana2 = 20000;
    private boolean xselesai = true;
    public float zuang, zuang2;
    /** tower already handled this era (package-private for tests) */
    boolean buatTower, buatTower2;
    private boolean musuhSpecial, jagoanSpecial;
    public boolean xpaused;
    public boolean ended;

    // ---- HUD state (frame_mc / special_mc) ----
    public String select = "SELECT SOLDIER TO TRAIN OR TOWER TO BUILD:";
    public String delayText;
    public boolean specialVisible;
    public boolean specialEnabled = true;
    public int specialFrame = 1;         // 1 normal, 3 "used"
    public String specialInfo = "";
    public int specialMenuFrame = 1;
    private boolean tandaSpecial;
    /** qindi of the tower being placed (tower_mc), 0 = none */
    public int towerMode;
    public final boolean[][] highlight = new boolean[19][19];

    // ---- timers (setInterval) ----
    private float tSementara, tSementara2, tWaktu, tAI, tAI2;
    private boolean idSementara = true, idSementara2, idWaktu = true, idAI, idAI2;

    public Battle(GameData data, SoundSink audio, AnimLengths lengths, String level, int map, int land, boolean demo, int delaytime, boolean adaEfek) {
        this(data, audio, lengths, level, map, land, demo, delaytime, adaEfek, new Random());
    }

    /** @param rng source of every random(n) call; pass a seeded Random to replay a battle exactly */
    public Battle(GameData data, SoundSink audio, AnimLengths lengths, String level, int map, int land, boolean demo, int delaytime, boolean adaEfek,
                  Random rng) {
        this.data = data;
        this.rng = rng;
        this.audio = audio;
        this.lengths = lengths;
        this.xlevel = level;
        this.jenisMaping = map;
        this.jenisLand = land;
        this.demo = demo;
        this.adaEfek = adaEfek;
        switch (level) {
            case "easy": jenisLevel = 1; break;
            case "normal": jenisLevel = 2; break;
            case "hard": jenisLevel = 4; break;
            default: jenisLevel = 8;
        }
        awalDelay = delaytime;
        mulaiSaja();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    private int random(int n) {
        return n <= 0 ? 0 : rng.nextInt(n);
    }

    private float lvl(float easy, float normal, float hard, float extreme) {
        switch (xlevel) {
            case "easy": return easy;
            case "normal": return normal;
            case "hard": return hard;
            default: return extreme;
        }
    }

    // =====================================================================================
    // display list helpers
    // =====================================================================================

    private Clip attach(Clip.Kind kind, String sym, int depth) {
        Clip c = new Clip();
        c.kind = kind;
        c.sym = sym;
        Clip old = list.get(depth);
        if (old != null) removeClip(old);
        c.depth = depth;
        list.put(depth, c);
        return c;
    }

    void removeClip(Clip c) {
        if (c == null || c.removed) return;
        c.removed = true;
        c.onEnterFrame = null;
        if (list.get(c.depth) == c) list.remove(c.depth);
        if (c.kind == Clip.Kind.UNIT && archers.get(c.ke2) == c) archers.remove(c.ke2);
    }

    private void swapDepths(Clip c, int depth) {
        if (c.depth == depth) return;
        Clip other = list.get(depth);
        list.remove(c.depth);
        if (other != null) {
            other.depth = c.depth;
            list.put(other.depth, other);
        }
        c.depth = depth;
        list.put(depth, c);
    }

    private Clip archer(int idx) {
        if (idx < 0) return null;
        Clip c = archers.get(idx);
        return c == null || c.removed ? null : c;
    }

    private static int at(IntArray a, int idx) {
        return idx >= 0 && idx < a.size ? a.get(idx) : -1;
    }

    private Clip pohon(int j, int i) {
        if (j < 0 || i < 0 || j > lebar || i > panjang) return null;
        Clip c = list.get(pohonDepth[j][i]);
        return c;
    }

    private float pohonX(int j, int i) {
        Clip c = pohon(j, i);
        return c == null ? Float.NaN : c.x;
    }

    private float pohonY(int j, int i) {
        Clip c = pohon(j, i);
        return c == null ? Float.NaN : c.y;
    }

    private int mapAt(int j, int i) {
        if (j < 0 || i < 0 || j > lebar || i > panjang) return Integer.MIN_VALUE; // undefined
        return mapping[j][i];
    }

    // =====================================================================================
    // mulaiSaja / winit / buatKotak
    // =====================================================================================

    private void mulaiSaja() {
        winit();
        buatKotak();
        kedelay = awalDelay;
        delayText = "NEW: " + awalDelay;
        specialVisible = false;
        if (demo) idSementara2 = true;
    }

    private void winit() {
        pasKe = 1;
        pasKe2 = 1;
        serpihKe = 110000;
        panahKe = 120000;
        darahKe = 130000;
        meledakKe = 190000;
        asapKe = 200000;
        darah2Ke = darahAwal2;
        if (jenisMaping == 3 || jenisMaping == 5 || jenisMaping == 6) {
            zuang = 3000;
            zuang2 = 3000;
        } else if (jenisMaping == 4) {
            zuang = 4000;
            zuang2 = 4000;
        } else {
            zuang = 2500;
            zuang2 = 2500;
        }
        int[][] m = data.maps[jenisMaping].mapping;
        for (int j = 0; j <= lebar; j++) System.arraycopy(m[j], 0, mapping[j], 0, 19);
    }

    private static final String[][] LAND_TILE = {{}, {"rumput5_mc", "rumput2_mc"}, {"tanah2_mc", "tanah4_mc"}, {"es0_mc", "es0_mc"}};
    private static final String[][] LAND_DECOR = {{}, {"pohon3_mc", "pohon4_mc"}, {"batu3_mc", "batu4_mc"}, {"es3_mc", "es5_mc"}};

    private void buatKotak() {
        int dalam1 = 2;
        int dalam2 = (panjang * lebar) + 1000;
        int rand = 0; // global "rand" is not yet assigned on the first tile (undefined >= 1 is false)
        for (int i = 0; i <= panjang; i++) {
            for (int j = 0; j <= lebar; j++) {
                int v = mapping[j][i];
                String tileSym;
                if (v == 7) {
                    mapping[j][i] = 0;
                    tileSym = "laut_mc";
                } else if (v == 8 || v == 11 || v == 12) {
                    tileSym = "laut_mc";
                } else if (v == 15) {
                    mapping[j][i] = 0;
                    tileSym = "jalan_mc";
                } else if (v == 16 || v == 13 || v == 14) {
                    tileSym = "jalan_mc";
                } else if (rand >= 1) {
                    tileSym = LAND_TILE[jenisLand][0];
                } else {
                    tileSym = LAND_TILE[jenisLand][1];
                }
                Clip t = attach(Clip.Kind.TILE, tileSym, dalam1);
                t.totalFrames = 2;
                float posX = i * 50, posY = j * 50;
                t.x = 50 + (300 + posX - posY);
                t.y = -100 + (-100 + (posX + posY) / 2);
                t.xscale = t.yscale = 165;
                rumput[j][i] = t;

                rand = random(2);
                Clip d = attach(Clip.Kind.DECOR, LAND_DECOR[jenisLand][rand == 0 ? 0 : 1], dalam2);
                v = mapping[j][i];
                if (v == 1 || v == 4 || v == 6) {
                    d.visible = true;
                } else if (v == 8) {
                    mapping[j][i] = 1;
                    d.visible = false;
                } else {
                    d.visible = false;
                }
                v = mapping[j][i];
                if (v == 4) {
                    d.jenisTag = "pohon";
                } else if (v == 5) {
                    mapping[j][i] = 1;
                } else if (v == 2) { mapping[j][i] = 0; posMunculJ[1] = j; posMunculI[1] = i; }
                else if (v == -2) { mapping[j][i] = 0; posMunculJ[7] = j; posMunculI[7] = i; }
                else if (v == 3) { mapping[j][i] = 0; posMunculJ[2] = j; posMunculI[2] = i; }
                else if (v == -3) { mapping[j][i] = 0; posMunculJ[8] = j; posMunculI[8] = i; }
                else if (v == 11) { mapping[j][i] = 0; posMunculJ[3] = j; posMunculI[3] = i; }
                else if (v == 12) { mapping[j][i] = 0; posMunculJ[4] = j; posMunculI[4] = i; }
                else if (v == 13) { mapping[j][i] = 0; posMunculJ[5] = j; posMunculI[5] = i; }
                else if (v == 14) { mapping[j][i] = 0; posMunculJ[6] = j; posMunculI[6] = i; }
                else if (v == 9) {
                    d = attach(Clip.Kind.CASTLE, "istana2_mc", dalam2);
                    d.totalFrames = 65;
                    d.visible = true;
                    namaIstana1 = d;
                    d.gotoAndStop(10);
                    d.awalBar = 1;
                    d.nyawa = 20000;
                } else if (v == 10) {
                    d = attach(Clip.Kind.CASTLE, "istana1_mc", dalam2);
                    d.totalFrames = 65;
                    d.visible = true;
                    namaIstana2 = d;
                    d.gotoAndStop(10);
                    d.awalBar = 1;
                    d.nyawa = 20000;
                }
                if (mapping[j][i] == 10) {
                    d.x = t.x;
                    d.y = t.y + 40;
                } else {
                    d.x = t.x + 10;
                    d.y = t.y - 55;
                }
                d.xscale = d.yscale = 145;
                pohonDepth[j][i] = dalam2;
                dalam1++;
                dalam2 += 300;
            }
        }
        // posMunculX[7] / [8] stay undefined on maps without those markers
        if (!hasMarker(-2)) posMunculJ[7] = posMunculI[7] = -99;
        if (!hasMarker(-3)) posMunculJ[8] = posMunculI[8] = -99;
    }

    private boolean hasMarker(int code) {
        for (int[] row : data.maps[jenisMaping].mapping) for (int v : row) if (v == code) return true;
        return false;
    }

    // =====================================================================================
    // frame loop
    // =====================================================================================

    /** One SWF frame. */
    public void step() {
        if (ended) return;
        audio.tick();
        timers();
        snapshot.clear();
        snapshot.addAll(list.values());
        for (int k = 0, n = snapshot.size(); k < n && !ended; k++) {
            Clip c = snapshot.get(k);
            if (c.removed || c.onEnterFrame == null) continue;
            c.onEnterFrame.run(c);
        }
        if (ended) return;
        advanceTimelines();
    }

    private void timers() {
        if (idSementara) {
            tSementara += FRAME_MS;
            while (tSementara >= 2000 && idSementara) {
                tSementara -= 2000;
                sai();
            }
        }
        if (idSementara2) {
            tSementara2 += FRAME_MS;
            while (tSementara2 >= 2000 && idSementara2) {
                tSementara2 -= 2000;
                sai2();
            }
        }
        if (idWaktu) {
            tWaktu += FRAME_MS;
            while (tWaktu >= 1000 && idWaktu) {
                tWaktu -= 1000;
                kurangWaktu();
            }
        }
        if (idAI) {
            tAI += FRAME_MS;
            while (tAI >= 100) {
                tAI -= 100;
                kompAI();
            }
        }
        if (idAI2) {
            tAI2 += FRAME_MS;
            while (tAI2 >= 100) {
                tAI2 -= 100;
                kompAI2();
            }
        }
    }

    private void advanceTimelines() {
        snapshot.clear();
        snapshot.addAll(list.values());
        for (int k = 0, n = snapshot.size(); k < n; k++) {
            Clip c = snapshot.get(k);
            if (c.removed) continue;
            switch (c.kind) {
                case UNIT:
                    if (c.footPlaying || c.jenisSen >= 49) c.footTime++;
                    break;
                case DEATH:
                    c.footTime++;
                    if (c.footTime >= c.deathLength - 1) removeClip(c); // nested clip removes _parent on its last frame
                    break;
                case PROJECTILE:
                    c.footTime++;
                    break;
                case EFFECT:
                    if (c.totalFrames > 1) {
                        c.frame++;
                        if (c.frame >= c.totalFrames) removeClip(c); // removeMovieClip(this) on the last frame
                    }
                    break;
                case CASTLE:
                    if (c.playing) {
                        c.frame++;
                        if (c.frame >= 65) {
                            c.frame = 65;
                            c.playing = false;
                            sudahSelesai(c == namaIstana1);
                            return;
                        }
                    }
                    break;
                default:
                    break;
            }
        }
    }

    // =====================================================================================
    // timers: sai, sai2, kurangWaktu
    // =====================================================================================

    private void sai() {
        if (!xpaused) {
            idSementara = false;
            // AS: only special._visible is guarded by jenisMaen == "maen"; the enemy special is armed in demo too
            if (!demo) specialVisible = true;
            musuhSpecial = true;
            specialInfo = data.judulSpecial[pasukanKe + 1];
            specialMenuFrame = pasukanKe + 1;
            idAI = true;
            tAI = 0;
        }
    }

    private void sai2() {
        if (!xpaused) {
            idSementara2 = false;
            jagoanSpecial = true;
            idAI2 = true;
            tAI2 = 0;
        }
    }

    private static final int[] ERA_BONUS = {2500, 5000, 7500, 10000, 15000, 25000, 50000, 75000, 125000, 150000, 200000, 500000, 750000, 1000000};

    private void kurangWaktu() {
        if (xpaused) return;
        kedelay--;
        if (kedelay <= 0) {
            int from = pasukanKe;
            if (from <= 13) {
                zuang += ERA_BONUS[from];
                zuang2 += ERA_BONUS[from];
                buatTower = false;
                buatTower2 = false;
                pasukanKe++;
                if (from == 13) {
                    idWaktu = false; // clearInterval without restart: the era timer stops for good
                } else {
                    kedelay = awalDelay;
                    tWaktu = 0;
                }
                zuang *= lvl(1.25f, 1, 1, 0.75f);
                zuang2 *= lvl(0.75f, 1, 1, 1.25f);
                if (jenisMaping == 3 || jenisMaping == 5 || jenisMaping == 6) {
                    zuang *= 1.5f;
                    zuang2 *= 1.5f;
                } else if (jenisMaping == 4) {
                    zuang *= 2;
                    zuang2 *= 2;
                }
                zuang = (float) Math.ceil(zuang);
                zuang2 = (float) Math.ceil(zuang2);
                specialEnabled = true;
                specialInfo = data.judulSpecial[Math.min(15, pasukanKe + 1)];
                specialMenuFrame = Math.min(15, pasukanKe + 1);
                specialFrame = 1;
                musuhSpecial = true;
                jagoanSpecial = true;
                eraChanged = true;
            }
        }
        if (pasukanKe >= 14) delayText = "NO MORE NEW";
        else delayText = "NEW: " + kedelay;
    }

    /** set when an era transition happened; the HUD clears it after jumping pages */
    public boolean eraChanged;

    /** Box ids 1..unlocked are trainable/buildable (kurangWaktu / buatFrame). */
    public int unlockedBoxes() {
        return Math.min(60, 4 * (pasukanKe + 1));
    }

    // =====================================================================================
    // player commands (frame_mc box buttons, special_mc)
    // =====================================================================================

    /** box<id>_btn.onRelease */
    public void pressBox(int id) {
        if (xpaused || ended || demo || id < 1 || id > unlockedBoxes()) return;
        if (id % 4 == 0) {
            zbuatTower(id);
            return;
        }
        balikTower();
        towerMode = 0;
        if (xjmlPasukan1 >= 50) {
            select = "CAN'T TRAIN. TOO MANY SOLDIERS";
        } else if (zuang >= data.zharga[id]) {
            zuang -= data.zharga[id];
            munculChara(id);
            // the original's messages for 31, 43 and 55 have a comma (AS 1585, 1229, 880)
            select = data.units[id].name + (id == 31 || id == 43 || id == 55 ? ", ADDED" : " ADDED");
        } else {
            select = "CAN'T TRAIN. NOT ENOUGH MONEY";
        }
    }

    public String tooltip(int id) {
        if (id % 4 == 0) return data.towers[id].tooltip;
        return data.units[id].tooltip;
    }

    /** zbuatTower(qindi): pick a tower; valid slots are highlighted (tile frame 2). */
    private void zbuatTower(int qindi) {
        if (towerMode == 0) {
            if (zuang >= data.zharga[qindi]) {
                audio.klik();
                towerMode = qindi;
                for (int i = 0; i <= panjang; i++) {
                    for (int j = 0; j <= lebar; j++) {
                        if (mapping[j][i] != 4) continue;
                        Clip p = pohon(j, i);
                        boolean ok = false;
                        if (p != null && "pohon".equals(p.jenisTag)) {
                            p.visible = false;
                            ok = true;
                        } else if (p != null && p.jenisSen != qindi) {
                            p.visible = false;
                            ok = true;
                        }
                        if (ok) rumput[j][i].gotoAndStop(2);
                        highlight[j][i] = ok;
                    }
                }
            } else {
                select = "CAN'T BUILD. NOT ENOUGH MONEY";
                balikTower();
                towerMode = 0;
            }
        } else {
            balikTower();
            towerMode = 0;
        }
    }

    /** Tile tap while placing a tower (rumput_mc.onRelease set by zbuatTower). */
    public boolean placeTower(int j, int i) {
        if (towerMode == 0 || xpaused || !highlight[j][i]) return false;
        int qindi = towerMode;
        audio.play("backBangun");
        towerMode = 0;
        Clip t = rumput[j][i];
        int xdalam = pohonDepth[j][i];
        Clip tw = makeTower(qindi, xdalam, t.x + 50, t.y);
        tw.onEnterFrame = this::enterTower;
        select = data.towers[qindi].addedMessage;
        balikTower();
        zuang -= data.zharga[qindi];
        return true;
    }

    private Clip makeTower(int qindi, int depth, float x, float y) {
        GameData.Tower td = data.towers[qindi];
        Clip tw = attach(Clip.Kind.TOWER, td.symbol, depth);
        tw.x = x;
        tw.y = y;
        tw.xscale = tw.yscale = 200;
        tw.jarak = td.range;
        tw.awal = td.initialCooldown;
        tw.delay = td.cooldown;
        tw.jenisSen = qindi;
        tw.jenisTag = "tower";
        return tw;
    }

    /** Cancels tower placement (box press while placing, or Back). */
    public void cancelTower() {
        if (towerMode != 0) {
            balikTower();
            towerMode = 0;
        }
    }

    private void balikTower() {
        for (int i = 0; i <= panjang; i++) {
            for (int j = 0; j <= lebar; j++) {
                rumput[j][i].gotoAndStop(1);
                highlight[j][i] = false;
                Clip p = pohon(j, i);
                int v = mapping[j][i];
                if (v == 1 || v == 4) {
                    if (p != null && "pohon".equals(p.jenisTag) && v == 4) p.visible = true;
                    else if (p != null && "tower".equals(p.jenisTag) && v == 4) p.visible = true;
                } else if (v != 6 && v != 9 && v != 10) {
                    if (p != null) p.visible = false;
                }
            }
        }
    }

    /** cekPause: Space/P in the original; pause button / Android Back here. */
    public void cekPause() {
        if (!xpaused) {
            cancelTower();
            for (Clip c : list.values()) if (c.kind == Clip.Kind.UNIT) c.footPlaying = false;
            if (specialEnabled) {
                tandaSpecial = true;
                specialEnabled = false;
            } else {
                tandaSpecial = false;
            }
            xpaused = true;
        } else {
            if (tandaSpecial) specialEnabled = true;
            xpaused = false;
        }
    }

    /** special_mc.onRelease = theSpecialOne */
    public void pressSpecial() {
        if (!specialVisible || !specialEnabled || demo) return;
        theSpecialOne(true);
    }

    // =====================================================================================
    // spawning: munculChara / munculMusuh / enterChara2 / enterChara3
    // =====================================================================================

    private void munculChara(int zjenis) {
        audio.klik();
        spawn(zjenis, 1);
    }

    private void munculMusuh(int zjenis) {
        spawn(zjenis, 2);
    }

    private void spawn(int zjenis, int side) {
        int j, i;
        if (zjenis >= 49 && zjenis <= 60) { j = posMunculJ[side == 1 ? 5 : 6]; i = posMunculI[side == 1 ? 5 : 6]; }
        else if (zjenis >= 37 && zjenis <= 48) { j = posMunculJ[side == 1 ? 3 : 4]; i = posMunculI[side == 1 ? 3 : 4]; }
        else { j = posMunculJ[side == 1 ? 1 : 2]; i = posMunculI[side == 1 ? 1 : 2]; }
        Clip p = pohon(j, i);
        GameData.Unit u = data.units[zjenis];
        Clip c = attach(Clip.Kind.UNIT, side == 1 ? u.playerSymbol : u.enemySymbol, pohonDepth[j][i] + pasKe2);
        if (zjenis >= 49 && zjenis <= 60) {
            c.awalX = random(41) - 10;
            c.awalY = random(41) - 10;
        } else if (zjenis >= 37 && zjenis <= 48) {
            c.awalX = random(41) + 30;
            c.awalY = random(41) + 30;
        } else {
            c.awalX = random(41) + 10;
            c.awalY = random(41) + 10;
        }
        c.x = p.x + c.awalX;
        c.y = p.y + c.awalY;
        c.xscale = c.yscale = 65;
        c.totalFrames = 4;
        if (side == 1) c.gotoAndStop((jenisMaping == 3 || jenisMaping == 4 || jenisMaping == 6) ? 2 : 1);
        else c.gotoAndStop((jenisMaping == 4 || jenisMaping == 6) ? 4 : 3);
        c.footPlaying = false;
        c.masihHidup = false;
        c.jenisSen = zjenis;
        c.nyawa = u.hp;
        c.jarak = u.range;
        c.awal = u.initialCooldown;
        c.delay = u.cooldown;
        c.espeed = u.speed;
        if (side == 2) c.nyawa *= lvl(0.6f, 1, 1.4f, 1.8f);
        c.jenis = side;
        c.ke = pasKe2;
        c.ke2 = pasKe;
        c.posJ = j;
        c.posI = i;
        c.awalBar = 0;
        c.akhirBar = 300;
        c.speedBar = side == 1 ? 24 : lvl(20, 24, 28, 32);
        c.finish = false;
        c.onEnterFrame = side == 1 ? this::enterChara2 : this::enterChara3;
        archers.put(pasKe, c);
        if (side == 1) {
            jagoanKe.add(pasKe);
            barJagoan.add(pasKe);
            arrayJagoan.add(pasKe);
            xjmlPasukan1++;
        } else {
            musuhKe.add(pasKe);
            barMusuh.add(pasKe);
            arrayMusuh.add(pasKe);
            xjmlPasukan2++;
        }
        pasKe++;
        pasKe2++;
        if (pasKe2 >= 200) pasKe2 = 1;
    }

    private void enterChara2(Clip c) {
        if (xpaused) return;
        if (c.ke2 == at(barJagoan, currentBar1)) {
            c.awalBar += c.speedBar;
            if (c.awalBar >= c.akhirBar) {
                jmlPasukan1++;
                currentBar1++;
                c.awalBar = c.akhirBar;
                c.munculVisible = false;
                c.masihHidup = true;
                c.onEnterFrame = this::enterChara;
            }
        }
    }

    private void enterChara3(Clip c) {
        if (xpaused) return;
        if (c.ke2 == at(barMusuh, currentBar2)) {
            c.awalBar += c.speedBar;
            if (c.awalBar >= c.akhirBar) {
                jmlPasukan2++;
                currentBar2++;
                c.awalBar = c.akhirBar;
                c.munculVisible = false;
                c.masihHidup = true;
                c.onEnterFrame = this::enterChara;
            }
        }
    }

    // =====================================================================================
    // enterChara: unit AI, firing and movement
    // =====================================================================================

    private float dist(Clip a, Clip b) {
        float dx = a.x - b.x, dy = a.y - b.y;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private void enterChara(Clip c) {
        if (xpaused) return;
        int side = c.jenis;
        // shared global "namaBaru2" of the original: the tile whose pohon position gates a step
        int nbJ = Integer.MIN_VALUE, nbI = Integer.MIN_VALUE;
        int target = -1;
        if (!c.finish) {
            int trand = random(2);
            if (side == 1) target = trand == 1 ? at(musuhKe, ygSerang1) : at(arrayMusuh, random(arrayMusuh.size));
            else target = trand == 1 ? at(jagoanKe, ygSerang2) : at(arrayJagoan, random(arrayJagoan.size));
        }
        Clip t = archer(target);
        if (t != null) c.xJarak = t.masihHidup ? dist(c, t) : 999;
        else c.xJarak = 999;
        if (c.finish) c.xJarak = 1;
        c.awal++;
        if (c.xJarak <= c.jarak) {
            c.gerakKanan = c.gerakAtas = false;
            c.gerakKiri = c.gerakBawah = false;
            c.footPlaying = false;
            if (c.awal >= c.delay) {
                c.rotation = 0;
                c.awal = 0;
                fireUnitShot(c, t);
            }
        } else {
            if (side == 1) {
                nbJ = c.posJ - 1;
                nbI = c.posI;
                if (mapAt(nbJ, nbI) == 0) {
                    c.gotoAndStop(1);
                    c.footPlaying = true;
                    c.gerakKanan = true;
                } else c.gerakKanan = false;
                nbJ = c.posJ;
                nbI = c.posI - 1;
                if (mapAt(nbJ, nbI) == 0) {
                    c.gotoAndStop(2);
                    c.footPlaying = true;
                    c.gerakAtas = true;
                } else c.gerakAtas = false;
                checkFinishPlayer(c, false);
            } else {
                nbJ = c.posJ + 1;
                nbI = c.posI;
                if (mapAt(nbJ, nbI) == 0) {
                    c.gotoAndStop(3);
                    c.footPlaying = true;
                    c.gerakKiri = true;
                } else c.gerakKiri = false;
                nbJ = c.posJ;
                nbI = c.posI + 1;
                if (mapAt(nbJ, nbI) == 0) {
                    c.gotoAndStop(4);
                    c.footPlaying = true;
                    c.gerakBawah = true;
                } else c.gerakBawah = false;
                checkFinishEnemy(c, false);
            }
        }
        // ---- movement (shared by both sides) ----
        float px = pohonX(nbJ, nbI) + c.awalX, py = pohonY(nbJ, nbI) + c.awalY;
        if (c.gerakKanan) {
            c.x += 2 * c.espeed;
            c.y -= c.espeed;
            if (c.x >= px && c.y <= py) {
                swapDepths(c, pohonDepth[nbJ][nbI] + c.ke);
                c.posJ--;
            }
        } else if (c.gerakAtas) {
            c.x -= 2 * c.espeed;
            c.y -= c.espeed;
            if (c.x <= px && c.y <= py) {
                swapDepths(c, pohonDepth[nbJ][nbI] + c.ke);
                c.posI--;
            }
        } else if (c.gerakKiri) {
            c.x -= 2 * c.espeed;
            c.y += c.espeed;
            if (c.x <= px && c.y >= py) {
                swapDepths(c, pohonDepth[nbJ][nbI] + c.ke);
                c.posJ++;
            }
        } else if (c.gerakBawah) {
            c.x += 2 * c.espeed;
            c.y += c.espeed;
            if (c.x >= px && c.y >= py) {
                swapDepths(c, pohonDepth[nbJ][nbI] + c.ke);
                c.posI++;
            }
        } else {
            if (istana1 > 0 && istana2 > 0) {
                if (side == 1) checkFinishPlayer(c, true);
                else checkFinishEnemy(c, true);
            } else {
                c.finish = false;
            }
            c.footPlaying = false;
        }
        c.munculVisible = false;
    }

    private boolean at(Clip c, int k) {
        return c.posI == posMunculI[k] && c.posJ == posMunculJ[k];
    }

    private void checkFinishPlayer(Clip c, boolean idle) {
        if (c.jenisSen >= 49 && c.jenisSen <= 60) {
            if (at(c, 6)) c.finish = true;
            if (idle && at(c, 2)) c.finish = true;
        } else if (c.jenisSen >= 37 && c.jenisSen <= 48) {
            if (at(c, 4)) c.finish = true;
        } else if (at(c, 2)) c.finish = true;
        if (at(c, 8)) c.finish = true;
    }

    private void checkFinishEnemy(Clip c, boolean idle) {
        if (c.jenisSen >= 49 && c.jenisSen <= 60) {
            if (at(c, 5)) c.finish = true;
            if (idle && at(c, 1)) c.finish = true;
        } else if (c.jenisSen >= 37 && c.jenisSen <= 48) {
            if (at(c, 3)) c.finish = true;
        } else if (at(c, 1)) c.finish = true;
        if (at(c, 7)) c.finish = true;
    }

    private void fireUnitShot(Clip c, Clip t) {
        GameData.Unit u = data.units[c.jenisSen];
        GameData.Shot s = u.shot;
        Clip p = attach(Clip.Kind.PROJECTILE, s.symbol, panahKe);
        p.speed = s.speed;
        p.damage = s.damage;
        p.visible = s.visible;
        for (String fn : (c.jenis == 1 ? s.sounds : s.enemySounds)) audio.call(fn);
        p.speed *= 0.75f;
        if (c.finish) p.panahFinish = Boolean.TRUE;
        p.jenisPasukan = "orang";
        p.jenisSen = c.jenisSen;
        p.x = c.x + 15;
        p.y = c.y + 15;
        p.xscale = p.yscale = (c.jenisSen == 11) ? 8 : 10;
        if (c.finish) {
            if (c.jenis == 1) {
                p.xtujuX = namaIstana1.x + 50 + random(30) - 15;
                p.xtujuY = namaIstana1.y + 50 + random(30) - 15;
            } else {
                p.xtujuX = namaIstana2.x + 100 + random(30) - 15;
                p.xtujuY = namaIstana2.y + random(30) - 15;
            }
            p.tujuan = -1;
        } else {
            p.xtujuX = t.x + 15;
            p.xtujuY = t.y + random(31);
            p.tujuan = t.ke2;
        }
        aim(p);
        p.jenis = c.jenis;
        p.onEnterFrame = c.jenis == 1 ? this::enterPanah : this::enterPanah2;
        panahKe++;
        if (panahKe >= 121000) panahKe = 120000;
    }

    private void aim(Clip p) {
        float x1 = p.xtujuX - p.x, y1 = p.xtujuY - p.y;
        p.rotation = rot(x1, y1) + random(21) - 10;
    }

    private static float rot(float x1, float y1) {
        float sudutPel = (float) (57.29577951308232 * Math.atan(y1 / x1));
        if (sudutPel >= -90 && sudutPel <= 90 && x1 >= 0) return sudutPel;
        return sudutPel - 180;
    }

    // =====================================================================================
    // towers: enterTower (player) / enterTower2 (enemy) / qbuatTower
    // =====================================================================================

    private void enterTower(Clip c) {
        towerTick(c, 1);
    }

    private void enterTower2(Clip c) {
        towerTick(c, 2);
    }

    private void towerTick(Clip c, int side) {
        if (xpaused) return;
        int x = side == 1 ? at(musuhKe, ygSerang1) : at(jagoanKe, ygSerang2);
        c.awal++;
        if (x < 0) return;
        Clip t = archer(x);
        c.xJarak = (t != null && t.masihHidup) ? dist(c, t) : 999;
        if (c.xJarak > c.jarak) {
            x = side == 1 ? at(arrayMusuh, random(arrayMusuh.size)) : at(arrayJagoan, random(arrayJagoan.size));
            t = archer(x);
            c.xJarak = (t != null && t.masihHidup) ? dist(c, t) : 999;
        }
        if (c.xJarak <= c.jarak && c.awal >= c.delay) {
            c.awal = 0;
            GameData.Shot s = data.towers[c.jenisSen].shot;
            Clip p = attach(Clip.Kind.PROJECTILE, s.symbol, panahKe);
            p.speed = s.speed;
            p.damage = s.damage;
            for (String fn : s.sounds) audio.call(fn);
            if (side == 2) p.damage *= lvl(0.6f, 1, 1.4f, 1.8f);
            p.jenisPasukan = "tower";
            p.jenisSen = c.jenisSen;
            p.x = c.x + 15;
            p.y = c.y + 15;
            p.xscale = p.yscale = 20;
            p.xtujuX = t.x + 15;
            p.xtujuY = t.y + random(31);
            p.tujuan = x;
            aim(p);
            p.jenis = side;
            p.onEnterFrame = side == 1 ? this::enterPanah : this::enterPanah2;
            panahKe++;
            if (panahKe >= 121000) panahKe = 120000;
        }
    }

    /** qbuatTower (enemy, map code 6) / qbuatTower22 (demo player, map code 4). */
    private void qbuatTower(int qindi, int side) {
        int code = side == 2 ? 6 : 4;
        for (int i = 0; i <= panjang; i++) {
            for (int j = 0; j <= lebar; j++) {
                if (mapping[j][i] != code) continue;
                float money = side == 2 ? zuang2 : zuang;
                if (money < data.zharga[qindi]) continue;
                Clip p = pohon(j, i);
                float posX = p.x, posY = p.y;
                if (qindi == 4) {
                    posX += 40;
                    posY += 40;
                }
                Clip tw = makeTower(qindi, pohonDepth[j][i], posX, posY);
                if (side == 2) {
                    tw.onEnterFrame = this::enterTower2;
                    zuang2 -= data.zharga[qindi];
                } else {
                    tw.onEnterFrame = this::enterTower;
                    zuang -= data.zharga[qindi];
                }
            }
        }
    }

    // =====================================================================================
    // AI: kompAI (enemy) / kompAI2 (demo player) driven by data/ai.json
    // =====================================================================================

    private void kompAI() {
        if (xlevel.equals("hard") || xlevel.equals("extreme")) {
            int wrandom = random(10);
            if (jmlPasukan1 > 25 + wrandom && musuhSpecial) {
                musuhSpecial = false;
                theSpecialTwo();
            }
            if (xlevel.equals("extreme") && kedelay <= 5 + wrandom && musuhSpecial) {
                musuhSpecial = false;
                theSpecialTwo();
            }
        }
        if (xpaused || xjmlPasukan2 >= 50) return;
        aiTick(data.enemyAi[pasukanKe], 2);
    }

    private void kompAI2() {
        if (xpaused || xjmlPasukan1 >= 50) return;
        aiTick(data.demoAi[pasukanKe], 1);
    }

    /** One AI decision for a side (2 = enemy kompAI, 1 = demo kompAI2). Package-private for tests. */
    void aiTick(GameData.Era e, int side) {
        if (e.towerBeforeSpawn) aiTower(e.tower, side);
        boolean xadaUang = false;
        int drand = e.drandRange > 1 ? random(e.drandRange) : 0;
        GameData.Option[] grp = e.groups[Math.min(drand, e.groups.length - 1)];
        GameData.Option o = grp[random(grp.length)];
        if (money(side) >= data.zharga[o.check]) {
            xadaUang = true;
            spend(side, data.zharga[o.deduct]);
            spawnSide(side, o.spawn);
        }
        if (!xadaUang) {
            for (GameData.Option f : e.fallback) {
                if (money(side) >= data.zharga[f.check]) {
                    spend(side, data.zharga[f.deduct]);
                    spawnSide(side, f.spawn);
                    break;
                }
            }
        }
        if (!e.towerBeforeSpawn) aiTower(e.tower, side);
    }

    private void aiTower(int id, int side) {
        if (side == 2) {
            if (!buatTower) {
                buatTower = true;
                qbuatTower(id, 2);
            }
        } else if (!buatTower2) {
            buatTower2 = true;
            qbuatTower(id, 1);
        }
    }

    private float money(int side) {
        return side == 2 ? zuang2 : zuang;
    }

    private void spend(int side, int v) {
        if (side == 2) zuang2 -= v;
        else zuang -= v;
    }

    private void spawnSide(int side, int id) {
        if (side == 2) munculMusuh(id);
        else munculChara(id);
    }

    // =====================================================================================
    // specials: theSpecialOne (player) / theSpecialTwo (enemy)
    // =====================================================================================

    private void theSpecialOne(boolean fromButton) {
        if (xpaused || jmlPasukan2 <= 0) return;
        audio.klik();
        if (!demo && fromButton) {
            specialFrame = 3;
            specialInfo = "SPECIAL USED";
            specialEnabled = false;
        }
        fireSpecial(1);
    }

    private void theSpecialOne() {
        theSpecialOne(false);
    }

    private void theSpecialTwo() {
        if (xpaused || jmlPasukan1 <= 0) return;
        fireSpecial(2);
    }

    private final IntArray masukKena = new IntArray();

    private void fireSpecial(int side) {
        IntArray targets = side == 1 ? arrayMusuh : arrayJagoan;
        int army = side == 1 ? jmlPasukan2 : jmlPasukan1;
        masukKena.clear();
        for (int zi = 0; zi <= targets.size; zi++) {
            int xrand;
            if (army <= 5) xrand = 6;
            else if (army <= 15) xrand = 7;
            else if (army <= 25) xrand = 8;
            else if (army <= 35) xrand = 9;
            else xrand = 10;
            if (random(xrand) <= 5) masukKena.add(at(targets, zi));
        }
        int idx = Math.min(15, pasukanKe + 1);
        GameData.Special sp = data.specials[idx];
        int n = masukKena.size;
        for (int i = 0; i <= n; i++) {
            int randKena = random(2) + 1;
            for (int j = 0; j <= randKena; j++) {
                Clip t = archer(i < n ? masukKena.get(i) : -1);
                if (t == null || !t.masihHidup) continue;
                int v = 0;
                if (sp.symbols.length > 1) v = random(2) == 1 ? 0 : 1;
                Clip p = attach(Clip.Kind.PROJECTILE, sp.symbols[v], panahKe);
                p.speed = sp.speed;
                p.damage = sp.damage;
                p.jenisSen = sp.effectIds[v];
                for (String fn : sp.sounds[v]) audio.call(fn);
                p.speed *= 0.75f;
                p.damage *= 2.5f;
                if (side == 2) p.damage *= lvl(0.6f, 1, 1.4f, 1.8f);
                p.jenisPasukan = "tower";
                if (sp.sky) {
                    p.x = t.x + random(100) - 50;
                    p.y = random(100) - 200;
                } else {
                    Clip own = side == 1 ? namaIstana2 : namaIstana1;
                    p.x = own.x + random(30) - 15;
                    p.y = own.y + random(30) - 15;
                }
                p.xscale = p.yscale = sp.scale;
                p.xtujuX = t.x + 15;
                p.xtujuY = t.y + random(31);
                p.tujuan = t.ke2;
                aim(p);
                p.jenis = side;
                p.onEnterFrame = side == 1 ? this::enterPanah : this::enterPanah2;
                panahKe++;
                if (panahKe >= 121000) panahKe = 120000;
            }
        }
    }

    // =====================================================================================
    // projectiles: enterPanah (player shots) / enterPanah2 (enemy shots)
    // =====================================================================================

    private void enterPanah(Clip c) {
        panah(c, 1);
    }

    private void enterPanah2(Clip c) {
        panah(c, 2);
    }

    private void panah(Clip c, int side) {
        if (xpaused) return;
        float x1 = c.xtujuX - c.x, y1 = c.xtujuY - c.y;
        float rot = rot(x1, y1);
        if (Math.sqrt(x1 * x1 + y1 * y1) > speedPeluru) {
            if (c.jenisSen == 11) c.speed += 0.5f;
            if (c.jenisSen == 14) c.rotation += 2;
            // explicit form of the compound assignment (same double arithmetic, same rounding to float)
            c.x = (float) (c.x + c.speed * Math.cos(-rot * 0.017453));
            c.y = (float) (c.y - c.speed * Math.sin(-rot * 0.017453));
            return;
        }
        impact(c, side);
        removeClip(c);
    }

    private void impact(Clip c, int side) {
        int js = c.jenisSen;
        Clip target = archer(c.tujuan);
        boolean finish = c.panahFinish == Boolean.TRUE;
        // ---- projectile-type effects (both castle and unit hits) ----
        if (js == 10 || js == 11 || js == 12) {
            if (adaEfek) for (int i = 0; i <= 10; i++) serpih("serpih11", c.x, c.y, true);
        } else if (js == 30 || js == 45) {
            if (adaEfek) for (int i = 0; i <= 3; i++) asap(random(2) == 1 ? "asap2_mc" : "asap_mc", c.x + random(20) - 10, c.y + random(20) - 10, random(25) + 25, random(15) + 1);
        } else if (js == 34 || js == 35 || js == 36 || js == 39 || js == 43 || js == 40) {
            if (adaEfek) for (int i = 0; i <= 3; i++) fxAsapSlot("kilat_mc", c.x + random(20) - 10, c.y + random(20) - 10, random(50) + 25, random(360), random(15) + 1);
        } else if (js == 44 || js == 46 || js == 54) {
            if (adaEfek) fxAsapSlot("ledakson_mc", c.x + random(20) - 10, c.y + random(20) - 10, random(50) + 25, random(360), 1);
        } else if (js == 47 || js == 48 || js == 55) {
            if (adaEfek) fxAsapSlot("ledakion", c.x + random(20) - 10, c.y + random(20) - 10, random(50) + 25, 0, 1);
        } else if (js == 56 || js == 58) {
            if (adaEfek) fxAsapSlot("ledakion2", c.x + random(20) - 10, c.y + random(20) - 10, random(50) + 25, 0, 1);
        } else if (js == 59 || js == 60) {
            if (adaEfek) {
                float sc = side == 1 ? random(20) + 20 : random(50) + 50;
                fxMeledakSlot("ledakatom_mc", c.x + random(21) - 10, c.y + random(21) - 10, sc, 0);
            }
            if (target != null && target.jenisSen <= 24) {
                // "if(this.finish == false)": finish is only ever true or undefined, so no decal here
            } else if (adaEfek) {
                for (int i = 0; i <= 10; i++) serpih("serpih" + (random(10) + 1), c.x, c.y, true);
            }
        }
        if (finish) castleHit(c, side);
        else unitHit(c, side, target);
        if (namaIstana1 != null) namaIstana1.nyawa = (float) Math.ceil(istana1);
        if (namaIstana2 != null) namaIstana2.nyawa = (float) Math.ceil(istana2);
    }


    private void castleHit(Clip c, int side) {
        int js = c.jenisSen;
        Clip castle;
        float hp;
        if (side == 1) {
            istana1 -= c.damage;
            zuang += (float) Math.floor(c.damage);
            xscore += (int) Math.ceil(c.damage * jenisLevel);
            if (musuhSpecial) {
                musuhSpecial = false;
                theSpecialTwo();
            }
            castle = namaIstana1;
            hp = istana1;
        } else {
            istana2 -= c.damage;
            zuang2 += (float) Math.floor(c.damage);
            if (demo && jagoanSpecial) {
                jagoanSpecial = false;
                theSpecialOne();
            }
            castle = namaIstana2;
            hp = istana2;
        }
        if (hp <= 0) {
            for (int i = 0; i <= 5; i++) {
                if (adaEfek) {
                    float sc = random(250) + 250;
                    if (side == 1) fxMeledakSlot("meledak_mc", c.x + 35 + random(40) - 20, c.y + random(40) - 20, sc, 0);
                    else fxMeledakSlot("meledak_mc", c.x - 50 + random(40) - 20, c.y - 50 + random(40) - 20, sc, 0);
                }
            }
            for (int i = 0; i <= 25; i++) if (adaEfek) serpih("serpih" + (random(10) + 1), c.x, c.y, true);
            if (xselesai) {
                xselesai = false;
                castle.gotoAndPlay(15);
            }
        } else {
            // gotoAndStop(floor(10*hp/20000)); frame 0 (hp < 2000) behaves like frame 1
            castle.gotoAndStop(Math.max(1, (int) Math.floor(10 * (hp / 20000))));
            castle.awalBar = hp / 20000; // bar.bar_mc._xscale
            // AS (8571-8750 / 9554-9725): smoke, debris, fire/water, the big explosion and its sound only
            // on a 1-in-5 roll; the player side always draws the roll, the enemy side only with effects
            // on, and there the ledak_mc list runs on every hit
            boolean roll = side == 1 ? random(5) == 1 : adaEfek && random(5) == 1;
            if (roll) {
                if (adaEfek) {
                    if (hp <= 10000) asap("asap_mc", c.x, c.y, random(25) + 25, random(3) + 10);
                    if (hp <= 5000) asap("asap2_mc", c.x + random(20) - 10, c.y + random(20) - 10, random(25) + 25, random(3) + 10);
                    for (int i = 0; i <= 3; i++) serpih("serpih" + (random(10) + 1), c.x, c.y, false);
                    if (js == 3 || js == 6 || js == 11) {
                        int bykApi = random(6) + 3;
                        for (int i = 0; i <= bykApi; i++) darah("api2_mc", c.x + random(11) - 20, c.y + random(11) - 20, random(13) + 5, 0, random(16) + 1);
                    }
                    if (js == 4 || js == 7 || (side == 2 && js == 8)) {
                        int bykApi = random(6) + 3;
                        for (int i = 0; i <= bykApi; i++) darah("air2_mc", c.x + random(11) - 20, c.y + random(11) - 20, random(25) + 25, 0, 1);
                    }
                    if (js == 1) darah("xpanah_mc", c.x, c.y, c.xscale, c.rotation, 1);
                }
                bigExplosion(c, js);
                if (side == 1) ledakList(c, js);
            }
            if (side == 2) ledakList(c, js);
        }
    }

    /** unit hits: the big explosion and the ledak_mc list run on every hit */
    private void explosionTail(Clip c, int js) {
        bigExplosion(c, js);
        ledakList(c, js);
    }

    /** "if(this.jenisSen >= 13) { backLedak(); meledak x4 + serpih12 x11 }" */
    private void bigExplosion(Clip c, int js) {
        if (js >= 13) {
            audio.backLedak();
            if (adaEfek) {
                for (int i = 0; i <= 3; i++) fxMeledakSlot("meledak_mc", c.x + random(10) - 5, c.y + random(10) - 5, random(50) + 25, 0);
                for (int i = 0; i <= 10; i++) serpih("serpih12", c.x, c.y, true);
            }
        }
    }

    /** ledak_mc x4 for the listed shot ids (effects on) */
    private void ledakList(Clip c, int js) {
        if (adaEfek && isLedak(js)) {
            for (int i = 0; i <= 3; i++) fxMeledakSlot("ledak_mc", c.x + random(10) - 5, c.y + random(10) - 5, random(50) + 25, 0);
        }
    }

    private static boolean isLedak(int js) {
        switch (js) {
            case 15: case 17: case 18: case 19: case 20: case 23: case 24: case 26: case 28: case 29: case 30:
            case 32: case 33: case 34: case 36:
                return true;
            default:
                return false;
        }
    }

    private static boolean isLis(int js) {
        switch (js) {
            case 24: case 27: case 35: case 36: case 39: case 40: case 42: case 43: case 50: case 53: case 57:
                return true;
            default:
                return false;
        }
    }

    private void unitHit(Clip c, int side, Clip target) {
        int js = c.jenisSen;
        if (target != null && target.jenisSen <= 24) {
            if (adaEfek) {
                darah("darah_mc", c.x + random(16) - 7, c.y + random(16) - 7, random(50) + 50, random(360), 1);
            }
            audio.backDarah();
        }
        // AS 9751: the enemy fire shot plays backApi before the effects check
        if (side == 2 && (js == 3 || js == 6 || js == 11)) audio.play("backApi");
        if (adaEfek) {
            int off = side == 1 ? 0 : 1;
            if (js == 3 || js == 6 || js == 11) {
                int bykApi = random(6) + 3;
                for (int i = 0; i <= bykApi; i++) {
                    float x = off == 0 ? c.x + random(11) - 20 : c.x + random(21) - 10;
                    float y = off == 0 ? c.y + random(11) - 20 : c.y + random(21) - 10;
                    darah("api2_mc", x, y, random(9) + 3, 0, random(16) + 1);
                }
            } else if (js == 4 || js == 7 || js == 8) {
                int bykApi = random(6) + 3;
                for (int i = 0; i <= bykApi; i++) {
                    float x = off == 0 ? c.x + random(11) - 20 : c.x + random(21) - 10;
                    float y = off == 0 ? c.y + random(11) - 20 : c.y + random(21) - 10;
                    darah("air2_mc", x, y, random(25) + 25, 0, 1);
                }
            }
        }
        explosionTail(c, js);
        if (adaEfek && isLis(js)) {
            for (int i = 0; i <= 2; i++) fxMeledakSlot("lis_mc", c.x + random(21) - 10, c.y + random(21) - 10, random(50) + 50, 0);
        }
        if (adaEfek && (js == 51 || js == 52)) {
            for (int i = 0; i <= 2; i++) fxMeledakSlot("listesla_mc", c.x + random(21) - 10, c.y + random(21) - 10, random(50) + 50, 0);
        }
        if (target == null) return;
        if (target.masihHidup) {
            target.rotation += random(11) - 5;
            target.nyawa -= c.damage;
            if (side == 1) xscore += (int) Math.ceil(target.jenisSen * jenisLevel);
        }
        if (target.nyawa <= 0 && target.masihHidup) kill(c, side, target);
    }

    private void kill(Clip c, int side, Clip target) {
        int js = c.jenisSen;
        IntArray arr = side == 1 ? arrayMusuh : arrayJagoan;
        for (int zi = 0; zi < arr.size; zi++) {
            if (arr.get(zi) == target.ke2) {
                arr.removeIndex(zi);
                break;
            }
        }
        float price = data.zharga[target.jenisSen];
        if (side == 1) {
            if ("tower".equals(c.jenisPasukan)) zuang += (float) Math.floor(price * 1.5f);
            else zuang += (float) Math.floor(price * 0.8f);
        } else {
            if ("tower".equals(c.jenisPasukan)) zuang2 += (float) Math.floor(price * lvl(1, 1.5f, 2, 2.5f));
            else zuang2 += (float) Math.floor(price * lvl(1, 0.8f, 1, 1));
        }
        if (target.jenisSen <= 24) {
            if (target.jenisSen >= 9 && target.jenisSen <= 11) audio.play("backKuda");
            else audio.backMati();
            if (adaEfek) {
                for (int i = 0; i <= 5; i++) {
                    float x = side == 1 ? c.x + 25 + random(11) - 20 : c.x + random(21) + 10;
                    float y = side == 1 ? c.y + 25 + random(11) - 20 : c.y + random(21) + 10;
                    decal("darah2_mc", x, y, random(50) + 50, random(360));
                }
            }
        } else if (adaEfek) {
            for (int i = 0; i <= 10; i++) asap(random(2) == 1 ? "asap2_mc" : "asap_mc", c.x + random(20) - 10, c.y + random(20) - 10, random(25) + 25, random(15) + 1);
        }
        target.masihHidup = false;
        target.onEnterFrame = null;
        int dalamKe = target.depth;
        int goKe = target.frame;
        float xKe = target.x, yKe = target.y;
        int xrand = random(3);
        String v = side == 1 ? "2" : "1"; // victims of the player are enemies (mati2), and vice versa
        String sym;
        int jsT = target.jenisSen;
        if (jsT <= 3) sym = "mati" + v + "_mc" + (xrand + 1);
        else if (jsT <= 7) sym = "xmati" + v + "_mc" + (xrand + 1);
        else if (jsT <= 11) sym = "mati3_mc" + (side == 1 ? "2" : "1");
        else if (jsT <= 15) sym = "ymati" + v + "_mc";
        else {
            target.visible = false;
            removeClip(target);
            if (adaEfek) fxMeledakSlot("meledak_mc", c.x + random(10) - 5, c.y + random(10) - 5, random(150) + 100, 0);
            sym = null; // invisible ymati clip: nothing to draw
        }
        if (sym != null) {
            Clip m = attach(Clip.Kind.DEATH, sym, dalamKe); // replaces the unit at its depth
            m.xscale = m.yscale = 65;
            m.x = xKe;
            m.y = yKe;
            m.frame = goKe;
            m.rotation += random(20) - 10;
            m.deathLength = lengths.frames("d_" + sym + "_" + goKe);
        } else {
            removeClip(target);
        }
        if (side == 1) {
            ygSerang1++;
            jmlPasukan2--;
            xjmlPasukan2--;
        } else {
            ygSerang2++;
            jmlPasukan1--;
            xjmlPasukan1--;
        }
        // AS 9111 / 10113: backLedak plays on the kill regardless of the effects setting
        if (js >= 13) audio.backLedak();
        if (adaEfek) {
            if (js == 4 || js == 7 || js == 8) for (int i = 0; i <= 5; i++) decal("water2_mc", c.x + 25 + random(11) - 20, c.y + 25 + random(11) - 20, random(75) + 50, random(360));
            if (js >= 13) {
                for (int i = 0; i <= 3; i++) fxMeledakSlot("meledak_mc", c.x + random(10) - 5, c.y + random(10) - 5, random(50) + 25, 0);
                for (int i = 0; i <= 10; i++) serpih("serpih12", c.x, c.y, true);
            }
            if (isLedak(js)) for (int i = 0; i <= 3; i++) fxMeledakSlot("ledak_mc", c.x + random(10) - 5, c.y + random(10) - 5, random(50) + 25, 0);
            if (isLis(js)) for (int i = 0; i <= 2; i++) fxMeledakSlot("lis_mc", c.x + random(21) - 10, c.y + random(21) - 10, random(50) + 50, 0);
            if (js == 47 || js == 48 || js == 55) fxAsapSlot("ledakion_mc", c.x + random(20) - 10, c.y + random(20) - 10, random(50) + 25, 0, 1);
            if (js == 56 || js == 58) fxAsapSlot("ledakion_mc2", c.x + random(20) - 10, c.y + random(20) - 10, random(50) + 25, 0, 1);
            if (js == 51 || js == 52) for (int i = 0; i <= 2; i++) fxMeledakSlot("listesla_mc", c.x + random(21) - 10, c.y + random(21) - 10, random(50) + 50, 0);
            if (js == 59 || js == 60) fxMeledakSlot("ledakatom_mc", c.x + random(21) - 10, c.y + random(21) - 10, random(50) + 50, 0);
        }
    }

    // =====================================================================================
    // effects
    // =====================================================================================

    /** Frame counts of the effect timelines (the last frame calls removeMovieClip(this)). */
    private static int fxFrames(String sym) {
        switch (sym) {
            case "ledak_mc": case "ledakion_mc": case "ledakion_mc2": case "darah_mc": case "air2_mc":
            case "xpanah_mc": case "meledak_mc": case "splash_mc":
                return 15;
            case "ledakson_mc": return 30;
            case "ledakion": case "ledakion2": return 10;
            case "ledakatom_mc": return 5;
            case "lis_mc": return 6;
            case "listesla_mc": return 3;
            case "darah2_mc": case "water2_mc": return 100;
            case "api2_mc": return 35;
            case "kilat_mc": return 22;
            default: return 1;
        }
    }

    private static int fxStart(String sym, Battle b) {
        switch (sym) {
            case "darah2_mc": case "water2_mc": return b.random(20) + 1;
            case "api2_mc": return b.random(16) + 1;
            case "kilat_mc": return b.random(15) + 1;
            default: return 1;
        }
    }

    private Clip fx(String sym, int depth, float x, float y, float scale, float rotation) {
        Clip e = attach(Clip.Kind.EFFECT, sym, depth);
        e.x = x;
        e.y = y;
        e.xscale = e.yscale = scale;
        e.rotation = rotation;
        e.totalFrames = fxFrames(sym);
        e.frame = fxStart(sym, this);
        return e;
    }

    private void fxMeledakSlot(String sym, float x, float y, float scale, float rotation) {
        fx(sym, meledakKe, x, y, scale, rotation);
        meledakKe++;
        if (meledakKe >= 192000) meledakKe = 190000;
    }

    private void fxAsapSlot(String sym, float x, float y, float scale, float rotation, float speed) {
        Clip e = fx(sym, asapKe, x, y, scale, rotation);
        e.speed = speed;
        asapKe++;
        if (asapKe >= 201000) asapKe = 200000;
    }

    /** smoke puff with enterAsap */
    private void asap(String sym, float x, float y, float scale, float speed) {
        Clip e = fx(sym, asapKe, x, y, scale, random(360));
        e.speed = speed;
        e.onEnterFrame = this::enterAsap;
        asapKe++;
        if (asapKe >= 201000) asapKe = 200000;
    }

    /** debris with enterSerpih; meledakSlot = uses the meledakKe counter (else serpihKe) */
    private Clip serpih(String sym, float x, float y, boolean meledakSlot) {
        int depth = meledakSlot ? meledakKe : serpihKe;
        Clip e = fx(sym, depth, x, y, random(5) + 3, random(360));
        e.speed = random(10) + 5;
        e.rand = random(2);
        e.speedY = random(5) + 2;
        e.onEnterFrame = this::enterSerpih;
        if (meledakSlot) {
            meledakKe++;
            if (meledakKe >= 192000) meledakKe = 190000;
        } else {
            serpihKe++;
            if (serpihKe >= 111000) serpihKe = 110000;
        }
        return e;
    }

    /** darahKe layer (grows without wrapping: the original resets the misspelled "derahKe") */
    private void darah(String sym, float x, float y, float scale, float rotation, int startFrame) {
        Clip e = fx(sym, darahKe, x, y, scale, rotation);
        if (startFrame > 1) e.frame = startFrame;
        darahKe++;
    }

    /** ground decals below the units (darah2Ke 424..823, wrapping) */
    private void decal(String sym, float x, float y, float scale, float rotation) {
        fx(sym, darah2Ke, x, y, scale, rotation);
        darah2Ke++;
        if (darah2Ke >= batasDarah2) darah2Ke = darahAwal2;
    }

    private void enterAsap(Clip c) {
        if (xpaused) return;
        c.y -= c.speed / 1.5f;
        if (random(2) == 0) c.x -= 0.5f;
        else c.x += 0.5f;
        c.alpha -= random(4) + 1;
        if (c.alpha <= 0) removeClip(c);
    }

    private void enterSerpih(Clip c) {
        if (xpaused) return;
        c.y -= c.speed;
        if (c.rand == 0) c.x -= c.speedY;
        else c.x += c.speedY;
        c.rotation += 5;
        c.speed--;
        if (c.speed <= -10) removeClip(c);
    }

    // =====================================================================================
    // end
    // =====================================================================================

    /** sudahSelesai("menang"/"kalah") called by frame 65 of the destroyed castle. */
    private void sudahSelesai(boolean win) {
        ended = true;
        idWaktu = idAI = idAI2 = idSementara = idSementara2 = false;
        if (listener != null) listener.finished(win);
    }

    public int money() {
        return (int) zuang;
    }

    public Array<Clip> unitsOf(int side) {
        Array<Clip> out = new Array<>();
        for (Clip c : list.values()) if (c.kind == Clip.Kind.UNIT && c.jenis == side) out.add(c);
        return out;
    }
}
