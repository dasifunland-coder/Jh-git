"""Unity 리소스 추출 워커.

GUI가 별도 프로세스로 실행합니다. 진행 상황은 protocol 형식으로 stdout에 씁니다.
게임 파일은 읽기만 하고 수정하지 않습니다. 암호화된 파일은 건너뜁니다.

리소스마다 "만들 파일 목록(Output)"을 만든 뒤 한 곳(_write)에서 저장합니다.
그래서 이어서 받기(이미 받은 리소스 건너뛰기)와 중복 제거(같은 내용 파일 한 번만 저장)가 모든 종류에 똑같이 적용됩니다.
"""

from __future__ import annotations

import argparse
import io
import json
import os
import re
import shutil
import sys
import tempfile
import traceback
import zipfile
from collections import Counter
from dataclasses import dataclass
from pathlib import Path

from . import protocol
from .detect import ARCHIVE_EXTS
from .manifest import Manifest, sha1_bytes, sha1_file
from .unity_index import BundleIndex

# 유니티 파일이 아닌 게 확실한 확장자 (읽어볼 필요 없음)
SKIP_EXTS = {
    ".dll", ".exe", ".pdb", ".mdb", ".json", ".txt", ".xml", ".ini", ".cfg", ".log", ".config",
    ".pak", ".utoc", ".ucas", ".png", ".jpg", ".jpeg", ".mp4", ".webm", ".ogg", ".wav", ".mp3",
    ".bank", ".wem", ".bnk", ".so", ".dylib", ".js", ".html", ".css", ".plist", ".dex", ".md",
    ".ress", ".resource", ".dat", ".manifest", ".hash", ".meta", ".py", ".lua", ".bytes",
    ".skel", ".atlas", ".moc3",
}
# 풀어서 그대로 복사할 '이미 일반 포맷인' 아트 파일
LOOSE_ART_EXTS = {
    ".png", ".jpg", ".jpeg", ".tga", ".bmp", ".ogg", ".wav", ".mp3", ".bank", ".mp4", ".webm", ".ttf", ".otf",
}
UNITY_MAGICS = (b"UnityFS", b"UnityWeb", b"UnityRaw", b"UnityArchive")

CATEGORY_DIRS = {
    "texture": "텍스처",
    "sprite": "스프라이트",
    "audio": "오디오",
    "mesh": "3D모델",
    "font": "폰트",
    "video": "영상",
    "animation": "애니메이션",
    "material": "머티리얼",
    "fx": "이펙트",
    "spine": "2D애니메이션/Spine",
    "live2d": "2D애니메이션/Live2D",
    "loose": "원본파일",
}

# 설정값을 JSON으로 꺼내는 클래스 → (종류 옵션, 저장 분류)
JSON_CLASSES = {
    "AnimationClip": ("animation", "animation"),
    "AnimatorController": ("animation", "animation"),
    "AnimatorOverrideController": ("animation", "animation"),
    "Avatar": ("animation", "animation"),
    "Material": ("fx", "material"),
    "ParticleSystem": ("fx", "fx"),
    "VisualEffectAsset": ("fx", "fx"),
    "TrailRenderer": ("fx", "fx"),
    "LineRenderer": ("fx", "fx"),
}

# Live2D Cubism 보조 파일 (Unity에 넣으면 마지막 .json이 빠진 이름의 TextAsset이 됨)
LIVE2D_JSON_SUFFIXES = (".model3", ".motion3", ".physics3", ".cdi3", ".exp3", ".pose3", ".userdata3")
IMAGE_EXTS = (".png", ".jpg", ".jpeg", ".webp", ".tga")

_bad_chars = re.compile(r'[<>:"/\\|?*\x00-\x1f]')


def safe_name(name: str, fallback: str) -> str:
    name = _bad_chars.sub("_", (name or "").strip()).strip(". ")
    return name[:120] or fallback


def _json_default(o):
    if isinstance(o, (bytes, bytearray, memoryview)):
        return {"__bytes__": len(o)}  # 바이너리 덩어리는 크기만 기록
    if hasattr(o, "__dict__"):
        return {k: v for k, v in vars(o).items() if not k.startswith("_")}
    return str(o)


def to_json(data) -> str:
    return json.dumps(data, ensure_ascii=False, indent=1, default=_json_default)


def png_bytes(img) -> bytes:
    buf = io.BytesIO()
    img.save(buf, format="PNG")
    return buf.getvalue()


