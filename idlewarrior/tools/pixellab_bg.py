#!/usr/bin/env python3
"""배경화면판 지역 배경을 픽셀랩으로 그린다 (돈 듦: 쓰기 전에 사용자에게 물어볼 것).
  python3 tools/pixellab_bg.py back <지역> [seed]   먼 배경(하늘·산·성) 한 장 → gen/pixellab_bg/back_<지역>.png
  python3 tools/pixellab_bg.py props <지역> [seed]  땅 소품 16장(64px) → gen/pixellab_bg/props_<지역>_N.png
"""
import base64, io, json, os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixellab_stills import call, balance, ROOT
from PIL import Image
OUT = ROOT + '/gen/pixellab_bg/'
MOOD = 'dark medieval fantasy, muted desaturated colors, moody, side-scrolling 2D game background, wide panorama, no characters, no text'
BACK = {
    'grass': 'rolling green grassland plains, distant blue-grey mountains, a stone castle with towers on a far hill, overcast sky with soft clouds',
    'forest': 'dense dark pine forest, misty distant hills, ruined stone watchtower among the trees, grey-green cloudy sky',
    'desert': 'sandy desert dunes, distant rocky mesas, ancient ruined sandstone temple and broken pillars, hazy warm sky',
    'snow': 'snowy tundra, snow-capped jagged mountains, frozen stone fortress, snowy pine trees, pale cold sky',
    'volcano': 'scorched volcanic wasteland, erupting volcano with glowing lava, black jagged rocks, dark citadel silhouette, ash red sky',
}
PROPS = {
    'grass': 'single ground decoration object for grassland: bush, boulder, grass tuft, wildflowers, wooden fence, tree stump, old signpost',
    'forest': 'single ground decoration object for dark forest: fern, mossy rock, mushroom cluster, fallen log, thorny bush, gravestone',
    'desert': 'single ground decoration object for desert: small cactus, sandstone rock, animal skull, bones, broken pillar, dry shrub',
    'snow': 'single ground decoration object for snowfield: snowy rock, ice crystal, frozen bush, snow mound, broken sword in snow',
    'volcano': 'single ground decoration object for volcanic land: black rock, glowing lava crack rock, dead tree, skull, charred stump',
}
def save_b64(b, path):
    Image.open(io.BytesIO(base64.b64decode(b))).save(path)

def wait(job):
    for _ in range(80):
        time.sleep(6)
        j = json.loads(call('background-jobs/' + job))
        if j.get('status') in ('completed', 'failed'): return j
    return j

def back(reg, seed):
    body = {'description': BACK[reg] + ', ' + MOOD, 'image_size': {'width': 400, 'height': 248},
            'view': 'side', 'shading': 'medium shading', 'detail': 'highly detailed', 'outline': 'lineless', 'seed': seed}
    o = call('create-image-pixflux', body)
    try: j = json.loads(o)
    except Exception: print('FAIL', o[:300]); return
    if 'image' not in j: print('FAIL', o[:300]); return
    save_b64(j['image']['base64'], OUT + 'back_%s.png' % reg)
    print(reg, 'usd', (j.get('usage') or {}).get('usd'), 'balance', balance())

def props(reg, seed):
    body = {'description': PROPS[reg] + ', dark medieval fantasy pixel art, muted colors, side view', 'image_size': {'width': 64, 'height': 64},
            'no_background': True, 'seed': seed}
    o = call('generate-image-v2', body)
    j = json.loads(o); job = j.get('background_job_id')
    if not job: print('FAIL', o[:300]); return
    j = wait(job)
    if j.get('status') != 'completed': print('FAIL', str(j)[:300]); return
    r = j['last_response']; imgs = r.get('images') or [r.get('image')]
    for i, im in enumerate(imgs): save_b64(im['base64'], OUT + 'props_%s_%d.png' % (reg, i))
    print(reg, len(imgs), 'imgs usd', (j.get('usage') or r.get('usage') or {}), 'balance', balance())

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    cmd, reg = sys.argv[1], sys.argv[2]; seed = int(sys.argv[3]) if len(sys.argv) > 3 else 7
    {'back': back, 'props': props}[cmd](reg, seed)
