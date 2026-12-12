#!/usr/bin/env python3
"""유물 16종 아이콘을 픽셀랩으로 새로 그린다 (유료, 한 장씩). gen/pixellab_relic/r_N.png 에 둔다.
  python3 tools/pixellab_relics.py [번호,…]"""
import base64, json, os, sys, time
from concurrent.futures import ThreadPoolExecutor
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixellab_stills import call, balance, ROOT
OUT = ROOT + '/gen/pixellab_relic/'
DESC = ["an old grey whetstone sharpening stone with a small sword blade resting on it",
        "a glowing red giant heart gem, large ruby heart",
        "a small brown leather pouch overflowing with shiny gold coins",
        "a hunter's monocle spyglass with a sharp golden eye lens",
        "a single light blue magic feather with wind swirls",
        "a glowing yellow star shard crystal fragment, falling star piece",
        "an ornate golden hourglass with blue sand",
        "a rolled parchment treasure map with a red dotted path and arrow",
        "a soft purple dream pillow with a small crescent moon and stars",
        "a dark purple soul urn jar with glowing cyan soul wisp",
        "a lucky four leaf clover gold coin",
        "a brown hunting horn with gold rims",
        "a round wooden pet treat box with a bone and fish snacks",
        "a small blue banner flag on a pole with a gold emblem",
        "a sturdy iron round shield with rivets",
        "an old worn golden crown with red jewels"]
def one(i):
    p = OUT + 'r_%d.png' % i
    if os.path.exists(p): return
    body = {'description': DESC[i] + ', single game item icon, centered', 'image_size': {'width': 48, 'height': 48}, 'no_background': True,
            'outline': 'single color black outline', 'shading': 'basic shading', 'detail': 'medium detail', 'view': 'side'}
    for a in range(8):
        o = call('create-image-pixflux', body)
        if 'concurrent jobs' not in o and 'Too Many' not in o: break
        time.sleep(5 + a * 3)
    try:
        j = json.loads(o); open(p, 'wb').write(base64.b64decode(j['image']['base64'].split(',')[-1]))
        print(i, 'ok %.4f' % (j.get('usage') or {}).get('usd', 0), flush=True)
    except Exception: print(i, 'FAIL', o[:160].replace('\n', ' '), flush=True)
if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    ids = [int(x) for x in sys.argv[1].split(',')] if len(sys.argv) > 1 else range(16)
    print('balance', balance(), flush=True)
    with ThreadPoolExecutor(3) as ex: list(ex.map(one, ids))
    print('balance', balance(), flush=True)
