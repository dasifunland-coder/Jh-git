"""앱 테마 (다크/라이트). 외부 패키지 없이 Qt 스타일시트로 그립니다."""

from __future__ import annotations

from pathlib import Path

from PySide6.QtGui import QColor, QFont, QPalette

from .registry import config_dir

FONT_FAMILIES = [
    "Pretendard", "Pretendard Variable", "SUIT", "Segoe UI Variable Text", "Segoe UI",
    "Malgun Gothic", "Apple SD Gothic Neo", "Noto Sans KR", "Noto Sans CJK KR", "WenQuanYi Zen Hei", "sans-serif",
]
MONO_FAMILIES = ["JetBrains Mono", "Cascadia Mono", "Consolas", "D2Coding", "Menlo", "DejaVu Sans Mono", "monospace"]

DARK = {
    "bg": "#0d0f14", "sidebar": "#111319", "card": "#171a22", "card2": "#1d212b", "input": "#12151c",
    "border": "#262b36", "border_hi": "#353c4a", "text": "#e8eaf0", "muted": "#8a93a6", "faint": "#5b6475",
    "accent": "#8b5cf6", "accent2": "#3b82f6", "accent_text": "#ffffff", "accent_soft": "rgba(139,92,246,0.16)",
    "hover": "rgba(255,255,255,0.05)", "danger": "#f87171", "danger_soft": "rgba(248,113,113,0.12)",
    "warn": "#fbbf24", "warn_soft": "rgba(251,191,36,0.10)", "ok": "#34d399", "log_bg": "#0a0c10",
}
LIGHT = {
    "bg": "#f6f7fb", "sidebar": "#ffffff", "card": "#ffffff", "card2": "#f1f3f8", "input": "#f7f8fb",
    "border": "#e3e6ee", "border_hi": "#cfd4df", "text": "#151821", "muted": "#5f6878", "faint": "#9aa2b1",
    "accent": "#7c3aed", "accent2": "#2563eb", "accent_text": "#ffffff", "accent_soft": "rgba(124,58,237,0.10)",
    "hover": "rgba(15,23,42,0.04)", "danger": "#dc2626", "danger_soft": "rgba(220,38,38,0.08)",
    "warn": "#b45309", "warn_soft": "rgba(217,119,6,0.10)", "ok": "#059669", "log_bg": "#f3f4f8",
}

# 엔진 배지 색 (배경, 글자)
ENGINE_BADGE = {
    "unity": ("rgba(148,163,184,0.18)", "#cbd5e1", "rgba(100,116,139,0.14)", "#334155"),
    "unreal": ("rgba(59,130,246,0.18)", "#93c5fd", "rgba(37,99,235,0.12)", "#1d4ed8"),
    "pending": ("rgba(251,191,36,0.16)", "#fcd34d", "rgba(217,119,6,0.12)", "#b45309"),
    "unknown": ("rgba(248,113,113,0.14)", "#fca5a5", "rgba(220,38,38,0.10)", "#b91c1c"),
}


def badge_style(engine: str, dark: bool) -> str:
    bg_d, fg_d, bg_l, fg_l = ENGINE_BADGE.get(engine, ENGINE_BADGE["unknown"])
    bg, fg = (bg_d, fg_d) if dark else (bg_l, fg_l)
    return f"background:{bg}; color:{fg}; border-radius:9px; padding:2px 9px; font-size:11px; font-weight:600;"


def _icon_files(c: dict, name: str) -> dict[str, str]:
    """콤보박스 화살표 등 스타일시트에서 쓸 작은 SVG를 만들어 경로를 돌려줍니다."""
    d = config_dir() / "theme"
    d.mkdir(parents=True, exist_ok=True)
    chevron = (
        '<svg xmlns="http://www.w3.org/2000/svg" width="12" height="12" viewBox="0 0 24 24" fill="none" '
        f'stroke="{c["muted"]}" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">'
        '<polyline points="6 9 12 15 18 9"/></svg>'
    )
    p = Path(d / f"chevron_{name}.svg")
    p.write_text(chevron, encoding="utf-8")
    return {"chevron": p.as_posix()}


def app_font(size: int = 10) -> QFont:
    f = QFont()
    f.setFamilies(FONT_FAMILIES)
    f.setPointSize(size)
    f.setHintingPreference(QFont.PreferNoHinting)
    return f


