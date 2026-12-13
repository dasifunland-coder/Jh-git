"""새 종이 벽지(게임) 뼈대를 템플릿(reef/template)에서 만든다. 순서·체크리스트는 reef/NEW_WALLPAPER_TEMPLATE.md.

쓰는 법(저장소 맨 위에서):
  python3 reef/tools/new_wallpaper.py <id> <Class> "<벽지 이름>" "<지도 장소 이름>" "<한 줄 소개>" [--font Jua-Regular.ttf] [--standalone-only]
예:
  python3 reef/tools/new_wallpaper.py garden Garden "종이 정원" "꽃 언덕" "오린 종이 꽃이 자라요. 빈 곳을 톡 하면 물을 줘요." --font /tmp/Jua-Regular.ttf

만드는 것
  1) <id>/               혼자 깔리는 시험 앱(패키지 com.jh.<id>): 엔진·장면·규칙·저장·소리·글꼴·게임 화면·시험·썸네일 자리
  2) 모음 앱 연결(--standalone-only면 건너뜀, 총괄 본부만 한다):
     reef/src/com/jh/<id>/<Class>Bridge.java, reef/src/com/jh/reef/<Class>Paper.java·<Class>Activity.java,
     reef/build.gradle(srcDirs·assets·썸네일), reef/AndroidManifest.xml(화면 등록), Papers.ALL(한 줄)
이미 있는 폴더·파일은 덮어쓰지 않고 멈춘다. --font(주아체 원본)를 주면 부분 글꼴까지 만든다(pip install fonttools).
"""
import os, re, shutil, struct, subprocess, sys, zlib

here = os.path.dirname(os.path.abspath(__file__))
reef = os.path.dirname(here)
root = os.path.dirname(reef)
tpl = os.path.join(reef, "template")


def die(msg):
    print("멈춤:", msg)
    sys.exit(1)


def fill(text, gid, cls, title, place, blurb):
    return (text.replace("Tmpl", cls).replace("tmpl", gid)
            .replace("@TITLE@", title).replace("@PLACE@", place).replace("@BLURB@", blurb))


def copy_tree(src, dst, args):
    for d, _, files in os.walk(src):
        for f in files:
            s = os.path.join(d, f)
            rel = fill(os.path.relpath(s, src), *args[:2], "", "", "")
            t = os.path.join(dst, rel)
            if os.path.exists(t):
                die(t + " 이(가) 이미 있음")
            os.makedirs(os.path.dirname(t), exist_ok=True)
            open(t, "w", encoding="utf-8").write(fill(open(s, encoding="utf-8").read(), *args))
            print("  +", os.path.relpath(t, root))


def png(path, w, h, rgb):
    raw = b"".join(b"\x00" + bytes(rgb) * w for _ in range(h))
    def chunk(t, data):
        return struct.pack(">I", len(data)) + t + data + struct.pack(">I", zlib.crc32(t + data) & 0xFFFFFFFF)
    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "wb").write(data)


def patch(path, fn, what):
    s = open(path, encoding="utf-8").read()
    t = fn(s)
    if t is None or t == s:
        print("  ! 손으로 하기:", what, "(" + os.path.relpath(path, root) + ")")
        return
    open(path, "w", encoding="utf-8").write(t)
    print("  ~", os.path.relpath(path, root), "·", what)


def add_to_list(line_key, item):
    def fn(s):
        m = re.search(r"(" + re.escape(line_key) + r"\s*=\s*\[)([^\]]*)\]", s)
        if not m or item in m.group(2):
            return None
        return s[:m.end(2)] + ", " + item + s[m.end(2):]
    return fn


