#!/usr/bin/env python3
"""새로 그린 지역(18번째부터)의 몬스터를 게임에 넣는다: PNG로 바꾸고 GameState의 지역 표를 다시 쓴다."""
import json, os, re, subprocess
T = os.path.dirname(os.path.abspath(__file__)); R = os.path.join(T, ".."); G = os.path.join(R, "gen")
zones = json.load(open(os.path.join(G, "text/zones.json"), encoding="utf-8"))
src = os.path.join(R, "src/com/jh/idlewarrior/GameState.java")
s = open(src, encoding="utf-8").read()
OLD = 17
names = re.search(r'ZONE = \{(.*?)\};', s).group(1).split(", ")[:OLD]
mons = re.findall(r'\{("[a-z_0-9]+"(?:, "[a-z_0-9]+")*)\}', re.search(r'ZONE_MON = \{(.*?)\};', s, re.S).group(1))[:OLD]
boss = re.search(r'ZONE_BOSS = \{(.*?)\};', s).group(1).split(", ")[:OLD]
args = []
def png(svg, key, size):
    if os.path.exists(os.path.join(G, svg)):
        args.extend([os.path.join(G, svg), os.path.join(R, "assets/idlewarrior/img", key + ".png")]); return True
    return False
for z in range(OLD, len(zones)):
    ms = [f"z{z}_m{i}" for i in range(4) if png(f"zones/z{z:02d}_m{i}.svg", f"m_z{z}_m{i}", 256)]
    b = f"z{z}_boss" if png(f"zones/z{z:02d}_boss_0.svg", f"m_z{z}_boss", 256) or png(f"zones/z{z:02d}_boss_1.svg", f"m_z{z}_boss", 256) else None
    if not ms or not b: break
    names.append('"%s"' % zones[z]["name"]); mons.append(", ".join('"%s"' % m for m in ms)); boss.append('"%s"' % b)
    for k, f in [(m, f"z{z:02d}_m{m[-1]}") for m in ms] + [(b, f"z{z:02d}_boss_0")]:
        png(f"poses2/{f}_attack.svg", f"m_{k}_a", 256); png(f"poses2/{f}_hurt.svg", f"m_{k}_h", 256)
s = re.sub(r'ZONE = \{.*?\};', lambda m: "ZONE = {" + ", ".join(names) + "};", s, count=1)
s = re.sub(r'ZONE_MON = \{.*?\};', lambda m: "ZONE_MON = {\n" + ",\n".join("            {%s}" % x for x in mons) + "};", s, count=1, flags=re.S)
s = re.sub(r'ZONE_BOSS = \{.*?\};', lambda m: "ZONE_BOSS = {" + ", ".join(boss) + "};", s, count=1)
open(src, "w", encoding="utf-8").write(s)
# 기존 몬스터의 공격·피격 자세
for f in os.listdir(os.path.join(G, "poses")):
    m = re.match(r"(.+)_(attack|hurt)\.svg", f)
    if m: png("poses/" + f, f"m_{m.group(1)}_{m.group(2)[0]}", 256)
subprocess.run(["node", os.path.join(T, "rasterize.js")] + args + ["192"], check=True)
print("지역", len(names), "그림", len(args) // 2)
