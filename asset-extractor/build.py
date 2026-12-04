"""배포용 빌드: Unreal 헬퍼(.NET 자체 포함) + GUI(PyInstaller)를 dist/GameAssetExtractor 폴더로 묶습니다.

필요: Python 3.11+, .NET 10 SDK
사용: python build.py            (현재 OS용)
"""

from __future__ import annotations

import os
import platform
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
DIST = ROOT / "dist" / "GameAssetExtractor"


# 쓰지 않는 무거운 모듈은 빼서 용량을 줄입니다.
EXCLUDES = [
    "pandas", "matplotlib", "tkinter", "IPython", "pytest",
    "PySide6.QtWebEngineCore", "PySide6.QtWebEngineWidgets", "PySide6.QtWebEngineQuick", "PySide6.QtWebChannel",
    "PySide6.Qt3DCore", "PySide6.Qt3DRender", "PySide6.Qt3DExtras", "PySide6.QtQuick", "PySide6.QtQml",
    "PySide6.QtQuickWidgets", "PySide6.QtMultimedia", "PySide6.QtCharts", "PySide6.QtDataVisualization",
    "PySide6.QtPdf", "PySide6.QtPdfWidgets", "PySide6.QtBluetooth", "PySide6.QtPositioning", "PySide6.QtSql",
]


def rid() -> str:
    arch = "arm64" if platform.machine().lower() in ("arm64", "aarch64") else "x64"
    if sys.platform == "win32":
        return f"win-{arch}"
    if sys.platform == "darwin":
        return f"osx-{arch}"
    return f"linux-{arch}"


def run(cmd: list[str]) -> None:
    print("$", " ".join(cmd), flush=True)
    subprocess.run(cmd, check=True, cwd=ROOT)


def main() -> None:
    shutil.rmtree(ROOT / "dist", ignore_errors=True)
    shutil.rmtree(ROOT / "build", ignore_errors=True)

    # 오픈소스 라이선스 고지는 실제로 묶이는 패키지 기준으로 매번 새로 만듭니다.
    run(["dotnet", "restore", "ue_helper/UeHelper.csproj", "-r", rid()])
    run([sys.executable, "tools/collect_licenses.py"])

    run([sys.executable, "-m", "PyInstaller", "--noconfirm", "--clean", "--windowed",
         "--name", "GameAssetExtractor",
         "--icon", str(ROOT / "assets" / "app.ico"),
         "--collect-all", "UnityPy", "--collect-all", "fmod_toolkit", "--collect-all", "texture2ddecoder",
         "--collect-all", "etcpak", "--collect-all", "astc_encoder", "--collect-all", "tpk_ar",
         "--collect-all", "archspec",
         "--collect-submodules", "app",
         "--add-data", f"THIRD_PARTY_NOTICES.txt{os.pathsep}.",
         *[a for m in EXCLUDES for a in ("--exclude-module", m)],
         "run.py"])

    helper_out = DIST / "ue_helper"
    run(["dotnet", "publish", "ue_helper/UeHelper.csproj", "-c", "Release", "-r", rid(),
         "--self-contained", "true", "-p:PublishSingleFile=true", "-p:IncludeNativeLibrariesForSelfExtract=true",
         "-o", str(helper_out)])
    for pdb in helper_out.glob("*.pdb"):
        pdb.unlink()
    if (ROOT / "README.md").exists():
        shutil.copy2(ROOT / "README.md", DIST / "README.md")
    shutil.copy2(ROOT / "THIRD_PARTY_NOTICES.txt", DIST / "THIRD_PARTY_NOTICES.txt")
    shutil.copytree(ROOT / "licenses", DIST / "licenses", dirs_exist_ok=True)
    print(f"\n완료: {DIST}")


if __name__ == "__main__":
    main()