def main():
    a = [x for x in sys.argv[1:] if not x.startswith("--")]
    font = None
    if "--font" in sys.argv:
        font = sys.argv[sys.argv.index("--font") + 1]
        a = [x for x in a if x != font]
    if len(a) != 5:
        print(__doc__)
        sys.exit(1)
    gid, cls, title, place, blurb = a
    if not re.fullmatch(r"[a-z][a-z0-9]*", gid) or gid in ("reef", "sea", "template"):
        die("id는 영어 소문자·숫자(예: garden), reef·sea 금지")
    if not re.fullmatch(r"[A-Z][A-Za-z0-9]*", cls):
        die("Class는 대문자로 시작(예: Garden)")
    args = (gid, cls, title, place, blurb)
    game = os.path.join(root, gid)
    if os.path.exists(game):
        die(gid + "/ 폴더가 이미 있음")

    print("1) 혼자 깔리는 앱:", gid + "/")
    copy_tree(os.path.join(tpl, "game"), game, args)
    shutil.copy(os.path.join(reef, "debug.keystore"), os.path.join(game, "debug.keystore"))
    os.makedirs(os.path.join(game, "licenses"), exist_ok=True)
    shutil.copy(os.path.join(reef, "licenses", "Jua-OFL.md"), os.path.join(game, "licenses", "Jua-OFL.md"))
    # 썸네일 자리(렌더 시험이 진짜로 덮어씀)
    png(os.path.join(game, "res", "drawable-nodpi", gid + "_thumb.png"), 270, 585, (0xF7, 0xEC, 0xD3))
    fdir = os.path.join(game, "assets", gid, "font")
    os.makedirs(fdir, exist_ok=True)
    if font:
        subprocess.check_call([sys.executable, os.path.join(game, "tools", "subset_jua.py"), font])
    else:
        shutil.copy(os.path.join(reef, "assets", "reef", "font", "jua.ttf"), os.path.join(fdir, "jua.ttf"))
        print("  ! 글꼴은 임시로 공통부 것을 복사함. 문구를 다 넣은 뒤 python3", gid + "/tools/subset_jua.py <Jua-Regular.ttf>")

    if "--standalone-only" in sys.argv:
        print("끝(모음 앱 연결은 총괄 본부가 한다)")
        return

    print("2) 모음 앱 연결")
    col = os.path.join(tpl, "collection")
    for src, dst in ((os.path.join(col, "bridge", "TmplBridge.java"), os.path.join(reef, "src", "com", "jh", gid, cls + "Bridge.java")),
                     (os.path.join(col, "reef", "TmplPaper.java"), os.path.join(reef, "src", "com", "jh", "reef", cls + "Paper.java")),
                     (os.path.join(col, "reef", "TmplActivity.java"), os.path.join(reef, "src", "com", "jh", "reef", cls + "Activity.java"))):
        if os.path.exists(dst):
            die(dst + " 이(가) 이미 있음")
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        open(dst, "w", encoding="utf-8").write(fill(open(src, encoding="utf-8").read(), *args))
        print("  +", os.path.relpath(dst, root))

    bg = os.path.join(reef, "build.gradle")
    patch(bg, add_to_list("java.srcDirs", "'../%s/src'" % gid), "java.srcDirs에 ../%s/src" % gid)
    patch(bg, add_to_list("assets.srcDirs", "'../%s/assets'" % gid), "assets.srcDirs에 ../%s/assets" % gid)

    def thumbs(s):
        lines = s.split("\n")
        idx = [i for i, l in enumerate(lines) if l.strip().startswith("from('../") and "_thumb.png" in l]
        if not idx:
            return None
        lines.insert(idx[-1] + 1, "    from('../%s/res/drawable-nodpi') { include '%s_thumb.png' }" % (gid, gid))
        return "\n".join(lines)
    patch(bg, thumbs, "paperThumbs에 썸네일 복사")

    act = ('        <!-- %s(지도 장소 "%s") 게임 화면: %s/ 를 %sActivity로 덧댐 -->\n'
           '        <activity\n            android:name=".%sActivity"\n            android:exported="false"\n'
           '            android:screenOrientation="portrait" />\n\n        <service') % (title, place, gid, cls, cls)
    patch(os.path.join(reef, "AndroidManifest.xml"),
          lambda s: s.replace("        <service", act, 1) if (".%sActivity" % cls) not in s else None, "화면 등록")

    def papers(s):
        line = "            new %sPaper()," % cls
        if line in s:
            return None
        i = s.find("            new Paper.Soon(")
        if i < 0:
            i = s.find("    ));")
        return s[:i] + line + "\n" + s[i:] if i >= 0 else None
    patch(os.path.join(reef, "src", "com", "jh", "reef", "Papers.java"), papers, "Papers.ALL에 한 줄")

    print("""
다음(NEW_WALLPAPER_TEMPLATE.md 3~7단계):
  - %s/ 에서 규칙(%s.java)·장면(%sScene.java)·소리(%sSound.java)를 게임에 맞게 바꾸기
  - cd %s && ANDROID_HOME=/opt/android-sdk gradle --no-daemon -q testDebugUnitTest assembleDebug  (단독 시험, 썸네일 생성)
  - 지도 장소 그림: WorldMap에 전용 함수 만들고 %sPaper.drawPlace에서 부르기
  - reef/test/.../PapersTest에 장면 시험 추가, reef versionCode 올려 빌드, STATUS.md에 줄 추가""" % (gid, cls, cls, cls, gid, cls))


if __name__ == "__main__":
    main()