@dataclass
class Output:
    category: str
    name: str  # 확장자 제외 파일 이름
    ext: str  # ".png" 등
    data: bytes
    exact_name: bool = False  # True면 이름을 그대로 써야 함 (Spine 아틀라스 페이지처럼 다른 파일이 이름으로 참조)


# ---------------------------------------------------------------- Spine / Live2D 판별
def classify_text_asset(name: str, data: bytes) -> tuple[str, str, str] | None:
    """TextAsset이 Spine·Live2D 파일이면 (분류, 저장 이름, 확장자)를 돌려줍니다."""
    low = name.lower()
    head = data[:512]
    if low.endswith(".moc3") or head.startswith(b"MOC3"):
        return "live2d", name[:-5] if low.endswith(".moc3") else name, ".moc3"
    for suf in LIVE2D_JSON_SUFFIXES:
        if low.endswith(suf):
            return "live2d", name, ".json"
        if low.endswith(suf + ".json"):
            return "live2d", name[:-5], ".json"
    if low.endswith(".skel"):
        return "spine", name[:-5], ".skel"
    if low.endswith(".atlas"):
        return "spine", name[:-6], ".atlas"
    if low.endswith(".json") or head.lstrip().startswith(b"{"):
        text = head.decode("utf-8", "ignore")
        if '"skeleton"' in text and '"spine"' in text:
            return "spine", name[:-5] if low.endswith(".json") else name, ".json"
    # 확장자 없이 들어온 Spine 아틀라스: 첫 페이지 이름 다음 줄에 size:/format: 이 옴
    text = head.decode("utf-8", "ignore").lstrip()
    first = text.splitlines()[0].strip() if text else ""
    if first.lower().endswith(IMAGE_EXTS) and re.search(r"^\s*(size|format|filter)\s*:", text, re.M):
        return "spine", name, ".atlas"
    return None


def atlas_pages(atlas_text: str) -> list[str]:
    """Spine 아틀라스에서 페이지(텍스처) 파일 이름 목록."""
    pages = []
    lines = atlas_text.splitlines()
    for i, line in enumerate(lines):
        s = line.strip()
        if not s or ":" in s or line[:1].isspace():
            continue
        if s.lower().endswith(IMAGE_EXTS) and (i == 0 or not lines[i - 1].strip() or i + 1 < len(lines) and ":" in lines[i + 1]):
            pages.append(s)
    return list(dict.fromkeys(pages))


def extract_moc3(raw: bytes) -> bytes | None:
    """CubismMoc(MonoBehaviour) 원시 데이터에서 .moc3 바이트 배열을 찾습니다. (길이 int32 + 'MOC3'...)"""
    idx = raw.find(b"MOC3")
    if idx < 4:
        return None
    length = int.from_bytes(raw[idx - 4:idx], "little")
    if length < 64 or idx + length > len(raw):
        return None
    return raw[idx:idx + length]


