"""추출 워커(Unity: Python, Unreal: C# 헬퍼)를 실행할 명령을 만듭니다."""

from __future__ import annotations

import os
import shutil
import sys
from pathlib import Path

from .detect import ue_version_to_egame
from .registry import GameEntry

UNITY_TYPES = {"texture", "sprite", "audio", "mesh", "font", "video", "animation", "fx", "spine2d"}
UE_TYPES = {"texture", "audio", "mesh", "animation", "fx", "spine2d", "loose"}


def app_root() -> Path:
    if getattr(sys, "frozen", False):  # PyInstaller 빌드
        return Path(getattr(sys, "_MEIPASS", Path(sys.executable).parent))
    return Path(__file__).resolve().parent.parent


def find_ue_helper() -> list[str] | None:
    """Unreal 헬퍼 실행 명령. 배포본은 자체 포함 exe, 개발 중엔 dotnet + dll."""
    exe = "ue_helper.exe" if sys.platform == "win32" else "ue_helper"
    candidates = [
        app_root() / "ue_helper" / exe,
        Path(sys.executable).parent / "ue_helper" / exe,
        app_root() / "ue_helper" / "bin" / "publish" / exe,
    ]
    for c in candidates:
        if c.is_file():
            return [str(c)]
    dll_dirs = [app_root() / "ue_helper" / "bin" / cfg / "net10.0" for cfg in ("Release", "Debug")]
    dotnet = shutil.which("dotnet")
    for d in dll_dirs:
        if (d / "ue_helper.dll").is_file() and dotnet:
            return [dotnet, str(d / "ue_helper.dll")]
    return None


def unity_command(game: GameEntry, out_dir: Path, types: list[str], resume: bool = True, dedup: bool = True) -> list[str]:
    t = [x for x in types if x in UNITY_TYPES]
    if getattr(sys, "frozen", False):
        base = [sys.executable, "--unity-worker"]
    else:
        base = [sys.executable, "-m", "app.unity_worker"]
    cmd = base + ["--src", game.path, "--out", str(out_dir), "--types", ",".join(t)]
    if "loose" in types:
        cmd.append("--loose")
    return cmd + _mode_flags(resume, dedup)


def _mode_flags(resume: bool, dedup: bool) -> list[str]:
    return ([] if resume else ["--no-resume"]) + ([] if dedup else ["--no-dedup"])


def unreal_command(game: GameEntry, out_dir: Path, types: list[str], mesh_format: str,
                   resume: bool = True, dedup: bool = True) -> list[str] | None:
    helper = find_ue_helper()
    if not helper:
        return None
    t = [x for x in types if x in UE_TYPES or x == "sprite"]
    t = sorted({"texture" if x == "sprite" else x for x in t})
    version = game.ue_version_override or ue_version_to_egame(game.version, "iostore" in game.notes)
    cmd = helper + ["--game", game.path, "--out", str(out_dir), "--types", ",".join(t),
                    "--version", version, "--mesh-format", mesh_format]
    if game.usmap:
        cmd += ["--usmap", game.usmap]
    if game.oodle:
        cmd += ["--oodle", game.oodle]
    cmd += _mode_flags(resume, dedup)
    return cmd


def worker_env() -> dict[str, str]:
    env = dict(os.environ)
    env["PYTHONIOENCODING"] = "utf-8"
    env["PYTHONUNBUFFERED"] = "1"
    env["DOTNET_CLI_TELEMETRY_OPTOUT"] = "1"
    if not getattr(sys, "frozen", False):
        env["PYTHONPATH"] = str(app_root()) + os.pathsep + env.get("PYTHONPATH", "")
    return env
