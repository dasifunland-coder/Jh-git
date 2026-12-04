"""핵심 로직 테스트. 실행: python -m pytest tests

실제 게임 파일 없이 돌아가는 테스트만 기본으로 포함합니다.
UNITY_SAMPLES 환경 변수에 Unity 번들 폴더를 주면 Unity 추출도 확인합니다.
Unreal 헬퍼가 빌드돼 있으면 합성 .pak으로 헬퍼도 확인합니다.
"""

from __future__ import annotations

import json
import os
import subprocess
import sys
import zipfile
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))

from app import protocol  # noqa: E402
from app.detect import detect, scan_ue_version, ue_version_to_egame, unity_version_from_header  # noqa: E402
from app.registry import GameEntry, Registry  # noqa: E402
from app.runner import find_ue_helper, unreal_command  # noqa: E402
from tests.make_test_pak import make_pak  # noqa: E402


def run_lines(cmd: list[str]) -> list[dict]:
    env = dict(os.environ, PYTHONPATH=str(ROOT), PYTHONIOENCODING="utf-8")
    out = subprocess.run(cmd, capture_output=True, env=env, timeout=600).stdout.decode("utf-8")
    return [m for m in map(protocol.parse, out.splitlines()) if m]


def test_unity_version_header():
    assert unity_version_from_header(b"UnityFS\x00\x00\x00\x00\x065.x.x\x002021.3.5f1\x00") == "2021.3.5f1"
    assert unity_version_from_header(b"UnityFS\x00\x00\x00\x00\x065.x.x\x006000.0.23f1\x00") == "6000.0.23f1"


def test_ue_version_scan(tmp_path):
    exe = tmp_path / "Game-Win64-Shipping.exe"
    exe.write_bytes(b"MZ" + b"\0" * 1000 + "++UE5+Release-5.4".encode("utf-16-le") + b"\0\0")
    assert scan_ue_version(exe) == "5.4"
    exe.write_bytes(b"MZ" + b"\0" * 10 + b"++UE4+Release-4.26\0")
    assert scan_ue_version(exe) == "4.26"


def test_egame_mapping():
    assert ue_version_to_egame("5.3") == "GAME_UE5_3"
    assert ue_version_to_egame(None, has_iostore=True) == "GAME_UE5_LATEST"
    assert ue_version_to_egame(None) == "GAME_UE4_LATEST"


def test_detect_unity_folder(tmp_path):
    data = tmp_path / "MyGame_Data"
    data.mkdir()
    (tmp_path / "UnityPlayer.dll").write_bytes(b"MZ")
    (data / "globalgamemanagers").write_bytes(b"\0" * 20 + b"2022.3.10f1\0" + b"\0" * 40)
    info = detect(str(tmp_path))
    assert info.engine == "unity"
    assert info.version == "2022.3.10f1"


def test_detect_unreal_folder(tmp_path):
    paks = tmp_path / "MyGame" / "Content" / "Paks"
    paks.mkdir(parents=True)
    make_pak(paks / "MyGame-WindowsNoEditor.pak", {"a.png": b"x"})
    binaries = tmp_path / "MyGame" / "Binaries" / "Win64"
    binaries.mkdir(parents=True)
    (binaries / "MyGame-Win64-Shipping.exe").write_bytes(b"MZ" + "++UE5+Release-5.2".encode("utf-16-le"))
    info = detect(str(tmp_path))
    assert info.engine == "unreal"
    assert info.version == "5.2"


def test_detect_apk(tmp_path):
    apk = tmp_path / "game.apk"
    with zipfile.ZipFile(apk, "w") as z:
        z.writestr("assets/bin/Data/data.unity3d", b"UnityFS")
        z.writestr("lib/arm64-v8a/libunity.so", b"")
    assert detect(str(apk)).engine == "unity"


def test_detect_unknown(tmp_path):
    (tmp_path / "readme.txt").write_text("hi")
    assert detect(str(tmp_path)).engine == "unknown"


def test_registry_roundtrip(tmp_path):
    reg = Registry(tmp_path / "games.json")
    g = reg.add(GameEntry(name="테스트", path="/x", engine="unreal", version="5.3", usmap="/m.usmap"))
    reg2 = Registry(tmp_path / "games.json")
    assert reg2.get(g.id).name == "테스트"
    assert reg2.get(g.id).usmap == "/m.usmap"
    reg2.remove(g.id)
    assert Registry(tmp_path / "games.json").games == []


