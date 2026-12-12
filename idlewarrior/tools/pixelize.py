#!/usr/bin/env python3
"""기존 그림을 도트풍으로 바꾼다: 작게 줄이고(BOX), 가장자리를 또렷하게 자르고, 색 수를 제한한다.
픽셀랩으로 따로 만든 그림(px_ 원본이 이미 있는 것)은 건드리지 않는다.  사용: python3 tools/pixelize.py"""
from PIL import Image
import glob, os, re
R = os.path.join(os.path.dirname(__file__), '..', 'res', 'drawable-nodpi') + '/'
KEEP = {'mushroom', 'boar', 'bee', 'mushroom_king'}   # 픽셀랩 그림이 있는 몬스터

def conv(src, dst, px, colors=20):
    im = Image.open(src).convert('RGBA').resize((px, px), Image.BOX)
    a = im.getchannel('A').point(lambda v: 255 if v >= 110 else 0)
    rgb = im.convert('RGB').quantize(colors=colors, method=Image.MEDIANCUT, dither=Image.NONE).convert('RGB')
    Image.merge('RGBA', (*rgb.split(), a)).save(dst, optimize=True)

n = 0
for f in sorted(glob.glob(R + 'm_*.png')):
    name = os.path.basename(f)[2:-4]
    key = re.sub(r'_(a|h)$', '', name)
    if key in KEEP: continue
    conv(f, R + 'px_m_' + name + '.png', 52); conv(f, R + 'px_mb_' + name + '.png', 82, 24); n += 2
for f in sorted(glob.glob(R + 'c[0-3][1-4]_*.png')):
    if f.endswith('_icon.png'): continue
    conv(f, R + 'px_' + os.path.basename(f), 64); n += 1
for f in sorted(glob.glob(R + 'a[0-2]_*.png')):
    if f.endswith('_icon.png'): continue
    conv(f, R + 'px_' + os.path.basename(f), 48); n += 1
for f in sorted(glob.glob(R + 'p_*.png')):
    conv(f, R + 'px_' + os.path.basename(f), 28, 14); n += 1
for f in sorted(glob.glob(R + 'it_w*.png')):
    conv(f, R + 'px_' + os.path.basename(f), 30, 14); n += 1
print(n, 'files')
