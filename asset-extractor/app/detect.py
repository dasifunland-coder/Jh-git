"""등록한 게임이 어떤 엔진인지, 어떤 버전인지 추정합니다."""

from __future__ import annotations

import os
import re
import zipfile
from dataclasses import dataclass, field
from pathlib import Path

ARCHIVE_EXTS = {".apk", ".xapk", ".apks", ".ipa", ".zip", ".obb"}
UE_CONTAINER_EXTS = {".pak", ".utoc", ".ucas"}
UNITY_MAGICS = (b"UnityFS", b"UnityWeb", b"UnityRaw", b"UnityArchive", b"UnityWebData1.0")
UNITY_DATA_NAMES = {"globalgamemanagers", "maindata", "data.unity3d", "unity default resources"}

_UNITY_VERSION_RE = re.compile(rb"((?:20\d\d|[3-6]|6000)\.\d{1,2}\.\d{1,3}[abcfpx]\d{1,3})")
# 언리얼 실행 파일 안의 브랜치 문자열. 예: "++UE5+Release-5.3"
_UE_BRANCH_ASCII = re.compile(rb"\+\+UE([45])\+Release-([45])\.(\d{1,2})")

_UE_BRANCH_UTF16 = re.compile(
    rb"\+\x00\+\x00U\x00E\x00([45])\x00\+\x00R\x00e\x00l\x00e\x00a\x00s\x00e\x00-\x00([45])\x00\.\x00(\d)\x00(?:(\d)\x00)?"
)

MAX_WALK_ENTRIES = 300_000


@dataclass
class GameInfo:
    path: str
    engine: str = "unknown"  # unity | unreal | unknown
    version: str | None = None  # Unity: "2021.3.5f1", Unreal: "5.3"
    notes: list[str] = field(default_factory=list)

    @property
    def engine_label(self) -> str:
        name = {"unity": "Unity", "unreal": "Unreal"}.get(self.engine, "알 수 없음")
        return f"{name} {self.version}" if self.version else name


def ue_version_to_egame(version: str | None, has_iostore: bool = False) -> str:
    """"5.3" → "GAME_UE5_3". 모르면 최신 버전으로 둡니다."""
    if version:
        m = re.match(r"([45])\.(\d+)", version)
        if m:
            return f"GAME_UE{m.group(1)}_{m.group(2)}"
    return "GAME_UE5_LATEST" if has_iostore else "GAME_UE4_LATEST"


def _walk(root: Path):
    count = 0
    for dirpath, dirnames, filenames in os.walk(root):
        for name in filenames:
            count += 1
            if count > MAX_WALK_ENTRIES:
                return
            yield Path(dirpath) / name


def read_head(path: Path, size: int = 512) -> bytes:
    try:
        with open(path, "rb") as f:
            return f.read(size)
    except OSError:
        return b""


def unity_version_from_header(head: bytes) -> str | None:
    m = _UNITY_VERSION_RE.search(head)
    return m.group(1).decode() if m else None


def scan_ue_version(path: Path, chunk: int = 16 * 1024 * 1024) -> str | None:
    """실행 파일(.exe/.so)에서 언리얼 엔진 버전 문자열을 찾습니다."""
    utf16 = _UE_BRANCH_UTF16
    tail = b""
    try:
        with open(path, "rb") as f:
            while True:
                data = f.read(chunk)
                if not data:
                    break
                buf = tail + data
                for rx in (_UE_BRANCH_ASCII, utf16):
                    m = rx.search(buf)
                    if m:
                        minor = m.group(3).decode()
                        if rx is utf16 and m.group(4):
                            minor += m.group(4).decode()
                        return f"{m.group(2).decode()}.{minor}"
                tail = buf[-128:]
    except OSError:
        return None
    return None


def detect(path: str) -> GameInfo:
    p = Path(path)
    info = GameInfo(path=str(p))
    if not p.exists():
        info.notes.append("경로가 존재하지 않습니다.")
        return info
    if p.is_file():
        return _detect_file(p, info)
    return _detect_dir(p, info)


def _detect_file(p: Path, info: GameInfo) -> GameInfo:
    ext = p.suffix.lower()
    if ext in UE_CONTAINER_EXTS:
        info.engine = "unreal"
        info.notes.append("단일 Unreal 컨테이너 파일입니다. 같은 폴더의 다른 .pak/.utoc도 함께 읽습니다.")
        return info
    if ext in ARCHIVE_EXTS or zipfile.is_zipfile(p):
        try:
            with zipfile.ZipFile(p) as z:
                names = z.namelist()
        except (zipfile.BadZipFile, OSError):
            names = []
        lower = [n.lower() for n in names]
        if any(n.endswith((".pak", ".utoc")) or n.endswith(".obb") and "ue4" in n for n in lower) or any(
            "libue4.so" in n or "libunreal.so" in n for n in lower
        ):
            info.engine = "unreal"
        elif any(
            "assets/bin/data/" in n or "/data/managed/" in n or n.endswith(("data.unity3d", "globalgamemanagers"))
            or "libunity.so" in n
            for n in lower
        ):
            info.engine = "unity"
        elif any(n.endswith((".apk", ".obb")) for n in lower):
            info.notes.append("패키지 안의 APK/OBB를 풀어서 다시 판별합니다.")
            info.engine = "unity" if any("unity" in n for n in lower) else "unknown"
        info.notes.append(f"압축 패키지({len(names)}개 항목)입니다. 임시 폴더에 풀어서 처리합니다.")
        return info
    head = read_head(p, 64 * 1024)
    if any(head.startswith(m) for m in UNITY_MAGICS) or b"UnityFS" in head:
        info.engine = "unity"
        info.version = unity_version_from_header(head[:512])
    return info


def _detect_dir(root: Path, info: GameInfo) -> GameInfo:
    unity_score = 0
    ue_score = 0
    unity_version = None
    ue_candidates: list[Path] = []
    has_iostore = False
    for f in _walk(root):
        name = f.name.lower()
        ext = f.suffix.lower()
        if name in ("unityplayer.dll", "libunity.so", "unityplayer.so", "unityframework"):
            unity_score += 5
        elif name in UNITY_DATA_NAMES or name.startswith(("sharedassets", "level")) and ext in ("", ".assets"):
            unity_score += 3
            if unity_version is None:
                unity_version = unity_version_from_header(read_head(f))
        elif ext in (".unity3d", ".bundle", ".ab", ".unityweb") or name.endswith(".data.unityweb"):
            unity_score += 1
            if unity_version is None:
                unity_version = unity_version_from_header(read_head(f))
        elif ext in (".pak", ".utoc"):
            ue_score += 5
            has_iostore |= ext == ".utoc"
        elif ext in (".exe", ".so") and (
            "shipping" in name or name in ("libue4.so", "libunreal.so") or "binaries" in str(f.parent).lower()
        ):
            ue_candidates.append(f)
        elif ext == ".uasset":
            ue_score += 1
    if ue_score > unity_score:
        info.engine = "unreal"
        for exe in sorted(ue_candidates, key=lambda x: ("shipping" not in x.name.lower(), x.stat().st_size)):
            v = scan_ue_version(exe)
            if v:
                info.version = v
                break
        if not info.version:
            info.notes.append(
                "엔진 버전을 자동으로 찾지 못했습니다. 추출이 실패하면 버전을 직접 골라주세요."
                + (" (IoStore 사용: UE4.26 이상 또는 UE5)" if has_iostore else "")
            )
        if has_iostore:
            info.notes.append("iostore")
    elif unity_score > 0:
        info.engine = "unity"
        info.version = unity_version
    return info