def test_unreal_command_options(tmp_path):
    if not find_ue_helper():
        pytest.skip("Unreal 헬퍼가 빌드되지 않음")
    g = GameEntry(name="g", path=str(tmp_path), engine="unreal", version="5.1", usmap="m.usmap")
    cmd = unreal_command(g, tmp_path / "out", ["texture", "sprite", "audio", "animation", "fx", "font"], "gltf")
    assert cmd[cmd.index("--version") + 1] == "GAME_UE5_1"
    assert cmd[cmd.index("--types") + 1] == "animation,audio,fx,texture"
    assert "--usmap" in cmd


def test_unity_command_types(tmp_path):
    from app.runner import unity_command

    g = GameEntry(name="g", path=str(tmp_path), engine="unity")
    cmd = unity_command(g, tmp_path / "out", ["texture", "animation", "fx", "loose"])
    assert cmd[cmd.index("--types") + 1] == "texture,animation,fx"
    assert "--loose" in cmd


def test_unity_worker_handles_non_unity(tmp_path):
    src = tmp_path / "src"
    src.mkdir()
    (src / "random.bin").write_bytes(os.urandom(4096))
    msgs = run_lines([sys.executable, "-m", "app.unity_worker", "--src", str(src), "--out", str(tmp_path / "out")])
    done = [m for m in msgs if m["type"] == "done"][-1]
    assert done["ok"] is True
    assert done["counts"] == {}


def test_unity_worker_loose_files_in_apk(tmp_path):
    apk = tmp_path / "game.apk"
    with zipfile.ZipFile(apk, "w") as z:
        z.writestr("assets/icon.png", b"\x89PNG\r\n\x1a\n" + b"\0" * 32)
        z.writestr("../evil.png", b"\x89PNG")  # 경로 탈출 시도는 무시되어야 함
    msgs = run_lines([sys.executable, "-m", "app.unity_worker", "--src", str(apk), "--out", str(tmp_path / "out"), "--loose"])
    done = [m for m in msgs if m["type"] == "done"][-1]
    assert done["counts"].get("loose") == 1
    assert not (tmp_path / "evil.png").exists()


@pytest.mark.skipif(not os.environ.get("UNITY_SAMPLES"), reason="UNITY_SAMPLES 미지정")
def test_unity_worker_samples(tmp_path):
    msgs = run_lines([sys.executable, "-m", "app.unity_worker", "--src", os.environ["UNITY_SAMPLES"], "--out", str(tmp_path)])
    done = [m for m in msgs if m["type"] == "done"][-1]
    assert done["ok"] and sum(done["counts"].values()) > 0
    assert any(tmp_path.rglob("*.png"))


def test_ue_helper_synthetic_pak(tmp_path):
    helper = find_ue_helper()
    if not helper:
        pytest.skip("Unreal 헬퍼가 빌드되지 않음")
    game = tmp_path / "game"
    game.mkdir()
    png = b"\x89PNG\r\n\x1a\n" + b"\0" * 16
    make_pak(game / "A-WindowsNoEditor.pak", {"UI/Icon.png": png, "Movies/Intro.bk2": b"BIK2", "x.ini": b"a"})
    make_pak(game / "B-WindowsNoEditor.pak", {"UI/Hidden.png": png}, encrypted_index=True)
    msgs = run_lines(helper + ["--game", str(game), "--out", str(tmp_path / "out"), "--version", "4.27"])
    done = [m for m in msgs if m["type"] == "done"][-1]
    assert done["ok"] is True
    assert done["counts"] == {"loose": 2}
    assert done["skipped_encrypted"] == 1
    assert (tmp_path / "out" / "원본파일" / "TestGame" / "Content" / "UI" / "Icon.png").read_bytes() == png


# ---------- Unity 설정값(JSON) 추출: 실제 파일 대신 UnityPy 객체 모양을 흉내 낸 가짜 객체로 확인 ----------
class _Named:
    def __init__(self, name):
        self.m_Name = name


class _PPtr:
    def __init__(self, target, reader=None):
        self.m_PathID = 1 if target is not None else 0
        self._t = target
        self._r = reader

    def deref_parse_as_object(self):
        return self._t

    def deref(self):
        return self._r


class _Reader:
    def __init__(self, type_name, inst):
        self.type = type("T", (), {"name": type_name})()
        self._i = inst

    def parse_as_object(self):
        return self._i