class UnityExtractor:
    def __init__(self, out_dir: Path, types: set[str], include_loose: bool, resume: bool = True, dedup: bool = True):
        self.out = out_dir
        self.types = types
        self.include_loose = include_loose
        self.resume = resume
        self.dedup = dedup
        self.manifest = Manifest(out_dir)
        if not resume:  # 다시 받기: 이전 기록을 버리고 처음부터 (같은 이름의 파일은 덮어씀)
            self.manifest.items.clear()
            self.manifest.hashes.clear()
        self.counts: Counter[str] = Counter()
        self.failed = 0
        self.skipped_encrypted = 0
        self.skipped_existing = 0
        self.duplicates = 0
        self._used: set[str] = set()
        self.index = BundleIndex()
        self._local_files: list[str] = []
        self._local_simple: list[str] = []

    # ---------- 파일 저장 ----------
    def _target(self, category: str, sub: str, name: str, ext: str, exact: bool = False) -> Path:
        base = self.out / CATEGORY_DIRS[category]
        if sub:
            base = base / sub
        base.mkdir(parents=True, exist_ok=True)
        stem = safe_name(name, category)
        path = base / f"{stem}{ext}"
        if exact:
            self._used.add(str(path).lower())
            return path
        i = 1
        # 이어서 받기: 기존 파일을 지키려고 새 이름을 씀 / 다시 받기: 같은 이름이면 덮어씀
        while str(path).lower() in self._used or (self.resume and path.exists()):
            path = base / f"{stem}_{i}{ext}"
            i += 1
        self._used.add(str(path).lower())
        return path

    def _write(self, key: str, sub: str, outputs: list[Output]) -> None:
        """리소스 하나가 만든 파일들을 저장하고 기록합니다."""
        self.manifest.begin(key)
        for o in outputs:
            digest = sha1_bytes(o.data)
            if self.dedup and not o.exact_name:
                dup = self.manifest.find_duplicate(o.category, digest)
                if dup is not None:
                    self.manifest.record(key, dup)
                    self.duplicates += 1
                    continue
            target = self._target(o.category, sub, o.name, o.ext, o.exact_name)
            target.write_bytes(o.data)
            self.manifest.record(key, target)
            self.manifest.add_hash(o.category, digest, target)
            self.counts[o.category] += 1

    def _done(self, key: str) -> bool:
        if self.resume and self.manifest.is_done(key):
            self.skipped_existing += 1
            return True
        return False

    # ---------- 입력 수집 ----------
    def collect(self, src: Path, tmp: Path) -> list[Path]:
        if src.is_file():
            if src.suffix.lower() in ARCHIVE_EXTS or zipfile.is_zipfile(src):
                dest = tmp / "unpacked"
                self._unzip(src, dest)
                return self._walk(dest)
            return [src]
        return self._walk(src)

    def _unzip(self, archive: Path, dest: Path, depth: int = 0) -> None:
        protocol.log(f"압축 해제: {archive.name}")
        dest.mkdir(parents=True, exist_ok=True)
        root = dest.resolve()
        with zipfile.ZipFile(archive) as z:
            members = z.infolist()
            # 압축 폭탄 방지: 풀었을 때 크기가 남은 디스크 공간을 넘거나, 압축률이 비정상이면 중단
            total = sum(m.file_size for m in members)
            free = shutil.disk_usage(root).free
            if total > free * 0.9:
                raise RuntimeError(f"압축을 풀면 {total / 2**30:.1f}GB가 필요한데 남은 공간이 {free / 2**30:.1f}GB뿐입니다.")
            for member in members:
                target = (root / member.filename).resolve()
                if not target.is_relative_to(root) or target == root:
                    protocol.log(f"폴더 밖을 가리키는 항목을 건너뜀: {member.filename}", "warn")
                    continue  # 경로 탈출 방지
                if member.file_size > 2**26 and member.compress_size and member.file_size / member.compress_size > 1000:
                    protocol.log(f"압축률이 비정상인 항목을 건너뜀: {member.filename}", "warn")
                    continue
                z.extract(member, root)
        if depth < 2:  # XAPK 안의 APK/OBB
            for inner in list(dest.rglob("*")):
                if inner.is_file() and inner.suffix.lower() in (".apk", ".obb") and zipfile.is_zipfile(inner):
                    self._unzip(inner, inner.with_suffix(inner.suffix + "_x"), depth + 1)

    def _walk(self, root: Path) -> list[Path]:
        files = []
        for dirpath, _, names in os.walk(root):
            for n in names:
                files.append(Path(dirpath) / n)
        return sorted(files)

    def is_candidate(self, f: Path) -> bool:
        ext = f.suffix.lower()
        if ext in SKIP_EXTS or ext.endswith("ress"):
            return False
        try:
            if f.stat().st_size < 20:
                return False
        except OSError:
            return False
        return True

    # ---------- 추출 ----------
    def run(self, src: Path) -> None:
        import UnityPy  # 무거운 import는 여기서

        UnityPy.config.FALLBACK_UNITY_VERSION = "2020.3.0f1"
        if self.resume and self.manifest.items:
            protocol.log(f"이어서 받기: 이전 기록 {len(self.manifest.items):,}건을 확인합니다.")
        tmp = Path(tempfile.mkdtemp(prefix="asset_extractor_"))
        try:
            files = self.collect(src, tmp)
            root = src if src.is_dir() else (tmp / "unpacked" if (tmp / "unpacked").exists() else src.parent)
            protocol.log(f"파일 {len(files)}개를 검사합니다.")
            candidates = [f for f in files if self.is_candidate(f)]
            n = self.index.build(candidates)
            if n:
                protocol.log(f"번들 간 참조 색인: 내부 파일 {n:,}개")
            self._prepare_local_files(root, files)
            total = len(files)
            for i, f in enumerate(files, 1):
                rel = self._rel(f, root)
                protocol.progress(i - 1, total, rel)
                ext = f.suffix.lower()
                name = f.name.lower()
                if self.include_loose and ext in LOOSE_ART_EXTS:
                    self._copy_loose(f, rel, "loose")
                    continue
                if "spine2d" in self.types and (ext in (".skel", ".atlas", ".moc3") or
                                                any(name.endswith(s + ".json") for s in LIVE2D_JSON_SUFFIXES)):
                    self._copy_loose(f, rel, "live2d" if ext == ".moc3" or name.endswith(".json") else "spine")
                    continue
                if not self.is_candidate(f):
                    continue
                self._process_file(UnityPy, f, rel)
            protocol.progress(total, total, "")
            if self.index.attached:
                protocol.log(f"다른 번들을 참조한 리소스를 위해 번들 {self.index.attached:,}번 연결했습니다.")
        finally:
            self.manifest.save()
            shutil.rmtree(tmp, ignore_errors=True)

    def _rel(self, f: Path, root: Path) -> str:
        try:
            return Path(f.relative_to(root)).as_posix()
        except ValueError:
            return f.name

    def _copy_loose(self, f: Path, rel: str, category: str) -> None:
        key = f"loose:{rel}"
        if self._done(key):
            return
        sub = str(Path(rel).parent) if str(Path(rel).parent) != "." else ""
        digest = sha1_file(f)
        self.manifest.begin(key)
        # Spine·Live2D는 파일끼리 이름으로 참조하므로 세트가 깨지지 않게 중복 제거에서 뺌
        if self.dedup and category not in ("spine", "live2d"):
            dup = self.manifest.find_duplicate(category, digest)
            if dup is not None:
                self.manifest.record(key, dup)
                self.duplicates += 1
                return
        target = self._target(category, sub, f.stem, f.suffix.lower(), exact=category in ("spine", "live2d"))
        shutil.copy2(f, target)
        self.manifest.record(key, target)
        self.manifest.add_hash(category, digest, target)
        self.counts[category] += 1

    def _prepare_local_files(self, root: Path, files: list[Path]) -> None:
        """UnityPy가 참조 파일을 찾을 때마다 게임 폴더 전체를 다시 훑지 않도록 목록을 미리 만들어 둡니다."""
        from UnityPy.environment import simplify_name

        self._local_files = [str(f) for f in files]
        self._local_simple = [os.path.join(str(f.parent), simplify_name(f.name)) for f in files]

    def _attach(self, env, f: Path):
        if self._local_files:
            env.local_files = list(self._local_files)
            env.local_files_simple = list(self._local_simple)
        self.index.attach(env, f)
        return env

    def _load_env(self, UnityPy, f: Path):
        with open(f, "rb") as fh:
            head = fh.read(64 * 1024)
        env = UnityPy.load(str(f))
        if env.objects:
            return self._attach(env, f)
        # 앞에 쓰레기 바이트를 붙여 둔 번들: 시그니처 위치부터 다시 읽기
        idx = head.find(b"UnityFS")
        if idx > 0:
            data = f.read_bytes()[idx:]
            env = UnityPy.Environment(path=str(f.parent))
            env.load_file(data, name=f.name)
            return self._attach(env, f)
        return env

    def _process_file(self, UnityPy, f: Path, rel: str) -> None:
        try:
            env = self._load_env(UnityPy, f)
        except Exception as e:  # 유니티 파일이 아니거나 암호화됨
            msg = str(e).lower()
            if "encrypt" in msg or "unitycn" in msg:
                self.skipped_encrypted += 1
                protocol.log(f"암호화되어 건너뜀: {rel}", "warn")
            return
        objects = list(env.objects)
        if not objects:
            return
        sub = self._container_sub(rel)
        atlases: list[tuple[str, str]] = []  # (아틀라스 텍스트, 저장 하위 폴더)
        for obj in objects:
            tname = obj.type.name
            key = f"{rel}#{obj.path_id}"
            handler = self._handler(tname)
            if handler is None:
                continue
            if self._done(key):
                continue
            try:
                outputs = handler(obj, tname, atlases)
                self._write(key, sub, outputs)
            except Exception as e:
                self.failed += 1
                protocol.log(f"{tname} 추출 실패 ({rel}): {e}", "warn")
        if atlases:
            self._atlas_pages(objects, rel, sub, atlases)

    def _handler(self, tname: str):
        t = self.types
        table = {
            "Texture2D": ("texture", self._texture),
            "Sprite": ("sprite", self._sprite),
            "AudioClip": ("audio", self._audio),
            "Mesh": ("mesh", self._mesh),
            "Font": ("font", self._font),
            "VideoClip": ("video", self._video),
            "TextAsset": ("spine2d", self._text_asset),
            "MonoBehaviour": ("spine2d", self._mono_moc),
        }
        if tname in table and table[tname][0] in t:
            return table[tname][1]
        if tname in JSON_CLASSES and JSON_CLASSES[tname][0] in t:
            category = JSON_CLASSES[tname][1]
            return lambda obj, tn, _a: self._json(obj, tn, category)
        return None

    @staticmethod
    def _container_sub(rel: str) -> str:
        p = Path(rel)
        parent = p.parent.as_posix() if str(p.parent) != "." else ""
        return f"{parent}/{safe_name(p.name, 'file')}" if parent else safe_name(p.name, "file")

    # ---------- 종류별 변환 (저장할 Output 목록을 돌려줌) ----------
    def _texture(self, obj, _t, _a) -> list[Output]:
        tex = obj.parse_as_object()
        if tex.m_Width == 0 or tex.m_Height == 0:
            return []
        return [Output("texture", tex.m_Name, ".png", png_bytes(tex.image))]

    def _sprite(self, obj, _t, _a) -> list[Output]:
        spr = obj.parse_as_object()
        return [Output("sprite", spr.m_Name, ".png", png_bytes(spr.image))]

    def _audio(self, obj, _t, _a) -> list[Output]:
        clip = obj.parse_as_object()
        outs = []
        for name, data in (clip.samples or {}).items():
            stem, ext = os.path.splitext(name)
            outs.append(Output("audio", stem or clip.m_Name, ext or ".wav", bytes(data)))
        return outs

    def _mesh(self, obj, _t, _a) -> list[Output]:
        mesh = obj.parse_as_object()
        text = mesh.export()
        return [Output("mesh", mesh.m_Name, ".obj", text.encode("utf-8"))] if text else []

    def _font(self, obj, _t, _a) -> list[Output]:
        font = obj.parse_as_object()
        data = bytes(font.m_FontData or b"")
        if not data:
            return []
        return [Output("font", font.m_Name, ".otf" if data[:4] == b"OTTO" else ".ttf", data)]

    def _video(self, obj, _t, _a) -> list[Output]:
        from UnityPy.helpers.ResourceReader import get_resource_data

        clip = obj.parse_as_object()
        res = clip.m_ExternalResources
        if not res.m_Source or not res.m_Size:
            return []
        data = get_resource_data(res.m_Source, obj.assets_file, res.m_Offset, res.m_Size)
        ext = os.path.splitext(getattr(clip, "m_OriginalPath", "") or "")[1] or ".mp4"
        return [Output("video", clip.m_Name, ext, bytes(data))]

    def _text_asset(self, obj, _t, atlases) -> list[Output]:
        ta = obj.parse_as_object()
        script = ta.m_Script
        data = script.encode("utf-8", "surrogateescape") if isinstance(script, str) else bytes(script or b"")
        kind = classify_text_asset(ta.m_Name or "", data)
        if not kind:
            return []
        category, name, ext = kind
        if ext == ".atlas":
            atlases.append((data.decode("utf-8", "ignore"), category))
        return [Output(category, name, ext, data, exact_name=True)]

    def _mono_moc(self, obj, _t, _a) -> list[Output]:
        raw = obj.get_raw_data()
        if b"MOC3" not in raw:
            return []
        moc = extract_moc3(bytes(raw))
        if not moc:
            return []
        try:
            name = obj.peek_name() or f"moc_{obj.path_id}"
        except Exception:
            name = f"moc_{obj.path_id}"
        return [Output("live2d", name, ".moc3", moc, exact_name=True)]

    def _atlas_pages(self, objects, rel: str, sub: str, atlases: list[tuple[str, str]]) -> None:
        """Spine 아틀라스가 참조하는 페이지 텍스처를 같은 폴더에 같은 이름으로 넣어, 바로 열 수 있는 세트로 만듭니다."""
        textures = {}
        for obj in objects:
            if obj.type.name == "Texture2D":
                try:
                    textures.setdefault((obj.peek_name() or "").lower(), obj)
                except Exception:
                    pass
        for text, category in atlases:
            for page in atlas_pages(text):
                stem = os.path.splitext(page)[0]
                tex_obj = textures.get(stem.lower())
                key = f"{rel}#atlaspage:{page}"
                if tex_obj is None or self._done(key):
                    continue
                try:
                    img = tex_obj.parse_as_object().image
                    self._write(key, sub, [Output(category, stem, ".png", png_bytes(img), exact_name=True)])
                except Exception as e:
                    self.failed += 1
                    protocol.log(f"Spine 페이지 텍스처 실패 ({page}): {e}", "warn")

    # ---------- 설정값(JSON) ----------
    @staticmethod
    def _deref_name(pptr) -> str | None:
        """PPtr이 가리키는 오브젝트의 이름. 못 찾으면 None."""
        try:
            if not pptr or not getattr(pptr, "m_PathID", 0):
                return None
            target = pptr.deref_parse_as_object()
            return getattr(target, "m_Name", None) or type(target).__name__
        except Exception:
            return None

    def _owner_name(self, inst) -> str | None:
        go = getattr(inst, "m_GameObject", None)
        return self._deref_name(go) if go else None

    def _json(self, obj, tname: str, category: str, sub: str = "") -> list[Output]:
        data = obj.parse_as_dict()
        inst = None
        try:
            inst = obj.parse_as_object()
        except Exception:
            pass
        name = data.get("m_Name") or (self._owner_name(inst) if inst else None) or f"{tname}_{obj.path_id}"
        refs: dict = {}
        if inst is not None:
            if tname == "Material":
                refs["textures"] = self._material_textures(inst)
                shader = self._deref_name(getattr(inst, "m_Shader", None))
                if shader:
                    refs["shader"] = shader
            elif tname in ("ParticleSystem", "TrailRenderer", "LineRenderer"):
                refs.update(self._renderer_refs(inst))
        payload = {"class": tname, "name": name}
        if refs:
            payload["references"] = refs
        payload["data"] = data
        return [Output(category, name, ".json", to_json(payload).encode("utf-8"))]

    def _material_textures(self, mat) -> dict:
        out = {}
        try:
            envs = mat.m_SavedProperties.m_TexEnvs
        except AttributeError:
            return out
        for item in envs or []:
            key, env = (item if isinstance(item, tuple) else (getattr(item, "first", None), getattr(item, "second", None)))
            tex_name = self._deref_name(getattr(env, "m_Texture", None))
            key = getattr(key, "name", key)  # FastPropertyName 또는 문자열
            if key and tex_name:
                out[str(key)] = tex_name
        return out

    def _renderer_refs(self, inst) -> dict:
        """파티클이 붙은 게임오브젝트의 렌더러에서 머티리얼·메시 이름을 찾습니다."""
        refs: dict = {}
        try:
            go = inst.m_GameObject.deref_parse_as_object()
            refs["game_object"] = go.m_Name
            comps = [c.component if hasattr(c, "component") else (c[1] if isinstance(c, tuple) else c)
                     for c in go.m_Component]
            for c in comps:
                try:
                    reader = c.deref()
                except Exception:
                    continue
                if reader.type.name in ("ParticleSystemRenderer", "TrailRenderer", "LineRenderer"):
                    r = reader.parse_as_object()
                    mats = [n for n in (self._deref_name(m) for m in getattr(r, "m_Materials", []) or []) if n]
                    if mats:
                        refs["materials"] = mats
                    mesh = self._deref_name(getattr(r, "m_Mesh", None))
                    if mesh:
                        refs["mesh"] = mesh
        except Exception:
            pass
        return refs


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(prog="unity_worker")
    ap.add_argument("--src", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--types", default="texture,sprite,audio,mesh,font,video,animation,fx,spine2d")
    ap.add_argument("--loose", action="store_true", help="이미 일반 포맷인 파일(png/ogg 등)도 복사")
    ap.add_argument("--no-resume", action="store_true", help="이미 받은 리소스도 다시 추출(같은 파일을 덮어씀)")
    ap.add_argument("--no-dedup", action="store_true", help="내용이 같은 파일도 모두 저장")
    args = ap.parse_args(argv)
    protocol.ensure_utf8_stdout()

    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    ex = UnityExtractor(out, set(filter(None, args.types.split(","))), args.loose,
                        resume=not args.no_resume, dedup=not args.no_dedup)
    ok = True
    try:
        ex.run(Path(args.src))
    except Exception as e:
        ok = False
        protocol.log(f"추출 중 오류: {e}\n{traceback.format_exc()}", "error")
    protocol.emit(
        {
            "type": "done",
            "ok": ok,
            "counts": dict(ex.counts),
            "failed": ex.failed,
            "skipped_encrypted": ex.skipped_encrypted,
            "skipped_existing": ex.skipped_existing,
            "duplicates": ex.duplicates,
        }
    )
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