def palette(c: dict) -> QPalette:
    p = QPalette()
    p.setColor(QPalette.Window, QColor(c["bg"]))
    p.setColor(QPalette.WindowText, QColor(c["text"]))
    p.setColor(QPalette.Base, QColor(c["input"]))
    p.setColor(QPalette.AlternateBase, QColor(c["card2"]))
    p.setColor(QPalette.Text, QColor(c["text"]))
    p.setColor(QPalette.Button, QColor(c["card2"]))
    p.setColor(QPalette.ButtonText, QColor(c["text"]))
    p.setColor(QPalette.Highlight, QColor(c["accent"]))
    p.setColor(QPalette.HighlightedText, QColor(c["accent_text"]))
    p.setColor(QPalette.ToolTipBase, QColor(c["card2"]))
    p.setColor(QPalette.ToolTipText, QColor(c["text"]))
    p.setColor(QPalette.PlaceholderText, QColor(c["faint"]))
    return p


def stylesheet(dark: bool = True) -> str:
    c = DARK if dark else LIGHT
    ic = _icon_files(c, "dark" if dark else "light")
    mono = ", ".join(f'"{m}"' for m in MONO_FAMILIES)
    grad = f"qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 {c['accent']}, stop:1 {c['accent2']})"
    return f"""
* {{ outline: 0; }}
QWidget {{ color: {c['text']}; font-size: 13px; }}
QMainWindow, #content {{ background: {c['bg']}; }}
QToolTip {{ background: {c['card2']}; color: {c['text']}; border: 1px solid {c['border_hi']}; border-radius: 6px; padding: 6px 8px; }}

/* ---------- 사이드바 ---------- */
#sidebar {{ background: {c['sidebar']}; border-right: 1px solid {c['border']}; }}
#logo {{ background: {grad}; border-radius: 10px; color: white; font-size: 17px; font-weight: 800; }}
#brandTitle {{ font-size: 15px; font-weight: 700; }}
#brandSub, #muted {{ color: {c['muted']}; font-size: 12px; }}
#sectionLabel {{ color: {c['faint']}; font-size: 11px; font-weight: 700; letter-spacing: 1px; }}
#gameList {{ background: transparent; border: none; }}
#gameList::item {{ border-radius: 10px; margin: 2px 0; }}
#gameList::item:hover {{ background: {c['hover']}; }}
#gameList::item:selected {{ background: {c['accent_soft']}; border: 1px solid {c['accent']}; }}
#gameName {{ font-weight: 600; font-size: 13px; background: transparent; }}
#gamePath {{ color: {c['faint']}; font-size: 11px; background: transparent; }}
#dropHint {{ border: 1.5px dashed {c['border_hi']}; border-radius: 12px; color: {c['muted']}; font-size: 12px; padding: 14px; }}
#dropHint[active="true"] {{ border-color: {c['accent']}; background: {c['accent_soft']}; color: {c['text']}; }}

/* ---------- 헤더 ---------- */
#gameTitle {{ font-size: 22px; font-weight: 800; }}
#pathLabel {{ color: {c['muted']}; font-size: 12px; }}
#banner {{ background: {c['warn_soft']}; color: {c['warn']}; border-radius: 10px; padding: 10px 12px; font-size: 12px; }}

/* ---------- 탭(세그먼트) ---------- */
QTabWidget::pane {{ border: none; top: -1px; }}
QTabBar {{ qproperty-drawBase: 0; }}
QTabBar::tab {{ background: transparent; color: {c['muted']}; padding: 8px 18px; margin-right: 4px;
                border-radius: 9px; font-weight: 600; }}
QTabBar::tab:hover {{ color: {c['text']}; background: {c['hover']}; }}
QTabBar::tab:selected {{ color: {c['text']}; background: {c['card2']}; }}

/* ---------- 카드 ---------- */
#card {{ background: {c['card']}; border: 1px solid {c['border']}; border-radius: 14px; }}
#cardTitle {{ font-size: 14px; font-weight: 700; background: transparent; }}
#cardDesc {{ color: {c['muted']}; font-size: 12px; background: transparent; }}
#fieldLabel {{ color: {c['muted']}; font-size: 12px; font-weight: 600; background: transparent; }}
#card QLabel {{ background: transparent; }}

/* ---------- 버튼 ---------- */
QPushButton {{ background: {c['card2']}; border: 1px solid {c['border']}; border-radius: 9px;
               padding: 8px 14px; font-weight: 600; }}
QPushButton:hover {{ border-color: {c['border_hi']}; background: {c['hover']}; }}
QPushButton:pressed {{ background: {c['border']}; }}
QPushButton:disabled {{ color: {c['faint']}; background: {c['card']}; border-color: {c['border']}; }}
QPushButton#primary {{ background: {grad}; border: none; color: {c['accent_text']}; font-size: 14px;
                       font-weight: 700; padding: 12px 22px; border-radius: 11px; }}
QPushButton#primary:hover {{ background: qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 {c['accent2']}, stop:1 {c['accent']}); }}
QPushButton#primary:disabled {{ background: {c['card2']}; color: {c['faint']}; }}
QPushButton#ghost {{ background: transparent; border: 1px solid transparent; color: {c['muted']}; }}
QPushButton#ghost:hover {{ background: {c['hover']}; color: {c['text']}; }}
QPushButton#danger {{ background: transparent; border: 1px solid transparent; color: {c['muted']}; }}
QPushButton#danger:hover {{ background: {c['danger_soft']}; color: {c['danger']}; }}
QPushButton#addBtn {{ background: {c['accent_soft']}; border: 1px solid transparent; color: {c['accent'] if not dark else '#c4b5fd'}; }}
QPushButton#addBtn:hover {{ border-color: {c['accent']}; }}

/* 칩(토글) */
QPushButton#chip {{ background: {c['input']}; border: 1px solid {c['border']}; border-radius: 10px;
                    padding: 9px 14px; color: {c['muted']}; font-weight: 600; text-align: left; }}
QPushButton#chip:hover {{ border-color: {c['border_hi']}; color: {c['text']}; }}
QPushButton#chip:checked {{ background: {c['accent_soft']}; border-color: {c['accent']}; color: {c['text']}; }}

/* ---------- 입력 ---------- */
QLineEdit, QComboBox {{ background: {c['input']}; border: 1px solid {c['border']}; border-radius: 9px;
                        padding: 7px 10px; selection-background-color: {c['accent']}; }}
QLineEdit:focus, QComboBox:focus {{ border-color: {c['accent']}; }}
QLineEdit:hover, QComboBox:hover {{ border-color: {c['border_hi']}; }}
QComboBox::drop-down {{ border: none; width: 26px; }}
QComboBox::down-arrow {{ image: url("{ic['chevron']}"); width: 12px; height: 12px; }}
QComboBox QAbstractItemView {{ background: {c['card2']}; border: 1px solid {c['border_hi']}; border-radius: 8px;
                               padding: 4px; selection-background-color: {c['accent_soft']}; selection-color: {c['text']}; }}

/* ---------- 진행 ---------- */
QProgressBar {{ background: {c['card2']}; border: none; border-radius: 4px; max-height: 8px; min-height: 8px; }}
QProgressBar::chunk {{ background: {grad}; border-radius: 4px; }}
#statusLabel {{ color: {c['muted']}; font-size: 12px; background: transparent; }}
#card QLabel#statChip {{ background: {c['card2']}; border: 1px solid {c['border']}; border-radius: 8px; padding: 5px 10px; font-size: 12px; }}

/* ---------- 로그 ---------- */
QPlainTextEdit#log {{ background: {c['log_bg']}; border: 1px solid {c['border']}; border-radius: 10px; padding: 8px;
                      font-family: {mono}; font-size: 12px; color: {c['muted']}; }}

/* ---------- 갤러리 ---------- */
QListWidget#gallery {{ background: transparent; border: none; }}
QListWidget#gallery::item {{ background: {c['card']}; border: 1px solid {c['border']}; border-radius: 12px;
                             margin: 5px; padding: 8px 4px 6px 4px; color: {c['muted']}; }}
QListWidget#gallery::item:hover {{ border-color: {c['border_hi']}; color: {c['text']}; }}
QListWidget#gallery::item:selected {{ border-color: {c['accent']}; background: {c['accent_soft']}; color: {c['text']}; }}

/* ---------- 빈 화면 ---------- */
#emptyIcon {{ background: {c['accent_soft']}; border-radius: 28px; color: {c['accent'] if not dark else '#c4b5fd'}; font-size: 26px; }}
#emptyTitle {{ font-size: 20px; font-weight: 800; }}

/* ---------- 스크롤 ---------- */
QScrollArea {{ background: transparent; border: none; }}
QScrollArea > QWidget > QWidget {{ background: transparent; }}
QScrollBar:vertical {{ background: transparent; width: 10px; margin: 2px; }}
QScrollBar::handle:vertical {{ background: {c['border_hi']}; border-radius: 4px; min-height: 30px; }}
QScrollBar::handle:vertical:hover {{ background: {c['faint']}; }}
QScrollBar:horizontal {{ background: transparent; height: 10px; margin: 2px; }}
QScrollBar::handle:horizontal {{ background: {c['border_hi']}; border-radius: 4px; min-width: 30px; }}
QScrollBar::add-line, QScrollBar::sub-line, QScrollBar::add-page, QScrollBar::sub-page {{ background: none; border: none; width: 0; height: 0; }}

QMessageBox {{ background: {c['card']}; }}
QMessageBox QLabel {{ color: {c['text']}; }}
"""
