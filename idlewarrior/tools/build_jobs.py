#!/usr/bin/env python3
"""마지막 대량 생성용 작업 목록을 만든다: gen/jobs_*.json"""
import json, os, re, sys

T = os.path.dirname(os.path.abspath(__file__))
G = os.path.join(T, "..", "gen")
sys.path.insert(0, T)
from gen_assets import STYLE
from gen_warrior import WARRIOR

OPUS, FABLE = "claude-opus-5-5", "claude-fable-5-2"
slug = lambda s: re.sub(r"[^a-z0-9]+", "_", s.lower()).strip("_")[:40]
read = lambda p: open(os.path.join(G, p), encoding="utf-8").read()
NEED = ['id="body"', 'id="face-normal"', 'id="face-sad"', 'id="face-dead"', 'id="weapon"']


def svg(path, prompt, model=OPUS, max_tokens=12000, need=None):
    return {"path": os.path.join(G, path), "prompt": prompt, "max_tokens": max_tokens, "kind": "svg", "model": model,
            "need": need or []}


def js(path, prompt, max_tokens=16000):
    return {"path": os.path.join(G, path), "prompt": prompt, "max_tokens": max_tokens, "kind": "json", "model": OPUS}


def save(name, jobs):
    json.dump(jobs, open(os.path.join(G, name), "w", encoding="utf-8"), ensure_ascii=False)
    print(name, len(jobs))


# ---------- B. 콘텐츠 확장 ----------
B = []
items = json.loads(read("text/items.json"))
RAR = {"common": "common, plain gray steel/leather", "rare": "rare, blue accents", "epic": "epic, purple magical accents",
       "legendary": "legendary, orange-gold with a soft glow and sparkles"}
for slot in ("weapon", "armor", "accessory"):
    for rar in RAR:
        for i, it in enumerate(items[slot][rar]):
            B.append(svg(f"items/{slot}_{rar}_{i}.svg",
                         f"Draw an RPG equipment icon as SVG. Item (Korean name): \"{it['name']}\" - {it['desc']}. "
                         f"Slot: {slot}. Rarity: {RAR[rar]}. Draw exactly the object the name describes "
                         f"(e.g. a trident for a trident, a robe for a robe). Centered, fills the frame. {STYLE}"))
FX = ["sword slash arc (white-blue crescent)", "hit spark burst (yellow-white star impact)", "lightning bolt strike from above",
      "falling meteor with fire trail", "whirlwind tornado swirl", "healing sparkles with green plus signs",
      "red rage aura flames ring", "shield impact shockwave ring", "level up golden burst with upward arrows",
      "gold coins burst", "critical hit explosion star (orange-red)", "poof smoke cloud (monster defeated)"]
for i, x in enumerate(FX):
    for v in range(2):
        B.append(svg(f"fx/{i:02d}_{slug(x)}_{v}.svg",
                     f"Draw a game visual effect sprite as SVG: {x}. No character, effect only, centered, semi-transparent "
                     f"parts allowed (use opacity). {STYLE}"))
CLASSES = {"knight": "noble knight: full helmet with a blue plume, blue cape, kite shield with a lion crest",
           "berserker": "wild berserker: no helmet, spiky red hair, fur shoulder pelt, war paint, a big axe instead of a sword",
           "paladin": "holy paladin: white-gold armor with a halo-like circlet, golden cape, shield with a sun emblem",
           "spellblade": "spellblade: dark hooded half-cloak, glowing purple runes, a slim sword with a magic glow"}
TIERS = ["tier 1: simple worn gear, cloth and leather", "tier 2: solid steel gear", "tier 3: ornate gear with gems and trims",
         "tier 4: legendary gear, radiant, glowing accents, most elaborate"]
for c, look in CLASSES.items():
    for t, tier in enumerate(TIERS):
        for v in range(2):
            B.append(svg(f"classes/{c}_t{t + 1}_{v}.svg", WARRIOR.format(look=f"{look}; equipment {tier}"), need=NEED))
pets = sorted(f for f in os.listdir(os.path.join(G, "pets")) if f.endswith("_0.svg"))
for f in pets:
    base = read("pets/" + f)
    for st, desc in ((2, "its grown-up second form: about 30% bigger, more confident, one small accessory or armor piece"),
                     (3, "its majestic final form: clearly bigger and more heroic, glowing accents, small wings or aura if fitting")):
        B.append(svg(f"pets_evo/{f[:-6]}_s{st}.svg",
                     f"Here is the SVG of a baby companion pet from a fantasy idle RPG:\n\n{base}\n\nDraw {desc}. It must be "
                     f"clearly the SAME creature: same palette, same face style, same outline style, facing right. {STYLE}"))
