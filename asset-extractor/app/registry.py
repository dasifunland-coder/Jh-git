"""등록한 게임 목록과 설정을 사용자 폴더에 저장합니다."""

from __future__ import annotations

import json
import os
import sys
import uuid
from dataclasses import asdict, dataclass, field
from pathlib import Path


def config_dir() -> Path:
    if sys.platform == "win32":
        base = Path(os.environ.get("APPDATA", Path.home()))
    elif sys.platform == "darwin":
        base = Path.home() / "Library" / "Application Support"
    else:
        base = Path(os.environ.get("XDG_CONFIG_HOME", Path.home() / ".config"))
    d = base / "GameAssetExtractor"
    d.mkdir(parents=True, exist_ok=True)
    return d


@dataclass
class GameEntry:
    name: str
    path: str
    engine: str = "unknown"
    version: str | None = None
    usmap: str | None = None  # Unreal 매핑 파일(선택)
    oodle: str | None = None  # Unreal Oodle 압축 해제기 oo2core 파일(선택)
    ue_version_override: str | None = None  # 사용자가 직접 고른 엔진 버전
    notes: list[str] = field(default_factory=list)
    id: str = field(default_factory=lambda: uuid.uuid4().hex[:12])


@dataclass
class Settings:
    output_root: str = str(Path.home() / "GameAssetExtractor")
    types: list[str] = field(default_factory=lambda: ["texture", "sprite", "audio", "mesh", "animation", "fx", "spine2d", "font", "video", "loose"])
    mesh_format: str = "gltf"
    accepted_notice: bool = False
    dark_mode: bool = True
    resume: bool = True  # 이어서 받기
    dedup: bool = True  # 중복 파일 제거


class Registry:
    def __init__(self, path: Path | None = None):
        self.path = path or (config_dir() / "games.json")
        self.games: list[GameEntry] = []
        self.settings = Settings()
        self.load()

    def load(self) -> None:
        if not self.path.exists():
            return
        try:
            data = json.loads(self.path.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            return
        fields = GameEntry.__dataclass_fields__
        self.games = [GameEntry(**{k: v for k, v in g.items() if k in fields}) for g in data.get("games", [])]
        s = data.get("settings", {})
        self.settings = Settings(**{k: v for k, v in s.items() if k in Settings.__dataclass_fields__})

    def save(self) -> None:
        data = {"games": [asdict(g) for g in self.games], "settings": asdict(self.settings)}
        tmp = self.path.with_suffix(".tmp")
        tmp.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
        tmp.replace(self.path)

    def add(self, entry: GameEntry) -> GameEntry:
        self.games.append(entry)
        self.save()
        return entry

    def remove(self, game_id: str) -> None:
        self.games = [g for g in self.games if g.id != game_id]
        self.save()

    def get(self, game_id: str) -> GameEntry | None:
        return next((g for g in self.games if g.id == game_id), None)
