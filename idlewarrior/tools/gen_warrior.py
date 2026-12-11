#!/usr/bin/env python3
"""전사 그림 시안(SVG)과 대사를 Claude API로 뽑는다. 키는 ANTHROPIC_API_KEY 환경변수로 준다.

전사는 몸과 무기를 따로 움직여야 하므로, 한 SVG 안에 정해진 id의 그룹으로 나눠 그리게 한다.
"""
import json, os, re, sys, urllib.request
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "gen")
MODEL = "claude-opus-5-5"

WARRIOR = """Draw the HERO of a cute chibi fantasy idle RPG as one SVG: a small brave warrior kid, {look}.
He faces RIGHT (3/4 view), standing ready to fight, holding a sword in his front hand and a round shield on the other arm.

Style: thick dark outline (#2B2540, stroke-width about 2), soft rounded shapes, big head (about half the height),
simple radial or flat fills, small pink blush, readable at 48px. Transparent background.
viewBox="0 0 100 100". Feet touch the ground at y=92. The body is centered around x=45.

STRUCTURE (very important, the game animates the parts separately). The <svg> must contain exactly these top-level groups, in this order:
1. <g id="body"> everything except the face expression and the sword: cape, legs, torso, shield, head, helmet, hair.
2. <g id="face-normal"> determined happy eyes and mouth.
3. <g id="face-sad"> tired, hungry, droopy eyes and frown (drawn at the same place as face-normal).
4. <g id="face-dead"> X-shaped eyes and small mouth (same place).
5. <g id="weapon"> the sword AND the hand gripping it. The grip/hand center must be exactly at (64,66). At rest the blade
   points up and slightly forward (tip near (78,30)). Nothing else in this group.
All three face groups are drawn fully (the game shows only one at a time). Do not put transform attributes on these five groups.

Use ONLY: svg, g, path, circle, ellipse, rect, polygon, line, defs, radialGradient, linearGradient, stop.
No text, images, filters, scripts or external references. Reply with the SVG only."""

LOOKS = [
    "steel helmet with a red feather plume, red cape, blue shield with a gold boss",
    "steel helmet with a red feather plume, red cape, blue shield with a gold boss",
    "steel helmet with a red feather plume, red cape, blue shield with a gold boss",
    "spiky brown hair with a red headband, red scarf, light armor, blue shield",
    "spiky brown hair with a red headband, red scarf, light armor, blue shield",
    "horned viking-style helmet, blond hair, fur-trimmed cape, wooden round shield",
    "knight helmet with open visor, white-and-gold armor, blue cape, kite-like round shield",
    "hooded adventurer with green cloak, leather armor, small buckler",
]

DIALOGUE = """한국어로, 귀엽고 씩씩한 꼬마 전사가 하는 짧은 혼잣말을 써 줘. 각 대사는 20자 이내, 반말, 이모지 없이.
상황 키마다 정확히 15개씩: idle, hungry, starving, level_up, stage_up, boss_start, boss_win, defeated, new_item,
welcome_back, cheered, fed. 다른 말 없이 JSON 객체 하나로만 답해: {"idle": ["...", ...], ...}"""


def ask(prompt, max_tokens):
    body = json.dumps({"model": MODEL, "max_tokens": max_tokens,
                       "messages": [{"role": "user", "content": prompt}]}).encode()
    req = urllib.request.Request("https://api.anthropic.com/v1/messages", data=body, headers={
        "x-api-key": os.environ["ANTHROPIC_API_KEY"], "anthropic-version": "2023-06-01",
        "content-type": "application/json"})
    with urllib.request.urlopen(req, timeout=300) as r:
        d = json.load(r)
    return "".join(b.get("text", "") for b in d["content"]), d["usage"], d.get("stop_reason")


def warrior(i):
    path = os.path.join(ROOT, "warrior", f"w{i}.svg")
    if os.path.exists(path):
        return 0, 0
    out, u, _ = ask(WARRIOR.format(look=LOOKS[i]), 9000)
    m = re.search(r"<svg.*?</svg>", out, re.S)
    need = ['id="body"', 'id="face-normal"', 'id="face-sad"', 'id="face-dead"', 'id="weapon"']
    if not m or any(n not in m.group(0) for n in need) or re.search(r"<script|<image|<foreignObject", m.group(0), re.I):
        print(f"버림 w{i}", file=sys.stderr)
    else:
        open(path, "w", encoding="utf-8").write(m.group(0))
        print(f"완료 w{i}")
    return u["input_tokens"], u["output_tokens"]


def dialogue():
    path = os.path.join(ROOT, "text", "dialogue.json")
    if os.path.exists(path):
        return 0, 0
    out, u, stop = ask(DIALOGUE, 8000)
    m = re.search(r"\{.*\}", out, re.S)
    try:
        data = json.loads(m.group(0))
        open(path, "w", encoding="utf-8").write(json.dumps(data, ensure_ascii=False, indent=1))
        print("완료 dialogue")
    except Exception as e:
        print(f"버림 dialogue ({stop}): {e}", file=sys.stderr)
    return u["input_tokens"], u["output_tokens"]


if __name__ == "__main__":
    os.makedirs(os.path.join(ROOT, "warrior"), exist_ok=True)
    os.makedirs(os.path.join(ROOT, "text"), exist_ok=True)
    with ThreadPoolExecutor(9) as ex:
        res = list(ex.map(lambda f: f(), [dialogue] + [lambda i=i: warrior(i) for i in range(len(LOOKS))]))
    tin, tout = sum(r[0] for r in res), sum(r[1] for r in res)
    print(f"입력 {tin} 토큰, 출력 {tout} 토큰, 약 ${tin / 1e6 * 4 + tout / 1e6 * 20:.2f}")