zones = json.loads(read("text/zones.json"))
for zi, z in enumerate(zones):
    for mi, m in enumerate(z["monsters"]):
        B.append(svg(f"zones/z{zi:02d}_m{mi}.svg",
                     f"Draw a game monster as SVG. Monster (Korean name): \"{m}\", living in \"{z['name']}\" ({z['desc']}). "
                     f"Facing left, ready to fight. {STYLE}"))
    for v in range(2):
        B.append(svg(f"zones/z{zi:02d}_boss_{v}.svg",
                     f"Draw a BOSS monster as SVG. Boss (Korean name): \"{z['boss']}\", ruler of \"{z['name']}\" ({z['desc']}). "
                     f"Bigger, more imposing and more detailed than a normal monster, facing left. {STYLE}"))
for v in range(6):
    B.append(svg(f"appicon/icon_{v}.svg",
                 "Draw a mobile game app icon as SVG for a cute fantasy idle RPG about a small warrior kid: a close-up of the "
                 "hero's face with a steel helmet and red feather plume, holding a sword, on a rounded-square background with a "
                 "vivid gradient. Bold, readable at 48px, no text. Fill the whole 100x100 frame with the background. " + STYLE))
save("jobs_b.json", B)

# ---------- D. 글 ----------
D = []
mons = sorted(f[:-4] for f in os.listdir(os.path.join(G, "monsters")) if f.endswith("_0.svg") or
              not os.path.exists(os.path.join(G, "monsters", f[:-5] + "0.svg")))
keys = [re.sub(r"^\d+_|_\d$", "", m) for m in mons]
for i in range(0, len(keys), 30):
    part = keys[i:i + 30]
    D.append(js(f"text/dex_{i // 30}.json",
                "판타지 방치형 RPG의 몬스터 도감을 한국어로 써 줘. 아래 영어 키마다 귀여운 한국어 이름(8자 이내)과 "
                "재치 있는 도감 설명(40자 이내), 약점 한 단어를 지어 줘. 다른 말 없이 JSON 객체로만 답해: "
                "{\"키\": {\"name\": ..., \"desc\": ..., \"weak\": ...}}\n키: " + ", ".join(part)))
for i in range(0, 30, 10):
    part = [{"name": z["name"], "desc": z["desc"], "boss": z["boss"]} for z in zones[i:i + 10]]
    D.append(js(f"text/story_{i // 10}.json",
                "판타지 방치형 RPG의 지역별 짧은 이야기를 한국어로 써 줘. 주인공은 씩씩한 꼬마 전사야. 지역마다 "
                "도착했을 때 2문장(intro), 보스를 만났을 때 1문장(boss), 지역을 깼을 때 2문장(clear). 문장은 각 40자 이내. "
                "다른 말 없이 JSON 배열로만 답해: [{\"name\":..., \"intro\":..., \"boss\":..., \"clear\":...}]\n지역: "
                + json.dumps(part, ensure_ascii=False)))
for i in range(4):
    D.append(js(f"text/achievements_{i}.json",
                "판타지 방치형 전사 키우기 게임의 업적 50개를 한국어로 지어 줘. 묶음 " + str(i + 1) + "/4: "
                + ["처치 수·스테이지·보스", "레벨·훈련·장비 수집", "환생·동료 펫·기술", "돌봄(먹이기·응원)·방치·숨은 재미 업적"][i]
                + " 주제야. 각 업적은 재치 있는 이름(12자 이내), 조건 설명(30자 이내), 조건 종류(kills, stage, level, "
                  "rebirths, pets, feeds, cheers, items, bosses, upgrades, hours 중 하나), 목표 숫자. "
                  "다른 말 없이 JSON 배열로만: [{\"name\":..., \"desc\":..., \"type\":..., \"goal\": 숫자}]"))
for i in range(2):
    D.append(js(f"text/quests_{i}.json",
                "판타지 방치형 전사 키우기 게임의 일일 퀘스트 50개를 한국어로 지어 줘. 의뢰인(마을 사람 이름과 직업), "
                "한 줄 의뢰 대사(40자 이내), 조건 종류(kills, bosses, feeds, cheers, upgrades, stages 중 하나), 목표 숫자. "
                "다른 말 없이 JSON 배열로만: [{\"giver\":..., \"line\":..., \"type\":..., \"goal\": 숫자}]"))
texts = {"dialogue": read("text/dialogue.json"), "items": read("text/items.json"), "zones": read("text/zones.json")}
for lang, lname in (("en", "natural, playful English"), ("ja", "natural, cute Japanese")):
    for k, v in texts.items():
        D.append(js(f"text/{lang}/{k}.json",
                    f"Translate every Korean string value in this JSON into {lname} for a cute fantasy mobile game. Keep the "
                    f"JSON structure and keys exactly, translate values only, keep lines short. Reply with JSON only.\n\n{v}",
                    max_tokens=24000))
