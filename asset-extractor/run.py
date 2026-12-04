"""진입점 (python run.py). 인자 없이 실행하면 GUI, --unity-worker 로 실행하면 Unity 추출 워커."""

from __future__ import annotations

import sys


def main() -> int:
    if len(sys.argv) > 1 and sys.argv[1] == "--unity-worker":
        from app.unity_worker import main as worker_main

        return worker_main(sys.argv[2:])
    from app.gui import run_gui

    return run_gui()


if __name__ == "__main__":
    sys.exit(main())
