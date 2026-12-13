#!/usr/bin/env python3
"""기존 그림을 픽셀랩의 '그림 → 도트' 변환으로 다시 그려 gen/pixellab_full/<이름>.png 에 모은다.
디자인은 그대로 두고 도트로 새로 그리는 방식이라 화풍이 유지된다. 이미 받은 것은 건너뛴다.
사용: python3 tools/pixellab_stills.py [--only 이름,이름…] [--floor 남길 잔액(USD)]
토큰은 환경 변수 PIXELLAB_TOKEN (클라우드 세션에서는 프록시가 넣어 주므로 비워 둔다)."""
import base64, glob, io, json, os, re, subprocess, sys, threading, time
from collections import deque
from concurrent.futures import ThreadPoolExecutor
from PIL import Image, ImageFilter
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
R = ROOT + '/assets/idlewarrior/img/'; OUT = ROOT + '/gen/pixellab_full/'
TOKEN = os.environ.get('PIXELLAB_TOKEN', 'proxy-injected')
API = 'https://api.pixellab.ai/v2/'

def call(path, body=None, t=240):
    a = ['curl', '-sS', '-m', str(t), API + path, '-H', 'Authorization: Bearer ' + TOKEN]
    if body is not None: a += ['-X', 'POST', '-H', 'Content-Type: application/json', '-d', '@-']
    return subprocess.run(a, input=json.dumps(body) if body is not None else None, capture_output=True, text=True).stdout

def balance():
    try: return json.loads(call('balance'))['credits']['usd']
    except Exception: return -1

def zone_bosses():
    s = open(ROOT + '/src/com/jh/idlewarrior/GameState.java', encoding='utf8').read()
    return set(re.findall(r'"(\w+)"', re.search(r'ZONE_BOSS = \{(.*?)\};', s, re.S).group(1)))

def jobs():
    """(이름, 원본 그림 함수, 출력 크기, 효과 그림인가)"""
    out = []
    boss = zone_bosses()
    for f in sorted(glob.glob(R + 'm_*.png')):
        k = os.path.basename(f)[2:-4]
        if re.search(r'_(a|h)$', k): continue
        out.append(('m_' + k, f, 128 if k in boss else 64, False))
        if k not in boss: out.append(('mb_' + k, f, 128, False))   # 스테이지 보스로 크게 나올 때 쓰는 큰 판
    looks = ['w'] + ['c%d%d' % (j, t) for j in range(4) for t in range(1, 5)] + ['a0', 'a1', 'a2']
    for l in looks: out.append((l + '_idle', [R + l + '_body.png', R + l + '_face_normal.png', R + l + '_weapon.png'], 64 if l[0] == 'a' else 96, False))
    for l in looks:   # 시무룩한 모습과 쓰러진 모습 (동료는 쓰러졌을 때도 시무룩한 얼굴을 쓴다)
        for face in ('sad',) if l[0] == 'a' else ('sad', 'dead'):
            out.append((l + '_' + face, [R + l + '_body.png', R + l + '_face_' + face + '.png', R + l + '_weapon.png'], 64 if l[0] == 'a' else 96, False))
    for f in sorted(glob.glob(R + 'p_*.png')): out.append((os.path.basename(f)[:-4], f, 40, False))
    for pat in ('i_*.png', 's_*.png', 'it_*.png', 'c[0-3][1-4]_icon.png', 'a[0-2]_icon.png'):
        for f in sorted(glob.glob(R + pat)): out.append((os.path.basename(f)[:-4], f, 32, False))
    big = {'boom', 'slam', 'feverburst', 'fever', 'rage', 'levelup', 'meteor', 'whirl', 'shock', 'crater'}
    mid = {'chest', 'coins', 'glitter', 'heal', 'bolt', 'holy', 'warning', 'ko', 'slashx', 'crit'}
    for f in sorted(glob.glob(R + 'fx_*.png')):
        k = os.path.basename(f)[3:-4]
        out.append(('fx_' + k, f, 96 if k in big else 64 if k in mid else 48, True))
    return out

