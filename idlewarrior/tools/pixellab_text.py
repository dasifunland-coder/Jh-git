#!/usr/bin/env python3
"""픽셀랩이 '글 설명'만 보고 처음부터 새로 그리게 하는 방식 (첫 시범 때의 화풍).
기존 그림은 설명을 뽑는 데만 쓰고, 생김새는 픽셀랩이 새로 정한다.

  describe          기존 그림을 글로 옮겨 gen/pixellab_text/desc.json 에 모은다
  stills [이름,…]   설명대로 새 그림을 받아 gen/pixellab_text/raw/<이름>.png 에 둔다
  anims atk|walk [이름,…]  받은 그림을 첫 장면으로 공격·걷기 프레임을 만든다 (raw/<이름>_atk_N.png)
  build             raw/ 의 그림을 게임 칸에 맞게 다듬어 gen/pixellab_text/ 에 둔다 (좌우 뒤집기·여백 정리)
공통 옵션: --floor 남길 잔액(USD)"""
import base64, glob, io, json, os, re, sys, threading, time
from concurrent.futures import ThreadPoolExecutor
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixellab_stills import call, balance, zone_bosses, load, R, ROOT
T = ROOT + '/gen/pixellab_text/'; RAW = T + 'raw/'
DESC = T + 'desc.json'; FLIP = T + 'flip.txt'
LOOKS = ['c%d%d' % (j, t) for j in range(4) for t in range(1, 5)] + ['a0', 'a1', 'a2']
DONE = {'m_mushroom', 'm_bee', 'm_boar', 'm_mushroom_king', 'w_idle'}   # 첫 시범 때 받아 둔 것

def targets():
    """(이름, 원본, 크기, 보는 방향)"""
    out = []; boss = zone_bosses()
    for l in LOOKS: out.append((l + '_idle', [R + l + '_body.png', R + l + '_face_normal.png', R + l + '_weapon.png'], 64, 'east'))
    for f in sorted(glob.glob(R + 'm_*.png')):
        k = os.path.basename(f)[2:-4]
        if re.search(r'_(a|h)$', k): continue
        out.append(('m_' + k, f, 96 if k in boss else 64, 'west'))
    for f in sorted(glob.glob(R + 'p_*.png')): out.append((os.path.basename(f)[:-4], f, 32, 'east'))
    return [t for t in out if t[0] not in DONE]

def b64(im):
    buf = io.BytesIO(); im.save(buf, 'PNG'); return base64.b64encode(buf.getvalue()).decode()

def retry(path, body):
    for attempt in range(10):
        o = call(path, body)
        if 'concurrent jobs' not in o and 'Too Many' not in o: break
        time.sleep(5 + attempt * 3)
    return o

def clean(text):
    """그림 설명에서 화풍·배경 이야기를 걷어 낸다 (화풍은 픽셀랩에 맡긴다)."""
    keep = [s for s in re.split(r'(?<=\.)\s+', text.strip())
            if not re.search(r'background|The image is|full-body shot|aesthetic|The art style|The design|outlines|lighting|^The character is', s)]
    s = ' '.join(keep) or text
    s = re.sub(r',?\s*(rendered|drawn|illustrated|depicted|presented|set|shown)\s+(in|with|against)\s[^.]*', '', s)
    s = re.sub(r'\b(cartoon|vector|chibi|kawaii|flat|sticker|clip-?art|digital)([- ](style|art|illustration))?[- ]?(style|illustration)?\b,?\s*', '', s, flags=re.I)
    s = re.sub(r'\b(2D )?pixel[- ]art( style)?( character)?( illustration)?( of)?\b', '', s, flags=re.I)
    s = re.sub(r'^\s*(An?|The)\s+(character\s+)?(illustration\s+)?(of\s+)?', '', re.sub(r'\s+', ' ', s).strip())
    s = re.sub(r'\s+', ' ', s).strip(' .,')
    return s[:420]

