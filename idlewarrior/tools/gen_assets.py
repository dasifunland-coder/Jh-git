#!/usr/bin/env python3
"""Claude API로 게임용 그림(SVG)과 글을 대량으로 뽑는 스크립트.

사용법:
  export ANTHROPIC_API_KEY=...            # 키는 환경변수로만 준다
  python3 tools/gen_assets.py --price-in <입력 100만 토큰당 달러> --price-out <출력 100만 토큰당 달러>

가격은 모델마다 다르므로 콘솔의 요금표에서 확인해 넣는다. 계산한 누적 비용이
--budget(기본 30달러)에 닿으면 새 요청을 멈춘다. 결과는 gen/ 폴더에 쌓이고,
이미 있는 파일은 건너뛰므로 중간에 끊겨도 다시 돌리면 이어서 한다.
"""
import argparse, json, os, re, sys, threading, urllib.request
from concurrent.futures import ThreadPoolExecutor

STYLE = (
    "Style: cute chibi fantasy mobile game, thick dark outline (#2B2540-ish, stroke-width about 2), "
    "soft rounded shapes, simple radial or flat fills, big readable silhouette that still reads at 48px. "
    "Transparent background. viewBox=\"0 0 100 100\", feet/ground contact at y=92. "
    "Use ONLY these elements: svg, g, path, circle, ellipse, rect, polygon, line, defs, radialGradient, "
    "linearGradient, stop. No text, no images, no filters, no scripts, no external references. "
    "Reply with the SVG only."
)

MONSTERS = """mushroom, wolf pup, orc grunt, ghost, spider, golem, fire imp, ice spirit, treant, mimic chest,
harpy, lizardman, zombie, mummy, gargoyle, cyclops, minotaur, dark knight, wraith, lich, sand worm, scorpion,
snake, bee, boar, crab, jellyfish, pirate skeleton, kobold, gnoll, troll, ogre, witch, cursed doll, living armor,
will-o-wisp, lava slime, poison slime, metal slime, king slime, baby dragon, wyvern, hydra, kraken tentacle,
demon, succubus bat, cerberus pup, phoenix chick, griffin, unicorn (corrupted), yeti, snowman, ice wolf, frost giant,
cactus monster, desert bandit, sphinx, anubis guard, djinn, crystal golem, mine bat, mole, rock turtle, mushroom king,
pumpkin head, scarecrow, crow, vampire, werewolf, banshee, bone dragon, eyeball monster, tentacle blob, slime knight,
goblin archer, goblin shaman, goblin king, orc warlord, plant monster, man-eating flower, thunder bird, storm elemental,
shadow assassin, void spawn, star fragment, angel (fallen), demon lord, ancient dragon""".replace("\n", " ").split(",")

ICONS = [f"{rar} {item}" for item in ["sword", "greatsword", "axe", "spear", "leather armor", "chain mail",
         "plate armor", "dragon scale armor", "ring", "necklace", "amulet", "royal seal"]
         for rar in ["common (gray)", "rare (blue)", "epic (purple)", "legendary (orange, glowing)"]]

TEXT_JOBS = {
    "dialogue.json": "한국어로, 귀엽고 씩씩한 꼬마 전사가 하는 짧은 혼잣말(각 25자 이내)을 상황별로 40개씩 써 줘. "
                     "상황 키: idle, hungry, starving, level_up, stage_up, boss_start, boss_win, defeated, new_item, "
                     "welcome_back, cheered, fed, night, morning. JSON 객체 하나로만 답해: {\"상황\": [\"대사\", ...]}",
    "zones.json": "한국어 판타지 방치형 RPG의 지역 30개를 난이도 순으로 지어 줘. 각 지역은 스테이지 10개 분량이야. "
                  "JSON 배열로만 답해: [{\"name\": 지역명, \"desc\": 한 줄 설명(30자 이내), \"monsters\": [몬스터 이름 4개], "
                  "\"boss\": 보스 이름}]",
    "items.json": "한국어 판타지 RPG 장비 이름과 한 줄 설명(30자 이내)을 지어 줘. 칸은 weapon, armor, accessory, "
                  "등급은 common, rare, epic, legendary, 등급마다 8개씩. JSON으로만 답해: "
                  "{\"weapon\": {\"common\": [{\"name\":..., \"desc\":...}], ...}, ...}",
}

