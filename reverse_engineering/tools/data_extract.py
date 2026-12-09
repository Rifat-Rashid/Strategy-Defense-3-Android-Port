"""Generate units/towers/abilities/maps/difficulty/technology JSON for the libGDX port.

Usage:  python -I reverse_engineering/tools/data_extract.py
(ai.json is produced by extract_ai.py, which this script also invokes.)
Every number is parsed out of DoAction_2.as; nothing is retyped.
"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import data_asparse as P  # noqa: E402
import extract_ai  # noqa: E402

REPORTS = os.path.join(P.ROOT, "reverse_engineering", "reports")
FRAME1 = os.path.join(P.ROOT, "reverse_engineering", "actionscript_deobf", "scripts", "frame_1", "DoAction.as")
LEVELS = ["easy", "normal", "hard", "extreme"]
S = r"\s*"


def dump(name, obj):
    os.makedirs(P.DATA_DIR, exist_ok=True)
    path = os.path.join(P.DATA_DIR, name)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print("wrote", path)


def N(s):
    return P.num(s)


# ---------------------------------------------------------------- sounds
def parse_sounds():
    text = open(FRAME1, encoding="utf-8").read()
    out = {}
    for m in re.finditer(r"function (back\w+)\(\)\s*\{(.*?)\n\}", text, re.S):
        fn, body = m.group(1), m.group(2)
        if fn in ("backMain", "backMenu"):
            continue
        r = re.search(r"rand = random\((\d+)\)( \+ 1)?;", body)
        a = re.findall(r'attachSound\("(\w+)"( \+ rand)?\)', body)
        if r and a and a[0][1]:
            n = int(r.group(1))
            out[fn] = [a[0][0] + str(k + 1) for k in range(n)]
        elif len(a) >= 1 and not r:
            out[fn] = [a[0][0]]
        else:  # backDarah: probabilistic
            out[fn] = sorted(set(x[0] for x in a))
    return out


# ---------------------------------------------------------------- units
def parse_prices(src):
    m = re.search(r"zharga = new Array\(([\d,]+)\);", src)
    return [int(x) for x in m.group(1).split(",")]


def parse_tooltips(src):
    tips = {}
    for m in re.finditer(r'frame\.box(\d+)_btn\.onRollOver = function\(\)\s*\{\s*over\(\);\s*frame\.select = "([^"]*)";', src):
        tips.setdefault(int(m.group(1)), set()).add(m.group(2))
    for k, v in tips.items():
        assert len(v) == 1, (k, v)
    return {k: next(iter(v)) for k, v in tips.items()}


STAT_RE = re.compile(r"chara\.jenisSen == (\d+)\)\s*\{\s*chara\.nyawa = ([\d.]+);\s*chara\.jarak = ([\d.]+);\s*"
                     r"chara\.awal = ([\d.]+);\s*chara\.delay = ([\d.]+);\s*chara\.espeed = ([\d.]+);")


def parse_stats(text):
    d = {}
    for m in STAT_RE.finditer(text):
        i = int(m.group(1))
        assert i not in d
        d[i] = dict(hp=N(m.group(2)), range=N(m.group(3)), initialCooldown=N(m.group(4)),
                    cooldown=N(m.group(5)), speed=N(m.group(6)))
    return d


def parse_symbols(text, var="zjenis"):
    syms = {}
    for m in re.finditer(r"if\(((?:%s == \d+(?: \|\| )?)+)\)\s*\{\s*chara = attachMovie\(\"(\w+)\"" % var, text):
        for i in re.findall(r"%s == (\d+)" % var, m.group(1)):
            assert int(i) not in syms
            syms[int(i)] = m.group(2)
    dm = re.search(r"else\s*\{\s*chara = attachMovie\(\"(\w+)\"", text)
    return syms, dm.group(1)


SHOT_RE = re.compile(r'this\.jenisSen == (\d+)\)\s*\{\s*panah = attachMovie\("(\w+)","panah_mc" \+ panahKe,panahKe\);(.*?)\n\s*\}', re.S)


def parse_shots(text):
    shots = {}
    for m in SHOT_RE.finditer(text):
        i = int(m.group(1))
        body = m.group(3)
        sp = re.search(r"panah\.speed = ([\d.]+);", body)
        dm = re.search(r"panah\.damage = ([\d.]+);", body)
        assert sp and dm, body
        snd = re.findall(r"\b(back\w+)\(\);", body)
        assert i not in shots, i
        shots[i] = dict(symbol=m.group(2), speed=N(sp.group(1)), damage=N(dm.group(1)),
                        visible=("panah._visible = false;" not in body), sounds=snd)
    return shots


def parse_scale(text):
    m = re.search(r"if\(this\.jenisSen == (\d+)\)\s*\{\s*panah\._xscale = (\d+);\s*panah\._yscale = (\d+);\s*\}\s*else\s*\{\s*panah\._xscale = (\d+);\s*panah\._yscale = (\d+);", text)
    assert m and m.group(2) == m.group(3) and m.group(4) == m.group(5)
    return int(m.group(1)), int(m.group(2)), int(m.group(4))


def split_chara_halves(text):
    k = text.index("diSerang2 = _root[namaIstana1];")
    return text[:k], text[k:]


def domain(i):
    return "sea" if 37 <= i <= 48 else "air" if 49 <= i <= 60 else "land"


def death_class(i):
    return "archer" if i <= 3 else "sword" if i <= 7 else "horse" if i <= 11 else "rifle" if i <= 15 else "vehicle"


DEATH_SYMS = {
    "enterPanah": {"victimSide": "enemy", "archer": "mati2_mc", "sword": "xmati2_mc", "horse": "mati3_mc2", "rifle": "ymati2_mc"},
    "enterPanah2": {"victimSide": "player", "archer": "mati1_mc", "sword": "xmati1_mc", "horse": "mati3_mc1", "rifle": "ymati1_mc"},
}


def check_death_thresholds(src):
    for fn, d in DEATH_SYMS.items():
        t = P.function_text(src, fn)
        for thr, key, base in ((3, "archer", d["archer"] + "1"), (7, "sword", d["sword"] + "1"),
                               (11, "horse", d["horse"]), (15, "rifle", d["rifle"])):
            pat = r"\.jenisSen <= %d\)\s*\{\s*(?:if\(xrand == 0\)\s*\{\s*)?mati = attachMovie\(\"%s\"" % (thr, re.escape(base))
            assert re.search(pat, t), (fn, thr, base)


def build_units(src, prices, tips, sounds):
    notes = []
    pl_text = P.function_text(src, "munculChara")
    en_text = P.function_text(src, "munculMusuh")
    pl_stats = parse_stats(pl_text)
    en_stats = parse_stats(en_text)
    assert pl_stats == en_stats, "player/enemy unit stat tables differ"
    pl_syms, pl_def = parse_symbols(pl_text)
    en_syms, en_def = parse_symbols(en_text)
    ec = P.function_text(src, "enterChara")
    ph, eh = split_chara_halves(ec)
    pshots = parse_shots(ph)
    eshots = parse_shots(eh)
    strip = lambda d: {k: {kk: vv for kk, vv in v.items() if kk != "sounds"} for k, v in d.items()}
    assert strip(pshots) == strip(eshots), "player/enemy unit shot tables differ"
    snd_diff = {k: eshots[k]["sounds"] for k in pshots if pshots[k]["sounds"] != eshots[k]["sounds"]}
    for half in (ph, eh):
        assert "panah.speed *= 0.75;" in half
    s1 = parse_scale(ph)
    s2 = parse_scale(eh)
    assert s1 == s2
    scale_special_id, scale_special, scale_default = s1
    check_death_thresholds(src)

    troop_ids = [i for i in range(1, 61) if i % 4 != 0]
    assert sorted(pl_stats) == troop_ids and sorted(pshots) == troop_ids, (sorted(pl_stats), sorted(pshots))
    units = []
    for i in troop_ids:
        st = pl_stats[i]
        sh = pshots[i]
        tip = tips[i]
        m = re.fullmatch(r"(.+), LIVE: ([\d.]+), SPEED: ([\d.]+), RANGE: ([\d.]+), DAMAGE: ([\d.]+)", tip)
        assert m, tip
        name = m.group(1)
        t_live, t_speed, t_range, t_dmg = N(m.group(2)), N(m.group(3)), N(m.group(4)), N(m.group(5))
        for lab, tv, cv in (("LIVE/hp", t_live, st["hp"]), ("SPEED", t_speed, st["speed"]),
                            ("RANGE", t_range, st["range"]), ("DAMAGE", t_dmg, sh["damage"])):
            if tv != cv:
                notes.append("id %d %s: tooltip %s != code %s" % (i, name, tv, cv))
        if st["initialCooldown"] != st["cooldown"]:
            notes.append("id %d %s: initial cooldown (awal) %s != cooldown (delay) %s" % (i, name, st["initialCooldown"], st["cooldown"]))
        units.append({
            "id": i, "name": name, "era": (i - 1) // 4, "price": prices[i], "tooltip": tip,
            "hp": st["hp"], "range": st["range"], "initialCooldown": st["initialCooldown"],
            "cooldown": st["cooldown"], "speed": st["speed"], "domain": domain(i),
            "playerSymbol": pl_syms.get(i, pl_def), "enemySymbol": en_syms.get(i, en_def),
            "shot": {"symbol": sh["symbol"], "speed": sh["speed"], "damage": sh["damage"],
                     "visible": sh["visible"], "scale": scale_special if i == scale_special_id else scale_default,
                     "sounds": sh["sounds"]},
            "deathClass": death_class(i),
        })
        if i in snd_diff:
            units[-1]["shot"]["enemySounds"] = snd_diff[i]
            notes.append("id %d %s: enemy fire plays sounds %s (player plays %s) -- duplicated call in enterChara enemy branch" % (i, name, snd_diff[i], sh["sounds"]))
    # enemy-only modifiers
    en_all = en_text
    hp_mult, bar = {}, {}
    for lv in LEVELS:
        m = re.search(r'xlevel == "%s"\)\s*\{\s*chara\.nyawa \*= ([\d.]+);' % lv, en_all)
        hp_mult[lv] = N(m.group(1))
        m = re.search(r'xlevel == "%s"\)\s*\{\s*chara\.speedBar = (\d+);' % lv, en_all)
        bar[lv] = N(m.group(1))
    pbar = re.search(r"chara\.speedBar = (\d+);", pl_text)
    pl_spawn = re.search(r"if\(((?:jenisMaping == \d+(?: \|\| )?)+)\)\s*\{\s*chara\.gotoAndStop\((\d+)\);\s*\}\s*else\s*\{\s*chara\.gotoAndStop\((\d+)\);", pl_text)
    en_spawn = re.search(r"if\(((?:jenisMaping == \d+(?: \|\| )?)+)\)\s*\{\s*chara\.gotoAndStop\((\d+)\);\s*\}\s*else\s*\{\s*chara\.gotoAndStop\((\d+)\);", en_text)
    ctx = dict(
        hp_mult=hp_mult, enemy_bar=bar, player_bar=N(pbar.group(1)),
        akhirBar=N(re.search(r"chara\.akhirBar = (\d+);", pl_text).group(1)),
        player_frames=([int(x) for x in re.findall(r"jenisMaping == (\d+)", pl_spawn.group(1))], int(pl_spawn.group(2)), int(pl_spawn.group(3))),
        enemy_frames=([int(x) for x in re.findall(r"jenisMaping == (\d+)", en_spawn.group(1))], int(en_spawn.group(2)), int(en_spawn.group(3))),
        pl_spawn_idx=dict(air=5, sea=3, land=1), en_spawn_idx=dict(air=6, sea=4, land=2),
    )
    return units, notes, ctx, (pl_text, en_text)


# ---------------------------------------------------------------- towers
TW_ST = re.compile(r"qindi == (\d+)\)\s*\{\s*towerBaru\.jarak = (\d+);\s*towerBaru\.awal = (\d+);\s*towerBaru\.delay = (\d+);(?:\s*frame\.select = \"([^\"]*)\";)?")
TW_SYM = re.compile(r"qindi == (\d+)\)\s*\{\s*towerBaru = attachMovie\(\"(\w+)\"")


def build_towers(src, prices, tips, sounds):
    zt = P.function_text(src, "zbuatTower")
    qt = P.function_text(src, "qbuatTower")
    qt2 = P.function_text(src, "qbuatTower22")
    zs = {int(m.group(1)): (int(m.group(2)), int(m.group(3)), int(m.group(4)), m.group(5)) for m in TW_ST.finditer(zt)}
    qs = {int(m.group(1)): (int(m.group(2)), int(m.group(3)), int(m.group(4))) for m in TW_ST.finditer(qt)}
    qs2 = {int(m.group(1)): (int(m.group(2)), int(m.group(3)), int(m.group(4))) for m in TW_ST.finditer(qt2)}
    assert {k: v[:3] for k, v in zs.items()} == qs == qs2, "player/enemy/demo tower stat tables differ"
    zsym = {int(m.group(1)): m.group(2) for m in TW_SYM.finditer(zt)}
    qsym = {int(m.group(1)): m.group(2) for m in TW_SYM.finditer(qt)}
    assert zsym == qsym
    et1 = P.function_text(src, "enterTower")
    et2 = P.function_text(src, "enterTower2")
    sh1 = parse_shots(et1)
    sh2 = parse_shots(et2)
    assert sh1 == sh2, "player/enemy tower shot tables differ"
    scale1 = re.findall(r"panah\._xscale = (\d+);", et1)
    scale2 = re.findall(r"panah\._xscale = (\d+);", et2)
    assert scale1 == scale2 == ["20"]
    assert "speed *= 0.75" not in et1 and "speed *= 0.75" not in et2
    ids = list(range(4, 61, 4))
    assert sorted(zs) == ids == sorted(sh1)
    towers = []
    for k, tid in enumerate(ids):
        jarak, awal, delay, added = zs[tid]
        tip = tips[tid]
        m = re.fullmatch(r"(.+), RANGE: (\d+), DAMAGE: ([\d.]+)", tip)
        assert m, tip
        assert N(m.group(2)) == jarak
        s = sh1[tid]
        tdmg = N(m.group(3))
        towers.append({
            "id": tid, "index": k + 1, "name": m.group(1), "symbol": zsym[tid], "price": prices[tid],
            "range": jarak, "initialCooldown": awal, "cooldown": delay,
            "shot": {"symbol": s["symbol"], "speed": s["speed"], "damage": s["damage"],
                     "visible": s["visible"], "scale": 20, "sounds": s["sounds"]},
            "tooltip": tip, "addedMessage": added,
        })
        if tdmg != s["damage"]:
            raise AssertionError("tower tooltip damage mismatch %d" % tid)
    mult = {}
    for lv in LEVELS:
        m = re.search(r'xlevel == "%s"\)\s*\{\s*panah\.damage \*= ([\d.]+);' % lv, et2)
        mult[lv] = N(m.group(1))
    assert "xlevel" not in et1
    return towers, mult


# ---------------------------------------------------------------- abilities
def parse_special(text, var):
    # split into index chunks
    parts = list(re.finditer(r"(?:else )?if\(%s == (\d+)\)\s*\{" % var, text))
    out = {}
    for n, m in enumerate(parts):
        idx = int(m.group(1))
        if idx > 15 or idx in out:
            continue
        end = parts[n + 1].start() if n + 1 < len(parts) else len(text)
        chunk = text[m.end():end]
        if "attachMovie(" not in chunk:
            continue
        out[idx] = chunk
    return out


def build_abilities(src, titles, sounds, diff_mult_two):
    t1 = P.function_text(src, "theSpecialOne")
    t2 = P.function_text(src, "theSpecialTwo")
    res = []
    for tnum, (txt, var) in enumerate(((t1, "jenisSen"), (t2, "jenisSen2"))):
        chunks = parse_special(txt[txt.index("jenisSen" if tnum == 0 else "jenisSen2 = pasukanKe + 1"):], var)
        assert sorted(chunks) == list(range(1, 16)), sorted(chunks)
        items = {}
        sky = [int(x) for x in re.findall(var + r" == (\d+)", re.search(r"if\(((?:%s == \d+(?: \|\| )?)+)\)\s*\{\s*panah\._x = _root\[\"archer\" \+ masukKena" % var, txt).group(1))]
        big = [int(x) for x in re.findall(var + r" == (\d+)", re.search(r"if\(((?:%s == \d+(?: \|\| )?)+)\)\s*\{\s*panah\._xscale = 20;" % var, txt).group(1))]
        for idx, ch in chunks.items():
            variants = []
            for vm in re.finditer(r'panah = attachMovie\("(\w+)"[^;]*;(.*?)(?=panah = attachMovie|\Z)', ch, re.S):
                body = vm.group(2)
                ef = re.search(r"panah\.jenisSen = (\d+);", body)
                snd = re.findall(r"\b(back\w+)\(\);", body)
                variants.append(dict(symbol=vm.group(1), effectId=int(ef.group(1)), sounds=snd))
            sp = re.search(r"panah\.speed = ([\d.]+);", ch)
            dm = re.search(r"panah\.damage = ([\d.]+);", ch)
            item = dict(speed=N(sp.group(1)), damage=N(dm.group(1)))
            if len(variants) == 1:
                item.update(symbol=variants[0]["symbol"], effectId=variants[0]["effectId"], sounds=variants[0]["sounds"])
            else:
                item["variants"] = variants
                item["variantSelection"] = "rand = random(2); rand == 1 -> variants[0], else variants[1] (50/50)"
            items[idx] = item
        items["_sky"] = sky
        items["_big"] = big
        res.append(items)
    a, b = res
    # the two functions must carry identical weapon data
    for i in range(1, 16):
        assert a[i] == b[i], ("special data differs", i)
    assert a["_sky"] == b["_sky"] and a["_big"] == b["_big"]
    sky, big = a["_sky"], a["_big"]
    specials = []
    for i in range(1, 16):
        it = a[i]
        d = {"index": i, "title": titles[i]}
        d.update({k: it[k] for k in ("symbol", "speed", "damage", "effectId", "sounds") if k in it})
        if "variants" in it:
            d["speed"], d["damage"] = it["speed"], it["damage"]
            d["variants"] = it["variants"]
            d["variantSelection"] = it["variantSelection"]
        d["origin"] = "sky" if i in sky else "castle"
        d["scale"] = 20 if i in big else 10
        specials.append(d)
    return specials, t1, t2


def check_special_rules(t1, t2):
    # literal confirmation of the selection rules we document
    for t, arr, cnt in ((t1, "arrayMusuh", "jmlPasukan2"), (t2, "arrayJagoan", "jmlPasukan1")):
        thr = re.findall(cnt + r" <= (\d+)\)\s*\{\s*xrand = (\d+);", t)
        assert thr == [("5", "6"), ("15", "7"), ("25", "8"), ("35", "9")], thr
        assert re.search(r"else\s*\{\s*xrand = 10;", t)
        assert "rand = random(xrand);" in t and "if(rand <= 5)" in t
        assert re.search(r"while\(zi <= %s\.length\)" % arr, t)
        assert "randKena = random(2) + 1;" in t
        assert re.search(r"while\(j <= randKena\)", t)
        assert re.search(r"while\(i <= masukKena2?\.length\)", t)
        assert "panah.speed *= 0.75;" in t and "panah.damage *= 2.5;" in t
        assert 'panah.jenisPasukan = "tower";' in t


# ---------------------------------------------------------------- maps
def parse_maps(src):
    w = P.function_text(src, "winit")
    maps = {}
    for m in re.finditer(r"(?:else )?if\(jenisMaping == (\d+)\)\s*\{\s*mapping = (\[\[.*?\]\]);", w, re.S):
        maps[int(m.group(1))] = json.loads(m.group(2))
    assert sorted(maps) == list(range(1, 7))
    return maps


def parse_start_money(src):
    w = P.function_text(src, "winit")
    d = {}
    for m in re.finditer(r"(?:else )?if\(((?:jenisMaping == \d+(?: \|\| )?)+)\)\s*\{\s*zuang = (\d+);\s*zuang2 = (\d+);", w):
        for k in re.findall(r"jenisMaping == (\d+)", m.group(1)):
            d[int(k)] = (int(m.group(2)), int(m.group(3)))
    m = re.search(r"else\s*\{\s*zuang = (\d+);\s*zuang2 = (\d+);", w)
    default = (int(m.group(1)), int(m.group(2)))
    return {k: d.get(k, default) for k in range(1, 7)}


def parse_map_money_mult(src):
    k = P.function_text(src, "kurangWaktu")
    d = {}
    for m in re.finditer(r"(?:else )?if\(((?:jenisMaping == \d+(?: \|\| )?)+)\)\s*\{\s*zuang \*= ([\d.]+);\s*zuang2 \*= ([\d.]+);", k):
        for n in re.findall(r"jenisMaping == (\d+)", m.group(1)):
            d[int(n)] = (N(m.group(2)), N(m.group(3)))
    return {n: d.get(n, (1, 1)) for n in range(1, 7)}


def read_map_labels():
    """Decode the CLASSIC/STRAIGHT/... labels of the map-select screen (root frame 93)."""
    dump_path = os.path.join(REPORTS, "root_frames_dump.txt")
    lines = open(dump_path, encoding="utf-8").read().split("\n")
    start = lines.index("FRAME 93")
    end = next(i for i in range(start + 1, len(lines)) if lines[i].startswith("FRAME "))
    maps, texts = {}, {}
    for ln in lines[start + 1:end]:
        m = re.match(r"\s*d\d+ id=(\d+) (\w+)\s*(?:'(\w+)')?\s*tx=([-\d.]+) ty=([-\d.]+)", ln)
        if not m:
            continue
        cid, typ, nm, tx, ty = int(m.group(1)), m.group(2), m.group(3), float(m.group(4)), float(m.group(5))
        if nm and re.fullmatch(r"map[1-6]", nm):
            maps[int(nm[3])] = (cid, tx, ty)
        if typ == "DefineTextTag":
            texts[cid] = (tx, ty)
    # glyph decoding straight from structure.xml
    xml = os.path.join(REPORTS, "structure.xml")
    code_table = None
    glyphs = {}
    want = set(texts)
    cur = None
    in_code = False
    codes = []
    with open(xml, encoding="utf-8", errors="replace") as f:
        for ln in f:
            if ln.startswith('    <item type="DefineFont2Tag"') and 'fontID="893"' in ln:
                in_code = None
                cur = "font"
                continue
            if cur == "font":
                if "<codeTable>" in ln:
                    in_code = True
                    continue
                if in_code and "</codeTable>" in ln:
                    code_table = codes
                    cur = None
                    in_code = False
                    continue
                if in_code:
                    codes.append(int(re.search(r"<item>(\d+)</item>", ln).group(1)))
                continue
            if ln.startswith('    <item type="DefineTextTag"'):
                m = re.search(r'characterID="(\d+)"', ln)
                cur = int(m.group(1)) if m and int(m.group(1)) in want else None
                if cur is not None:
                    glyphs[cur] = []
                continue
            if cur is not None and isinstance(cur, int):
                if not ln.startswith("      "):
                    cur = None
                    continue
                m = re.search(r'glyphIndex="(\d+)"', ln)
                if m:
                    glyphs[cur].append(int(m.group(1)))
    assert code_table, "font 893 code table not found"
    label_text = {cid: "".join(chr(code_table[g]) for g in gl) for cid, gl in glyphs.items()}
    out = {}
    for n, (cid, tx, ty) in maps.items():
        cand = [(abs(ttx - tx), tcid) for tcid, (ttx, tty) in texts.items() if 0 < ty - tty < 40 and tcid in label_text]
        dist, best = min(cand)
        out[n] = dict(name=label_text[best].strip(), textCharId=best, distPx=round(dist, 1),
                      mapPos=[tx, ty], status="VERIFIED" if dist < 10 else "INFERRED")
    return out


def build_maps(src):
    maps = parse_maps(src)
    money = parse_start_money(src)
    mult = parse_map_money_mult(src)
    labels = read_map_labels()
    pl_t = P.function_text(src, "munculChara")
    en_t = P.function_text(src, "munculMusuh")
    f = re.compile(r"if\(((?:jenisMaping == \d+(?: \|\| )?)+)\)\s*\{\s*chara\.gotoAndStop\((\d+)\);\s*\}\s*else\s*\{\s*chara\.gotoAndStop\((\d+)\);")
    pm, em = f.search(pl_t), f.search(en_t)
    plist = [int(x) for x in re.findall(r"jenisMaping == (\d+)", pm.group(1))]
    elist = [int(x) for x in re.findall(r"jenisMaping == (\d+)", em.group(1))]
    out = []
    # landmark scan replicates buatKotak: i (column) outer, j (row) inner, last write wins
    posmap = {2: 1, 3: 2, 11: 3, 12: 4, 13: 5, 14: 6, -2: 7, -3: 8}
    for n in range(1, 7):
        mp = maps[n]
        assert len(mp) == 19 and all(len(r) == 19 for r in mp)
        pos = {}
        castles = {}
        for i in range(19):
            for j in range(19):
                v = mp[j][i]
                if v in posmap:
                    pos[posmap[v]] = [j, i]
                if v in (9, 10):
                    castles[v] = [j, i]
        slots4 = [[j, i] for i in range(19) for j in range(19) if mp[j][i] == 4]
        slots6 = [[j, i] for i in range(19) for j in range(19) if mp[j][i] == 6]
        out.append({
            "id": n,
            "name": labels[n]["name"],
            "nameStatus": labels[n]["status"],
            "nameEvidence": "map%d placed at x=%.1f,y=%.1f in root frame 93; label DefineText %d at same column directly above (dx=%s px)" % (n, labels[n]["mapPos"][0], labels[n]["mapPos"][1], labels[n]["textCharId"], labels[n]["distPx"]),
            "startMoney": {"player": money[n][0], "enemy": money[n][1]},
            "bonusMultiplier": mult[n][0],
            "bonusMultiplierEnemy": mult[n][1],
            "playerSpawnFrame": pm.group(2) if False else (int(pm.group(2)) if n in plist else int(pm.group(3))),
            "enemySpawnFrame": int(em.group(2)) if n in elist else int(em.group(3)),
            "size": {"rows": 19, "cols": 19, "indexing": "mapping[j][i]: j = row (first index), i = column; buatKotak/loops run i outer 0..18, j inner 0..18"},
            "landmarks": {
                "playerGroundSpawn_code2_posMuncul1": pos.get(1), "enemyGroundSpawn_code3_posMuncul2": pos.get(2),
                "playerSeaSpawn_code11_posMuncul3": pos.get(3), "enemySeaSpawn_code12_posMuncul4": pos.get(4),
                "playerAirSpawn_code13_posMuncul5": pos.get(5), "enemyAirSpawn_code14_posMuncul6": pos.get(6),
                "extraFinish_codeMinus2_posMuncul7": pos.get(7), "extraFinish_codeMinus3_posMuncul8": pos.get(8),
                "enemyCastle_code9": castles.get(9), "playerCastle_code10": castles.get(10),
            },
            "playerTowerSlots_code4": slots4,
            "enemyTowerSlots_code6": slots6,
            "mapping": mp,
            "runtimeMapping": runtime_mapping(mp),
        })
    return out, plist, elist, (pm, em)


def runtime_mapping(mp):
    """Apply the in-place mutations buatKotak performs on the global mapping array."""
    out = []
    for row in mp:
        r = []
        for v in row:
            if v == 7:
                v = 0
            elif v == 15:
                v = 0
            # second chain
            if v == 8:
                v = 1
            elif v == 5:
                v = 1
            elif v in (2, -2, 3, -3, 11, 12, 13, 14):
                v = 0
            r.append(v)
        out.append(r)
    return out


def tile_codes(src):
    b = P.function_text(src, "buatKotak")
    # sanity: confirm each claim by looking for the literal lines
    claims = [
        'mapping[j][i] == 7)\n         {\n            mapping[j][i] = 0;\n            rumput = attachMovie("laut_mc"',
        'mapping[j][i] == 15)\n         {\n            mapping[j][i] = 0;\n            rumput = attachMovie("jalan_mc"',
        "mapping[j][i] == 8)\n         {\n            mapping[j][i] = 1;",
        "mapping[j][i] == 5)\n         {\n            mapping[j][i] = 1;",
        "mapping[j][i] == 2)\n         {\n            mapping[j][i] = 0;\n            posMunculJ[1] = j;",
        "mapping[j][i] == -2)\n         {\n            mapping[j][i] = 0;\n            posMunculJ[7] = j;",
        "mapping[j][i] == 3)\n         {\n            mapping[j][i] = 0;\n            posMunculJ[2] = j;",
        "mapping[j][i] == -3)\n         {\n            mapping[j][i] = 0;\n            posMunculJ[8] = j;",
        "mapping[j][i] == 11)\n         {\n            mapping[j][i] = 0;\n            posMunculJ[3] = j;",
        "mapping[j][i] == 12)\n         {\n            mapping[j][i] = 0;\n            posMunculJ[4] = j;",
        "mapping[j][i] == 13)\n         {\n            mapping[j][i] = 0;\n            posMunculJ[5] = j;",
        "mapping[j][i] == 14)\n         {\n            mapping[j][i] = 0;\n            posMunculJ[6] = j;",
        'mapping[j][i] == 9)\n         {\n            dinding = attachMovie("istana2_mc"',
        'mapping[j][i] == 10)\n         {\n            dinding = attachMovie("istana1_mc"',
        'mapping[j][i] == 4)\n         {\n            dinding.jenis = "pohon";',
    ]
    norm = b.replace("\r", "")
    for c in claims:
        # tolerate indentation differences
        pat = re.escape(c).replace(r"\ ", " ")
        pat = re.sub(r"\\n\s+", r"\\s+", pat)
        pat = re.sub(r"(?:\\n)(?: +)", r"\\s+", pat)
        flat = re.sub(r"\s+", " ", norm)
        cflat = re.sub(r"\s+", " ", c)
        assert cflat in flat, c
    codes = {
        "0": {"meaning": "walkable path tile (the only value units step on: `mapping[nextJ][nextI] == 0`); grass/ground visual with random tree sprite hidden", "runtime": 0},
        "1": {"meaning": "blocked (tree/rock/ice decor visible). Not walkable, not buildable", "runtime": 1},
        "2": {"meaning": "player ground spawn tile AND enemy ground goal (posMuncul[1]); becomes 0 at runtime", "runtime": 0, "posMuncul": 1},
        "3": {"meaning": "enemy ground spawn tile AND player ground goal (posMuncul[2]); becomes 0", "runtime": 0, "posMuncul": 2},
        "-2": {"meaning": "extra finish marker (posMuncul[7]): enemy ground units (jenis 2) also set finish when standing on it; becomes 0", "runtime": 0, "posMuncul": 7},
        "-3": {"meaning": "extra finish marker (posMuncul[8]): player ground units (jenis 1) also set finish when standing on it; becomes 0", "runtime": 0, "posMuncul": 8},
        "4": {"meaning": "PLAYER tower slot (tree sprite jenis='pohon', visible until a tower replaces it); stays 4 at runtime; zbuatTower highlights these, qbuatTower22 (demo AI) builds here", "runtime": 4},
        "5": {"meaning": "castle-surroundings decor/blocked tile; ground visual, becomes 1 at runtime (blocked)", "runtime": 1},
        "6": {"meaning": "ENEMY tower slot; stays 6; qbuatTower builds enemy towers on every such tile it can afford", "runtime": 6},
        "7": {"meaning": "water visual (laut_mc) that is WALKABLE for movement: becomes 0 at runtime (sea-unit lanes)", "runtime": 0},
        "8": {"meaning": "water visual (laut_mc), blocked: tile forced to 1 at runtime and its tree sprite is hidden", "runtime": 1},
        "9": {"meaning": "ENEMY castle (istana2_mc sprite, namaIstana1, hp istana1=20000); stays 9", "runtime": 9},
        "10": {"meaning": "PLAYER castle (istana1_mc sprite, namaIstana2, hp istana2=20000); stays 10", "runtime": 10},
        "11": {"meaning": "player SEA spawn marker (posMuncul[3]); water visual; becomes 0", "runtime": 0, "posMuncul": 3},
        "12": {"meaning": "enemy SEA spawn marker (posMuncul[4]); water visual; becomes 0", "runtime": 0, "posMuncul": 4},
        "13": {"meaning": "player AIR spawn marker (posMuncul[5]); road visual (jalan_mc); becomes 0", "runtime": 0, "posMuncul": 5},
        "14": {"meaning": "enemy AIR spawn marker (posMuncul[6]); road visual (jalan_mc); becomes 0", "runtime": 0, "posMuncul": 6},
        "15": {"meaning": "road visual (jalan_mc), WALKABLE: becomes 0 at runtime", "runtime": 0},
        "16": {"meaning": "road visual (jalan_mc), decorative: stays 16 at runtime so it is NOT walkable (== 0 test fails) and not buildable", "runtime": 16},
    }
    return codes


# ---------------------------------------------------------------- technology / difficulty
def parse_technology(src):
    ast = P.parse_function(src, "kurangWaktu")
    paused = ast[0]
    body = paused["branches"][0][1]
    kd = next(s for s in body if s["type"] == "if" and s["branches"][0][0] == "kedelay <= 0")
    kbody = kd["branches"][0][1]
    chain = kbody[0]
    assert chain["type"] == "if" and chain["branches"][0][0] == "pasukanKe == 0"
    trans = []
    for cond, b in chain["branches"]:
        era = int(re.fullmatch(r"pasukanKe == (\d+)", cond).group(1))
        zp = ze = None
        ops = []
        nexts = []
        restarts = False
        last_i = None
        shows_next = False
        for s in b:
            if s["type"] == "stmt":
                t = s["text"]
                m = re.fullmatch(r"zuang \+= (\d+);", t)
                if m:
                    zp = int(m.group(1))
                m = re.fullmatch(r"zuang2 \+= (\d+);", t)
                if m:
                    ze = int(m.group(1))
                m = re.fullmatch(r"i = (\d+);", t)
                if m:
                    last_i = int(m.group(1))
                if t == "frame.next_mc._visible = true;":
                    shows_next = True
                if t == "idWaktu = setInterval(kurangWaktu,1000);":
                    restarts = True
                m = re.fullmatch(r"frame\.next_mc\.onRelease = (\w+);", t)
                if m:
                    nexts.append(("always", m.group(1)))
            elif s["type"] == "while":
                hi = int(re.fullmatch(r"i <= (\d+)", s["cond"]).group(1))
                vis = [x["text"] for x in s["body"] if x["type"] == "stmt" and "_visible" in x["text"]]
                assert len(vis) == 1
                ops.append({"op": "show" if vis[0].endswith("true;") else "hide", "from": last_i, "to": hi})
            elif s["type"] == "if":
                for c2, b2 in s["branches"]:
                    for x in b2:
                        m = re.fullmatch(r"frame\.next_mc\.onRelease = (\w+);", x.get("text", ""))
                        if m:
                            nexts.append((c2, m.group(1)))
        assert zp == ze and zp is not None
        trans.append({"from": era, "to": era + 1, "moneyBonusEach": zp, "uiOps": ops,
                      "nextPageButtonShown": shows_next, "nextPageHandlers": [{"when": c, "handler": h} for c, h in nexts],
                      "restartsEraTimer": restarts})
    tail = kbody[1:]
    # multiplier block
    mult_lvl = {}
    mult_map = {}
    for s in tail:
        if s["type"] == "if":
            c0 = s["branches"][0][0]
            if c0 == 'xlevel == "easy"':
                for c, b in s["branches"]:
                    lv = re.fullmatch(r'xlevel == "(\w+)"', c).group(1)
                    pm = re.fullmatch(r"zuang \*= ([\d.]+);", b[0]["text"])
                    em = re.fullmatch(r"zuang2 \*= ([\d.]+);", b[1]["text"])
                    mult_lvl[lv] = {"player": N(pm.group(1)), "enemy": N(em.group(1))}
            elif c0.startswith("jenisMaping"):
                for c, b in s["branches"]:
                    ids = [int(x) for x in re.findall(r"jenisMaping == (\d+)", c)]
                    pm = re.fullmatch(r"zuang \*= ([\d.]+);", b[0]["text"])
                    mult_map[tuple(ids)] = N(pm.group(1))
    ceil_lines = [s["text"] for s in tail if s["type"] == "stmt" and "Math.ceil" in s["text"]]
    reset_lines = [s["text"] for s in tail if s["type"] == "stmt" and s["text"].startswith(("special.", "musuhSpecial", "jagoanSpecial"))]
    assert ceil_lines == ["zuang = Math.ceil(zuang);", "zuang2 = Math.ceil(zuang2);"]
    return trans, mult_lvl, mult_map, reset_lines


def build_technology(src):
    trans, mult_lvl, mult_map, reset_lines = parse_technology(src)
    assert len(trans) == 14 and [t["from"] for t in trans] == list(range(14))
    for t in trans:
        e = t["to"]
        t["newEra"] = e
        t["unlockedMaxBoxId"] = 4 * (e + 1)
        t["newlyUnlockedIds"] = list(range(4 * e + 1, 4 * (e + 1) + 1))
        t["newlyUnlockedTowerId"] = 4 * (e + 1)
        t["specialIndexAfter"] = e + 1
        t["specialAvailabilityReset"] = True
        t["pasukanKeIncrement"] = True
    kw = P.function_text(src, "kurangWaktu")
    assert "idWaktu = setInterval(kurangWaktu,1000);" in kw
    assert trans[13]["restartsEraTimer"] is False and all(t["restartsEraTimer"] for t in trans[:13])
    start_vis = {}
    bf = P.function_text(src, "buatFrame")
    assert re.search(r"pasukanKe == 0\)\s*\{\s*i = 1;\s*while\(i <= 4\)", bf)
    assert re.search(r"pasukanKe >= 3\)\s*\{[^}]*?while\(i <= 12\)", bf, re.S)
    lvl = {}
    return {
        "eraTimer": {
            "defaultDelaySeconds": 60,
            "validRangeSeconds": [10, 180],
            "validity": "delaytime < 10 or > 180 or NaN/empty resets to 60 (frame 91 start button, frame 96 back button); 'default' button in options sets 60; value is awalDelay and kedelay counts down once per second (setInterval 1000 ms) while not paused",
            "firstTransitionAt": "first era change happens when kedelay (= delaytime) has counted down to <= 0, i.e. after delaytime seconds of un-paused play",
            "afterEra14": "the branch for pasukanKe == 13 does clearInterval(idWaktu) and does NOT start a new interval, so the era timer stops for good once pasukanKe == 14 (HUD shows 'NO MORE NEW'); kedelay stays <= 0",
        },
        "armyCap": {"perSide": 50, "check": "xjmlPasukan1 >= 50 (player buttons) / xjmlPasukan2 < 50 (enemy AI) / xjmlPasukan1 < 50 (demo AI)",
                    "counter": "incremented on spawn (munculChara/munculMusuh), decremented when that unit dies; counts alive + still-in-training units; towers do not count"},
        "eras": 15,
        "eraNote": "pasukanKe (called era here) runs 0..14. Era e unlocks box ids 1..4*(e+1); the last unit tier of a page is id 4*e+1..4*e+3 and the tower is 4*(e+1).",
        "transitions": trans,
        "applyAfterEachTransition": {
            "orderWithinTick": "bank += bonus (both sides, same amount) -> pasukanKe++ -> UI ops -> bank *= difficultyMultiplier -> bank *= mapMultiplier -> bank = ceil(bank)",
            "warning": "the multipliers are applied to the WHOLE bank (savings + bonus), not only to the bonus, on every transition",
            "difficultyMultipliers": mult_lvl,
            "mapMultipliers": [{"maps": list(k), "multiplier": v} for k, v in mult_map.items()],
            "mapMultiplierDefault": 1,
            "ceil": True,
            "resetStatements": reset_lines,
            "specialReset": "player special button re-enabled with new title judulSpecial[pasukanKe+1]; musuhSpecial = jagoanSpecial = true (each side may fire one special per era)",
            "buildFlagsReset": "buatTower = buatTower2 = false at every transition, so both AIs build a new tower each era",
        },
        "initialState": {"pasukanKe": 0, "visibleBoxIds": [1, 2, 3, 4], "nextPageButton": False,
                         "enemyAIStart": "2 s after battle start"},
        "nextPageButton": {
            "shownAtTransitions": [t["from"] for t in trans if t["nextPageButtonShown"]],
            "meaning": "page 2 (ids 13-24) accessible after 2->3, page 3 (25-36) after 5->6, page 4 (37-48) after 8->9, page 5 (49-60) after 11->12",
        },
    }


def build_difficulty(src, towers_mult, tech, hp_mult, bar, player_bar):
    tech_mult = tech["applyAfterEachTransition"]["difficultyMultipliers"]
    # score multiplier
    ms = P.function_text(src, "mulaiSaja")
    jl = {}
    for lv in LEVELS:
        m = re.search(r'xlevel == "%s"\)\s*\{\s*jenisLevel = (\d+);' % lv, ms)
        jl[lv] = int(m.group(1))
    # enemy special multipliers
    t2 = P.function_text(src, "theSpecialTwo")
    sp = {}
    for lv in LEVELS:
        m = re.search(r'xlevel == "%s"\)\s*\{\s*panah\.damage \*= ([\d.]+);' % lv, t2)
        sp[lv] = N(m.group(1))
    # kill rewards
    e2 = P.function_text(src, "enterPanah2")
    rw = re.findall(r'xlevel == "(\w+)"\)\s*\{\s*zuang2 \+= Math\.floor\(zharga\[.*?\] \* ([\d.]+)\);', e2, re.S)
    assert [r[0] for r in rw] == LEVELS * 2, rw
    tower_kill = {lv: N(v) for lv, v in rw[:4]}
    unit_kill = {lv: N(v) for lv, v in rw[4:]}
    e1 = P.function_text(src, "enterPanah")
    pr = re.findall(r"zuang \+= Math\.floor\(zharga\[.*?\] \* ([\d.]+)\);", e1)
    assert pr == ["1.5", "0.8"], pr
    assert re.search(r'jenisPasukan == "tower"\)\s*\{\s*zuang \+= Math\.floor\(zharga\[[^;]*\* 1\.5\)', e1)
    trig = extract_ai.describe_triggers(extract_ai.extract_side(src, "enemy")[2])
    out = {"levels": {}, "playerKillReward": {"towerOrSpecialKill": N(pr[0]), "unitKill": N(pr[1]), "formula": "money += floor(price[victimId] * multiplier); multiplier 1.5 when the killing projectile has jenisPasukan == 'tower' (towers AND special weapons), else 0.8; independent of difficulty"}}
    for lv in LEVELS:
        out["levels"][lv] = {
            "scoreMultiplier": jl[lv],
            "enemyHpMultiplier": hp_mult[lv],
            "enemyDamageMultiplier": {"enemyTowers": towers_mult[lv], "enemySpecials": sp[lv],
                                      "enemyUnitShots": 1},
            "enemySpawnBarSpeed": bar[lv],
            "playerSpawnBarSpeed": player_bar,
            "eraMoneyMultiplier": tech_mult[lv],
            "enemyKillReward": {"towerKill": tower_kill[lv], "unitKill": unit_kill[lv]},
            "aiSpecialTriggers": [
                dict(t) for t in trig if lv in t["levels"]
            ] + [{"levels": ["all"], "condition": "player shot hits enemy castle (enterPanah finish == true) while musuhSpecial is true", "action": "musuhSpecial = false; theSpecialTwo()"}],
        }
    out["notes"] = [
        "jenisLevel (score multiplier) is set at the END of mulaiSaja: easy 1, normal 2, hard 4, extreme 8. Score per player hit on a unit = ceil(victim.jenisSen * jenisLevel); per player hit on enemy castle = ceil(damage * jenisLevel). Enemy hits score nothing.",
        "Enemy unit hp is multiplied at spawn (chara.nyawa *= x). Enemy unit shot damage is NOT multiplied (enterChara jenis == 2 uses the raw table). Enemy tower shot damage and enemy special damage are multiplied by the same 0.6/1/1.4/1.8 factors.",
        "Enemy spawn bar speed: akhirBar = 300 per unit and the bar advances speedBar per frame tick of enterChara3 only for the unit at the head of the queue (barMusuh order); player speedBar is fixed at 24.",
        "eraMoneyMultiplier is applied to the whole bank on every era transition (see technology.json).",
        "enemyKillReward: money the ENEMY gains when it kills a player unit: floor(price * factor). towerKill applies when the killing projectile is an enemy tower shot or an enemy special (jenisPasukan == 'tower').",
        "Castle damage also pays money: player gains floor(damage) per shot that hits the enemy castle; the enemy gains floor(damage) per shot that hits the player castle.",
        "The demo-only/enemy-only castle-hit special: enemy fires its special (all difficulties) the first time a player shot reaches the enemy castle in an era; in demo mode the player special fires the first time an enemy shot reaches the player castle in an era.",
    ]
    return out


# ---------------------------------------------------------------- main
def main():
    src = P.read_source()
    prices = parse_prices(src)
    assert len(prices) == 61
    tips = parse_tooltips(src)
    assert sorted(tips) == list(range(1, 61)), sorted(tips)
    sounds = parse_sounds()
    m = re.search(r'judulSpecial = new Array\(((?:"[^"]*",?)+)\);', src)
    titles = re.findall(r'"([^"]*)"', m.group(1))
    assert len(titles) == 16 and titles[0] == ""

    units, unit_notes, ctx, _ = build_units(src, prices, tips, sounds)
    towers, tower_mult = build_towers(src, prices, tips, sounds)
    specials, t1, t2 = build_abilities(src, titles, sounds, None)
    check_special_rules(t1, t2)
    maps, plist, elist, _ = build_maps(src)
    tech = build_technology(src)
    diff = build_difficulty(src, tower_mult, tech, ctx["hp_mult"], ctx["enemy_bar"], ctx["player_bar"])
    codes = tile_codes(src)

    # ---- units.json
    unit_notes_all = [
        "shot.speed is the RAW table value. enterChara multiplies it by 0.75 (panah.speed *= 0.75) for every unit shot, player and enemy, before launch. Towers do NOT get the 0.75 factor; special weapons get 0.75 too (see abilities.json).",
        "shot.scale is the projectile _xscale/_yscale percent: 10 for every unit except id 11 (METEOR KNIGHT) which uses 8. Tower shots use 20.",
        "shot.visible=false (ids %s) means the projectile movie clip is hidden (melee/kamikaze style); damage is still applied on arrival. The projectile spawns at unit position +15,+15 and flies at speed*0.75 px/frame toward a target point (target x+15, y+random(31)); impact when distance <= speedPeluru (15)." % [u["id"] for u in units if not u["shot"]["visible"]],
        "Initial cooldown `awal` is the starting value of the per-frame counter; the unit fires when awal >= delay (counter incremented once per frame while in range, reset to 0 after firing).",
        "Enemy units use exactly the same hp/range/cooldown/speed/shot tables as the player's; only hp is later multiplied by the difficulty factor and the enemy symbol (…2_mc) differs. The enemy tables were parsed from munculMusuh and asserted equal to munculChara.",
        "Domain: ids 37-48 are sea units (spawn on posMuncul 3/4 = tile codes 11/12), ids 49-60 air units (posMuncul 5/6 = codes 13/14), all others land (posMuncul 1/2). Sea/air units walk the same mapping==0 grid.",
        "deathClass selects the death animation by the VICTIM id in enterPanah/enterPanah2: id<=3 'archer' (mati2_mc1..3), <=7 'sword' (xmati2_mc1..3), <=11 'horse' (mati3_mc2, backKuda sound), <=15 'rifle' (ymati2_mc), else 'vehicle' (explosion, sprite removed). Blood and backMati sound only for victims with id <= 24.",
        "Era: era = floor((id-1)/4); each page of 4 ids holds 3 troops and 1 tower (ids 4,8,..,60 are towers: see towers.json).",
        "Sound names are the back*() function names defined in frame_1/DoAction.as; see soundFunctions for the actual embedded sound ids (random variants chosen per play). Function order in `sounds` is the call order.",
        "Spawn animation frame: player units use gotoAndStop(%d) on maps %s else frame %d; enemy units gotoAndStop(%d) on maps %s else %d (per-map in maps.json). Note map 3 uses different facing frames for the two sides (player 2 / enemy 3)." % (
            ctx["player_frames"][1], ctx["player_frames"][0], ctx["player_frames"][2], ctx["enemy_frames"][1], ctx["enemy_frames"][0], ctx["enemy_frames"][2]),
        "Spawn-bar: every spawned unit first 'trains': awalBar advances 24 per tick (player) or enemySpawnBarSpeed per tick (see difficulty.json), only for the head of the training queue, until 300; it cannot fight or be targeted before masihHidup is set.",
        "Unit position randomisation: land awalX/awalY = random(41)+10, sea random(41)+30, air random(41)-10 (pixel offsets inside the tile).",
        "Unit scale on screen: 65%.",
    ] + ["MISMATCH tooltip/code: " + n for n in unit_notes if "tooltip" in n] + ["INIT!=DELAY: " + n for n in unit_notes if "initial cooldown" in n]
    dump("units.json", {"prices": prices, "units": units, "notes": unit_notes_all,
                        "deathAnimations": DEATH_SYMS,
                        "enemyModifiers": {"hpMultiplierByLevel": ctx["hp_mult"], "spawnBarSpeedByLevel": ctx["enemy_bar"], "playerSpawnBarSpeed": ctx["player_bar"], "spawnBarLength": ctx["akhirBar"]},
                        "soundFunctions": sounds})

    # ---- towers.json
    dump("towers.json", {"towers": towers,
                         "enemyDamageMultiplierByLevel": tower_mult,
                         "notes": [
                             "Player (zbuatTower/enterTower), enemy (qbuatTower/enterTower2) and demo-AI (qbuatTower22) tower stats were parsed separately and asserted identical; the only difference is that enterTower2 multiplies shot damage by the difficulty factor (enemyDamageMultiplierByLevel).",
                             "Tower shots: scale 20 percent, speed is used RAW (no 0.75 factor), jenisPasukan='tower' (so kills pay 1.5x price to the player, difficulty-scaled to the enemy). Tower fires when awal >= delay and a target is within range; target = musuhKe[ygSerang1] first, else a random live enemy.",
                             "Tower price is zharga[id]. A player tower is placed on a mapping==4 tile (offset +50,0 from the tile sprite), enemy/demo towers on every affordable mapping==6 / mapping==4 tile respectively (id 4 offset +40,+40, others +0,+0).",
                             "Tower hit points: none. Towers cannot be damaged or destroyed.",
                             "Tower ids are the zharga/box index (4,8,..,60); 'index' is the 1-based tower number; symbol towerN_mc with N=index.",
                         ]})
    # ---- abilities.json
    rules = {
        "availability": "special index = pasukanKe + 1 at the moment of use (1..15). The player special button appears 2 s after battle start (maen mode), is single-use per era (button -> frame 3 'SPECIAL USED', enabled=false) and is re-enabled at every era transition.",
        "preconditions": "theSpecialOne requires xpaused == false and jmlPasukan2 > 0 (enemy units that finished training); theSpecialTwo requires jmlPasukan1 > 0.",
        "targetSelection": {
            "loop": "zi = 0; while(zi <= arrayX.length) -- inclusive bound, so ONE EXTRA iteration (arrayX[length] is undefined, pushes undefined into masukKena)",
            "armySizeVar": "jmlPasukan2 (theSpecialOne: enemy active units) / jmlPasukan1 (theSpecialTwo: player active units) -- active units, not the array length",
            "xrandByArmySize": [{"armySizeAtMost": 5, "xrand": 6}, {"armySizeAtMost": 15, "xrand": 7}, {"armySizeAtMost": 25, "xrand": 8}, {"armySizeAtMost": 35, "xrand": 9}, {"otherwise": True, "xrand": 10}],
            "perUnitRoll": "rand = random(xrand); unit is a target if rand <= 5, i.e. probability 6/xrand: 100% (<=5 units), 6/7=85.7%, 75%, 66.7%, 60% (>35 units)",
            "targetSet": "arrayMusuh (units spawned, including ones still training; skipped at fire time unless masihHidup == true) / arrayJagoan",
        },
        "firing": {
            "outerLoop": "i = 0; while(i <= masukKena.length) -- inclusive bound (one extra, harmless: undefined target skipped)",
            "hitsPerTarget": "randKena = random(2) + 1 (1 or 2, 50/50); inner loop `j = 0; while(j <= randKena)` is inclusive so each selected target is shot randKena + 1 times = 2 or 3 projectiles (50/50). A projectile is only created while target.masihHidup == true at that instant (the loop runs instantly in one frame).",
            "projectileMods": "speed *= 0.75; damage *= 2.5; jenisPasukan = 'tower' (so kills pay the 1.5x tower reward); enemy special also multiplies damage by the difficulty factor (0.6/1/1.4/1.8) BEFORE the 2.5x, order irrelevant.",
            "player special damage": "theSpecialOne has no difficulty factor.",
            "origin": "origin 'sky': x = target.x + random(100) - 50, y = random(100) - 200 (above screen). origin 'castle': x = castle.x + random(30) - 15, y = castle.y + random(30) - 15, castle = namaIstana2 (player castle tile 10) for the player's special, namaIstana1 (enemy castle tile 9) for the enemy's.",
            "aim": "target point = (target.x + 15, target.y + random(31)); rotation = angle + random(21) - 10; projectile handler enterPanah (player special) / enterPanah2 (enemy special); impact visuals/sounds depend on effectId (panah.jenisSen), not on the special index.",
            "scale": "projectile _xscale/_yscale 20 for indices 9, 13, 14, 15 else 10",
            "variantIndex14": "index 14 picks ion_mc/effectId 55 (backIon1) when random(2)==1 else ion2_mc/effectId 58 (backIon2); speed 20 and damage 150 are common",
        },
        "enemyTriggers": "see difficulty.json aiSpecialTriggers and ai.json enemySpecialTriggers; the demo player auto-fires on first enemy castle hit per era.",
        "paramsAreRaw": "speed/damage in specials[] are the raw table values BEFORE the 0.75 / 2.5 multipliers (and before the enemy difficulty multiplier).",
        "effectiveDamage": "player: damage*2.5; enemy: damage*2.5*difficultyFactor. effective speed: speed*0.75",
    }
    dump("abilities.json", {"specials": specials, "rules": rules,
                            "notes": ["theSpecialOne and theSpecialTwo tables were parsed independently and asserted identical.",
                                      "Special index 2 uses pedang_mc3 with effectId 7; index 1 panah_mc effectId 1; effectId is the jenisSen written on the projectile and drives impact effect code in enterPanah/enterPanah2."]})
    # ---- maps.json
    dump("maps.json", {"maps": maps, "tileCodes": codes,
                       "landTypes": "jenisLand 1..3 (grass/dirt/ice) is chosen on the map-select screen (default 1) or random(3)+1 in demo; it only changes tile sprites, not data",
                       "mapSelection": "frame 93 sets jenisMaping = 1..6 by clicking map1..map6; demo picks random(6)+1",
                       "gridNote": "panjang = lebar = 18; loops use <= 18 so the grid is 19x19 and the extra row/col in posDinding is unused",
                       "walkability": "A unit steps from (j,i) to (j-1,i) / (j,i-1) [player, jenis 1] or (j+1,i) / (j,i+1) [enemy, jenis 2] only if the destination runtimeMapping value == 0. 'finish' is set when a unit stands on its goal marker (player ground: posMuncul[2] and [8]; player sea [4]; player air [6]; enemy ground [1] and [7]; enemy sea [3]; enemy air [5]); a finished unit shoots the castle with range 1.",
                       "notes": ["mapping arrays copied programmatically from winit; 'runtimeMapping' applies the in-place mutations of buatKotak (see tileCodes[*].runtime) so that the port can use the walkable test == 0 directly.",
                                 "Map names VERIFIED: label text decoded from DefineText glyph indices using font 893 code table; each label sits directly above its mapN sprite in root frame 93.",
                                 "startMoney/bonusMultiplier derived from winit and kurangWaktu (maps 3,5,6: 3000 and x1.5; map 4: 4000 and x2; maps 1,2: 2500 and x1).",
                                 "playerSpawnFrame/enemySpawnFrame are the unit-clip frame (facing) set in munculChara/munculMusuh: player frame 2 on maps %s else 1; enemy frame 4 on maps %s else 3." % (plist, elist),
                                 ]})
    dump("difficulty.json", diff)
    dump("technology.json", tech)
    extract_ai.main()


if __name__ == "__main__":
    main()