def describe():
    d = json.load(open(DESC)) if os.path.exists(DESC) else {}
    todo = [t for t in targets() if t[0] not in d]
    lock = threading.Lock()
    def one(t):
        im = load(t[1]).resize((128, 128), Image.LANCZOS)
        bg = Image.new('RGBA', im.size, (255, 255, 255, 255)); bg.alpha_composite(im)
        o = retry('image-to-text', {'image': {'type': 'base64', 'base64': b64(bg.convert('RGB')), 'format': 'png'}})
        try:
            with lock: d[t[0]] = json.loads(o)['text']
        except Exception: print(t[0], 'FAIL', o[:160], flush=True)
    with ThreadPoolExecutor(3) as ex: list(ex.map(one, todo))
    json.dump(d, open(DESC, 'w'), ensure_ascii=False, indent=1, sort_keys=True)
    print(len(d), 'descriptions, balance', balance())

def stills(only, floor):
    d = json.load(open(DESC))
    todo = [t for t in targets() if (only is None or t[0] in only) and not os.path.exists(RAW + t[0] + '.png')]
    print(len(todo), 'to do, balance', balance(), flush=True)
    stop = threading.Event(); n = [0]
    def one(t):
        if stop.is_set(): return
        name, _, px, face = t
        who = 'monster' if name.startswith('m_') else 'small cute pet companion' if name.startswith('p_') else 'hero character'
        body = {'description': '%s, %s, full body, side view facing %s' % (clean(d[name]), who, 'left' if face == 'west' else 'right'),
                'image_size': {'width': px, 'height': px}, 'no_background': True, 'view': 'side', 'direction': face,
                'outline': 'single color black outline', 'shading': 'basic shading', 'detail': 'medium detail'}
        o = retry('create-image-pixflux', body)
        try:
            j = json.loads(o); open(RAW + name + '.png', 'wb').write(base64.b64decode(j['image']['base64'].split(',')[-1]))
            print(name, 'ok %.4f' % (j.get('usage') or {}).get('usd', 0), flush=True)
        except Exception: print(name, 'FAIL', o[:160].replace('\n', ' '), flush=True)
        n[0] += 1
        if n[0] % 20 == 0:
            b = balance(); print('-- balance', b, flush=True)
            if 0 <= b < floor: stop.set()
    with ThreadPoolExecutor(3) as ex: list(ex.map(one, todo))
    print('done, balance', balance(), flush=True)

ACT = {'a0': 'draws the bow, shoots an arrow forward, then lowers the bow',
       'a1': 'thrusts the magic staff forward casting a spell, then returns to the starting pose',
       'a2': 'raises the staff up high praying to cast a healing spell, then returns to the starting pose',
       'c': 'raises the weapon high above the head and strikes it down in front in a big overhead swing',
       'm': 'leans back then lunges forward to strike, attack', 'walk': 'walking forward, side view walk cycle'}

def anims(kind, only, floor):
    todo = []
    for f in sorted(glob.glob(RAW + '*.png')):
        n = os.path.basename(f)[:-4]
        if re.search(r'_(atk|walk)_\d+$', n) or n.startswith('p_'): continue
        base = n[:-5] if n.endswith('_idle') else n
        if kind == 'walk' and n.startswith('m_'): continue
        if only is not None and n not in only and base not in only: continue
        if os.path.exists(RAW + '%s_%s_0.png' % (base, kind)): continue
        act = ACT['walk'] if kind == 'walk' else ACT.get(base, ACT['m' if n.startswith('m_') else 'c'])
        todo.append((base + '_' + kind, f, act, 6 if kind == 'walk' else 4 if n.startswith('m_') else 8))
    print(len(todo), 'to do, balance', balance(), flush=True)
    run = {}; done = 0
    while todo or run:
        while todo and len(run) < 3:
            b = balance()
            if 0 <= b < floor: print('floor reached', b, flush=True); todo = []; break
            name, src, act, n = todo.pop(0)
            o = retry('animate-with-text-v3', {'first_frame': {'type': 'base64', 'base64': base64.b64encode(open(src, 'rb').read()).decode(), 'format': 'png'},
                                               'action': act, 'frame_count': n, 'no_background': True})
            try: run[json.loads(o)['background_job_id']] = (name, time.time())
            except Exception: print(name, 'FAIL', o[:160].replace('\n', ' '), flush=True)
        time.sleep(6)
        for i, (name, t0) in list(run.items()):
            try: jj = json.loads(call('background-jobs/' + i, None, 60))
            except Exception: continue
            if jj.get('status') == 'processing' and time.time() - t0 < 900: continue
            del run[i]
            imgs = (jj.get('last_response') or {}).get('images') or []
            for k, im in enumerate(imgs): open(RAW + '%s_%d.png' % (name, k), 'wb').write(base64.b64decode(im['base64'].split(',')[-1]))
            done += 1; print(name, jj.get('status'), len(imgs), 'frames', flush=True)
    print('done', done, 'balance', balance(), flush=True)

