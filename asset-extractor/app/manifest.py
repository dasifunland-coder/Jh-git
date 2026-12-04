"""추출 기록(매니페스트). 이어서 받기와 중복 제거에 씁니다.

게임별 결과 폴더에 `.asset_manifest.json`으로 저장합니다. Unreal 헬퍼(C#)도 같은 형식을 씁니다.
  {
    "version": 1,
    "items":  {"<원본 식별자>": ["텍스처/a/b.png", ...]},   # 이 리소스로 만들어진 파일 (결과 폴더 기준 상대 경로)
    "hashes": {"<분류>:<sha1>": "텍스처/a/b.png"}           # 같은 내용의 파일이 이미 있는지 찾는 용도
  }
"""

from __future__ import annotations

import hashlib
import json
import os
import time
from pathlib import Path

MANIFEST_NAME = ".asset_manifest.json"


def sha1_bytes(data: bytes) -> str:
    return hashlib.sha1(data).hexdigest()


def sha1_file(path: Path, chunk: int = 4 * 1024 * 1024) -> str:
    h = hashlib.sha1()
    with open(path, "rb") as f:
        while True:
            b = f.read(chunk)
            if not b:
                break
            h.update(b)
    return h.hexdigest()


class Manifest:
    def __init__(self, out_dir: Path):
        self.out = out_dir
        self.path = out_dir / MANIFEST_NAME
        self.items: dict[str, list[str]] = {}
        self.hashes: dict[str, str] = {}
        self._dirty = 0
        self._last_save = time.monotonic()
        if self.path.exists():
            try:
                data = json.loads(self.path.read_text(encoding="utf-8"))
                self.items = {k: list(v) for k, v in data.get("items", {}).items()}
                self.hashes = dict(data.get("hashes", {}))
            except (OSError, ValueError):
                pass  # 깨진 기록은 무시하고 새로 시작

    def rel(self, path: Path) -> str:
        return Path(os.path.relpath(path, self.out)).as_posix()

    def abs(self, rel: str) -> Path:
        return self.out / rel

    def is_done(self, key: str) -> bool:
        """이전에 이 리소스를 처리했고, 만든 파일이 모두 남아 있으면 True."""
        paths = self.items.get(key)
        return paths is not None and all(self.abs(p).exists() for p in paths)

    def previous_paths(self, key: str) -> list[str]:
        return self.items.get(key, [])

    def begin(self, key: str) -> None:
        self.items[key] = []
        self._touch()

    def record(self, key: str, path: Path) -> None:
        rel = self.rel(path)
        lst = self.items.setdefault(key, [])
        if rel not in lst:
            lst.append(rel)
        self._touch()

    def find_duplicate(self, category: str, digest: str) -> Path | None:
        rel = self.hashes.get(f"{category}:{digest}")
        if rel and self.abs(rel).exists():
            return self.abs(rel)
        return None

    def add_hash(self, category: str, digest: str, path: Path) -> None:
        self.hashes[f"{category}:{digest}"] = self.rel(path)
        self._touch()

    SAVE_INTERVAL = 10.0  # 초

    def _touch(self) -> None:
        # 중간에 멈춰도 기록이 남도록 주기적으로 저장. 건수가 아니라 시간 기준이라 기록이 커져도 저장 횟수가 늘지 않음
        self._dirty += 1
        if time.monotonic() - self._last_save >= self.SAVE_INTERVAL:
            self.save()

    def save(self) -> None:
        self._dirty = 0
        self._last_save = time.monotonic()
        self.out.mkdir(parents=True, exist_ok=True)
        tmp = self.path.with_suffix(".tmp")
        tmp.write_text(json.dumps({"version": 1, "items": self.items, "hashes": self.hashes}, ensure_ascii=False),
                       encoding="utf-8")
        tmp.replace(self.path)
