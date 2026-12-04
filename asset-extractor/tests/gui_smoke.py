"""GUI 스모크 테스트 (화면 없이 실행).

사용법: QT_QPA_PLATFORM=offscreen python tests/gui_smoke.py <unity샘플폴더> <unreal테스트폴더> <작업폴더>
"""

from __future__ import annotations

import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from PySide6.QtWidgets import QApplication  # noqa: E402

from app.gui import MainWindow, setup_app  # noqa: E402
from app.registry import Registry  # noqa: E402


def wait(app, cond, timeout=180):
    end = time.time() + timeout
    while time.time() < end:
        app.processEvents()
        if cond():
            return True
        time.sleep(0.02)
    return False


def main() -> int:
    unity_dir, ue_dir, work = map(Path, sys.argv[1:4])
    app = QApplication([])
    reg = Registry(work / "games.json")
    reg.settings.output_root = str(work / "out")
    reg.settings.accepted_notice = True
    setup_app(app, reg)
    win = MainWindow(reg)
    win.ed_out.setText(reg.settings.output_root)
    win.resize(1280, 820)
    win.show()
    wait(app, lambda: False, 0.3)
    win.grab().save(str(work / "empty.png"))
    ok = True
    for path in (unity_dir, ue_dir):
        win.register_path(str(path))
        assert wait(app, lambda: all(g.engine != "pending" for g in reg.games)), "판별 시간 초과"
    print("등록:", [(g.name, g.engine, g.version) for g in reg.games])
    for row in range(win.game_list.count()):
        win.game_list.setCurrentRow(row)
        win._start()
        assert wait(app, lambda: win.proc is None, 600), "추출 시간 초과"
        print(reg.games[row].name, "→", win.lbl_status.text(), "|", win.log.toPlainText().splitlines()[-1])
        ok &= win.lbl_status.text().startswith("완료")
        wait(app, lambda: False, 0.3)
        win.grab().save(str(work / f"done_{row}.png"))
    win.game_list.setCurrentRow(1)
    win.grab().save(str(work / "unreal_tab.png"))
    win.game_list.setCurrentRow(0)
    win.grab().save(str(work / "extract_tab.png"))
    win.tabs.setCurrentIndex(1)
    idx = win.cmb_cat.findText("스프라이트")
    win.cmb_cat.setCurrentIndex(max(idx, 0))
    win._refresh_gallery()
    wait(app, lambda: not win._thumb_queue, 30)
    win.grab().save(str(work / "gallery_tab.png"))
    print("갤러리 항목:", win.gallery.count())
    from PySide6.QtCore import QTimer
    from PySide6.QtWidgets import QDialog

    def grab_dialog():
        for w in app.topLevelWidgets():
            if isinstance(w, QDialog) and w.isVisible():
                w.grab().save(str(work / "licenses.png"))
                w.accept()

    QTimer.singleShot(500, grab_dialog)
    win._show_licenses()
    win.apply_theme(False)
    win.tabs.setCurrentIndex(0)
    wait(app, lambda: False, 0.3)
    win.grab().save(str(work / "light.png"))
    win.close()
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
