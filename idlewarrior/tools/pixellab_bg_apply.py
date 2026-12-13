#!/usr/bin/env python3
"""gen/pixellab_bg/ 그림을 assets/idlewarrior/img/ 에 넣는다: 배경 bg_N.png(위아래 검은 띠 자르기), 소품 px_g_N_K.png(여백 자르기)."""
import os, sys
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
G = ROOT + '/gen/pixellab_bg/'; RES = ROOT + '/assets/idlewarrior/img/'
REG = ['grass', 'forest', 'desert', 'snow', 'volcano']

def bar(im, y):
    """픽셀랩이 가끔 위아래에 까만 띠를 넣는다: 한 줄 전체가 같은 어두운 색"""
    px = set(im.getpixel((x, y)) for x in range(im.width))
    return len(px) == 1 and sum(next(iter(px))) < 120

for i, r in enumerate(REG):
    im = Image.open(G + 'back_%s.png' % r).convert('RGB')
    t, b = 0, im.height
    while t < 40 and bar(im, t): t += 1
    while b > im.height - 40 and bar(im, b - 1): b -= 1
    if t: t += 2   # 띠와 그림 사이 경계 두 줄도
    if b < im.height: b -= 2
    im.crop((0, t, im.width, b)).save(RES + 'bg_%d.png' % i)
    print(r, 'crop', t, im.height - b)
    for k in range(16):
        p = Image.open(G + 'props_%s_%d.png' % (r, k)).convert('RGBA')
        a = p.getchannel('A').point(lambda v: 255 if v > 40 else 0)
        bb = a.getbbox()
        if bb: p = p.crop(bb)
        p.save(RES + 'px_g_%d_%d.png' % (i, k))
