#!/usr/bin/env python3
"""2단계 기능(동료 펫, 스킬, 환생)과 메뉴에 쓸 그림을 미리 뽑는다. gen_assets.py 의 요청·필터·예산 처리를 그대로 쓴다.

  ANTHROPIC_API_KEY=... python3 tools/gen_extra.py --price-in 4 --price-out 20 --budget 10
"""
import argparse, os, re, sys
from concurrent.futures import ThreadPoolExecutor

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_assets as g

PETS = ["baby slime", "fox cub", "owl", "tiny dragon hatchling", "fairy", "cat with a wizard hat", "shiba puppy",
        "penguin chick", "baby phoenix", "little golem", "ghost puppy", "bunny knight", "hedgehog", "baby unicorn",
        "floating magic book", "treasure-carrying mole"]
SKILLS = ["power slash (sword arc)", "whirlwind spin attack", "shield bash", "flaming sword", "lightning strike",
          "ice blade", "healing light", "berserk rage (red aura)", "war cry (shout)", "meteor fall", "double strike",
          "critical eye (target)", "iron skin (armor up)", "gold rush (coins)", "exp boost (glowing star)",
          "life steal (red fang)"]
MISC = ["rebirth emblem (phoenix wings around a glowing orb)", "soul stone gem (rebirth currency)", "gold coin stack",
        "experience crystal", "roasted meat on a bone", "cheering megaphone", "treasure chest (closed)",
        "treasure chest (open, glowing)", "dungeon gate portal", "trophy cup (ranking)", "guild banner flag",
        "health potion", "training dummy", "sword training icon (sword with up arrow)",
        "heart training icon (heart with up arrow)", "world boss skull emblem"]


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--model", default="claude-opus-5-5")
    p.add_argument("--price-in", type=float, required=True)
    p.add_argument("--price-out", type=float, required=True)
    p.add_argument("--budget", type=float, default=10.0)
    a = p.parse_args()
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "gen")
    jobs = []
    slug = lambda s: re.sub(r"[^a-z]+", "_", s.lower()).strip("_")[:40]
    for i, x in enumerate(PETS):
        for v in range(2):
            jobs.append((os.path.join(root, "pets", f"{i:02d}_{slug(x)}_{v}.svg"),
                         f"Draw a small companion pet for the hero of a fantasy idle RPG as SVG: {x}. Friendly and brave, "
                         f"facing RIGHT, smaller and rounder than a monster. {g.STYLE}", 14000, "svg"))
    for i, x in enumerate(SKILLS):
        jobs.append((os.path.join(root, "skills", f"{i:02d}_{slug(x)}.svg"),
                     f"Draw an RPG skill icon as SVG: {x}. Put it on a rounded-square badge (rx 18) filling the frame, "
                     f"badge color matching the skill element. {g.STYLE}", 14000, "svg"))
    for i, x in enumerate(MISC):
        jobs.append((os.path.join(root, "misc", f"{i:02d}_{slug(x)}.svg"),
                     f"Draw a game UI icon as SVG: {x}. Centered, fills the frame. {g.STYLE}", 14000, "svg"))
    for sub in ("pets", "skills", "misc"):
        os.makedirs(os.path.join(root, sub), exist_ok=True)
    print(f"요청 {len(jobs)}건")
    with ThreadPoolExecutor(10) as ex:
        for j in jobs:
            ex.submit(g.job, a, *j)
    print(f"끝. 계산 비용 ${g.cost(a):.2f}")


if __name__ == "__main__":
    main()
