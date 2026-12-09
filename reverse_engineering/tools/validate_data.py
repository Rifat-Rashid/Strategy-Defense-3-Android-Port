"""Independent validator: re-reads DoAction_2.as with a LINE-BASED scanner (different technique
from data_extract.py / extract_ai.py, which use regex + AST) and asserts the generated JSON matches.

Usage:  python -I reverse_engineering/tools/validate_data.py
Exit code 0 = all checks passed.
"""
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
AS = os.path.join(ROOT, "reverse_engineering", "actionscript_deobf", "scripts", "frame_97", "DoAction_2.as")
DATA = os.path.join(ROOT, "app", "src", "main", "assets", "data")

LINES = [l.strip() for l in open(AS, encoding="utf-8").read().split("\n")]
checks = 0
failures = []


def check(cond, msg):
    global checks
    checks += 1
    if not cond:
        failures.append(msg)


def load(name):
    with open(os.path.join(DATA, name), encoding="utf-8") as f:
        return json.load(f)


def func_lines(name):
    s = next(i for i, l in enumerate(LINES) if l.startswith("function " + name + "("))
    e = next((j for j in range(s + 1, len(LINES)) if LINES[j].startswith("function ")), len(LINES))
    return LINES[s:e]


def num(x):
    f = float(x)
    return int(f) if f == int(f) else f


def eq(a, b):
    return float(a) == float(b)


# ------------------------------------------------------------------ prices / tooltips
prices_src = None
for l in func_lines("mulaiSaja"):
    m = re.match(r"zharga = new Array\((.*)\);", l)
    if m:
        prices_src = [int(x) for x in m.group(1).split(",")]
check(prices_src is not None and len(prices_src) == 61, "zharga not found / not 61 entries")

units = load("units.json")
check(units["prices"] == prices_src, "units.json prices differ from zharga")
tips = {}
cur_box = None
for i, l in enumerate(LINES):
    m = re.match(r"frame\.box(\d+)_btn\.onRollOver = function\(\)$", l)
    if m:
        cur_box = int(m.group(1))
        continue
    if cur_box is not None:
        m = re.match(r'frame\.select = "(.*)";$', l)
        if m:
            tips.setdefault(cur_box, set()).add(m.group(1))
            cur_box = None
        elif l in ("}", "};") or l.startswith("frame.box"):
            cur_box = None
check(sorted(tips) == list(range(1, 61)), "tooltips not found for boxes 1..60")
check(all(len(v) == 1 for v in tips.values()), "tooltip text differs between pages")

# ------------------------------------------------------------------ unit stats (player + enemy)


def scan_stats(fn):
    out = {}
    cur = None
    for l in func_lines(fn):
        m = re.match(r"if\(chara\.jenisSen == (\d+)\)$|else if\(chara\.jenisSen == (\d+)\)$", l)
        if m:
            cur = int(m.group(1) or m.group(2))
            out[cur] = {}
            continue
        m = re.match(r"chara\.(nyawa|jarak|awal|delay|espeed) = ([\d.]+);$", l)
        if m and cur is not None:
            out[cur][m.group(1)] = num(m.group(2))
    return out


