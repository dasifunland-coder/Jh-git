#!/usr/bin/env python3
"""업적·의뢰·도감 문구(JSON)를 게임이 쓰는 Goals.java로 바꾼다."""
import glob, json, os
T = os.path.dirname(os.path.abspath(__file__)); G = os.path.join(T, "..", "gen", "text")
TYPES = ["kills", "stage", "bosses", "level", "upgrades", "hours", "cheers", "items", "rebirths", "pets", "feeds", "stages"]
KO = ["처치", "최고 스테이지", "보스 처치", "최고 레벨", "훈련", "플레이 시간", "응원", "장비 획득", "환생", "펫", "먹이", "스테이지 돌파"]
q = lambda s: '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("\n", " ") + '"'
ach = {t: {} for t in TYPES}
for f in sorted(glob.glob(os.path.join(G, "achievements_*.json"))):
    for a in json.load(open(f, encoding="utf-8")):
        if a["type"] in ach: ach[a["type"]].setdefault(int(a["goal"]), a["name"])
quests = []
for f in sorted(glob.glob(os.path.join(G, "quests_*.json"))):
    for a in json.load(open(f, encoding="utf-8")):
        if a["type"] in TYPES: quests.append(a)
dex = {}
for f in sorted(glob.glob(os.path.join(G, "dex_*.json"))): dex.update(json.load(open(f, encoding="utf-8")))
zones = json.load(open(os.path.join(G, "zones.json"), encoding="utf-8"))
for z in range(17, len(zones)):
    for i, n in enumerate(zones[z]["monsters"]): dex[f"z{z}_m{i}"] = {"name": n, "desc": zones[z]["name"] + "에 사는 몬스터.", "weak": "?"}
    dex[f"z{z}_boss"] = {"name": zones[z]["boss"], "desc": zones[z]["name"] + "의 지배자.", "weak": "?"}
o = ["package com.jh.idlewarrior;", "", "/** 업적·의뢰·도감 문구. tools/gen_goals.py 가 만든다. 직접 고치지 않는다. */", "final class Goals {",
     "    static final String[] TYPE_KO = {" + ", ".join(q(k) for k in KO) + "};",
     "    static final long[][] ACH_GOAL = {"]
for t in TYPES: o.append("            {" + ", ".join(str(g) + "L" for g in sorted(ach[t])) + "},")
o += ["    };", "    static final String[][] ACH_NAME = {"]
for t in TYPES: o.append("            {" + ", ".join(q(ach[t][g]) for g in sorted(ach[t])) + "},")
o += ["    };",
      "    static final String[] Q_GIVER = {" + ", ".join(q(a["giver"]) for a in quests) + "};",
      "    static final String[] Q_LINE = {" + ", ".join(q(a["line"]) for a in quests) + "};",
      "    static final int[] Q_TYPE = {" + ", ".join(str(TYPES.index(a["type"])) for a in quests) + "};",
      "    static final int[] Q_GOAL = {" + ", ".join(str(int(a["goal"])) for a in quests) + "};",
      "    static final String[] DEX_KEY = {" + ", ".join(q(k) for k in dex) + "};",
      "    static final String[] DEX_NAME = {" + ", ".join(q(v["name"]) for v in dex.values()) + "};",
      "    static final String[] DEX_DESC = {" + ", ".join(q(v["desc"]) for v in dex.values()) + "};",
      "    static final String[] DEX_WEAK = {" + ", ".join(q(str(v.get("weak", "?"))) for v in dex.values()) + "};",
      "", "    private Goals() { }", "}", ""]
open(os.path.join(T, "..", "src/com/jh/idlewarrior/Goals.java"), "w", encoding="utf-8").write("\n".join(o))
print("업적", sum(len(v) for v in ach.values()), "의뢰", len(quests), "도감", len(dex))
