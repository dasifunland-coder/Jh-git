"""Unity 리소스 추출 워커.

GUI가 별도 프로세스로 실행합니다. 진행 상황은 protocol 형식으로 stdout에 씁니다.
게임 파일은 읽기만 하고 수정하지 않습니다. 암호화된 파일은 건너뜁니다.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import sys
import tempfile
import traceback
import zipfile
from collections import Counter
from pathlib import Path

from . import protocol
from .detect import ARCHIVE_EXTS

# 유니티 파일이 아닌 게 확실한 확장자 (읽어볼 필요 없음)
SKIP_EXTS = {
    ".dll", ".exe", ".pdb", ".mdb", ".json", ".txt", ".xml", ".ini", ".cfg", ".log", ".config",
    ".pak", ".utoc", ".ucas", ".png", ".jpg", ".jpeg", ".mp4", ".webm", ".ogg", ".wav", ".mp3",
    ".bank", ".wem", ".bnk", ".so", ".dylib", ".js", ".html", ".css", ".plist", ".dex", ".md",
    ".ress", ".resource", ".dat", ".manifest", ".hash", ".meta", ".py", ".lua", ".bytes",
}
# 풀어서 그대로 복사할 '이미 일반 포맷인' 아트 파일
LOOSE_ART_EXTS = {
    ".png": "texture", ".jpg": "texture", ".jpeg": "texture", ".tga": "texture", ".bmp": "texture",
    ".ogg": "audio", ".wav": "audio", ".mp3": "audio", ".bank": "audio",
    ".mp4": "video", ".webm": "video", ".ttf": "font", ".otf": "font",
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


def _json_default(o):
    if isinstance(o, (bytes, bytearray, memoryview)):
        return {"__bytes__": len(o)}  # 바이너리 덩어리는 크기만 기록
    if hasattr(o, "__dict__"):
        return {k: v for k, v in vars(o).items() if not k.startswith("_")}
    return str(o)


def to_json(data) -> str:
    return json.dumps(data, ensure_ascii=False, indent=1, default=_json_default)

_bad_chars = re.compile(r'[<>:"/\\|?*\x00-\x1f]')


def safe_name(name: str, fallback: str) -> str:
    name = _bad_chars.sub("_", (name or "").strip()).strip(". ")
    return name[:120] or fallback


class UnityExtractor:
    def __init__(self, out_dir: Path, types: set[str], include_loose: bool):
        self.out = out_dir
        self.types = types
        self.include_loose = include_loose
        self.counts: Counter[str] = Counter()
        self.failed = 0
        self.skipped_encrypted = 0
        self._used: set[str] = set()

    # ---------- 파일 저장 ----------
    def _target(self, category: str, sub: str, name: str, ext: str) -> Path:
        base = self.out / CATEGORY_DIRS[category]
        if sub:
            base = base / sub
        base.mkdir(parents=True, exist_ok=True)
        stem = safe_name(name, category)
        path = base / f"{stem}{ext}"
        i = 1
        while str(path).lower() in self._used or path.exists():
            path = base / f"{stem}_{i}{ext}"
            i += 1
        self._used.add(str(path).lower())
        return path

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
        with zipfile.ZipFile(archive) as z:
            for member in z.infolist():
                target = (dest / member.filename).resolve()
                if not str(target).startswith(str(dest.resolve())):
                    continue  # 경로 탈출 방지
                z.extract(member, dest)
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
        tmp = Path(tempfile.mkdtemp(prefix="asset_extractor_"))
        try:
            files = self.collect(src, tmp)
            root = src if src.is_dir() else (tmp / "unpacked" if (tmp / "unpacked").exists() else src.parent)
            protocol.log(f"파일 {len(files)}개를 검사합니다.")
            total = len(files)
            for i, f in enumerate(files, 1):
                rel = self._rel(f, root)
                protocol.progress(i - 1, total, rel)
                ext = f.suffix.lower()
                if self.include_loose and ext in LOOSE_ART_EXTS:
                    self._copy_loose(f, rel)
                    continue
                if not self.is_candidate(f):
                    continue
                self._process_file(UnityPy, f, rel)
            protocol.progress(total, total, "")
        finally:
            shutil.rmtree(tmp, ignore_errors=True)

    def _rel(self, f: Path, root: Path) -> str:
        try:
            return str(f.relative_to(root))
        except ValueError:
            return f.name

    def _copy_loose(self, f: Path, rel: str) -> None:
        sub = str(Path(rel).parent) if str(Path(rel).parent) != "." else ""
        target = self._target("loose", sub, f.stem, f.suffix.lower())
        shutil.copy2(f, target)
        self.counts["loose"] += 1

    def _load_env(self, UnityPy, f: Path):
        head = b""
        with open(f, "rb") as fh:
            head = fh.read(64 * 1024)
        env = UnityPy.load(str(f))
        if env.objects:
            return env
        # 앞에 쓰레기 바이트를 붙여 둔 번들: 시그니처 위치부터 다시 읽기
        idx = head.find(b"UnityFS")
        if idx > 0:
            data = f.read_bytes()[idx:]
            env = UnityPy.Environment(path=str(f.parent))
            env.load_file(data, name=f.name)
            return env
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
        for obj in objects:
            tname = obj.type.name
            try:
                if tname == "Texture2D" and "texture" in self.types:
                    self._texture(obj, sub)
                elif tname == "Sprite" and "sprite" in self.types:
                    self._sprite(obj, sub)
                elif tname == "AudioClip" and "audio" in self.types:
                    self._audio(obj, sub)
                elif tname == "Mesh" and "mesh" in self.types:
                    self._mesh(obj, sub)
                elif tname == "Font" and "font" in self.types:
                    self._font(obj, sub)
                elif tname == "VideoClip" and "video" in self.types:
                    self._video(obj, sub)
                elif tname in JSON_CLASSES and JSON_CLASSES[tname][0] in self.types:
                    self._json(obj, sub, tname, JSON_CLASSES[tname][1])
            except Exception as e:
                self.failed += 1
                protocol.log(f"{tname} 추출 실패 ({rel}): {e}", "warn")

    @staticmethod
    def _container_sub(rel: str) -> str:
        p = Path(rel)
        parent = str(p.parent) if str(p.parent) != "." else ""
        return str(Path(parent) / safe_name(p.name, "file")) if parent else safe_name(p.name, "file")

    def _texture(self, obj, sub: str) -> None:
        tex = obj.parse_as_object()
        if tex.m_Width == 0 or tex.m_Height == 0:
            return
        img = tex.image
        target = self._target("texture", sub, tex.m_Name, ".png")
        img.save(target)
        self.counts["texture"] += 1

    def _sprite(self, obj, sub: str) -> None:
        spr = obj.parse_as_object()
        img = spr.image
        target = self._target("sprite", sub, spr.m_Name, ".png")
        img.save(target)
        self.counts["sprite"] += 1

    def _audio(self, obj, sub: str) -> None:
        clip = obj.parse_as_object()
        samples = clip.samples
        if not samples:
            return
        for name, data in samples.items():
            stem, ext = os.path.splitext(name)
            target = self._target("audio", sub, stem or clip.m_Name, ext or ".wav")
            target.write_bytes(data)
            self.counts["audio"] += 1

    def _mesh(self, obj, sub: str) -> None:
        mesh = obj.parse_as_object()
        text = mesh.export()
        if not text:
            return
        target = self._target("mesh", sub, mesh.m_Name, ".obj")
        target.write_text(text, encoding="utf-8")
        self.counts["mesh"] += 1

    def _font(self, obj, sub: str) -> None:
        font = obj.parse_as_object()
        data = bytes(font.m_FontData or b"")
        if not data:
            return
        ext = ".otf" if data[:4] == b"OTTO" else ".ttf"
        target = self._target("font", sub, font.m_Name, ext)
        target.write_bytes(data)
        self.counts["font"] += 1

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

    def _json(self, obj, sub: str, tname: str, category: str) -> None:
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
                refs.update(self._renderer_refs(inst, tname))
        payload = {"class": tname, "name": name, "source": sub}
        if refs:
            payload["references"] = refs
        payload["data"] = data
        target = self._target(category, sub, name, ".json")
        target.write_text(to_json(payload), encoding="utf-8")
        self.counts[category] += 1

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

    def _renderer_refs(self, inst, tname: str) -> dict:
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

    def _video(self, obj, sub: str) -> None:
        clip = obj.parse_as_object()
        res = clip.m_ExternalResources
        from UnityPy.helpers.ResourceReader import get_resource_data

        if not res.m_Source or not res.m_Size:
            return
        data = get_resource_data(res.m_Source, obj.assets_file, res.m_Offset, res.m_Size)
        ext = os.path.splitext(getattr(clip, "m_OriginalPath", "") or "")[1] or ".mp4"
        target = self._target("video", sub, clip.m_Name, ext)
        target.write_bytes(data)
        self.counts["video"] += 1


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(prog="unity_worker")
    ap.add_argument("--src", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--types", default="texture,sprite,audio,mesh,font,video,animation,fx")
    ap.add_argument("--loose", action="store_true", help="이미 일반 포맷인 파일(png/ogg 등)도 복사")
    args = ap.parse_args(argv)
    protocol.ensure_utf8_stdout()

    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    ex = UnityExtractor(out, set(filter(None, args.types.split(","))), args.loose)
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
        }
    )
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