pst = scan_stats("munculChara")
est = scan_stats("munculMusuh")
check(pst == est, "player vs enemy stat tables differ in source")
troops = [i for i in range(1, 61) if i % 4]
check(sorted(pst) == troops, "unit stat ids != 45 troop ids")
check(len(units["units"]) == 45, "units.json should have 45 units")
for u in units["units"]:
    i = u["id"]
    s = pst[i]
    check(u["hp"] == s["nyawa"] and u["range"] == s["jarak"] and u["initialCooldown"] == s["awal"]
          and u["cooldown"] == s["delay"] and u["speed"] == s["espeed"], "stats mismatch id %d" % i)
    check(u["price"] == prices_src[i], "price mismatch id %d" % i)
    check(u["era"] == (i - 1) // 4, "era mismatch id %d" % i)
    check(u["domain"] == ("sea" if 37 <= i <= 48 else "air" if 49 <= i <= 60 else "land"), "domain id %d" % i)
    check(u["tooltip"] == next(iter(tips[i])), "tooltip id %d" % i)
    check(u["name"] == u["tooltip"].split(", LIVE")[0], "name id %d" % i)
    dc = "archer" if i <= 3 else "sword" if i <= 7 else "horse" if i <= 11 else "rifle" if i <= 15 else "vehicle"
    check(u["deathClass"] == dc, "deathClass id %d" % i)

# enemy hp / bar multipliers
lvl = None
hp_mult, bar = {}, {}
for l in func_lines("munculMusuh"):
    m = re.match(r'(?:else )?if\(xlevel == "(\w+)"\)$', l)
    if m:
        lvl = m.group(1)
    m = re.match(r"chara\.nyawa \*= ([\d.]+);$", l)
    if m:
        hp_mult[lvl] = num(m.group(1))
    m = re.match(r"chara\.speedBar = (\d+);$", l)
    if m and lvl:
        bar[lvl] = num(m.group(1))
check(units["enemyModifiers"]["hpMultiplierByLevel"] == hp_mult, "enemy hp multipliers")
check(units["enemyModifiers"]["spawnBarSpeedByLevel"] == bar, "enemy spawn bar speeds")

# symbols
for fn, key in (("munculChara", "playerSymbol"), ("munculMusuh", "enemySymbol")):
    sym = {}
    ids = []
    for l in func_lines(fn):
        m = re.match(r"(?:else )?if\((zjenis == \d+(?: \|\| zjenis == \d+)*)\)$", l)
        if m:
            ids = [int(x) for x in re.findall(r"zjenis == (\d+)", m.group(1))]
            continue
        m = re.match(r'chara = attachMovie\("(\w+)"', l)
        if m:
            if ids:
                for k in ids:
                    sym[k] = m.group(1)
                ids = []
            else:
                default = m.group(1)
    for u in units["units"]:
        check(u[key] == sym.get(u["id"], default), "%s id %d" % (key, u["id"]))

# ------------------------------------------------------------------ shots (units + towers + specials)


def scan_shots(lines, id_re):
    out = {}
    cur = None
    cur_id = None
    for l in lines:
        m = re.match(id_re, l)
        if m:
            cur_id = int(m.group(1))
        m = re.match(r'panah = attachMovie\("(\w+)","panah_mc"', l)
        if m and cur_id is not None:
            cur = {"symbol": m.group(1), "visible": True, "sounds": []}
            out.setdefault(cur_id, []).append(cur)
            continue
        if cur is not None:
            m = re.match(r"panah\.speed = ([\d.]+);$", l)
            if m:
                cur["speed"] = num(m.group(1))
            m = re.match(r"panah\.damage = ([\d.]+);$", l)
            if m:
                cur["damage"] = num(m.group(1))
            if l == "panah._visible = false;":
                cur["visible"] = False
            m = re.match(r"(back\w+)\(\);$", l)
            if m:
                cur["sounds"].append(m.group(1))
            if l.startswith("panah.speed *=") or l.startswith("panah.jenisPasukan"):
                cur = None
    return out


ec = func_lines("enterChara")
split = next(i for i, l in enumerate(ec) if l == "diSerang2 = _root[namaIstana1];")
for half_name, half in (("player", ec[:split]), ("enemy", ec[split:])):
    shots = scan_shots(half, r"(?:else )?if\(this\.jenisSen == (\d+)\)$")
    check(sorted(shots) == troops, "unit shots ids (%s half)" % half_name)
    check("panah.speed *= 0.75;" in half, "0.75 factor present (%s)" % half_name)
    for u in units["units"]:
        if u["id"] not in shots:
            continue
        sh = shots[u["id"]][0]
        j = u["shot"]
        ok = (sh["symbol"] == j["symbol"] and eq(sh["speed"], j["speed"]) and eq(sh["damage"], j["damage"])
              and sh["visible"] == j["visible"])
        check(ok, "unit shot %s id %d" % (half_name, u["id"]))
        expected_sounds = j["sounds"] if half_name == "player" else j.get("enemySounds", j["sounds"])
        check(sh["sounds"] == expected_sounds, "unit shot sounds %s id %d" % (half_name, u["id"]))
    # scale
    txt = "\n".join(half)
    check("panah._xscale = 8;" in txt and "panah._xscale = 10;" in txt, "scale constants (%s)" % half_name)
for u in units["units"]:
    check(u["shot"]["scale"] == (8 if u["id"] == 11 else 10), "scale id %d" % u["id"])

# towers
towers = load("towers.json")
check(len(towers["towers"]) == 15, "15 towers")
for fn, mult_expected in (("enterTower", False), ("enterTower2", True)):
    sh = scan_shots(func_lines(fn), r"(?:else )?if\(this\.jenisSen == (\d+)\)$")
    check(sorted(sh) == list(range(4, 61, 4)), "tower shot ids " + fn)
    check(("xlevel" in "\n".join(func_lines(fn))) == mult_expected, "difficulty multiplier presence in " + fn)
    check("speed *= 0.75" not in "\n".join(func_lines(fn)), "no 0.75 on tower shots " + fn)
    for t in towers["towers"]:
        s = sh[t["id"]][0]
        check(s["symbol"] == t["shot"]["symbol"] and eq(s["speed"], t["shot"]["speed"])
              and eq(s["damage"], t["shot"]["damage"]) and s["sounds"] == t["shot"]["sounds"],
              "tower shot %s id %d" % (fn, t["id"]))


def scan_tower_stats(fn):
    out = {}
    cur = None
    for l in func_lines(fn):
        m = re.match(r"(?:else )?if\(qindi == (\d+)\)$", l)
        if m:
            cur = int(m.group(1))
        m = re.match(r"towerBaru\.(jarak|awal|delay) = (\d+);$", l)
        if m:
            out.setdefault(cur, {})[m.group(1)] = int(m.group(2))
    return out


for fn in ("zbuatTower", "qbuatTower", "qbuatTower22"):
    st = scan_tower_stats(fn)
    for t in towers["towers"]:
        s = st[t["id"]]
        check(s["jarak"] == t["range"] and s["awal"] == t["initialCooldown"] and s["delay"] == t["cooldown"],
              "tower stats %s id %d" % (fn, t["id"]))
for t in towers["towers"]:
    check(t["price"] == prices_src[t["id"]], "tower price %d" % t["id"])
    check(t["tooltip"] == next(iter(tips[t["id"]])), "tower tooltip %d" % t["id"])
    check(t["index"] * 4 == t["id"] and t["symbol"] == "tower%d_mc" % t["index"], "tower symbol/index %d" % t["id"])
lv = None
tm = {}
for l in func_lines("enterTower2"):
    m = re.match(r'(?:else )?if\(xlevel == "(\w+)"\)$', l)
    if m:
        lv = m.group(1)
    m = re.match(r"panah\.damage \*= ([\d.]+);$", l)
    if m:
        tm[lv] = num(m.group(1))
check(towers["enemyDamageMultiplierByLevel"] == tm, "enemy tower damage multipliers")

# specials
ab = load("abilities.json")
for fn, var in (("theSpecialOne", "jenisSen"), ("theSpecialTwo", "jenisSen2")):
    sh = scan_shots(func_lines(fn), r"(?:else )?if\(" + var + r" == (\d+)\)$")
    check(sorted(sh) == list(range(1, 16)), "special ids " + fn)
    for s in ab["specials"]:
        got = sh[s["index"]]
        if "variants" in s:
            check(len(got) == 2 and [g["symbol"] for g in got] == [v["symbol"] for v in s["variants"]], "special variants symbols")
            # speed/damage come after the variant branch: scan separately
        else:
            g = got[0]
            check(g["symbol"] == s["symbol"] and eq(g["speed"], s["speed"]) and eq(g["damage"], s["damage"])
                  and g["sounds"] == s["sounds"], "special %s idx %d" % (fn, s["index"]))
    txt = "\n".join(func_lines(fn))
    check("panah.speed *= 0.75;" in txt and "panah.damage *= 2.5;" in txt, "special multipliers " + fn)
    check(("xlevel" in txt) == (fn == "theSpecialTwo"), "difficulty only in enemy special")
    # effect ids
    effs = {}
    cur = None
    for l in func_lines(fn):
        m = re.match(r"(?:else )?if\(" + var + r" == (\d+)\)$", l)
        if m:
            cur = int(m.group(1))
        m = re.match(r"panah\.jenisSen = (\d+);$", l)
        if m and cur:
            effs.setdefault(cur, []).append(int(m.group(1)))
    for s in ab["specials"]:
        want = [v["effectId"] for v in s["variants"]] if "variants" in s else [s["effectId"]]
        check(effs[s["index"]] == want, "effect id %s idx %d" % (fn, s["index"]))
v14 = next(s for s in ab["specials"] if s["index"] == 14)
check(v14["speed"] == 20 and v14["damage"] == 150, "special 14 speed/damage")
titles = None
for l in func_lines("mulaiSaja"):
    m = re.match(r"judulSpecial = new Array\((.*)\);", l)
    if m:
        titles = re.findall(r'"([^"]*)"', m.group(1))
check([s["title"] for s in ab["specials"]] == titles[1:], "special titles")

# ------------------------------------------------------------------ maps
maps = load("maps.json")
w = func_lines("winit")
cur = None
src_maps = {}
for l in w:
    m = re.match(r"(?:else )?if\(jenisMaping == (\d+)\)$", l)
    if m:
        cur = int(m.group(1))
    m = re.match(r"mapping = (\[\[.*\]\]);$", l)
    if m:
        src_maps[cur] = json.loads(m.group(1))
check(sorted(src_maps) == list(range(1, 7)), "6 maps in source")
check([m["id"] for m in maps["maps"]] == list(range(1, 7)), "map ids")
for m in maps["maps"]:
    check(m["mapping"] == src_maps[m["id"]], "mapping map %d" % m["id"])
    check(len(m["mapping"]) == 19 and all(len(r) == 19 for r in m["mapping"]), "19x19 map %d" % m["id"])
    # runtime mapping: re-derive with an independent formulation
    rt = []
    for row in m["mapping"]:
        rt.append([0 if v in (7, 15, 2, -2, 3, -3, 11, 12, 13, 14) else 1 if v in (8, 5) else v for v in row])
    check(m["runtimeMapping"] == rt, "runtimeMapping map %d" % m["id"])
check({m["id"]: m["name"] for m in maps["maps"]} == {1: "CLASSIC", 2: "STRAIGHT", 3: "ZIGZAG", 4: "CROSS", 5: "NEAR", 6: "REVERSE"}, "map names")
for m in maps["maps"]:
    exp = (4000, 2) if m["id"] == 4 else (3000, 1.5) if m["id"] in (3, 5, 6) else (2500, 1)
    check(m["startMoney"]["player"] == exp[0] and m["startMoney"]["enemy"] == exp[0] and m["bonusMultiplier"] == exp[1],
          "map money %d" % m["id"])
    check(m["playerSpawnFrame"] == (2 if m["id"] in (3, 4, 6) else 1), "player frame %d" % m["id"])
    check(m["enemySpawnFrame"] == (4 if m["id"] in (4, 6) else 3), "enemy frame %d" % m["id"])
src_txt = "\n".join(LINES)
check("jenisMaping == 3 || jenisMaping == 4 || jenisMaping == 6" in src_txt, "player frame condition in source")
check("jenisMaping == 4 || jenisMaping == 6" in src_txt, "enemy frame condition in source")
check("jenisMaping == 3 || jenisMaping == 5 || jenisMaping == 6" in src_txt, "money condition in source")

# ------------------------------------------------------------------ technology
tech = load("technology.json")
bonuses = []
for l in func_lines("kurangWaktu"):
    m = re.match(r"zuang \+= (\d+);$", l)
    if m:
        bonuses.append(int(m.group(1)))
check(bonuses == [t["moneyBonusEach"] for t in tech["transitions"]] and len(bonuses) == 14, "era bonuses")
check(tech["eraTimer"]["defaultDelaySeconds"] == 60 and tech["eraTimer"]["validRangeSeconds"] == [10, 180], "delay range")
f91 = open(os.path.join(ROOT, "reverse_engineering", "actionscript_deobf", "scripts", "frame_91", "DoAction.as"), encoding="utf-8").read()
check("delaytime < 10" in f91 and "delaytime > 180" in f91 and "delaytime = 60" in f91, "delay validation in frame 91")
check(tech["armyCap"]["perSide"] == 50 and "xjmlPasukan1 >= 50" in src_txt and "xjmlPasukan2 < 50" in src_txt, "army cap")
mult = tech["applyAfterEachTransition"]["difficultyMultipliers"]
check(mult == {"easy": {"player": 1.25, "enemy": 0.75}, "normal": {"player": 1, "enemy": 1}, "hard": {"player": 1, "enemy": 1},
               "extreme": {"player": 0.75, "enemy": 1.25}}, "era money multipliers")
check("zuang *= 1.25;" in src_txt and "zuang2 *= 0.75;" in src_txt and "zuang *= 0.75;" in src_txt and "zuang2 *= 1.25;" in src_txt, "mult in source")

# ------------------------------------------------------------------ difficulty
diff = load("difficulty.json")
check([diff["levels"][k]["scoreMultiplier"] for k in ("easy", "normal", "hard", "extreme")] == [1, 2, 4, 8], "score multipliers")
check([diff["levels"][k]["enemyHpMultiplier"] for k in ("easy", "normal", "hard", "extreme")] == [0.6, 1, 1.4, 1.8], "hp multipliers")
check([diff["levels"][k]["enemySpawnBarSpeed"] for k in ("easy", "normal", "hard", "extreme")] == [20, 24, 28, 32], "bar speeds")
check([diff["levels"][k]["enemyKillReward"]["towerKill"] for k in ("easy", "normal", "hard", "extreme")] == [1, 1.5, 2, 2.5], "tower kill rewards")
check([diff["levels"][k]["enemyKillReward"]["unitKill"] for k in ("easy", "normal", "hard", "extreme")] == [1, 0.8, 1, 1], "unit kill rewards")
check(diff["playerKillReward"]["towerOrSpecialKill"] == 1.5 and diff["playerKillReward"]["unitKill"] == 0.8, "player rewards")

# ------------------------------------------------------------------ AI (flatten check)
ai = load("ai.json")


def scan_ai(fn, money, spawn):
    """Return {era: [(check, deduct, spawn), ...]} in source order."""
    out = {}
    era = None
    pend = None
    ded = None
    for l in func_lines(fn):
        m = re.match(r"(?:else )?if\(pasukanKe == (\d+)\)$", l)
        if m:
            era = int(m.group(1))
            out[era] = []
            continue
        if era is None:
            continue
        m = re.match(r"(?:else )?if\(%s >= zharga\[(\d+)\]\)$" % money, l)
        if m:
            pend = int(m.group(1))
            ded = None
            continue
        m = re.match(r"%s -= zharga\[(\d+)\];$" % money, l)
        if m and pend is not None:
            ded = int(m.group(1))
            continue
        m = re.match(r"%s\((\d+)\);$" % spawn, l)
        if m and pend is not None:
            out[era].append((pend, ded, int(m.group(1))))
            pend = None
    return out


for key, fn, money, spawn in (("enemy", "kompAI", "zuang2", "munculMusuh"), ("demo", "kompAI2", "zuang", "munculChara")):
    src_ai = scan_ai(fn, money, spawn)
    check(sorted(src_ai) == list(range(15)), "AI eras in source " + key)
    for e in ai[key]:
        flat = [(o["check"], o["deduct"], o["spawn"]) for g in e["groups"] for o in g] + \
               [(o["check"], o["deduct"], o["spawn"]) for o in e["fallback"]]
        check(flat == src_ai[e["era"]], "AI %s era %d option sequence" % (key, e["era"]))
        check(e["tower"] == 4 * (e["era"] + 1), "AI tower id era %d" % e["era"])
        check(e["towerBeforeSpawn"] == (e["era"] != 0), "AI tower order era %d" % e["era"])
        check(e["drandRange"] == (1 if e["era"] <= 9 else 2 if e["era"] <= 11 else 3), "AI drandRange era %d" % e["era"])
        check(len(e["groups"]) == e["drandRange"], "AI groups era %d" % e["era"])
# group sizes from rand = random(n)
for key, fn in (("enemy", "kompAI"), ("demo", "kompAI2")):
    sizes = {}
    era = None
    for l in func_lines(fn):
        m = re.match(r"(?:else )?if\(pasukanKe == (\d+)\)$", l)
        if m:
            era = int(m.group(1))
            sizes[era] = []
        m = re.match(r"rand = random\((\d+)\);$", l)
        if m:
            sizes[era].append(int(m.group(1)))
    for e in ai[key]:
        check(sizes[e["era"]] == [len(g) for g in e["groups"]], "AI group sizes %s era %d" % (key, e["era"]))

print("checks run: %d" % checks)
if failures:
    print("FAILURES (%d):" % len(failures))
    for f in failures[:50]:
        print("  -", f)
    sys.exit(1)
print("ALL VALIDATION CHECKS PASSED")
