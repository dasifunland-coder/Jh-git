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
    ex._json(_Obj("Material", {"m_Name": "FX_Fire", "blob": b"\0" * 10}, mat), "bundle", "Material", "material")
    out = json.loads((tmp_path / "머티리얼" / "bundle" / "FX_Fire.json").read_text(encoding="utf-8"))
    assert out["references"] == {"textures": {"_MainTex": "fire_tex"}, "shader": "Particles/Additive"}
    assert out["data"]["blob"] == {"__bytes__": 10}

    renderer = type("R", (), {"m_Materials": [_PPtr(_Named("FX_Fire"))], "m_Mesh": _PPtr(None)})()
    go = _Named("Explosion")
    go.m_Component = [(4, _PPtr(None, _Reader("Transform", None))),
                      (199, _PPtr(None, _Reader("ParticleSystemRenderer", renderer)))]
    ps = type("PS", (), {"m_GameObject": _PPtr(go)})()
    ex._json(_Obj("ParticleSystem", {"lengthInSec": 2.0}, ps), "bundle", "ParticleSystem", "fx")
    out = json.loads((tmp_path / "이펙트" / "bundle" / "Explosion.json").read_text(encoding="utf-8"))
    assert out["name"] == "Explosion"
    assert out["references"] == {"game_object": "Explosion", "materials": ["FX_Fire"]}

    ex._json(_Obj("AnimationClip", {"m_Name": "Run", "m_SampleRate": 30.0}, None), "", "AnimationClip", "animation")
    assert json.loads((tmp_path / "애니메이션" / "Run.json").read_text(encoding="utf-8"))["data"]["m_SampleRate"] == 30.0
    assert ex.counts == {"material": 1, "fx": 1, "animation": 1}
