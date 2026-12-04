"""데스크톱 GUI (PySide6)."""

from __future__ import annotations

import os
import re
import sys
from pathlib import Path

from PySide6.QtCore import QObject, QProcess, QSize, Qt, QThread, QTimer, QUrl, Signal
from PySide6.QtGui import QDesktopServices, QIcon, QPixmap
from PySide6.QtWidgets import (
    QAbstractItemView, QApplication, QCheckBox, QComboBox, QFileDialog, QFormLayout, QGridLayout,
    QGroupBox, QHBoxLayout, QLabel, QLineEdit, QListWidget, QListWidgetItem, QMainWindow, QMessageBox,
    QPlainTextEdit, QProgressBar, QPushButton, QSizePolicy, QSplitter, QTabWidget, QVBoxLayout, QWidget,
)

from . import __version__, protocol
from .detect import GameInfo, detect
from .registry import GameEntry, Registry
from .runner import find_ue_helper, unity_command, unreal_command, worker_env

TYPE_LABELS = [
    ("texture", "텍스처"),
    ("sprite", "스프라이트 (Unity)"),
    ("audio", "오디오"),
    ("mesh", "3D 모델"),
    ("animation", "애니메이션"),
    ("fx", "이펙트·머티리얼 (설정값 JSON)"),
    ("font", "폰트 (Unity)"),
    ("video", "영상 (Unity)"),
    ("loose", "원본 파일 (png·ogg·bk2·wem 등)"),
]
COUNT_LABELS = {"texture": "텍스처", "sprite": "스프라이트", "audio": "오디오", "mesh": "3D 모델",
                "font": "폰트", "video": "영상", "loose": "원본 파일",
                "animation": "애니메이션", "material": "머티리얼", "fx": "이펙트"}
UE_VERSIONS = ["auto"] + [f"GAME_UE4_{i}" for i in range(0, 28)] + [f"GAME_UE5_{i}" for i in range(0, 10)] + [
    "GAME_UE4_LATEST", "GAME_UE5_LATEST"]
IMAGE_EXTS = {".png", ".jpg", ".jpeg", ".bmp", ".tga", ".webp"}
THUMB = 112

NOTICE = (
    "이 프로그램은 <b>본인이 정당하게 보유한 게임</b>의 리소스를 개인 학습·분석·모딩 목적으로 살펴보기 위한 도구입니다.<br><br>"
    "• 추출한 리소스의 저작권은 각 게임사에 있습니다. <b>재배포하거나 다른 프로젝트에 사용하면 저작권 침해</b>입니다.<br>"
    "• 암호화된 리소스는 풀지 않고 건너뜁니다.<br>"
    "• 게임 파일은 읽기만 하며 수정하지 않습니다. 온라인 게임은 게임을 끈 상태에서 사용하세요.<br>"
    "• 회사 업무용 게임 클라이언트는 사용하지 마세요."
)


def safe_dir_name(name: str) -> str:
    return re.sub(r'[<>:"/\\|?*\x00-\x1f]', "_", name).strip(". ") or "game"


class DetectWorker(QObject):
    finished = Signal(str, object)  # 게임 id, GameInfo

    def __init__(self, game_id: str, path: str):
        super().__init__()
        self.game_id = game_id
        self.path = path

    def run(self) -> None:
        try:
            info = detect(self.path)
        except Exception as e:  # pragma: no cover
            info = GameInfo(path=self.path, notes=[f"판별 실패: {e}"])
        self.finished.emit(self.game_id, info)


