#!/usr/bin/env python3
"""픽셀랩으로 받은 정지 그림(gen/pixellab_full/)을 첫 장면으로 삼아 공격 동작 프레임을 만든다.
결과는 gen/pixellab_full/anim/<이름>_atk_<번호>.png. 이미 받은 것은 건너뛴다.
사용: python3 tools/pixellab_anims.py chars|walk|monsters|이름,이름… [--floor 남길 잔액(USD)]"""
import base64, glob, json, os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixellab_stills import call, balance, zone_bosses, OUT
ANIM = OUT + 'anim/'

SLASH = 'raises the weapon high and strikes it down in front in a big overhead swing, then returns to the starting pose'
CHAR = {'a0': 'draws the bow, shoots an arrow forward, then lowers the bow',
        'a1': 'thrusts the magic staff forward casting a spell, then returns to the starting pose',
        'a2': 'raises the staff up high praying to cast a healing spell, then returns to the starting pose'}
WALK = 'walking forward, side view walk cycle, legs stepping'
MON = 'leans back then lunges forward to bite and strike, attack, then returns to the starting pose'

def jobs(what):
    out = []
    if what in ('chars', 'all'):
        for f in sorted(glob.glob(OUT + '*_idle.png')):
            l = os.path.basename(f)[:-9]
            out.append((l, f, CHAR.get(l, SLASH), 8 if l[0] != 'a' else 6))
    if what == 'walk':
        for f in sorted(glob.glob(OUT + '*_idle.png')):
            out.append((os.path.basename(f)[:-9] + '_walk', f, WALK, 6))
        return [j for j in out if not os.path.exists(ANIM + j[0] + '_0.png')]
    if what in ('monsters', 'all'):
        for f in sorted(glob.glob(OUT + 'm_*.png')):
            out.append((os.path.basename(f)[:-4], f, MON, 4))
    if not out:
        for n in what.split(','):
            f = OUT + (n + '_idle.png' if os.path.exists(OUT + n + '_idle.png') else n + '.png')
            out.append((n, f, CHAR.get(n, MON if n.startswith('m_') else SLASH), 4 if n.startswith('m_') else 8))
    out = [(n + '_atk', f, a, c) for n, f, a, c in out]
    return [j for j in out if not os.path.exists(ANIM + j[0] + '_0.png')]

def post(name, src, action, n):
    body = {'first_frame': {'type': 'base64', 'base64': base64.b64encode(open(src, 'rb').read()).decode(), 'format': 'png'},
            'action': action, 'frame_count': n, 'no_background': True}
    for attempt in range(10):
        o = call('animate-with-text-v3', body)
        if 'concurrent jobs' not in o and 'Too Many' not in o: break
        time.sleep(6 + attempt * 3)
    try: return json.loads(o)['background_job_id']
    except Exception: print(name, 'FAIL', o[:200].replace('\n', ' '), flush=True)

if __name__ == '__main__':
    os.makedirs(ANIM, exist_ok=True)
    floor = 0.5
    for i, a in enumerate(sys.argv):
        if a == '--floor': floor = float(sys.argv[i + 1])
    todo = jobs(sys.argv[1]); print(len(todo), 'to do, balance', balance(), flush=True)
    run = {}; done = 0
    while todo or run:
        while todo and len(run) < 3:
            b = balance()
            if 0 <= b < floor: print('floor reached', b, flush=True); todo = []; break
            j = todo.pop(0); i = post(*j)
            if i: run[i] = (j[0], time.time())
        time.sleep(6)
        for i, (name, t0) in list(run.items()):
            try: jj = json.loads(call('background-jobs/' + i, None, 60))
            except Exception: continue
            if jj.get('status') == 'processing' and time.time() - t0 < 900: continue
            del run[i]
            imgs = (jj.get('last_response') or {}).get('images') or []
            for k, im in enumerate(imgs):
                open(ANIM + '%s_%d.png' % (name, k), 'wb').write(base64.b64decode(im['base64'].split(',')[-1]))
            done += 1
            print(name, jj.get('status'), len(imgs), 'frames', jj.get('usage'), flush=True)
    print('done', done, 'balance', balance(), flush=True)
