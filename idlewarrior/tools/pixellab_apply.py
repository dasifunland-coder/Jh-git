#!/usr/bin/env python3
"""gen/pixellab_full/ 의 픽셀랩 그림을 게임 리소스(assets/idlewarrior/img/px_*)로 옮긴다.
같은 자리를 차지하던 예전 변환 그림(자세·겹쳐 그리는 몸/얼굴/무기·큰 판)은 지우고, 이펙트 프레임을 새 그림으로 다시 만든다."""
import glob, math, os, re, shutil
from PIL import Image
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
R = ROOT + '/assets/idlewarrior/img/'; SRC = ROOT + '/gen/pixellab_full/'

def clean():
    have = {os.path.basename(f)[:-4] for f in glob.glob(SRC + '*.png')}
    n = 0
    for f in glob.glob(R + 'px_*.png'):
        k = os.path.basename(f)[3:-4]
        m = re.match(r'(w|c\d\d|a\d)_(body|weapon|face_\w+|idle|atk_\d+|walk_\d+)$', k)
        if m: gone = m.group(1) + '_idle' in have
        elif k.startswith(('m_', 'mb_')): gone = k not in have
        elif k.startswith('fx_'): gone = re.sub(r'_[fl]_\d+$', '', k) in have and k not in have
        else: gone = False
        if gone: os.remove(f); n += 1
    return n

def copy():
    n = 0
    for f in glob.glob(SRC + '*.png') + glob.glob(SRC + 'anim/*.png'):
        shutil.copy(f, R + 'px_' + os.path.basename(f)); n += 1
    return n

def overlay():
    """글로 설명해 새로 그린 그림(gen/pixellab_text/)을 맨 위에 덮는다. 디자인이 다르므로 같은 대상의 변환 그림(표정·큰 판)은 치운다."""
    T = ROOT + '/gen/pixellab_text/'
    have = {os.path.basename(f)[:-4] for f in glob.glob(T + '*.png')}
    for k in have:
        shutil.copy(T + k + '.png', R + 'px_' + k + '.png')
        stale = [k[:-5] + '_sad', k[:-5] + '_dead'] if k.endswith('_idle') else ['mb_' + k[2:]] if k.startswith('m_') else []
        for o in stale:
            if o not in have and os.path.exists(R + 'px_' + o + '.png'): os.remove(R + 'px_' + o + '.png')
    # 새 그림으로 바뀐 대상에 남아 있는 예전 동작 프레임(다른 생김새)은 지운다
    for f in glob.glob(R + 'px_*_atk_*.png') + glob.glob(R + 'px_*_walk_*.png'):
        k = os.path.basename(f)[3:-4]; base = re.sub(r'_(atk|walk)_\d+$', '', k)
        if (base + '_idle' in have or base in have) and k not in have: os.remove(f)
    return len(have)

# ----- 이펙트 프레임: 한 장짜리 그림을 키우고·번쩍이고·흩어지게 해서 6장으로 만든다 -----
def h(x, y, s=0):
    n = (x * 374761393 + y * 668265263 + s * 1274126177) & 0xffffffff; n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return ((n ^ (n >> 16)) & 0xffff) / 65536
def scale(im, k):
    S = im.width; n = max(2, round(S * k)); s = im.resize((n, n), Image.NEAREST); o = Image.new('RGBA', (S, S))
    if n <= S: o.paste(s, ((S - n) // 2, (S - n) // 2), s)
    else: o.paste(s.crop(((n - S) // 2, (n - S) // 2, (n - S) // 2 + S, (n - S) // 2 + S)), (0, 0))
    return o
def white(im, k):
    o = im.copy(); p = o.load()
    for y in range(o.height):
        for x in range(o.width):
            r, g, b, a = p[x, y]
            if a: p[x, y] = (int(r + (255 - r) * k), int(g + (255 - g) * k), int(b + (255 - b) * k), a)
    return o
def drop(im, frac, seed=0, push=0):
    S = im.width; o = Image.new('RGBA', im.size); p = im.load(); q = o.load(); c = (S - 1) / 2
    for y in range(S):
        for x in range(S):
            if p[x, y][3] == 0 or h(x // 2, y // 2, seed) < frac: continue
            d = math.hypot(x - c, y - c) or 1; nx = round(x + (x - c) / d * push); ny = round(y + (y - c) / d * push)
            if 0 <= nx < S and 0 <= ny < S: q[nx, ny] = p[x, y]
    return o
def mask(im, fn):
    o = im.copy(); p = o.load()
    for y in range(o.height):
        for x in range(o.width):
            if not fn(x / o.width, y / o.height): p[x, y] = (0, 0, 0, 0)
    return o
def burst(im): return [white(scale(im, .5), .6), white(scale(im, .85), .3), scale(im, 1.12), im, drop(im, .35, 1, 1), drop(im, .7, 2, 3)]
def wipe(im): return [white(mask(im, lambda x, y: x < .4), .5), white(mask(im, lambda x, y: x < .75), .3), im, mask(im, lambda x, y: x > .25),
                      drop(mask(im, lambda x, y: x > .5), .3, 1), drop(mask(im, lambda x, y: x > .7), .6, 2)]
def fall(im): return [mask(im, lambda x, y: y < .35), mask(im, lambda x, y: y < .7), white(im, .7), im, drop(im, .35, 1, 1), drop(im, .7, 2, 2)]
def wobble(im, n=6, amp=1.6):
    out = []
    for i in range(n):
        o = Image.new('RGBA', im.size)
        for y in range(im.height):
            dx = round(amp * math.sin(y / 5 + 2 * math.pi * i / n) * (1 - y / im.height * 0.7)); o.paste(im.crop((0, y, im.width, y + 1)), (dx, y))
        out.append(o)
    return out

def fx_frames():
    for f in glob.glob(R + 'px_fx_*_f_*.png') + glob.glob(R + 'px_fx_*_l_*.png'): os.remove(f)
    kinds = {burst: ['hit', 'crit', 'boom', 'poof', 'glitter', 'coins', 'feverburst', 'slam', 'shock', 'crater', 'levelup', 'heal', 'holy', 'ko'],
             wipe: ['slash', 'slash2', 'slashx'], fall: ['bolt', 'meteor']}
    n = 0
    for fn, keys in kinds.items():
        for k in keys:
            if not os.path.exists(R + 'px_fx_%s.png' % k): continue
            for i, fr in enumerate(fn(Image.open(R + 'px_fx_%s.png' % k).convert('RGBA'))): fr.save(R + 'px_fx_%s_f_%d.png' % (k, i)); n += 1
    for k, tag, amp in (('fever', 'l', 1.6), ('rage', 'l', 1.6), ('whirl', 'f', 3)):
        if not os.path.exists(R + 'px_fx_%s.png' % k): continue
        for i, fr in enumerate(wobble(Image.open(R + 'px_fx_%s.png' % k).convert('RGBA'), 6, amp)): fr.save(R + 'px_fx_%s_%s_%d.png' % (k, tag, i)); n += 1
    return n

if __name__ == '__main__':
    print('removed', clean()); print('copied', copy()); print('text', overlay()); print('fx frames', fx_frames())