class MainWindow(QMainWindow):
    # 판별 결과를 메인 스레드로 넘기기 위한 시그널 (게임 id, GameInfo)
    detected = Signal(str, object)

    def __init__(self, registry: Registry):
        super().__init__()
        self.detected.connect(self._detected)
        self.reg = registry
        self.proc: QProcess | None = None
        self._buf = b""
        self._threads: list[QThread] = []
        self._thumb_queue: list[Path] = []
        self.setWindowTitle(f"게임 아트 리소스 추출기 v{__version__}")
        self.resize(1180, 760)
        self.setAcceptDrops(True)
        self._build()
        self._reload_games()
        self._thumb_timer = QTimer(self, interval=0)
        self._thumb_timer.timeout.connect(self._load_thumbs)

    # ------------------------------------------------------------ UI
    def _build(self) -> None:
        split = QSplitter()
        self.setCentralWidget(split)

        left = QWidget()
        lv = QVBoxLayout(left)
        lv.addWidget(QLabel("<b>등록한 게임</b>  (폴더나 파일을 끌어다 놓아도 됩니다)"))
        self.game_list = QListWidget()
        self.game_list.currentItemChanged.connect(self._on_select)
        lv.addWidget(self.game_list, 1)
        row = QHBoxLayout()
        b1 = QPushButton("폴더 등록")
        b1.clicked.connect(self._add_folder)
        b2 = QPushButton("파일 등록")
        b2.setToolTip("APK, XAPK, IPA, ZIP, 단일 번들, .pak 등")
        b2.clicked.connect(self._add_file)
        self.btn_remove = QPushButton("삭제")
        self.btn_remove.clicked.connect(self._remove_game)
        for b in (b1, b2, self.btn_remove):
            row.addWidget(b)
        lv.addLayout(row)
        split.addWidget(left)

        self.tabs = QTabWidget()
        self.tabs.addTab(self._build_extract_tab(), "추출")
        self.tabs.addTab(self._build_gallery_tab(), "결과 보기")
        self.tabs.currentChanged.connect(lambda i: i == 1 and self._refresh_gallery())
        split.addWidget(self.tabs)
        split.setSizes([320, 860])

    def _build_extract_tab(self) -> QWidget:
        w = QWidget()
        v = QVBoxLayout(w)

        info = QGroupBox("게임 정보")
        f = QFormLayout(info)
        self.lbl_path = QLabel("-")
        self.lbl_path.setTextInteractionFlags(Qt.TextSelectableByMouse)
        self.lbl_path.setWordWrap(True)
        self.lbl_engine = QLabel("-")
        self.lbl_notes = QLabel("")
        self.lbl_notes.setWordWrap(True)
        self.lbl_notes.setStyleSheet("color:#a05a00")
        f.addRow("경로", self.lbl_path)
        f.addRow("엔진", self.lbl_engine)
        f.addRow("", self.lbl_notes)
        btn_redetect = QPushButton("엔진 다시 판별")
        btn_redetect.clicked.connect(self._redetect)
        f.addRow("", btn_redetect)
        v.addWidget(info)
        for box in (info,):
            box.setSizePolicy(QSizePolicy.Preferred, QSizePolicy.Maximum)

        self.ue_box = QGroupBox("Unreal 옵션")
        uf = QFormLayout(self.ue_box)
        self.cmb_ue = QComboBox()
        for name in UE_VERSIONS:
            label = "자동 (감지한 버전 사용)" if name == "auto" else name.replace("GAME_UE", "UE ").replace("_", ".", 1).replace("_", ".")
            self.cmb_ue.addItem(label, name)
        self.cmb_ue.currentIndexChanged.connect(self._save_game_options)
        uf.addRow("엔진 버전", self.cmb_ue)
        um = QHBoxLayout()
        self.ed_usmap = QLineEdit()
        self.ed_usmap.setPlaceholderText("UE5 게임 일부는 .usmap 매핑 파일이 있어야 텍스처를 읽을 수 있습니다 (선택)")
        self.ed_usmap.editingFinished.connect(self._save_game_options)
        bu = QPushButton("찾기")
        bu.clicked.connect(self._pick_usmap)
        um.addWidget(self.ed_usmap, 1)
        um.addWidget(bu)
        uf.addRow("매핑 파일", um)
        om = QHBoxLayout()
        self.ed_oodle = QLineEdit()
        self.ed_oodle.setPlaceholderText("Oodle 압축 게임에서 읽기 실패가 많을 때만 oo2core_*.dll 지정 (선택)")
        self.ed_oodle.editingFinished.connect(self._save_game_options)
        bo2 = QPushButton("찾기")
        bo2.clicked.connect(self._pick_oodle)
        om.addWidget(self.ed_oodle, 1)
        om.addWidget(bo2)
        uf.addRow("Oodle 파일", om)
        self.cmb_mesh = QComboBox()
        self.cmb_mesh.addItem("glTF 2.0 — Blender 등에서 바로 열림", "gltf")
        self.cmb_mesh.addItem("ActorX (.psk/.psa)", "psk")
        self.cmb_mesh.setCurrentIndex(max(0, self.cmb_mesh.findData(self.reg.settings.mesh_format)))
        uf.addRow("3D 모델 형식", self.cmb_mesh)
        v.addWidget(self.ue_box)
        self.ue_box.setSizePolicy(QSizePolicy.Preferred, QSizePolicy.Maximum)

        opts = QGroupBox("추출 설정")
        g = QGridLayout(opts)
        g.addWidget(QLabel("저장 폴더"), 0, 0)
        self.ed_out = QLineEdit(self.reg.settings.output_root)
        g.addWidget(self.ed_out, 0, 1, 1, 3)
        bo = QPushButton("변경")
        bo.clicked.connect(self._pick_out)
        g.addWidget(bo, 0, 4)
        self.type_checks: dict[str, QCheckBox] = {}
        for i, (key, label) in enumerate(TYPE_LABELS):
            cb = QCheckBox(label)
            cb.setChecked(key in self.reg.settings.types)
            self.type_checks[key] = cb
            g.addWidget(cb, 1 + i // 3, 1 + i % 3)
        g.addWidget(QLabel("종류"), 1, 0)
        v.addWidget(opts)
        opts.setSizePolicy(QSizePolicy.Preferred, QSizePolicy.Maximum)

        row = QHBoxLayout()
        self.btn_start = QPushButton("추출 시작")
        self.btn_start.setMinimumHeight(36)
        self.btn_start.clicked.connect(self._start)
        self.btn_cancel = QPushButton("취소")
        self.btn_cancel.setEnabled(False)
        self.btn_cancel.clicked.connect(self._cancel)
        self.btn_open = QPushButton("결과 폴더 열기")
        self.btn_open.clicked.connect(self._open_out)
        row.addWidget(self.btn_start, 2)
        row.addWidget(self.btn_cancel)
        row.addWidget(self.btn_open)
        v.addLayout(row)

        self.progress = QProgressBar()
        self.progress.setFormat("%v / %m")
        v.addWidget(self.progress)
        self.lbl_status = QLabel("게임을 등록하고 선택하세요.")
        self.lbl_status.setWordWrap(True)
        v.addWidget(self.lbl_status)
        self.log = QPlainTextEdit()
        self.log.setReadOnly(True)
        self.log.setMaximumBlockCount(5000)
        v.addWidget(self.log, 1)
        return w

    def _build_gallery_tab(self) -> QWidget:
        w = QWidget()
        v = QVBoxLayout(w)
        row = QHBoxLayout()
        self.cmb_cat = QComboBox()
        self.cmb_cat.currentIndexChanged.connect(self._refresh_gallery)
        self.ed_filter = QLineEdit()
        self.ed_filter.setPlaceholderText("파일 이름 검색")
        self.ed_filter.textChanged.connect(self._refresh_gallery)
        self.lbl_gallery = QLabel("")
        row.addWidget(QLabel("분류"))
        row.addWidget(self.cmb_cat)
        row.addWidget(self.ed_filter, 1)
        row.addWidget(self.lbl_gallery)
        v.addLayout(row)
        self.gallery = QListWidget()
        self.gallery.setViewMode(QListWidget.IconMode)
        self.gallery.setIconSize(QSize(THUMB, THUMB))
        self.gallery.setGridSize(QSize(THUMB + 30, THUMB + 40))
        self.gallery.setResizeMode(QListWidget.Adjust)
        self.gallery.setMovement(QListWidget.Static)
        self.gallery.setUniformItemSizes(True)
        self.gallery.setWordWrap(True)
        self.gallery.setSelectionMode(QAbstractItemView.ExtendedSelection)
        self.gallery.itemDoubleClicked.connect(
            lambda it: QDesktopServices.openUrl(QUrl.fromLocalFile(it.data(Qt.UserRole))))
        v.addWidget(self.gallery, 1)
        v.addWidget(QLabel("더블클릭하면 기본 프로그램으로 엽니다. 목록은 최대 5,000개까지 표시합니다."))
        return w

    # ------------------------------------------------------------ 게임 등록
    def _reload_games(self, select_id: str | None = None) -> None:
        self.game_list.clear()
        for g in self.reg.games:
            it = QListWidgetItem(f"{g.name}\n  {self._engine_label(g)}")
            it.setData(Qt.UserRole, g.id)
            self.game_list.addItem(it)
            if g.id == select_id:
                self.game_list.setCurrentItem(it)
        if select_id is None and self.game_list.count():
            self.game_list.setCurrentRow(0)
        self._on_select()

    @staticmethod
    def _engine_label(g: GameEntry) -> str:
        if g.engine == "pending":
            return "판별 중..."
        return GameInfo(g.path, g.engine, g.version).engine_label

    def current_game(self) -> GameEntry | None:
        it = self.game_list.currentItem()
        return self.reg.get(it.data(Qt.UserRole)) if it else None

    def _add_folder(self) -> None:
        d = QFileDialog.getExistingDirectory(self, "게임 설치 폴더 선택")
        if d:
            self.register_path(d)

    def _add_file(self) -> None:
        f, _ = QFileDialog.getOpenFileName(
            self, "게임 파일 선택", "",
            "게임 패키지 (*.apk *.xapk *.apks *.ipa *.zip *.obb *.pak *.utoc *.unity3d *.bundle *.ab *.assets);;모든 파일 (*)")
        if f:
            self.register_path(f)

    def register_path(self, path: str) -> None:
        path = os.path.normpath(path)
        if any(os.path.normcase(g.path) == os.path.normcase(path) for g in self.reg.games):
            QMessageBox.information(self, "이미 등록됨", "이미 등록한 경로입니다.")
            return
        name = Path(path).stem if Path(path).is_file() else Path(path).name
        g = self.reg.add(GameEntry(name=name or path, path=path, engine="pending"))
        self._reload_games(g.id)
        self._run_detect(g)

    def _run_detect(self, g: GameEntry) -> None:
        g.engine = "pending"
        self._reload_games(g.id)
        th = QThread(self)
        worker = DetectWorker(g.id, g.path)
        worker.moveToThread(th)
        th.started.connect(worker.run)
        worker.finished.connect(self.detected)  # 시그널→시그널: 메인 스레드에서 처리됨
        worker.finished.connect(th.quit)
        th.finished.connect(self._cleanup_threads)
        th._worker = worker  # 참조 유지
        self._threads.append(th)
        th.start()

    def _cleanup_threads(self) -> None:
        self._threads = [t for t in self._threads if t.isRunning()]

    def _detected(self, game_id: str, info: GameInfo) -> None:
        g = self.reg.get(game_id)
        if not g:
            return
        g.engine, g.version, g.notes = info.engine, info.version, info.notes
        self.reg.save()
        self._reload_games(game_id)
        if info.engine == "unknown":
            QMessageBox.warning(
                self, "엔진을 찾지 못함",
                "Unity나 Unreal 게임으로 보이지 않습니다.\n게임 설치 폴더(실행 파일이 있는 폴더)나 APK를 등록했는지 확인하세요.")

    def _redetect(self) -> None:
        g = self.current_game()
        if g:
            self._run_detect(g)

    def _remove_game(self) -> None:
        g = self.current_game()
        if g and QMessageBox.question(self, "삭제", f"'{g.name}'을(를) 목록에서 뺄까요?\n(게임 파일과 추출 결과는 지우지 않습니다)") == QMessageBox.Yes:
            self.reg.remove(g.id)
            self._reload_games()

    def dragEnterEvent(self, e):  # noqa: N802
        if e.mimeData().hasUrls():
            e.acceptProposedAction()

    def dropEvent(self, e):  # noqa: N802
        for url in e.mimeData().urls():
            if url.isLocalFile():
                self.register_path(url.toLocalFile())

    # ------------------------------------------------------------ 선택/옵션
    def _on_select(self, *_):
        g = self.current_game()
        has = g is not None
        self.btn_start.setEnabled(has and self.proc is None)
        self.btn_remove.setEnabled(has)
        if not g:
            self.lbl_path.setText("-")
            self.lbl_engine.setText("-")
            self.lbl_notes.setText("")
            self.ue_box.setVisible(False)
            return
        self.lbl_path.setText(g.path)
        if self.proc is None:
            self.log.clear()
            self.progress.setRange(0, 1)
            self.progress.setValue(0)
            out = self.out_dir(g)
            self.lbl_status.setText(f"저장 위치: {out}" + ("  (이전 추출 결과 있음)" if out.exists() else ""))
        self.lbl_engine.setText(self._engine_label(g))
        self.lbl_notes.setText("\n".join(n for n in g.notes if n != "iostore"))
        self.ue_box.setVisible(g.engine == "unreal")
        self.cmb_ue.blockSignals(True)
        self.cmb_ue.setCurrentIndex(max(0, self.cmb_ue.findData(g.ue_version_override or "auto")))
        self.cmb_ue.blockSignals(False)
        self.ed_usmap.setText(g.usmap or "")
        self.ed_oodle.setText(g.oodle or "")
        self._fill_categories()

    def _save_game_options(self) -> None:
        g = self.current_game()
        if not g:
            return
        v = self.cmb_ue.currentData()
        g.ue_version_override = None if v == "auto" else v
        g.usmap = self.ed_usmap.text().strip() or None
        g.oodle = self.ed_oodle.text().strip() or None
        self.reg.save()

    def _pick_usmap(self) -> None:
        f, _ = QFileDialog.getOpenFileName(self, "매핑 파일 선택", "", "Usmap (*.usmap);;모든 파일 (*)")
        if f:
            self.ed_usmap.setText(f)
            self._save_game_options()

    def _pick_oodle(self) -> None:
        f, _ = QFileDialog.getOpenFileName(self, "Oodle 라이브러리 선택", "", "Oodle (oo2core*);;모든 파일 (*)")
        if f:
            self.ed_oodle.setText(f)
            self._save_game_options()

    def _pick_out(self) -> None:
        d = QFileDialog.getExistingDirectory(self, "저장 폴더 선택", self.ed_out.text())
        if d:
            self.ed_out.setText(d)

    def out_dir(self, g: GameEntry) -> Path:
        return Path(self.ed_out.text().strip() or self.reg.settings.output_root) / safe_dir_name(g.name)

    def _open_out(self) -> None:
        g = self.current_game()
        if not g:
            return
        d = self.out_dir(g)
        if not d.exists():
            QMessageBox.information(self, "결과 없음", "아직 추출한 결과가 없습니다.")
            return
        QDesktopServices.openUrl(QUrl.fromLocalFile(str(d)))

    # ------------------------------------------------------------ 추출
    def _start(self) -> None:
        g = self.current_game()
        if not g or self.proc:
            return
        types = [k for k, cb in self.type_checks.items() if cb.isChecked()]
        if not types:
            QMessageBox.warning(self, "종류 선택", "추출할 종류를 하나 이상 고르세요.")
            return
        s = self.reg.settings
        s.output_root, s.types, s.mesh_format = self.ed_out.text().strip(), types, self.cmb_mesh.currentData()
        self.reg.save()
        out = self.out_dir(g)

        if g.engine == "unity":
            cmd = unity_command(g, out, types)
        elif g.engine == "unreal":
            cmd = unreal_command(g, out, types, s.mesh_format)
            if cmd is None:
                QMessageBox.critical(self, "Unreal 헬퍼 없음",
                                     "Unreal 추출 헬퍼(ue_helper)를 찾지 못했습니다.\nREADME의 빌드 방법을 확인하세요.")
                return
        elif g.engine == "pending":
            QMessageBox.information(self, "판별 중", "엔진을 판별하는 중입니다. 잠시 후 다시 시도하세요.")
            return
        else:
            QMessageBox.warning(self, "지원하지 않음", "Unity/Unreal 게임으로 판별되지 않아 추출할 수 없습니다.")
            return

        out.mkdir(parents=True, exist_ok=True)
        self.log.clear()
        self._append(f"▶ {g.name} → {out}")
        self.progress.setRange(0, 0)
        self.lbl_status.setText("준비 중...")
        self._done_msg = None
        self.proc = QProcess(self)
        env = worker_env()
        from PySide6.QtCore import QProcessEnvironment

        penv = QProcessEnvironment()
        for k, val in env.items():
            penv.insert(k, val)
        self.proc.setProcessEnvironment(penv)
        self.proc.setProcessChannelMode(QProcess.SeparateChannels)
        self.proc.readyReadStandardOutput.connect(self._read_stdout)
        self.proc.readyReadStandardError.connect(self._read_stderr)
        self.proc.finished.connect(self._finished)
        self.proc.errorOccurred.connect(lambda e: self._append(f"실행 오류: {e}", "error"))
        self.btn_start.setEnabled(False)
        self.btn_cancel.setEnabled(True)
        self._buf = b""
        self.proc.start(cmd[0], cmd[1:])

    def _cancel(self) -> None:
        if self.proc:
            self._append("취소 요청...", "warn")
            self.proc.kill()

    def _read_stdout(self) -> None:
        self._buf += bytes(self.proc.readAllStandardOutput())
        *lines, self._buf = self._buf.split(b"\n")
        for raw in lines:
            text = raw.decode("utf-8", "replace")
            msg = protocol.parse(text)
            if msg is None:
                if text.strip():
                    self._append(text.strip())
                continue
            self.handle_message(msg)

    def _read_stderr(self) -> None:
        text = bytes(self.proc.readAllStandardError()).decode("utf-8", "replace").strip()
        # 라이브러리의 상세 로그는 많아서 경고 이상만 보여줍니다.
        for line in text.splitlines():
            if re.search(r"\b(ERR|FTL|Error|Exception|Traceback)\b", line):
                self._append(line, "warn")

    def handle_message(self, msg: dict) -> None:
        t = msg.get("type")
        if t == "log":
            self._append(msg.get("msg", ""), msg.get("level", "info"))
        elif t == "progress":
            total = int(msg.get("total") or 0)
            self.progress.setRange(0, max(total, 1))
            self.progress.setValue(int(msg.get("done") or 0))
            cur = msg.get("current") or ""
            if cur:
                self.lbl_status.setText(f"처리 중: {cur}")
        elif t == "done":
            self._done_msg = msg

    def _append(self, text: str, level: str = "info") -> None:
        prefix = {"warn": "⚠ ", "error": "✖ "}.get(level, "")
        self.log.appendPlainText(prefix + text)

    def _finished(self, code: int, _status) -> None:
        msg = getattr(self, "_done_msg", None)
        self.proc = None
        self.btn_cancel.setEnabled(False)
        self.btn_start.setEnabled(self.current_game() is not None)
        self.progress.setRange(0, 1)
        self.progress.setValue(1 if msg and msg.get("ok") else 0)
        if not msg:
            self.lbl_status.setText(f"중단되었습니다 (종료 코드 {code}).")
            return
        counts = msg.get("counts") or {}
        parts = [f"{COUNT_LABELS.get(k, k)} {v:,}개" for k, v in counts.items() if v]
        summary = ", ".join(parts) if parts else "추출된 리소스 없음"
        extra = []
        if msg.get("failed"):
            extra.append(f"실패 {msg['failed']:,}개")
        if msg.get("skipped_encrypted"):
            extra.append(f"암호화로 건너뜀 {msg['skipped_encrypted']:,}개")
        status = ("완료: " if msg.get("ok") else "오류로 중단: ") + summary + (f" ({', '.join(extra)})" if extra else "")
        self.lbl_status.setText(status)
        self._append("■ " + status)
        self._fill_categories()

    # ------------------------------------------------------------ 결과 보기
    def _fill_categories(self) -> None:
        g = self.current_game()
        self.cmb_cat.blockSignals(True)
        prev = self.cmb_cat.currentText()
        self.cmb_cat.clear()
        if g and self.out_dir(g).exists():
            for d in sorted(p for p in self.out_dir(g).iterdir() if p.is_dir()):
                self.cmb_cat.addItem(d.name)
        idx = self.cmb_cat.findText(prev)
        self.cmb_cat.setCurrentIndex(idx if idx >= 0 else 0)
        self.cmb_cat.blockSignals(False)
        if self.tabs.currentIndex() == 1:
            self._refresh_gallery()

    def _refresh_gallery(self) -> None:
        self.gallery.clear()
        self._thumb_queue = []
        g = self.current_game()
        cat = self.cmb_cat.currentText()
        if not g or not cat:
            self.lbl_gallery.setText("")
            return
        root = self.out_dir(g) / cat
        needle = self.ed_filter.text().strip().lower()
        files = []
        for dirpath, _, names in os.walk(root):
            for n in names:
                if needle and needle not in n.lower():
                    continue
                files.append(Path(dirpath) / n)
                if len(files) >= 5000:
                    break
        files.sort()
        style = self.style()
        file_icon = style.standardIcon(style.StandardPixmap.SP_FileIcon)
        for f in files:
            it = QListWidgetItem(file_icon, f.name)
            it.setData(Qt.UserRole, str(f))
            it.setToolTip(str(f.relative_to(root)))
            self.gallery.addItem(it)
        self._thumb_queue = [i for i in range(self.gallery.count())
                             if Path(self.gallery.item(i).data(Qt.UserRole)).suffix.lower() in IMAGE_EXTS]
        self.lbl_gallery.setText(f"{len(files):,}개")
        self._thumb_timer.start()

    def _load_thumbs(self) -> None:
        for _ in range(24):  # 한 번에 조금씩 불러서 UI가 멈추지 않게
            if not self._thumb_queue:
                self._thumb_timer.stop()
                return
            i = self._thumb_queue.pop(0)
            it = self.gallery.item(i)
            if it is None:
                continue
            pm = QPixmap(it.data(Qt.UserRole))
            if not pm.isNull():
                it.setIcon(QIcon(pm.scaled(THUMB, THUMB, Qt.KeepAspectRatio, Qt.SmoothTransformation)))

    # ------------------------------------------------------------
    def closeEvent(self, e):  # noqa: N802
        if self.proc:
            if QMessageBox.question(self, "추출 중", "추출이 진행 중입니다. 중단하고 닫을까요?") != QMessageBox.Yes:
                e.ignore()
                return
            self.proc.kill()
            self.proc.waitForFinished(3000)
        for th in list(self._threads):
            th.quit()
            th.wait(3000)
        super().closeEvent(e)


def show_notice(parent, reg: Registry) -> bool:
    if reg.settings.accepted_notice:
        return True
    box = QMessageBox(parent)
    box.setWindowTitle("사용 전 안내")
    box.setTextFormat(Qt.RichText)
    box.setText(NOTICE)
    box.setStandardButtons(QMessageBox.Ok | QMessageBox.Cancel)
    box.button(QMessageBox.Ok).setText("이해했습니다")
    box.button(QMessageBox.Cancel).setText("닫기")
    if box.exec() != QMessageBox.Ok:
        return False
    reg.settings.accepted_notice = True
    reg.save()
    return True


def run_gui() -> int:
    app = QApplication(sys.argv)
    app.setApplicationName("GameAssetExtractor")
    reg = Registry()
    if not show_notice(None, reg):
        return 0
    win = MainWindow(reg)
    win.show()
    if find_ue_helper() is None:
        win._append("참고: Unreal 추출 헬퍼를 찾지 못했습니다. Unity 게임만 추출할 수 있습니다.", "warn")
    return app.exec()
