"""워커 프로세스와 GUI가 주고받는 JSON Lines 메시지.

Unity 워커(Python)와 Unreal 헬퍼(C#)가 같은 형식으로 stdout에 한 줄씩 씁니다.
  {"type": "log", "level": "info|warn|error", "msg": "..."}
  {"type": "progress", "done": 3, "total": 10, "current": "..."}
  {"type": "done", "ok": true, "counts": {"texture": 12, ...}, "failed": 0, "skipped_encrypted": 0}
"""

from __future__ import annotations

import json
import sys
import threading

_lock = threading.Lock()


def ensure_utf8_stdout() -> None:
    """창 모드로 빌드된 exe에서 stdout이 없거나 콘솔 인코딩(cp949 등)일 때를 대비합니다."""
    if sys.stdout is None:
        try:
            sys.stdout = open(1, "w", encoding="utf-8", closefd=False)  # noqa: SIM115
        except OSError:
            sys.stdout = open(sys.devnull, "w", encoding="utf-8")  # noqa: SIM115
    elif hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")


def emit(msg: dict) -> None:
    line = json.dumps(msg, ensure_ascii=False)
    with _lock:
        sys.stdout.write(line + "\n")
        sys.stdout.flush()


def log(msg: str, level: str = "info") -> None:
    emit({"type": "log", "level": level, "msg": msg})


def progress(done: int, total: int, current: str = "") -> None:
    emit({"type": "progress", "done": done, "total": total, "current": current})


def parse(line: str) -> dict | None:
    line = line.strip()
    if not line.startswith("{"):
        return None
    try:
        msg = json.loads(line)
    except json.JSONDecodeError:
        return None
    return msg if isinstance(msg, dict) and "type" in msg else None