class _Obj:
    def __init__(self, type_name, data, inst, path_id=7):
        self.type = type("T", (), {"name": type_name})()
        self._d, self._i, self.path_id = data, inst, path_id

    def parse_as_dict(self):
        return self._d

    def parse_as_object(self):
        return self._i


def test_unity_material_and_particle_json(tmp_path):
    from app.unity_worker import UnityExtractor

    ex = UnityExtractor(tmp_path, {"fx", "animation"}, False)
    fpn = type("FPN", (), {"name": "_MainTex"})()
    env = type("Env", (), {"m_Texture": _PPtr(_Named("fire_tex"))})()
    mat = type("Mat", (), {})()
    mat.m_SavedProperties = type("S", (), {"m_TexEnvs": [(fpn, env), ("_Mask", type("E", (), {"m_Texture": _PPtr(None)})())]})()
    mat.m_Shader = _PPtr(_Named("Particles/Additive"))
    ex._write("k1", "bundle", ex._json(_Obj("Material", {"m_Name": "FX_Fire", "blob": b"\0" * 10}, mat), "Material", "material"))
    out = json.loads((tmp_path / "머티리얼" / "bundle" / "FX_Fire.json").read_text(encoding="utf-8"))
    assert out["references"] == {"textures": {"_MainTex": "fire_tex"}, "shader": "Particles/Additive"}
    assert out["data"]["blob"] == {"__bytes__": 10}

    renderer = type("R", (), {"m_Materials": [_PPtr(_Named("FX_Fire"))], "m_Mesh": _PPtr(None)})()
    go = _Named("Explosion")
    go.m_Component = [(4, _PPtr(None, _Reader("Transform", None))),
                      (199, _PPtr(None, _Reader("ParticleSystemRenderer", renderer)))]
    ps = type("PS", (), {"m_GameObject": _PPtr(go)})()
    ex._write("k2", "bundle", ex._json(_Obj("ParticleSystem", {"lengthInSec": 2.0}, ps), "ParticleSystem", "fx"))
    out = json.loads((tmp_path / "이펙트" / "bundle" / "Explosion.json").read_text(encoding="utf-8"))
    assert out["name"] == "Explosion"
    assert out["references"] == {"game_object": "Explosion", "materials": ["FX_Fire"]}

    ex._write("k3", "", ex._json(_Obj("AnimationClip", {"m_Name": "Run", "m_SampleRate": 30.0}, None), "AnimationClip", "animation"))
    assert json.loads((tmp_path / "애니메이션" / "Run.json").read_text(encoding="utf-8"))["data"]["m_SampleRate"] == 30.0
    assert ex.counts == {"material": 1, "fx": 1, "animation": 1}


# ---------- Spine · Live2D ----------
def test_classify_text_asset():
    from app.unity_worker import classify_text_asset

    assert classify_text_asset("hero.skel", b"\x00\x01") == ("spine", "hero", ".skel")
    assert classify_text_asset("hero.atlas", b"hero.png\nsize: 2,2") == ("spine", "hero", ".atlas")
    assert classify_text_asset("hero", b'{"skeleton":{"spine":"4.1.00"}}') == ("spine", "hero", ".json")
    assert classify_text_asset("hero_noext", b"\nhero.png\nsize: 1024,1024\nformat: RGBA8888\n")[2] == ".atlas"
    assert classify_text_asset("chara.moc3", b"MOC3...") == ("live2d", "chara", ".moc3")
    assert classify_text_asset("chara.model3", b"{}") == ("live2d", "chara.model3", ".json")
    assert classify_text_asset("idle.motion3.json", b"{}") == ("live2d", "idle.motion3", ".json")
    assert classify_text_asset("readme", b"hello") is None
    assert classify_text_asset("config", b'{"a":1}') is None


def test_atlas_pages():
    from app.unity_worker import atlas_pages

    old = "\nhero.png\nsize: 512,512\nformat: RGBA8888\nhead\n  rotate: false\n\nhero2.png\nsize: 256,256\nbody\n  xy: 1,1\n"
    assert atlas_pages(old) == ["hero.png", "hero2.png"]
    new = "hero.png\nsize:512,512\nfilter:Linear,Linear\nhead\nbounds:1,1,2,2\n"
    assert atlas_pages(new) == ["hero.png"]


def test_extract_moc3():
    from app.unity_worker import extract_moc3

    moc = b"MOC3" + bytes(range(100))
    raw = b"\x00" * 20 + len(moc).to_bytes(4, "little") + moc + b"\x00" * 8
    assert extract_moc3(raw) == moc
    assert extract_moc3(b"no moc here") is None


