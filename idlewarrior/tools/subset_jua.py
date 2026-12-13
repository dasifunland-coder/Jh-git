"""주아체에서 idlewarrior 자바 소스의 문자열에 나오는 글자 + ASCII만 남겨 assets/idlewarrior/font/jua.ttf 로 만든다.
쓰는 법: pip install fonttools && python3 tools/subset_jua.py <Jua-Regular.ttf 경로>
원본은 구글 폰트(OFL): https://fonts.googleapis.com/css2?family=Jua 의 ttf 주소에서 받는다(무료).
새 글자를 쓰는 문구를 넣으면 다시 돌린다(없는 글자는 시스템 글꼴로 대신 보임)."""
import glob, os, re, subprocess, sys

here = os.path.dirname(os.path.abspath(__file__))
root = os.path.dirname(here)
chars = set(chr(i) for i in range(0x20, 0x7F)) | set("·…×%~!?★☆♥→←↑↓▲▼●○◆◇■□")
for f in glob.glob(os.path.join(root, "src", "**", "*.java"), recursive=True):
    src = open(f, encoding="utf-8").read()
    for s in re.findall(r'"((?:[^"\\]|\\.)*)"', src):
        chars.update(s)
    for s in re.findall(r"'((?:[^'\\]|\\.))'", src):
        chars.update(s)
txt = os.path.join(here, "jua_chars.txt")
open(txt, "w", encoding="utf-8").write("".join(sorted(c for c in chars if ord(c) >= 0x20)))
out = os.path.join(root, "assets", "idlewarrior", "font", "jua.ttf")
subprocess.check_call(["pyftsubset", sys.argv[1], "--text-file=" + txt, "--output-file=" + out, "--layout-features=*", "--no-hinting"])
os.remove(txt)
print(out, os.path.getsize(out), "bytes")
