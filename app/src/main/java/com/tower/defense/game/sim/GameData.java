package com.tower.defense.game.sim;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/**
 * Original data tables extracted from DoAction_2.as (assets/data/*.json, see
 * reverse_engineering/reports/data_extraction_report.md). Indices follow the original ids:
 * slots 1..60, where 4,8,..,60 are towers and the rest are troops.
 */
public final class GameData {
    public static final class Shot {
        public String symbol;
        public float speed, damage;
        public boolean visible = true;
        public int scale;
        public String[] sounds, enemySounds;
    }

    public static final class Unit {
        public int id, era, price;
        public String name, tooltip, domain, playerSymbol, enemySymbol;
        public float hp, range, speed;
        public int initialCooldown, cooldown;
        public Shot shot;
    }

    public static final class Tower {
        public int id, price;
        public String name, symbol, tooltip, addedMessage;
        public float range;
        public int initialCooldown, cooldown;
        public Shot shot;
    }

    public static final class Special {
        public int index;
        public String title;
        public String[] symbols;       // 1 or 2 variants
        public int[] effectIds;
        public String[][] sounds;
        public float speed, damage;
        public boolean sky;
        public int scale;
    }

    public static final class Option {
        public int check, deduct, spawn;
    }

    public static final class Era {
        public int tower;
        public boolean towerBeforeSpawn;
        public int drandRange;
        public Option[][] groups;
        public Option[] fallback;
    }

    public static final class MapDef {
        public int id;
        public String name;
        public int[][] mapping; // [j][i]
    }

    /** zharga: prices of slots 0..60 */
    public final int[] zharga = new int[61];
    public final Unit[] units = new Unit[61];
    public final Tower[] towers = new Tower[61];
    public final Special[] specials = new Special[16];
    public final String[] judulSpecial = new String[16];
    public final Era[] enemyAi = new Era[15];
    public final Era[] demoAi = new Era[15];
    public final MapDef[] maps = new MapDef[7];

    /** Reads a data file (path relative to the assets folder, e.g. "data/units.json") as text. */
    public interface Source {
        String read(String path);
    }

    /** Loads the tables from the app's assets. */
    public GameData() {
        this(path -> Gdx.files.internal(path).readString("UTF-8"));
    }

    public GameData(Source src) {
        JsonReader r = new JsonReader();
        JsonValue u = r.parse(src.read("data/units.json"));
        JsonValue prices = u.get("prices");
        if (prices != null && prices.isArray()) {
            int i = 0;
            for (JsonValue v = prices.child; v != null && i < 61; v = v.next) zharga[i++] = v.asInt();
        }
        for (JsonValue v = u.get("units").child; v != null; v = v.next) {
            Unit x = new Unit();
            x.id = v.getInt("id");
            x.era = v.getInt("era");
            x.price = v.getInt("price");
            x.name = v.getString("name");
            x.tooltip = v.getString("tooltip", x.name);
            x.domain = v.getString("domain", "land");
            x.playerSymbol = v.getString("playerSymbol");
            x.enemySymbol = v.getString("enemySymbol");
            x.hp = v.getFloat("hp");
            x.range = v.getFloat("range");
            x.speed = v.getFloat("speed");
            x.initialCooldown = v.getInt("initialCooldown");
            x.cooldown = v.getInt("cooldown");
            x.shot = shot(v.get("shot"));
            units[x.id] = x;
            zharga[x.id] = x.price;
        }
        JsonValue t = r.parse(src.read("data/towers.json"));
        for (JsonValue v = t.get("towers").child; v != null; v = v.next) {
            Tower x = new Tower();
            x.id = v.getInt("id");
            x.price = v.getInt("price");
            x.name = v.getString("name");
            x.symbol = v.getString("symbol");
            x.tooltip = v.getString("tooltip", x.name);
            x.addedMessage = v.getString("addedMessage", x.name + " ADDED");
            x.range = v.getFloat("range");
            x.initialCooldown = v.getInt("initialCooldown");
            x.cooldown = v.getInt("cooldown");
            x.shot = shot(v.get("shot"));
            towers[x.id] = x;
            zharga[x.id] = x.price;
        }
        JsonValue a = r.parse(src.read("data/abilities.json"));
        judulSpecial[0] = "";
        for (JsonValue v = a.get("specials").child; v != null; v = v.next) {
            Special s = new Special();
            s.index = v.getInt("index");
            s.title = v.getString("title");
            s.speed = v.getFloat("speed");
            s.damage = v.getFloat("damage");
            s.sky = "sky".equals(v.getString("origin", "castle"));
            s.scale = v.getInt("scale", 10);
            JsonValue vars = v.get("variants");
            if (vars != null) {
                s.symbols = new String[vars.size];
                s.effectIds = new int[vars.size];
                s.sounds = new String[vars.size][];
                int i = 0;
                for (JsonValue q = vars.child; q != null; q = q.next, i++) {
                    s.symbols[i] = q.getString("symbol");
                    s.effectIds[i] = q.getInt("effectId");
                    s.sounds[i] = q.get("sounds").asStringArray();
                }
            } else {
                s.symbols = new String[]{v.getString("symbol")};
                s.effectIds = new int[]{v.getInt("effectId")};
                s.sounds = new String[][]{v.get("sounds").asStringArray()};
            }
            specials[s.index] = s;
            judulSpecial[s.index] = s.title;
        }
        JsonValue ai = r.parse(src.read("data/ai.json"));
        readAi(ai.get("enemy"), enemyAi);
        readAi(ai.get("demo"), demoAi);
        JsonValue m = r.parse(src.read("data/maps.json"));
        for (JsonValue v = m.get("maps").child; v != null; v = v.next) {
            MapDef d = new MapDef();
            d.id = v.getInt("id");
            d.name = v.getString("name");
            JsonValue rows = v.get("mapping");
            d.mapping = new int[rows.size][];
            int j = 0;
            for (JsonValue row = rows.child; row != null; row = row.next) d.mapping[j++] = row.asIntArray();
            maps[d.id] = d;
        }
    }

    private static Shot shot(JsonValue v) {
        Shot s = new Shot();
        s.symbol = v.getString("symbol");
        s.speed = v.getFloat("speed");
        s.damage = v.getFloat("damage");
        s.visible = v.getBoolean("visible", true);
        s.scale = v.getInt("scale", 10);
        s.sounds = v.has("sounds") ? v.get("sounds").asStringArray() : new String[0];
        s.enemySounds = v.has("enemySounds") ? v.get("enemySounds").asStringArray() : s.sounds;
        return s;
    }

    private static void readAi(JsonValue arr, Era[] out) {
        for (JsonValue v = arr.child; v != null; v = v.next) {
            Era e = new Era();
            e.tower = v.getInt("tower");
            e.towerBeforeSpawn = v.getBoolean("towerBeforeSpawn");
            e.drandRange = v.getInt("drandRange", 1);
            JsonValue g = v.get("groups");
            e.groups = new Option[g.size][];
            int gi = 0;
            for (JsonValue grp = g.child; grp != null; grp = grp.next) e.groups[gi++] = options(grp);
            e.fallback = options(v.get("fallback"));
            out[v.getInt("era")] = e;
        }
    }

    private static Option[] options(JsonValue arr) {
        Option[] o = new Option[arr.size];
        int i = 0;
        for (JsonValue q = arr.child; q != null; q = q.next, i++) {
            o[i] = new Option();
            o[i].check = q.getInt("check");
            o[i].deduct = q.getInt("deduct");
            o[i].spawn = q.getInt("spawn");
        }
        return o;
    }
}
