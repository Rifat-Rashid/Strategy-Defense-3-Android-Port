"""Extract the enemy AI (kompAI) and demo-player AI (kompAI2) decision tables into ai.json.

Usage:  python -I reverse_engineering/tools/extract_ai.py
Everything is derived from DoAction_2.as by parsing; nothing is typed in by hand
except the *shape* expectations, which raise if the source deviates.
"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import data_asparse as P  # noqa: E402

OUT = os.path.join(P.DATA_DIR, "ai.json")

SIDE = {
    "enemy": dict(func="kompAI", money="zuang2", spawn="munculMusuh", flag="xadaUang",
                  tower_flag="buatTower", tower_fn="qbuatTower", cap_var="xjmlPasukan2"),
    "demo": dict(func="kompAI2", money="zuang", spawn="munculChara", flag="xadaUang2",
                 tower_flag="buatTower2", tower_fn="qbuatTower22", cap_var="xjmlPasukan1"),
}


def parse_option(cfg, branch_body, in_fallback):
    """branch_body is the body of `if(rand == m)` (or fallback `if(zuang2 >= zharga[a])`)."""
    money = re.escape(cfg["money"])
    # the body must be exactly one `if(money >= zharga[a])`
    if not in_fallback:
        assert len(branch_body) == 1 and branch_body[0]["type"] == "if", branch_body
        node = branch_body[0]
    else:
        node = None
    return node


def option_from_if(cfg, node, in_fallback):
    """node: an `if` AST node `if(money >= zharga[A]) { [flag = true;] money -= zharga[B]; spawn(C); }`."""
    money = re.escape(cfg["money"])
    flag = re.escape(cfg["flag"])
    cond, body = node["branches"][0]
    m = re.fullmatch(money + r" >= zharga\[(\d+)\]", cond)
    assert m, cond
    check = int(m.group(1))
    texts = [s["text"] for s in body]
    assert all(s["type"] == "stmt" for s in body), body
    sets_flag = False
    deduct = spawn = None
    for t in texts:
        if re.fullmatch(flag + r" = true;", t):
            sets_flag = True
            continue
        m = re.fullmatch(money + r" -= zharga\[(\d+)\];", t)
        if m:
            assert deduct is None
            deduct = int(m.group(1))
            continue
        m = re.fullmatch(cfg["spawn"] + r"\((\d+)\);", t)
        if m:
            assert spawn is None
            spawn = int(m.group(1))
            continue
        raise AssertionError("unexpected stmt in option: " + t)
    assert deduct is not None and spawn is not None
    opt = {"check": check, "deduct": deduct, "spawn": spawn}
    if not in_fallback and not sets_flag:
        opt["setsFlag"] = False
    if in_fallback and sets_flag:
        opt["setsFlag"] = True
    return opt


def parse_rand_chain(cfg, stmts):
    """stmts: block containing `rand = random(n);` followed by if-chain on rand.
    Returns list of options indexed by rand value."""
    assert stmts[0]["type"] == "stmt"
    m = re.fullmatch(r"rand = random\((\d+)\);", stmts[0]["text"])
    assert m, stmts[0]
    n = int(m.group(1))
    chain = stmts[1]
    assert chain["type"] == "if" and len(stmts) == 2, stmts
    opts = []
    for idx, (cond, body) in enumerate(chain["branches"]):
        mm = re.fullmatch(r"rand == (\d+)", cond or "")
        assert mm and int(mm.group(1)) == idx, (cond, idx)
        assert len(body) == 1 and body[0]["type"] == "if", body
        opts.append(option_from_if(cfg, body[0], False))
    assert len(opts) == n, (len(opts), n)
    return opts


def parse_fallback(cfg, node):
    cond, body = node["branches"][0]
    assert cond == cfg["flag"] + " == false", cond
    assert len(body) == 1 and body[0]["type"] == "if", body
    chain = body[0]
    out = []
    for cond, b in chain["branches"]:
        assert cond is not None
        sub = {"type": "if", "branches": [(cond, b)]}
        out.append(option_from_if(cfg, sub, True))
    return out


def parse_era(cfg, era, body):
    """body: statements inside `if(pasukanKe == N)`."""
    texts_before = []
    tower = None
    tower_before = None
    flag_seen = False
    groups = None
    drand_range = 1
    fallback = None
    idx = 0
    seq = []  # order of coarse steps for tower position
    while idx < len(body):
        s = body[idx]
        if s["type"] == "if":
            cond0 = s["branches"][0][0]
            if cond0 == cfg["tower_flag"] + " == false":
                b = s["branches"][0][1]
                assert [x["text"] for x in b] == [cfg["tower_flag"] + " = true;",
                                                  "%s(%s);" % (cfg["tower_fn"], re.search(r"\((\d+)\)", b[1]["text"]).group(1))], b
                tower = int(re.search(r"\((\d+)\)", b[1]["text"]).group(1))
                seq.append("tower")
                idx += 1
                continue
            if cond0 == cfg["flag"] + " == false":
                fallback = parse_fallback(cfg, s)
                seq.append("fallback")
                idx += 1
                continue
            m = re.fullmatch(r"drand == 0", cond0 or "")
            if m:
                groups = []
                for gi, (cond, gb) in enumerate(s["branches"]):
                    if cond is not None:
                        assert cond == "drand == %d" % gi, cond
                    groups.append(parse_rand_chain(cfg, gb))
                assert drand_range == len(groups) or drand_range == 1
                seq.append("spawn")
                idx += 1
                continue
            m = re.fullmatch(r"rand == 0", cond0 or "")
            if m:
                raise AssertionError("bare rand chain should be consumed with its rand=random")
            raise AssertionError("unexpected if " + str(cond0))
        t = s["text"]
        if t == cfg["flag"] + " = false;":
            idx += 1
            continue
        m = re.fullmatch(r"drand = random\((\d+)\);", t)
        if m:
            drand_range = int(m.group(1))
            idx += 1
            continue
        m = re.fullmatch(r"rand = random\((\d+)\);", t)
        if m:
            # rand chain directly in era body (no drand): next stmt is the chain
            chain = body[idx + 1]
            groups = [parse_rand_chain(cfg, [s, chain])]
            seq.append("spawn")
            idx += 2
            continue
        raise AssertionError("unexpected stmt " + t)
    assert groups is not None and fallback is not None
    assert len(groups) == drand_range, (len(groups), drand_range)
    first_spawn = seq.index("spawn")
    tower_before = seq.index("tower") < first_spawn if tower is not None else None
    return {"era": era, "tower": tower, "towerBeforeSpawn": tower_before,
            "drandRange": drand_range, "groups": groups, "fallback": fallback}


def extract_side(src, key):
    cfg = SIDE[key]
    ast = P.parse_function(src, cfg["func"])
    res = {"triggers": [], "cap": None}
    # top level: optional special trigger stmts, then `if(xpaused == false){ if(cap < 50){ era chain } }`
    top_if_hard = None
    paused = None
    for s in ast:
        if s["type"] == "if":
            c0 = s["branches"][0][0]
            if c0 == "xpaused == false":
                paused = s
            elif c0.startswith("xlevel =="):
                top_if_hard = s
            else:
                raise AssertionError(c0)
        else:
            raise AssertionError(s)
    assert paused is not None
    inner = paused["branches"][0][1]
    assert len(inner) == 1 and inner[0]["type"] == "if"
    cap_cond, cap_body = inner[0]["branches"][0]
    m = re.fullmatch(cfg["cap_var"] + r" < (\d+)", cap_cond)
    assert m, cap_cond
    res["cap"] = {"var": cfg["cap_var"], "lessThan": int(m.group(1))}
    chain = cap_body[0]
    assert chain["type"] == "if" and len(cap_body) == 1
    eras = {}
    for cond, b in chain["branches"]:
        mm = re.fullmatch(r"pasukanKe == (\d+)", cond)
        assert mm, cond
        eras[int(mm.group(1))] = parse_era(cfg, int(mm.group(1)), b)
    assert sorted(eras) == list(range(15)), sorted(eras)
    return res, [eras[i] for i in range(15)], top_if_hard


def describe_triggers(top_if_hard):
    """Parse the hard/extreme special triggers of kompAI literally."""
    node = top_if_hard
    cond, body = node["branches"][0]
    assert cond == 'xlevel == "hard" || xlevel == "extreme"', cond
    texts = []
    assert body[0]["text"] == "wrandom = random(10);"
    t1 = body[1]
    c1, b1 = t1["branches"][0]
    m1 = re.fullmatch(r"jmlPasukan1 > 25 \+ wrandom", c1)
    assert m1
    inner = b1[0]
    assert inner["branches"][0][0] == "musuhSpecial == true"
    assert [x["text"] for x in inner["branches"][0][1]] == ["musuhSpecial = false;", "theSpecialTwo();"]
    t2 = body[2]
    c2, b2 = t2["branches"][0]
    assert c2 == 'xlevel == "extreme"'
    c3, b3 = b2[0]["branches"][0]
    m3 = re.fullmatch(r"kedelay <= 5 \+ wrandom", c3)
    assert m3
    assert b3[0]["branches"][0][0] == "musuhSpecial == true"
    return [
        {"levels": ["hard", "extreme"],
         "random": "wrandom = random(10)  (0..9, re-rolled every AI tick)",
         "condition": "jmlPasukan1 > 25 + wrandom",
         "action": "if musuhSpecial then musuhSpecial=false; theSpecialTwo()",
         "meaning": "enemy fires its special when the player has more than 25..34 active units (jmlPasukan1 = active, finished-training units)"},
        {"levels": ["extreme"],
         "random": "same wrandom",
         "condition": "kedelay <= 5 + wrandom",
         "action": "if musuhSpecial then musuhSpecial=false; theSpecialTwo()",
         "meaning": "enemy fires its special in the last 5..14 seconds of each era (also immediately in era 14 because kedelay stays <= 0 there)"},
    ]


def main():
    src = P.read_source()
    out = {}
    enemy_meta, enemy, trig = extract_side(src, "enemy")
    demo_meta, demo, trig2 = extract_side(src, "demo")
    assert trig2 is None
    out["enemy"] = enemy
    out["demo"] = demo
    out["enemySpecialTriggers"] = describe_triggers(trig)
    out["armyCap"] = {
        "enemy": {"check": "xjmlPasukan2 < 50", "meaning": "AI tick is skipped entirely (no spawn, no tower) while enemy has >= 50 units alive or in training"},
        "demo": {"check": "xjmlPasukan1 < 50", "meaning": "same for demo player AI; the human player's buttons use the same >=50 check"},
        "counterNote": "xjmlPasukanN is incremented in munculChara/munculMusuh and decremented when a unit of that side dies, so it is a simultaneous cap (alive + still in training), not a lifetime counter",
    }
    out["timing"] = {
        "aiIntervalMs": 100,
        "enemyAiStartDelayMs": 2000,
        "enemyAiStart": "mulaiSaja: idSementara = setInterval(sai, 2000); sai() (when xpaused == false) clears itself, sets musuhSpecial = true and starts idAI = setInterval(kompAI, 100)",
        "demoAiStartDelayMs": 2000,
        "demoAiStart": "only when jenisMaen == 'demo': idSementara2 = setInterval(sai2, 2000); sai2() sets jagoanSpecial = true and starts idAI2 = setInterval(kompAI2, 100)",
        "pauseNote": "the hard/extreme special trigger block of kompAI runs BEFORE the xpaused check, so it keeps ticking (and can fire) while the game is paused; spawning does not",
    }
    notes = []
    for key, eras in (("enemy", enemy), ("demo", demo)):
        for e in eras:
            for gi, g in enumerate(e["groups"]):
                for ri, o in enumerate(g):
                    flags = []
                    if o["check"] != o["deduct"]:
                        flags.append("check!=deduct")
                    if o["deduct"] != o["spawn"]:
                        flags.append("deduct!=spawn")
                    if o["check"] != o["spawn"]:
                        flags.append("check!=spawn")
                    if o.get("setsFlag") is False:
                        flags.append("never sets xadaUang")
                    if flags:
                        notes.append("%s era %d group %d option %d: %s %s" % (key, e["era"], gi, ri, o, ",".join(flags)))
            for fi, o in enumerate(e["fallback"]):
                flags = []
                if o["check"] != o["deduct"]:
                    flags.append("check!=deduct")
                if o["deduct"] != o["spawn"]:
                    flags.append("deduct!=spawn")
                if o["check"] != o["spawn"]:
                    flags.append("check!=spawn")
                if flags:
                    notes.append("%s era %d fallback %d: %s %s" % (key, e["era"], fi, o, ",".join(flags)))
    out["anomalies"] = notes if notes else ["none: in every option check == deduct == spawn index"]
    out["notes"] = [
        "Each AI tick (every 100 ms, only while xpaused == false and cap check passes): switch on pasukanKe (= era). Era N entry is in out['enemy'][N].",
        "Era body order: (tower, when towerBeforeSpawn) -> xadaUang=false -> [drand = random(drandRange)] -> rand = random(len(group)) -> option -> if xadaUang still false: fallback chain, FIRST affordable entry fires (check -> deduct -> spawn) -> (tower, when not towerBeforeSpawn).",
        "Only era 0 builds its tower AFTER spawning (towerBeforeSpawn=false); all other eras build first. Era 0 builds tower 4 (water tower), era N builds tower id 4*(N+1).",
        "Tower build: qbuatTower(id)/qbuatTower22(id) is gated by buatTower/buatTower2 flag (reset to false at every era transition in kurangWaktu) and then buys the tower on EVERY tile with mapping == 6 (enemy) / mapping == 4 (demo player) it can afford, scanning i (columns) outer, j (rows) inner. Cost deducted from zuang2 / zuang per tower.",
        "Option semantics: an option spawns only if money >= zharga[check]; then money -= zharga[deduct]; spawn(spawn). If the chosen option is unaffordable, nothing happens and xadaUang stays false, so the fallback chain runs the same tick.",
        "drandRange 1 means the era has no drand statement (a single group). Group index = drand value; the final else branch of the drand chain is the last group.",
        "Era 14 enemy AI exists in the code (pasukanKe == 14 branch) even though era timer clearing stops era progress at 14; era 0 enemy AI runs from battle start +2 s.",
        "The demo AI (kompAI2) is the same table shape with money=zuang, flag=xadaUang2, spawn=munculChara and army cap xjmlPasukan1 < 50; it has no special-weapon trigger block (demo player special is fired from enterPanah2 when an enemy shot hits the player castle: jagoanSpecial).",
        "Enemy special additionally fires, for EVERY difficulty, the first time a player shot hits the enemy castle in an era (enterPanah: finish==true -> if musuhSpecial -> theSpecialTwo()).",
    ]
    os.makedirs(P.DATA_DIR, exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        json.dump(out, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print("wrote", OUT)
    print("anomalies:", len(notes))
    for n in notes:
        print("  ", n)


if __name__ == "__main__":
    main()
