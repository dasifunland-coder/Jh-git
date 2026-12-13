"""주아체에서 Paper World 공통부(src)·종이 바다(sea/src) 자바 문자열에 나오는 글자 + ASCII만 남겨 assets/reef/font/jua.ttf 로 만든다.
쓰는 법: pip install fonttools && python3 tools/subset_jua.py <Jua-Regular.ttf 경로>
원본은 구글 폰트(OFL): https://fonts.googleapis.com/css2?family=Jua 의 ttf 주소에서 받는다.
새 글자를 쓰는 문구를 넣으면 다시 돌린다."""
import glob, os, re, subprocess, sys

here = os.path.dirname(os.path.abspath(__file__))
root = os.path.dirname(here)
chars = set(chr(i) for i in range(0x20, 0x7F)) | set("·…×%~!?●○—–’“”")
for d in ("src", os.path.join("sea", "src")):
    for f in glob.glob(os.path.join(root, d, "**", "*.java"), recursive=True):
        for s in re.findall(r'"((?:[^"\\]|\\.)*)"', open(f, encoding="utf-8").read()):
            chars.update(s)
        for s in re.findall(r"'(.)'", open(f, encoding="utf-8").read()):
            chars.update(s)
txt = os.path.join(here, "jua_chars.txt")
open(txt, "w", encoding="utf-8").write("".join(sorted(c for c in chars if ord(c) >= 0x20)))
out = os.path.join(root, "assets", "reef", "font", "jua.ttf")
os.makedirs(os.path.dirname(out), exist_ok=True)
subprocess.check_call(["pyftsubset", sys.argv[1], "--text-file=" + txt, "--output-file=" + out, "--layout-features=*", "--no-hinting"])
os.remove(txt)
print(out, os.path.getsize(out), "bytes")