def test_unity_worker_spine_loose_files(tmp_path):
    src = tmp_path / "StreamingAssets" / "spine"
    src.mkdir(parents=True)
    (src / "hero.skel").write_bytes(b"skel")
    (src / "hero.atlas").write_text("hero.png\nsize: 2,2\n")
    (src / "chara.moc3").write_bytes(b"MOC3" + b"\0" * 80)
    (src / "chara.model3.json").write_text("{}")
    msgs = run_lines([sys.executable, "-m", "app.unity_worker", "--src", str(tmp_path / "StreamingAssets"),
                      "--out", str(tmp_path / "out"), "--types", "spine2d"])
    done = [m for m in msgs if m["type"] == "done"][-1]
    assert done["counts"] == {"spine": 2, "live2d": 2}
    assert (tmp_path / "out" / "2D애니메이션" / "Spine" / "spine" / "hero.skel").exists()
    assert (tmp_path / "out" / "2D애니메이션" / "Live2D" / "spine" / "chara.model3.json").exists()


# ---------- 이어서 받기 · 중복 제거 ----------
def test_unity_worker_resume_and_dedup(tmp_path):
    src = tmp_path / "src"
    (src / "a").mkdir(parents=True)
    (src / "b").mkdir()
    png = b"\x89PNG\r\n\x1a\n" + b"\1" * 40
    (src / "a" / "icon.png").write_bytes(png)
    (src / "b" / "icon_copy.png").write_bytes(png)  # 같은 내용
    (src / "b" / "other.png").write_bytes(b"\x89PNG\r\n\x1a\n" + b"\2" * 40)
    out = tmp_path / "out"
    base = [sys.executable, "-m", "app.unity_worker", "--src", str(src), "--out", str(out), "--loose", "--types", ""]

    def run(*extra):
        msgs = run_lines(base + list(extra))
        return [m for m in msgs if m["type"] == "done"][-1]

    first = run()
    assert first["counts"] == {"loose": 2} and first["duplicates"] == 1
    second = run()
    assert second["counts"] == {} and second["skipped_existing"] == 3
    # 다시 받기: 같은 파일을 덮어쓰므로 파일 수가 늘지 않음
    third = run("--no-resume")
    assert third["counts"] == {"loose": 2} and third["duplicates"] == 1
    files = sorted(p.name for p in out.rglob("*.png"))
    assert files == ["icon.png", "other.png"]
    # 중복 제거 끄기: 같은 내용도 따로 저장
    run("--no-resume", "--no-dedup")
    assert len(list(out.rglob("*.png"))) == 3


def test_ue_helper_resume_dedup_spine(tmp_path):
    helper = find_ue_helper()
    if not helper:
        pytest.skip("Unreal 헬퍼가 빌드되지 않음")
    game = tmp_path / "game"
    game.mkdir()
    png = b"\x89PNG\r\n\x1a\n" + b"\0" * 16
    make_pak(game / "A.pak", {"UI/Icon.png": png, "UI/IconCopy.png": png,
                               "Spine/hero.skel": b"skel", "L2D/c.moc3": b"MOC3" + b"\0" * 70})
    out = tmp_path / "out"

    def run(*extra):
        msgs = run_lines(helper + ["--game", str(game), "--out", str(out), "--version", "4.27", *extra])
        return [m for m in msgs if m["type"] == "done"][-1]

    first = run()
    assert first["counts"] == {"loose": 1, "spine": 1, "live2d": 1} and first["duplicates"] == 1
    assert (out / "2D애니메이션" / "Live2D" / "TestGame" / "Content" / "L2D" / "c.moc3").exists()
    second = run()
    assert second["counts"] == {} and second["skipped_existing"] == 4


def test_runner_mode_flags(tmp_path):
    from app.runner import unity_command

    g = GameEntry(name="g", path=str(tmp_path), engine="unity")
    cmd = unity_command(g, tmp_path, ["texture", "spine2d"], resume=False, dedup=False)
    assert "--no-resume" in cmd and "--no-dedup" in cmd
    assert cmd[cmd.index("--types") + 1] == "texture,spine2d"


