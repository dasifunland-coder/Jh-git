"""데스크톱 GUI (PySide6)."""

from __future__ import annotations

import os
import re
import sys
from pathlib import Path

from PySide6.QtCore import QObject, QProcess, QProcessEnvironment, QRectF, QSize, Qt, QThread, QTimer, QUrl, Signal
from PySide6.QtGui import (
    QBrush, QColor, QDesktopServices, QFont, QIcon, QLinearGradient, QPainter, QPainterPath, QPixmap,
)
from PySide6.QtWidgets import (
    QAbstractItemView, QApplication, QComboBox, QDialog, QFileDialog, QFrame, QGridLayout, QHBoxLayout, QLabel, QLineEdit,
    QListWidget, QListWidgetItem, QMainWindow, QMessageBox, QPlainTextEdit, QProgressBar, QPushButton, QScrollArea,
    QSizePolicy, QStackedWidget, QTabWidget, QVBoxLayout, QWidget,
)

from . import __version__, protocol, theme
from .detect import GameInfo, detect
from .registry import GameEntry, Registry
from .runner import app_root, find_ue_helper, unity_command, unreal_command, worker_env

TYPE_LABELS = [
    ("texture", "텍스처", ""),
    ("sprite", "스프라이트", "Unity"),
    ("audio", "오디오 · 효과음", ""),
    ("mesh", "3D 모델", ""),
    ("animation", "애니메이션", ""),
    ("fx", "이펙트 · 머티리얼", "JSON"),
    ("spine2d", "Spine · Live2D", "2D 애니메이션"),
    ("font", "폰트", "Unity"),
    ("video", "영상", "Unity"),
    ("loose", "원본 파일", "png·ogg·bk2·wem"),
]
COUNT_LABELS = {"texture": "텍스처", "sprite": "스프라이트", "audio": "오디오", "mesh": "3D 모델",
                "font": "폰트", "video": "영상", "loose": "원본 파일",
                "animation": "애니메이션", "material": "머티리얼", "fx": "이펙트",
                "spine": "Spine", "live2d": "Live2D"}
UE_VERSIONS = ["auto"] + [f"GAME_UE4_{i}" for i in range(0, 28)] + [f"GAME_UE5_{i}" for i in range(0, 10)] + [
    "GAME_UE4_LATEST", "GAME_UE5_LATEST"]
IMAGE_EXTS = {".png", ".jpg", ".jpeg", ".bmp", ".tga", ".webp"}
THUMB = 120

NOTICE = (
    "이 프로그램은 <b>본인이 정당하게 보유한 게임</b>의 리소스를 개인 학습·분석·모딩 목적으로 살펴보기 위한 도구입니다.<br><br>"
    "• 추출한 리소스의 저작권은 각 게임사에 있습니다. <b>재배포하거나 다른 프로젝트에 사용하면 저작권 침해</b>입니다.<br>"
    "• 암호화된 리소스는 풀지 않고 건너뜁니다.<br>"
    "• 게임 파일은 읽기만 하며 수정하지 않습니다. 온라인 게임은 게임을 끈 상태에서 사용하세요.<br>"
    "• 회사 업무용 게임 클라이언트는 사용하지 마세요."
)


def safe_dir_name(name: str) -> str:
    return re.sub(r'[<>:"/\\|?*\x00-\x1f]', "_", name).strip(". ") or "game"


def logo_icon(size: int = 64) -> QIcon:
    """보라→파랑 그라디언트 둥근 사각형 앱 아이콘."""
    pm = QPixmap(size, size)
    pm.fill(Qt.transparent)
    p = QPainter(pm)
    p.setRenderHint(QPainter.Antialiasing)
    g = QLinearGradient(0, 0, size, size)
    g.setColorAt(0, QColor("#8b5cf6"))
    g.setColorAt(1, QColor("#3b82f6"))
    path = QPainterPath()
    path.addRoundedRect(QRectF(0, 0, size, size), size * 0.24, size * 0.24)
    p.fillPath(path, QBrush(g))
    p.setPen(QColor("white"))
    f = QFont()
    f.setBold(True)
    f.setPixelSize(int(size * 0.5))
    p.setFont(f)
    p.drawText(pm.rect(), Qt.AlignCenter, "A")
    p.end()
    return QIcon(pm)


