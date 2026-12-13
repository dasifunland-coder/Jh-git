#!/usr/bin/env python3
"""갈무리11 글꼴에서 게임에 실제로 나오는 글자만 남겨 res/font 에 넣는다 (5MB → 약 0.2MB).
게임 문구에 새 글자를 추가했으면 다시 돌린다.
사용: pip install fonttools && python3 tools/subset_font.py <Galmuri11.ttf> <Galmuri11-Bold.ttf>
글꼴 원본: npm 패키지 galmuri (dist/), SIL OFL 1.1"""
import glob, os, subprocess, sys, tempfile
root = os.path.join(os.path.dirname(__file__), '..')
chars = set(chr(c) for c in range(0x20, 0x7f)) | set('%×·…→←↑↓★☆♥✓✕「」')
for f in glob.glob(root + '/src/**/*.java', recursive=True) + glob.glob(root + '/res/values*/*.xml') + glob.glob(root + '/gen/*.json'):
    chars |= {c for c in open(f, encoding='utf8').read() if ord(c) >= 0x20}
with tempfile.NamedTemporaryFile('w', suffix='.txt', delete=False, encoding='utf8') as t:
    t.write(''.join(sorted(chars)))
os.makedirs(root + '/assets/idlewarrior/font', exist_ok=True)
for src, dst in zip(sys.argv[1:3], ('galmuri11.ttf', 'galmuri11_bold.ttf')):
    subprocess.run(['pyftsubset', src, '--text-file=' + t.name, '--output-file=' + root + '/assets/idlewarrior/font/' + dst,
                    '--layout-features=*', '--no-hinting'], check=True)
    print(dst, os.path.getsize(root + '/assets/idlewarrior/font/' + dst))