lock = threading.Lock()
spent = {"in": 0, "out": 0}


def cost(a):
    return spent["in"] / 1e6 * a.price_in + spent["out"] / 1e6 * a.price_out


def ask(a, prompt, max_tokens):
    body = json.dumps({"model": a.model, "max_tokens": max_tokens,
                       "messages": [{"role": "user", "content": prompt}]}).encode()
    req = urllib.request.Request("https://api.anthropic.com/v1/messages", data=body, headers={
        "x-api-key": os.environ["ANTHROPIC_API_KEY"], "anthropic-version": "2023-06-01",
        "content-type": "application/json"})
    with urllib.request.urlopen(req, timeout=300) as r:
        d = json.load(r)
    with lock:
        spent["in"] += d["usage"]["input_tokens"]
        spent["out"] += d["usage"]["output_tokens"]
    return "".join(b.get("text", "") for b in d["content"])


def job(a, path, prompt, max_tokens, kind):
    if os.path.exists(path):
        return
    with lock:
        if cost(a) >= a.budget:
            return
    try:
        out = ask(a, prompt, max_tokens)
    except Exception as e:  # 한 건 실패해도 나머지는 계속한다
        print(f"실패 {path}: {e}", file=sys.stderr)
        return
    if kind == "svg":
        m = re.search(r"<svg.*?</svg>", out, re.S)
        if not m or re.search(r"<script|<image|<foreignObject|href=[\"'](?!#)|\son\w+=", m.group(0), re.I):
            print(f"버림 {path}: 허용하지 않는 내용", file=sys.stderr)
            return
        out = m.group(0)
    else:
        m = re.search(r"[\[{].*[\]}]", out, re.S)
        try:
            out = json.dumps(json.loads(m.group(0)), ensure_ascii=False, indent=1)
        except Exception:
            print(f"버림 {path}: JSON이 아님", file=sys.stderr)
            return
    with open(path, "w", encoding="utf-8") as f:
        f.write(out)
    print(f"완료 {path}  (누적 ${cost(a):.2f})")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--model", default="claude-opus-5-5")
    p.add_argument("--price-in", type=float, required=True, help="입력 100만 토큰당 달러")
    p.add_argument("--price-out", type=float, required=True, help="출력 100만 토큰당 달러")
    p.add_argument("--budget", type=float, default=30.0)
    p.add_argument("--variants", type=int, default=2, help="몬스터 한 종당 시안 수")
    p.add_argument("--workers", type=int, default=6)
    p.add_argument("--dry-run", action="store_true")
    a = p.parse_args()

    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "gen")
    jobs = []
    for name, prompt in TEXT_JOBS.items():
        jobs.append((os.path.join(root, "text", name), prompt, 16000, "json"))
    for i, m in enumerate(x.strip() for x in MONSTERS):
        slug = re.sub(r"[^a-z]+", "_", m.lower()).strip("_")
        for v in range(a.variants):
            jobs.append((os.path.join(root, "monsters", f"{i:02d}_{slug}_{v}.svg"),
                         f"Draw a game monster as SVG: {m}. Facing left, ready to fight. {STYLE}", 6000, "svg"))
    for i, ic in enumerate(ICONS):
        slug = re.sub(r"[^a-z]+", "_", ic.lower()).strip("_")
        jobs.append((os.path.join(root, "icons", f"{i:02d}_{slug}.svg"),
                     f"Draw an RPG equipment icon as SVG: {ic}. Centered, fills the frame. {STYLE}", 4000, "svg"))

    print(f"요청 {len(jobs)}건, 모델 {a.model}, 상한 ${a.budget}")
    if a.dry_run:
        return
    if "ANTHROPIC_API_KEY" not in os.environ:
        sys.exit("ANTHROPIC_API_KEY 환경변수가 없습니다.")
    for sub in ("text", "monsters", "icons"):
        os.makedirs(os.path.join(root, sub), exist_ok=True)
    with ThreadPoolExecutor(a.workers) as ex:
        for j in jobs:
            ex.submit(job, a, *j)
    print(f"끝. 입력 {spent['in']} 토큰, 출력 {spent['out']} 토큰, 계산 비용 ${cost(a):.2f}")


if __name__ == "__main__":
    main()