def build():
    """raw/ → 게임 칸. 캐릭터는 발이 높이의 92%, 몸 중심이 45%에 오게 옮기고, 몬스터·펫은 여백을 잘라 칸을 채운다."""
    flip = set(open(FLIP).read().split()) if os.path.exists(FLIP) else set()
    noanim = set(open(T + 'noanim.txt').read().split()) if os.path.exists(T + 'noanim.txt') else set()   # 동작이 어색해 정지 그림만 쓰는 것
    groups = {}
    for f in sorted(glob.glob(RAW + '*.png')):
        n = os.path.basename(f)[:-4]
        base = re.sub(r'_(idle|(atk|walk)_\d+)$', '', n)
        if base in noanim and n != base: continue
        groups.setdefault(base, []).append(n)
    made = 0
    for base, names in groups.items():
        ims = {n: Image.open(RAW + n + '.png').convert('RGBA') for n in names}
        if base in flip: ims = {n: i.transpose(Image.FLIP_LEFT_RIGHT) for n, i in ims.items()}
        ims = {n: i for n, i in ims.items() if i.getbbox()}
        still = ims.get(base + '_idle') or ims.get(base)
        if still is None: continue
        S = still.width; x0, y0, x1, y1 = still.getbbox()
        if base.startswith(('m_', 'p_')):
            bb = [i.getbbox() for i in ims.values()]
            ux0 = min(b[0] for b in bb); ux1 = max(b[2] for b in bb); uy0 = min(b[1] for b in bb)
            # 바닥은 서 있는 그림의 발끝, 한 변은 움직임까지 다 담기는 크기 (너무 작은 것은 칸을 다 채우지 않게 한다)
            side = min(S, max(ux1 - ux0, y1 - uy0, int(S * 0.62)))
            l = max(0, min(S - side, (ux0 + ux1 - side) // 2)); t = max(0, y1 - side)
            for n, i in ims.items(): i.crop((l, t, l + side, t + side)).save(T + n + '.png'); made += 1
        else:
            dx = round(S * 0.45 - (x0 + x1) / 2); dy = round(S * 0.92) - y1
            for n, i in ims.items():
                o = Image.new('RGBA', (S, S)); o.paste(i, (dx, dy)); o.save(T + n + '.png'); made += 1
            # 메뉴에 쓰는 얼굴 아이콘도 새 그림에서 잘라 만든다
            side = max(x1 - x0, y1 - y0); ic = Image.new('RGBA', (side, side))
            ic.paste(still.crop((x0, y0, x1, y1)), ((side - (x1 - x0)) // 2, side - (y1 - y0))); ic.save(T + base + '_icon.png'); made += 1
    print('built', made)

if __name__ == '__main__':
    os.makedirs(RAW, exist_ok=True)
    a = [x for x in sys.argv[1:]]
    floor = 0.8
    if '--floor' in a: i = a.index('--floor'); floor = float(a[i + 1]); del a[i:i + 2]
    cmd = a[0]
    if cmd == 'describe': describe()
    elif cmd == 'stills': stills(set(a[1].split(',')) if len(a) > 1 else None, floor)
    elif cmd == 'anims': anims(a[1], set(a[2].split(',')) if len(a) > 2 else None, floor)
    elif cmd == 'build': build()