save("jobs_d.json", D)

# ---------- A. 움직임 (몬스터 자세) ----------
used = sorted(f[2:-4] for f in os.listdir(os.path.join(T, "..", "assets", "idlewarrior", "img")) if f.startswith("m_"))
src = {re.sub(r"^\d+_|_\d$", "", f[:-4]): f for f in sorted(os.listdir(os.path.join(G, "monsters")), reverse=True)}
# 게임에 넣은 변형을 그대로 쓰도록 rasterize 때 고른 파일을 찾는다
chosen = {}
for line in open(os.path.join(T, "..", "gen", "chosen_monsters.txt"), encoding="utf-8"):
    chosen[re.sub(r"^\d+_|_\d$", "", line.strip())] = line.strip() + ".svg"
A = []
POSES = {"attack": "ATTACKING: lunging forward to the left, mouth open or weapon swung, dynamic and aggressive",
         "hurt": "HURT: recoiling backward, eyes squeezed shut (> <), small sweat drop or impact stars"}
for k in used:
    f = chosen.get(k, src.get(k))
    base = read("monsters/" + f)
    for pose, desc in POSES.items():
        A.append(svg(f"poses/{k}_{pose}.svg",
                     f"Here is the SVG of a game monster:\n\n{base}\n\nRedraw the SAME monster in a new pose, {desc}. Keep it "
                     f"unmistakably the same character: identical colors, proportions, face style, outline width, and the same "
                     f"viewBox with feet on the same ground line. Change only the pose and expression. {STYLE}"))
save("jobs_a_trial.json", A[:20])
save("jobs_a.json", A)

# ---------- E. 상위 모델로 주요 그림 다시 ----------
E = []
for v in range(3):
    E.append(svg(f"hero_fable/w{v}.svg", WARRIOR.format(look="steel helmet with a red feather plume, red cape, blue round shield "
                                                             "with a gold boss, brown hair, confident smile"), FABLE, 14000, NEED))
bosses = ["mushroom king", "ancient treant", "goblin king", "three-headed hydra", "vampire lord", "orc warlord",
          "anubis guardian", "sphinx", "kraken", "cyclops", "yeti", "dark knight", "wyvern", "phoenix", "demon lord", "lich king",
          "ancient dragon"]
for i, b in enumerate(bosses):
    for v in range(2):
        E.append(svg(f"boss_fable/{i:02d}_{slug(b)}_{v}.svg",
                     f"Draw a BOSS monster as SVG: {b}. Imposing but still cute-chibi, richly detailed, facing left, "
                     f"ready to fight. {STYLE}", FABLE, 14000))
save("jobs_e.json", E)

# ---------- C. 타로 78장 ----------
MAJOR = ["The Fool", "The Magician", "The High Priestess", "The Empress", "The Emperor", "The Hierophant", "The Lovers",
         "The Chariot", "Strength", "The Hermit", "Wheel of Fortune", "Justice", "The Hanged Man", "Death", "Temperance",
         "The Devil", "The Tower", "The Star", "The Moon", "The Sun", "Judgement", "The World"]
RANKS = ["Ace", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Page", "Knight", "Queen", "King"]
SUITS = ["Wands", "Cups", "Swords", "Pentacles"]
cards = [(f"major_{i:02d}_{slug(n)}", n) for i, n in enumerate(MAJOR)]
cards += [(f"{s.lower()}_{i + 1:02d}_{slug(r)}", f"{r} of {s}") for s in SUITS for i, r in enumerate(RANKS)]
C = []
for key, name in cards:
    C.append(svg(f"../../tarot/cards/{key}.svg",
                 f"Draw the tarot card \"{name}\" as an SVG illustration, following the traditional Rider-Waite-Smith symbolism "
                 f"(the key figures, objects and gestures that readers use to learn the card's meaning), in an original style: "
                 f"a dreamy 'starlight academy' look with a deep navy night sky, soft gold line accents, pastel highlights, "
                 f"gentle friendly storybook figures, clean dark-navy outlines (stroke-width about 2), small stars scattered in "
                 f"the sky. viewBox=\"0 0 300 500\". Fill the whole card with the scene, with a thin gold inner border "
                 f"(rounded rect inset by 10). No text, letters or numerals anywhere. Use ONLY: svg, g, path, circle, ellipse, "
                 f"rect, polygon, polyline, line, defs, radialGradient, linearGradient, stop, clipPath. No images, filters, "
                 f"scripts or external references. Reply with the SVG only.", OPUS, 20000))
save("jobs_c.json", C)