def test_collect_licenses(tmp_path):
    import importlib.util

    spec = importlib.util.spec_from_file_location("collect_licenses", ROOT / "tools" / "collect_licenses.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    text = mod.build(tmp_path / "N.txt").read_text(encoding="utf-8")
    assert "UnityPy" in text and "PySide6" in text and "LGPL-3.0" in text and "FMOD" in text


def _fake_unityfs(names: list[str], version: int = 6, engine: str = "2018.4.0f1", junk: bytes = b"") -> bytes:
    import struct

    info = b"\0" * 16 + struct.pack(">i", 1) + struct.pack(">IIH", 0, 0, 0) + struct.pack(">i", len(names))
    for n in names:
        info += struct.pack(">qqI", 0, 0, 4) + n.encode() + b"\0"
    head = b"UnityFS\0" + struct.pack(">I", version) + b"5.x.x\0" + engine.encode() + b"\0"
    head += struct.pack(">qIII", 0, len(info), len(info), 0)  # 압축 없음, 블록 정보는 헤더 바로 뒤
    if version >= 7:
        head += b"\0" * (-len(head) % 16)
    return junk + head + info


def test_bundle_entries(tmp_path):
    from app.unity_index import bundle_entries

    a = tmp_path / "a.bundle"
    a.write_bytes(_fake_unityfs(["CAB-aaa", "CAB-aaa.resS"]))
    assert bundle_entries(a) == ["CAB-aaa", "CAB-aaa.resS"]
    b = tmp_path / "b.bundle"
    b.write_bytes(_fake_unityfs(["CAB-bbb"], version=8, engine="2022.3.1f1", junk=b"XYZW" * 3))
    assert bundle_entries(b) == ["CAB-bbb"]
    c = tmp_path / "c.bin"
    c.write_bytes(os.urandom(256))
    assert bundle_entries(c) == []


def test_bundle_index_attach(tmp_path, monkeypatch):
    from app import unity_index
    from app.unity_index import BundleIndex

    a = tmp_path / "a.bundle"
    b = tmp_path / "b.bundle"
    a.write_bytes(_fake_unityfs(["CAB-aaa"]))
    b.write_bytes(_fake_unityfs(["CAB-bbb"]))
    idx = BundleIndex()
    assert idx.build([a, b]) == 2

    class FakeEnv:
        def __init__(self, cabs):
            self.cabs = dict(cabs)

        def get_cab(self, name):
            return self.cabs.get(name.lower())

        def register_cab(self, name, item):
            self.cabs[name.lower()] = item

        def find_file(self, name, is_dependency=True):
            return None

    opened = []
    monkeypatch.setattr(idx, "_open", lambda p: opened.append(p) or FakeEnv({"cab-bbb": "B"}))
    monkeypatch.setattr(unity_index.BundleIndex, "simplify", staticmethod(lambda n: n.lower()))
    env = FakeEnv({"cab-aaa": "A"})
    idx.attach(env, a)
    assert env.find_file("archive:/CAB-bbb/CAB-bbb".split("/")[-1]) == "B"
    assert opened == [b] and idx.attached == 1
    assert env.find_file("CAB-bbb") == "B"  # 이미 연결됨 → 다시 열지 않음
    assert opened == [b]
    assert env.find_file("CAB-zzz") is None  # 모르는 이름은 원래 동작으로


def test_unzip_blocks_prefix_escape(tmp_path):
    from app.unity_worker import UnityExtractor

    arc = tmp_path / "g.zip"
    with zipfile.ZipFile(arc, "w") as z:
        z.writestr("ok/a.txt", b"a")
        z.writestr("../x_evil/b.txt", b"b")  # 'x'로 시작하는 형제 폴더 — 앞부분 비교로는 막지 못하던 경우
        z.writestr("../../c.txt", b"c")
    dest = tmp_path / "x"
    UnityExtractor(tmp_path / "out", set(), False)._unzip(arc, dest)
    assert (dest / "ok" / "a.txt").exists()
    assert not (tmp_path / "x_evil").exists()
    assert not (tmp_path.parent / "c.txt").exists()


def test_manifest_time_based_save(tmp_path, monkeypatch):
    from app import manifest as mf

    clock = [100.0]
    monkeypatch.setattr(mf.time, "monotonic", lambda: clock[0])
    m = mf.Manifest(tmp_path)
    for i in range(2000):
        m.record(f"k{i}", tmp_path / f"{i}.png")
    assert not m.path.exists()  # 건수가 많아도 시간이 안 지났으면 저장하지 않음
    clock[0] += m.SAVE_INTERVAL + 1
    m.record("last", tmp_path / "last.png")
    data = json.loads(m.path.read_text(encoding="utf-8"))
    assert len(data["items"]) == 2001