def label(text: str = "", name: str | None = None, wrap: bool = False) -> QLabel:
    lb = QLabel(text)
    if name:
        lb.setObjectName(name)
    lb.setWordWrap(wrap)
    return lb


def button(text: str, name: str | None = None, slot=None, tip: str | None = None) -> QPushButton:
    b = QPushButton(text)
    if name:
        b.setObjectName(name)
    b.setCursor(Qt.PointingHandCursor)
    if slot:
        b.clicked.connect(slot)
    if tip:
        b.setToolTip(tip)
    return b


def card(title: str | None = None, desc: str | None = None, right: QWidget | None = None) -> tuple[QFrame, QVBoxLayout]:
    f = QFrame()
    f.setObjectName("card")
    v = QVBoxLayout(f)
    v.setContentsMargins(20, 18, 20, 20)
    v.setSpacing(12)
    if title:
        head = QHBoxLayout()
        tv = QVBoxLayout()
        tv.setSpacing(2)
        tv.addWidget(label(title, "cardTitle"))
        if desc:
            tv.addWidget(label(desc, "cardDesc", wrap=True))
        head.addLayout(tv, 1)
        if right:
            head.addWidget(right, 0, Qt.AlignTop)
        v.addLayout(head)
    return f, v


class GameItem(QWidget):
    """사이드바 목록의 게임 카드."""

    def __init__(self, g: GameEntry, dark: bool):
        super().__init__()
        self.setAttribute(Qt.WA_TranslucentBackground)
        h = QHBoxLayout(self)
        h.setContentsMargins(12, 10, 12, 10)
        h.setSpacing(10)
        v = QVBoxLayout()
        v.setSpacing(3)
        name = label(g.name, "gameName")
        v.addWidget(name)
        path = label("", "gamePath")
        path.setText(path.fontMetrics().elidedText(g.path, Qt.ElideMiddle, 170))
        v.addWidget(path)
        h.addLayout(v, 1)
        badge = label(MainWindow.engine_badge_text(g))
        badge.setStyleSheet(theme.badge_style(g.engine, dark))
        h.addWidget(badge, 0, Qt.AlignVCenter)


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
        self.dark = registry.settings.dark_mode
        self.proc: QProcess | None = None
        self._buf = b""
        self._done_msg: dict | None = None
        self._threads: list[QThread] = []
        self._thumb_queue: list[int] = []
        self.setWindowTitle("Asset Extractor — 게임 아트 리소스 추출기")
        self.setWindowIcon(logo_icon())
        self.resize(1280, 820)
        self.setMinimumSize(980, 640)
        self.setAcceptDrops(True)
        self._thumb_timer = QTimer(self, interval=0)
        self._thumb_timer.timeout.connect(self._load_thumbs)
        self._build()
        self.apply_theme(self.dark)
        self._reload_games()

    # ------------------------------------------------------------ 테마
    def apply_theme(self, dark: bool) -> None:
        self.dark = dark
        app = QApplication.instance()
        app.setPalette(theme.palette(theme.DARK if dark else theme.LIGHT))
        app.setStyleSheet(theme.stylesheet(dark))
        self.btn_theme.setText("라이트 모드" if dark else "다크 모드")
        if self.reg.settings.dark_mode != dark:
            self.reg.settings.dark_mode = dark
            self.reg.save()
        sel = self.current_game()
        self._reload_games(sel.id if sel else None)

    # ------------------------------------------------------------ UI
    def _build(self) -> None:
        root = QWidget()
        h = QHBoxLayout(root)
        h.setContentsMargins(0, 0, 0, 0)
        h.setSpacing(0)
        self.setCentralWidget(root)
        h.addWidget(self._build_sidebar())

        content = QWidget()
        content.setObjectName("content")
        self.stack = QStackedWidget()
        cv = QVBoxLayout(content)
        cv.setContentsMargins(0, 0, 0, 0)
        cv.addWidget(self.stack)
        self.stack.addWidget(self._build_empty())
        self.stack.addWidget(self._build_main())
        h.addWidget(content, 1)

    def _build_sidebar(self) -> QWidget:
        side = QFrame()
        side.setObjectName("sidebar")
        side.setFixedWidth(300)
        v = QVBoxLayout(side)
        v.setContentsMargins(18, 20, 18, 16)
        v.setSpacing(14)

        brand = QHBoxLayout()
        brand.setSpacing(12)
        logo = label("A", "logo")
        logo.setFixedSize(38, 38)
        logo.setAlignment(Qt.AlignCenter)
        brand.addWidget(logo)
        bt = QVBoxLayout()
        bt.setSpacing(0)
        bt.addWidget(label("Asset Extractor", "brandTitle"))
        bt.addWidget(label("Unity · Unreal 리소스 추출", "brandSub"))
        brand.addLayout(bt, 1)
        v.addLayout(brand)
        v.addSpacing(6)

        row = QHBoxLayout()
        row.addWidget(label("라이브러리", "sectionLabel"))
        row.addStretch(1)
        self.lbl_count = label("", "muted")
        row.addWidget(self.lbl_count)
        v.addLayout(row)

        self.game_list = QListWidget()
        self.game_list.setObjectName("gameList")
        self.game_list.setVerticalScrollMode(QAbstractItemView.ScrollPerPixel)
        self.game_list.currentItemChanged.connect(self._on_select)
        v.addWidget(self.game_list, 1)

        self.drop_hint = label("폴더나 APK·pak 파일을\n여기로 끌어다 놓으세요", "dropHint")
        self.drop_hint.setAlignment(Qt.AlignCenter)
        v.addWidget(self.drop_hint)

        add = QHBoxLayout()
        add.addWidget(button("+ 폴더", "addBtn", self._add_folder, "게임 설치 폴더 등록"))
        add.addWidget(button("+ 파일", "addBtn", self._add_file, "APK, XAPK, IPA, ZIP, 번들, .pak 등"))
        v.addLayout(add)

        foot = QHBoxLayout()
        self.btn_theme = button("라이트 모드", "ghost", lambda: self.apply_theme(not self.dark))
        foot.addWidget(self.btn_theme)
        foot.addWidget(button("라이선스", "ghost", self._show_licenses, "오픈소스 라이선스 고지"))
        foot.addStretch(1)
        foot.addWidget(label(f"v{__version__}", "muted"))
        v.addLayout(foot)
        return side

    def _build_empty(self) -> QWidget:
        w = QWidget()
        v = QVBoxLayout(w)
        v.addStretch(1)
        icon = label("+", "emptyIcon")
        icon.setFixedSize(56, 56)
        icon.setAlignment(Qt.AlignCenter)
        v.addWidget(icon, 0, Qt.AlignHCenter)
        v.addSpacing(10)
        t = label("게임을 추가해서 시작하세요", "emptyTitle")
        t.setAlignment(Qt.AlignCenter)
        v.addWidget(t)
        d = label("게임 설치 폴더나 APK·IPA·pak 파일을 등록하면 엔진과 버전을 자동으로 판별합니다.\n"
                  "창에 끌어다 놓아도 됩니다.", "muted")
        d.setAlignment(Qt.AlignCenter)
        v.addWidget(d)
        v.addSpacing(14)
        row = QHBoxLayout()
        row.addStretch(1)
        row.addWidget(button("폴더 선택", "primary", self._add_folder))
        row.addWidget(button("파일 선택", None, self._add_file))
        row.addStretch(1)
        v.addLayout(row)
        v.addStretch(2)
        return w

    def _build_main(self) -> QWidget:
        w = QWidget()
        v = QVBoxLayout(w)
        v.setContentsMargins(32, 26, 32, 24)
        v.setSpacing(14)

        head = QHBoxLayout()
        head.setSpacing(12)
        tv = QVBoxLayout()
        tv.setSpacing(4)
        tr = QHBoxLayout()
        tr.setSpacing(10)
        self.lbl_title = label("", "gameTitle")
        tr.addWidget(self.lbl_title)
        self.lbl_engine = label("")
        tr.addWidget(self.lbl_engine, 0, Qt.AlignVCenter)
        tr.addStretch(1)
        tv.addLayout(tr)
        self.lbl_path = label("", "pathLabel")
        self.lbl_path.setTextInteractionFlags(Qt.TextSelectableByMouse)
        tv.addWidget(self.lbl_path)
        head.addLayout(tv, 1)
        head.addWidget(button("다시 판별", "ghost", self._redetect), 0, Qt.AlignTop)
        self.btn_remove = button("목록에서 삭제", "danger", self._remove_game)
        head.addWidget(self.btn_remove, 0, Qt.AlignTop)
        v.addLayout(head)

        self.lbl_notes = label("", "banner", wrap=True)
        v.addWidget(self.lbl_notes)

        self.tabs = QTabWidget()
        self.tabs.setDocumentMode(True)
        self.tabs.addTab(self._build_extract_tab(), "추출")
        self.tabs.addTab(self._build_gallery_tab(), "결과 보기")
        self.tabs.currentChanged.connect(lambda i: i == 1 and self._refresh_gallery())
        v.addWidget(self.tabs, 1)
        return w

    def _build_extract_tab(self) -> QWidget:
        w = QWidget()
        outer = QVBoxLayout(w)
        outer.setContentsMargins(0, 12, 0, 0)
        outer.setSpacing(12)

        scroll = QScrollArea()
        scroll.setWidgetResizable(True)
        scroll.setFrameShape(QFrame.NoFrame)
        inner = QWidget()
        v = QVBoxLayout(inner)
        v.setContentsMargins(0, 0, 6, 0)
        v.setSpacing(12)
        scroll.setWidget(inner)
        outer.addWidget(scroll, 1)

        # 종류 선택
        toggle_all = button("전체 선택", "ghost", self._toggle_all_types)
        c, cv = card("추출할 리소스", "필요한 것만 고르면 더 빨리 끝납니다.", toggle_all)
        grid = QGridLayout()
        grid.setHorizontalSpacing(8)
        grid.setVerticalSpacing(8)
        self.type_checks: dict[str, QPushButton] = {}
        for i, (key, text, hint) in enumerate(TYPE_LABELS):
            base = f"{text}" + (f"   ·  {hint}" if hint else "")
            chip = button(base, "chip")
            chip.setCheckable(True)
            # 선택 상태를 색뿐 아니라 체크 표시로도 보여줍니다
            chip.toggled.connect(lambda on, b=chip, t=base: b.setText(("✓  " if on else "    ") + t))
            chip.setChecked(key in self.reg.settings.types)
            chip.setText(("✓  " if chip.isChecked() else "    ") + base)
            chip.setSizePolicy(QSizePolicy.Expanding, QSizePolicy.Fixed)
            self.type_checks[key] = chip
            grid.addWidget(chip, i // 3, i % 3)
        cv.addLayout(grid)
        v.addWidget(c)

        # 저장 위치
        c, cv = card("저장 위치", "게임 이름으로 하위 폴더가 만들어지고, 종류별로 나뉘어 저장됩니다.")
        row = QHBoxLayout()
        self.ed_out = QLineEdit(self.reg.settings.output_root)
        self.ed_out.textChanged.connect(self._update_status_idle)
        row.addWidget(self.ed_out, 1)
        row.addWidget(button("변경", None, self._pick_out))
        cv.addLayout(row)
        modes = QHBoxLayout()
        modes.setSpacing(8)
        self.chk_resume = self._toggle_chip("이어서 받기 · 이미 받은 건 건너뜀", self.reg.settings.resume,
                                            "끄면 처음부터 다시 추출하고, 같은 이름의 파일은 덮어씁니다.")
        self.chk_dedup = self._toggle_chip("중복 파일 제거 · 내용이 같으면 한 번만 저장", self.reg.settings.dedup,
                                           "여러 번들에 같은 리소스가 들어 있을 때 한 번만 저장합니다.")
        modes.addWidget(self.chk_resume)
        modes.addWidget(self.chk_dedup)
        modes.addStretch(1)
        cv.addLayout(modes)
        v.addWidget(c)

        # Unreal 옵션
        self.ue_box, uv = card("Unreal 고급 옵션", "대부분은 자동으로 맞춰집니다. 읽기 실패가 많을 때만 바꾸세요.")
        form = QGridLayout()
        form.setHorizontalSpacing(14)
        form.setVerticalSpacing(10)
        form.setColumnStretch(1, 1)
        self.cmb_ue = QComboBox()
        for name in UE_VERSIONS:
            text = "자동 (감지한 버전)" if name == "auto" else name.replace("GAME_UE", "UE ").replace("_", ".", 1).replace("_", ".")
            self.cmb_ue.addItem(text, name)
        self.cmb_ue.currentIndexChanged.connect(self._save_game_options)
        self.cmb_mesh = QComboBox()
        self.cmb_mesh.addItem("glTF 2.0 · Blender 등에서 바로 열림", "gltf")
        self.cmb_mesh.addItem("ActorX (.psk/.psa)", "psk")
        self.cmb_mesh.setCurrentIndex(max(0, self.cmb_mesh.findData(self.reg.settings.mesh_format)))
        self.ed_usmap = QLineEdit()
        self.ed_usmap.setPlaceholderText("UE5 게임 일부는 .usmap 매핑 파일이 있어야 텍스처를 읽을 수 있습니다")
        self.ed_usmap.editingFinished.connect(self._save_game_options)
        self.ed_oodle = QLineEdit()
        self.ed_oodle.setPlaceholderText("Oodle 압축 게임에서 실패가 많을 때만 oo2core_*.dll 지정")
        self.ed_oodle.editingFinished.connect(self._save_game_options)
        rows = [
            ("엔진 버전", self.cmb_ue, None),
            ("3D 모델 형식", self.cmb_mesh, None),
            ("매핑 파일", self.ed_usmap, self._pick_usmap),
            ("Oodle 파일", self.ed_oodle, self._pick_oodle),
        ]
        for r, (text, widget, picker) in enumerate(rows):
            form.addWidget(label(text, "fieldLabel"), r, 0)
            form.addWidget(widget, r, 1)
            if picker:
                form.addWidget(button("찾기", None, picker), r, 2)
        uv.addLayout(form)
        v.addWidget(self.ue_box)

        # 로그
        c, cv = card("작업 로그")
        self.log = QPlainTextEdit()
        self.log.setObjectName("log")
        self.log.setReadOnly(True)
        self.log.setMaximumBlockCount(5000)
        self.log.setMinimumHeight(170)
        cv.addWidget(self.log)
        v.addWidget(c)
        v.addStretch(1)

        # 하단 액션 바
        bar, bv = card()
        bv.setContentsMargins(20, 16, 20, 16)
        top = QHBoxLayout()
        top.setSpacing(10)
        sv = QVBoxLayout()
        sv.setSpacing(8)
        self.lbl_status = label("", "statusLabel")
        self.lbl_status.setSizePolicy(QSizePolicy.Ignored, QSizePolicy.Preferred)
        sv.addWidget(self.lbl_status)
        self.progress = QProgressBar()
        self.progress.setTextVisible(False)
        sv.addWidget(self.progress)
        top.addLayout(sv, 1)
        top.addSpacing(10)
        self.btn_open = button("폴더 열기", None, self._open_out)
        self.btn_cancel = button("취소", "ghost", self._cancel)
        self.btn_cancel.setEnabled(False)
        self.btn_start = button("추출 시작", "primary", self._start)
        self.btn_start.setMinimumWidth(150)
        for b in (self.btn_open, self.btn_cancel, self.btn_start):
            top.addWidget(b, 0, Qt.AlignVCenter)
        bv.addLayout(top)
        self.stats_row = QHBoxLayout()
        self.stats_row.setSpacing(6)
        bv.addLayout(self.stats_row)
        outer.addWidget(bar)
        return w

    def _build_gallery_tab(self) -> QWidget:
        w = QWidget()
        v = QVBoxLayout(w)
        v.setContentsMargins(0, 14, 0, 0)
        v.setSpacing(12)
        row = QHBoxLayout()
        row.setSpacing(8)
        self.cmb_cat = QComboBox()
        self.cmb_cat.setMinimumWidth(170)
        self.cmb_cat.currentIndexChanged.connect(self._refresh_gallery)
        self.ed_filter = QLineEdit()
        self.ed_filter.setPlaceholderText("파일 이름으로 검색")
        self.ed_filter.setClearButtonEnabled(True)
        self.ed_filter.textChanged.connect(self._refresh_gallery)
        self.lbl_gallery = label("", "muted")
        row.addWidget(self.cmb_cat)
        row.addWidget(self.ed_filter, 1)
        row.addWidget(self.lbl_gallery)
        v.addLayout(row)
        self.gallery = QListWidget()
        self.gallery.setObjectName("gallery")
        self.gallery.setViewMode(QListWidget.IconMode)
        self.gallery.setIconSize(QSize(THUMB, THUMB))
        self.gallery.setGridSize(QSize(THUMB + 44, THUMB + 58))
        self.gallery.setResizeMode(QListWidget.Adjust)
        self.gallery.setMovement(QListWidget.Static)
        self.gallery.setUniformItemSizes(True)
        self.gallery.setWordWrap(True)
        self.gallery.setVerticalScrollMode(QAbstractItemView.ScrollPerPixel)
        self.gallery.setSelectionMode(QAbstractItemView.ExtendedSelection)
        self.gallery.itemDoubleClicked.connect(
            lambda it: QDesktopServices.openUrl(QUrl.fromLocalFile(it.data(Qt.UserRole))))
        v.addWidget(self.gallery, 1)
        v.addWidget(label("더블클릭하면 기본 프로그램으로 엽니다 · 최대 5,000개까지 표시", "muted"))
        return w

    # ------------------------------------------------------------ 게임 등록
    def _reload_games(self, select_id: str | None = None) -> None:
        self.game_list.blockSignals(True)
        self.game_list.clear()
        current = None
        for g in self.reg.games:
            it = QListWidgetItem()
            it.setData(Qt.UserRole, g.id)
            item_w = GameItem(g, self.dark)
            it.setSizeHint(QSize(0, item_w.sizeHint().height() + 4))
            self.game_list.addItem(it)
            self.game_list.setItemWidget(it, item_w)
            if g.id == select_id:
                current = it
        if current is None and self.game_list.count():
            current = self.game_list.item(0)
        if current is not None:
            self.game_list.setCurrentItem(current)
        self.game_list.blockSignals(False)
        self.lbl_count.setText(f"{len(self.reg.games)}개" if self.reg.games else "")
        self._on_select()

    @staticmethod
    def engine_badge_text(g: GameEntry) -> str:
        if g.engine == "pending":
            return "판별 중"
        if g.engine == "unknown":
            return "미지원"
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
        sel = self.current_game()
        self._reload_games(sel.id if sel else game_id)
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
        if g and QMessageBox.question(
                self, "삭제", f"'{g.name}'을(를) 목록에서 뺄까요?\n(게임 파일과 추출 결과는 지우지 않습니다)") == QMessageBox.Yes:
            self.reg.remove(g.id)
            self._reload_games()

    def _set_drop_active(self, active: bool) -> None:
        self.drop_hint.setProperty("active", "true" if active else "false")
        self.drop_hint.style().unpolish(self.drop_hint)
        self.drop_hint.style().polish(self.drop_hint)

    def dragEnterEvent(self, e):  # noqa: N802
        if e.mimeData().hasUrls():
            e.acceptProposedAction()
            self._set_drop_active(True)

    def dragLeaveEvent(self, e):  # noqa: N802
        self._set_drop_active(False)

    def dropEvent(self, e):  # noqa: N802
        self._set_drop_active(False)
        for url in e.mimeData().urls():
            if url.isLocalFile():
                self.register_path(url.toLocalFile())

    # ------------------------------------------------------------ 선택/옵션
    def _on_select(self, *_):
        g = self.current_game()
        self.stack.setCurrentIndex(1 if g else 0)
        if not g:
            return
        self.btn_start.setEnabled(self.proc is None)
        self.lbl_title.setText(g.name)
        self.lbl_engine.setText(self.engine_badge_text(g))
        self.lbl_engine.setStyleSheet(theme.badge_style(g.engine, self.dark))
        self.lbl_path.setText(g.path)
        notes = [n for n in g.notes if n != "iostore"]
        self.lbl_notes.setText("\n".join(notes))
        self.lbl_notes.setVisible(bool(notes))
        self.ue_box.setVisible(g.engine == "unreal")
        self.cmb_ue.blockSignals(True)
        self.cmb_ue.setCurrentIndex(max(0, self.cmb_ue.findData(g.ue_version_override or "auto")))
        self.cmb_ue.blockSignals(False)
        self.ed_usmap.setText(g.usmap or "")
        self.ed_oodle.setText(g.oodle or "")
        if self.proc is None:
            self.log.clear()
            self.progress.setRange(0, 1)
            self.progress.setValue(0)
            self._set_stats({})
            self._update_status_idle()
        self._fill_categories()

    def _update_status_idle(self, *_):
        g = self.current_game()
        if not g or self.proc is not None:
            return
        out = self.out_dir(g)
        self._set_status(f"저장 위치  {out}" + ("   ·   이전 추출 결과 있음" if out.exists() else ""))

    @staticmethod
    def _toggle_chip(text: str, checked: bool, tip: str) -> QPushButton:
        chip = button(text, "chip", tip=tip)
        chip.setCheckable(True)
        chip.toggled.connect(lambda on, b=chip, t=text: b.setText(("✓  " if on else "    ") + t))
        chip.setChecked(checked)
        chip.setText(("✓  " if checked else "    ") + text)
        return chip

    def _set_status(self, text: str) -> None:
        """상태 줄은 한 줄로 유지하고, 길면 가운데를 줄입니다(전체는 툴팁)."""
        width = max(200, self.lbl_status.width() or 500)
        self.lbl_status.setText(self.lbl_status.fontMetrics().elidedText(text, Qt.ElideMiddle, width))
        self.lbl_status.setToolTip(text)

    def _toggle_all_types(self) -> None:
        on = not all(c.isChecked() for c in self.type_checks.values())
        for c in self.type_checks.values():
            c.setChecked(on)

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
        s.resume, s.dedup = self.chk_resume.isChecked(), self.chk_dedup.isChecked()
        self.reg.save()
        out = self.out_dir(g)

        if g.engine == "unity":
            cmd = unity_command(g, out, types, s.resume, s.dedup)
        elif g.engine == "unreal":
            cmd = unreal_command(g, out, types, s.mesh_format, s.resume, s.dedup)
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
        self._set_stats({})
        self._append(f"▶ {g.name} → {out}")
        self.progress.setRange(0, 0)
        self.lbl_status.setText("준비 중...")
        self._done_msg = None
        self.proc = QProcess(self)
        penv = QProcessEnvironment()
        for k, val in worker_env().items():
            penv.insert(k, val)
        self.proc.setProcessEnvironment(penv)
        self.proc.setProcessChannelMode(QProcess.SeparateChannels)
        self.proc.readyReadStandardOutput.connect(self._read_stdout)
        self.proc.readyReadStandardError.connect(self._read_stderr)
        self.proc.finished.connect(self._finished)
        self.proc.errorOccurred.connect(lambda e: self._append(f"실행 오류: {e}", "error"))
        self.btn_start.setEnabled(False)
        self.btn_start.setText("추출 중...")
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
            done = int(msg.get("done") or 0)
            self.progress.setRange(0, max(total, 1))
            self.progress.setValue(done)
            cur = msg.get("current") or ""
            pct = f"{done * 100 // total}%  ·  " if total else ""
            if cur:
                self._set_status(f"{pct}{done:,} / {total:,}  ·  {cur}")
        elif t == "done":
            self._done_msg = msg

    def _append(self, text: str, level: str = "info") -> None:
        prefix = {"warn": "⚠ ", "error": "✖ "}.get(level, "")
        self.log.appendPlainText(prefix + text)

    def _set_stats(self, counts: dict, extra: dict | None = None) -> None:
        while self.stats_row.count():
            item = self.stats_row.takeAt(0)
            w = item.widget()
            if w:
                w.hide()
                w.setParent(None)
                w.deleteLater()
        if not counts and not extra:
            return
        for k, val in counts.items():
            if val:
                self.stats_row.addWidget(label(f"{COUNT_LABELS.get(k, k)}  <b>{val:,}</b>", "statChip"))
        for text, val in (extra or {}).items():
            if val:
                chip = label(f"{text}  <b>{val:,}</b>", "statChip")
                self.stats_row.addWidget(chip)
        self.stats_row.addStretch(1)

    def _finished(self, code: int, _status) -> None:
        msg = self._done_msg
        self.proc = None
        self.btn_cancel.setEnabled(False)
        self.btn_start.setText("추출 시작")
        self.btn_start.setEnabled(self.current_game() is not None)
        self.progress.setRange(0, 1)
        self.progress.setValue(1 if msg and msg.get("ok") else 0)
        if not msg:
            self.lbl_status.setText(f"중단되었습니다 (종료 코드 {code}).")
            return
        counts = msg.get("counts") or {}
        total = sum(v for v in counts.values() if v)
        extra = {"이미 받음": msg.get("skipped_existing") or 0, "중복 제거": msg.get("duplicates") or 0,
                 "실패": msg.get("failed") or 0, "암호화로 건너뜀": msg.get("skipped_encrypted") or 0}
        parts = [f"{COUNT_LABELS.get(k, k)} {v:,}개" for k, v in counts.items() if v]
        summary = ", ".join(parts) if parts else "추출된 리소스 없음"
        tail = [f"{k} {v:,}개" for k, v in extra.items() if v]
        status = ("완료: " if msg.get("ok") else "오류로 중단: ") + summary + (f" ({', '.join(tail)})" if tail else "")
        self.lbl_status.setText(("완료 · " if msg.get("ok") else "오류로 중단 · ") + f"리소스 {total:,}개 추출")
        self._set_stats(counts, extra)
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
            self.lbl_gallery.setText("아직 결과가 없습니다")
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
    def _show_licenses(self) -> None:
        path = find_notices()
        text = path.read_text(encoding="utf-8") if path else "라이선스 고지 파일(THIRD_PARTY_NOTICES.txt)을 찾지 못했습니다."
        dlg = QDialog(self)
        dlg.setWindowTitle("오픈소스 라이선스")
        dlg.resize(760, 620)
        v = QVBoxLayout(dlg)
        v.setContentsMargins(20, 18, 20, 18)
        v.addWidget(label("오픈소스 라이선스", "cardTitle"))
        v.addWidget(label("이 프로그램이 사용하는 오픈소스 소프트웨어와 라이선스입니다.", "muted"))
        view = QPlainTextEdit(text)
        view.setObjectName("log")
        view.setReadOnly(True)
        v.addWidget(view, 1)
        row = QHBoxLayout()
        row.addStretch(1)
        row.addWidget(button("닫기", None, dlg.accept))
        v.addLayout(row)
        dlg.exec()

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


def find_notices() -> Path | None:
    for base in (app_root(), Path(sys.executable).parent):
        p = base / "THIRD_PARTY_NOTICES.txt"
        if p.is_file():
            return p
    return None


def show_notice(parent, reg: Registry) -> bool:
    if reg.settings.accepted_notice:
        return True
    box = QMessageBox(parent)
    box.setWindowTitle("사용 전 안내")
    box.setTextFormat(Qt.RichText)
    box.setText(NOTICE)
    box.setStandardButtons(QMessageBox.Ok | QMessageBox.Cancel)
    box.button(QMessageBox.Ok).setText("이해했습니다")
    box.button(QMessageBox.Ok).setObjectName("primary")
    box.button(QMessageBox.Cancel).setText("닫기")
    if box.exec() != QMessageBox.Ok:
        return False
    reg.settings.accepted_notice = True
    reg.save()
    return True


def setup_app(app: QApplication, reg: Registry) -> None:
    app.setApplicationName("GameAssetExtractor")
    app.setStyle("Fusion")  # OS 기본 스타일 대신 스타일시트가 일관되게 먹는 Fusion 사용
    app.setFont(theme.app_font())
    app.setWindowIcon(logo_icon())
    app.setPalette(theme.palette(theme.DARK if reg.settings.dark_mode else theme.LIGHT))
    app.setStyleSheet(theme.stylesheet(reg.settings.dark_mode))


def run_gui() -> int:
    if sys.platform == "win32":  # 작업 표시줄에 파이썬 아이콘 대신 앱 아이콘 표시
        try:
            import ctypes

            ctypes.windll.shell32.SetCurrentProcessExplicitAppUserModelID("GameAssetExtractor")
        except Exception:
            pass
    app = QApplication(sys.argv)
    reg = Registry()
    setup_app(app, reg)
    if not show_notice(None, reg):
        return 0
    win = MainWindow(reg)
    win.show()
    if find_ue_helper() is None:
        win._append("참고: Unreal 추출 헬퍼를 찾지 못했습니다. Unity 게임만 추출할 수 있습니다.", "warn")
    return app.exec()