def load(src):
    if isinstance(src, list):
        im = None
        for f in src:
            a = Image.open(f).convert('RGBA')
            im = a if im is None else Image.alpha_composite(im, a)
        return im
    return Image.open(src).convert('RGBA')

def convert(name, src, px, fx):
    dst = OUT + name + '.png'
    if os.path.exists(dst): return 'skip'
    im = load(src).resize((px * 4, px * 4), Image.LANCZOS)
    # 반투명한 그림자·번짐은 잘라 내고, 배경과 헷갈리지 않는 바탕색 위에 올려 보낸다
    a = im.getchannel('A').point(lambda v: 255 if v >= (50 if fx else 110) else 0)
    im.putalpha(a)
    bg = Image.new('RGBA', im.size, (36, 40, 56, 255) if fx else (255, 255, 255, 255)); bg.alpha_composite(im)
    buf = io.BytesIO(); bg.convert('RGB').save(buf, 'PNG')
    body = {'image': {'type': 'base64', 'base64': base64.b64encode(buf.getvalue()).decode(), 'format': 'png'},
            'image_size': {'width': px * 4, 'height': px * 4}, 'output_size': {'width': px, 'height': px}}
    for attempt in range(8):
        o = call('image-to-pixelart', body)
        if 'concurrent jobs' not in o and 'Too Many' not in o: break
        time.sleep(4 + attempt * 3)   # 동시 작업 수 제한에 걸리면 잠깐 쉬었다가 다시 보낸다
    try:
        j = json.loads(o); res = Image.open(io.BytesIO(base64.b64decode(j['image']['base64'].split(',')[-1]))).convert('RGB')
    except Exception:
        return 'FAIL ' + o[:160].replace('\n', ' ')
    cut(res, a.resize((px, px), Image.BOX)).save(dst)
    return 'ok %.4f' % (j.get('usage') or {}).get('usd', 0)

def cut(res, amask):
    """배경을 지운다: 가장자리에서 이어진 바탕색을 걷어 내고, 원본 윤곽을 조금 넓힌 범위 밖은 버린다."""
    w, h = res.size; p = res.load()
    edge = [p[x, y] for x in range(w) for y in (0, h - 1)] + [p[x, y] for y in range(h) for x in (0, w - 1)]
    bg = tuple(sorted(c[i] for c in edge)[len(edge) // 2] for i in range(3))
    near = lambda c: abs(c[0] - bg[0]) + abs(c[1] - bg[1]) + abs(c[2] - bg[2]) <= 60
    seen = [[False] * w for _ in range(h)]; q = deque()
    for x in range(w):
        for y in (0, h - 1): q.append((x, y))
    for y in range(h):
        for x in (0, w - 1): q.append((x, y))
    while q:
        x, y = q.popleft()
        if x < 0 or y < 0 or x >= w or y >= h or seen[y][x] or not near(p[x, y]): continue
        seen[y][x] = True
        q.extend(((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)))
    keep = amask.point(lambda v: 255 if v >= 40 else 0).filter(ImageFilter.MaxFilter(3)).load()
    out = res.convert('RGBA'); o = out.load()
    for y in range(h):
        for x in range(w):
            if seen[y][x] or not keep[x, y]: o[x, y] = (0, 0, 0, 0)
    return out

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    only = None; floor = 0.5
    for i, a in enumerate(sys.argv):
        if a == '--only': only = set(sys.argv[i + 1].split(','))
        if a == '--floor': floor = float(sys.argv[i + 1])
    todo = [j for j in jobs() if (only is None or j[0] in only) and not os.path.exists(OUT + j[0] + '.png')]
    print(len(todo), 'to do, balance', balance(), flush=True)
    stop = threading.Event(); n = [0]
    def run(j):
        if stop.is_set(): return
        r = convert(*j); n[0] += 1
        print(j[0], r, flush=True)
        if n[0] % 20 == 0:
            b = balance(); print('-- balance', b, flush=True)
            if 0 <= b < floor: stop.set()
    with ThreadPoolExecutor(3) as ex: list(ex.map(run, todo))
    print('done, balance', balance(), flush=True)
