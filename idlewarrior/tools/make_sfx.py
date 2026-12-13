#!/usr/bin/env python3
"""종이 소리 효과음을 코드로 합성한다 (외부 소리 파일 없음 → 저작권 걱정 없음). 리뉴얼(여백이) 뒤로는 칼·타격·비명 소리 없이 종이 소리만.

    python3 tools/make_sfx.py            # assets/idlewarrior/snd/s_*.ogg 를 전부 만든다 (ffmpeg libvorbis 필요)
    python3 tools/make_sfx.py s_hit1     # 하나만

모노 22050Hz. 원칙(종이 바다 왁뿌 원칙과 같게):
  톡 펴기   = 바삭 알갱이(2~16ms, 1.5~6kHz, 힘에 따라 3→12개) + 둔탁한 몸통(170→55Hz), 파일마다 ±10~20% 다르게(재생할 때도 음높이 흔듦)
  펴짐      = 종이 펼치는 '촥'
  콤보      = 2번마다 맑은 층(5음계, 392Hz 기준, 최대 5층) → s_combo 한 음을 SoundPool 재생 속도로 올린다
  큰 구김 펴짐 = 해방 화음
  접혀 쉼   = 부드러운 종이 접힘 '톡'
이름과 쓰임:
  s_hit1~3 톡 펴기(약·중·강)   s_crit 세게 펴기   s_kill 펴짐 '촥'   s_coin 색종이 조각   s_level 레벨 업   s_skill 기술
  s_boss 큰 구김 나타남   s_fever 틈바람   s_down 접혀 쉼   s_slam 꾹 누르기   s_goal 다음 여백   s_shot 종이 휙
  s_enh_ok/big 덧대기   s_enh_fail 덧대기 실패   s_enh_break 찢어짐   s_ward 마스킹테이프가 막음
  s_drop_rare/epic/leg 좋은 장비   s_boss_win 큰 구김 펴짐(해방 화음)   s_combo 콤보 맑은 층
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

SR = 22050
rng = np.random.default_rng(7)


def t(sec):
    return np.arange(int(SR * sec)) / SR


def band(sig, lo, hi):
    """FFT로 lo~hi Hz만 남긴다"""
    n = len(sig)
    f = np.fft.rfft(sig)
    fr = np.fft.rfftfreq(n, 1 / SR)
    mask = np.clip(np.minimum((fr - lo * 0.7) / (lo * 0.3 + 1), (hi * 1.3 - fr) / (hi * 0.3 + 1)), 0, 1)
    return np.fft.irfft(f * mask, n)


def grains(total, count, start=0.0, spread=0.05, lo=1500, hi=6000, vary=0.15):
    """바삭 알갱이: 2~16ms 짧은 잡음 조각을 흩뿌리고 1.5~6kHz로 거른다"""
    out = np.zeros(int(SR * total))
    for _ in range(count):
        ln = int(SR * rng.uniform(0.002, 0.016))
        g = rng.standard_normal(ln) * np.hanning(ln) * rng.uniform(1 - vary, 1 + vary)
        i = int(SR * (start + abs(rng.normal(0, spread))))
        j = min(len(out), i + ln)
        if i < len(out):
            out[i:j] += g[: j - i]
    return band(out, lo, hi)


def body(sec=0.22, f0=170, f1=55, d=0.07):
    """둔탁한 몸통: 170→55Hz로 떨어지는 짧은 울림"""
    x = t(sec)
    freq = f1 + (f0 - f1) * np.exp(-x / 0.03)
    ph = np.cumsum(freq) / SR
    return np.sin(2 * np.pi * ph) * np.exp(-x / d)


def swoosh(sec, lo=600, hi=4000, peak=0.35, rise=0.06):
    """종이를 펼치거나 휘두를 때 나는 '촥': 거른 잡음이 확 부풀었다 잦아든다"""
    x = t(sec)
    n = band(rng.standard_normal(len(x)), lo, hi)
    e = np.where(x < rise, x / rise, np.exp(-(x - rise) / max(1e-3, peak * sec)))
    return n * e


def wind(sec, lo=200, hi=1400):
    """틈바람: 낮게 부는 바람이 부풀었다 잦아든다"""
    x = t(sec)
    n = band(rng.standard_normal(len(x)), lo, hi)
    e = np.sin(np.pi * np.clip(x / sec, 0, 1)) ** 1.5 * (0.8 + 0.2 * np.sin(2 * np.pi * 3.1 * x))
    return n * e


def pluck(f, sec, d=0.25, bright=0.6):
    """맑은 층·종: 부드러운 실로폰"""
    x = t(sec)
    parts = [(1.0, 1.0), (2.0, 0.25 * bright), (3.0, 0.12 * bright), (4.2, 0.05 * bright)]
    s = sum(a * np.sin(2 * np.pi * f * r * x) * np.exp(-x / (d / (1 + 0.5 * i))) for i, (r, a) in enumerate(parts))
    na = int(SR * 0.004)
    s[:na] *= np.linspace(0, 1, na)
    return s


def chord(freqs, sec, attack=0.25, d=0.6):
    """해방 화음: 천천히 부풀어 오르는 장화음"""
    x = t(sec)
    e = np.minimum(1, x / attack) * np.exp(-np.maximum(0, x - attack) / d)
    s = sum(np.sin(2 * np.pi * f * x + 0.25 * np.sin(2 * np.pi * 4.5 * x)) for f in freqs) / len(freqs)
    return s * e


def tear(sec):
    """찢어짐: 촘촘한 알갱이가 길게 이어지는 '찌이익'"""
    out = np.zeros(int(SR * sec))
    n = int(sec * 260)
    for k in range(n):
        at = k / n * sec * 0.85 + rng.uniform(0, 0.004)
        ln = int(SR * rng.uniform(0.002, 0.008))
        i = int(SR * at)
        j = min(len(out), i + ln)
        out[i:j] += (rng.standard_normal(ln) * np.hanning(ln))[: j - i] * (0.6 + 0.4 * np.sin(np.pi * k / n))
    return band(out, 900, 7000)


def mix(total, *items):
    out = np.zeros(int(SR * total))
    for at, sig, vol in items:
        i = int(SR * at)
        j = min(len(out), i + len(sig))
        out[i:j] += sig[: j - i] * vol
    return out


def flutter(total, start, count, vol=0.18):
    """팔랑팔랑: 종이 조각이 흩날리는 작은 바스락들"""
    items = []
    for k in range(count):
        at = start + k * (total - start - 0.1) / max(1, count) + rng.uniform(0, 0.03)
        items.append((at, grains(0.05, 3, 0, 0.008, 2500, 7000), vol))
    return mix(total, *items)


def N(name):
    """음 이름 → 주파수 (A4 = 440)"""
    notes = {"C": -9, "D": -7, "E": -5, "F": -4, "G": -2, "A": 0, "B": 2}
    k = notes[name[0]]
    i = 1
    if name[i] in "#b":
        k += 1 if name[i] == "#" else -1
        i += 1
    octv = int(name[i:])
    return 440.0 * 2 ** ((k + 12 * (octv - 4)) / 12)


def finish(s, peak=0.9):
    s = s - np.mean(s)
    m = np.max(np.abs(s)) or 1
    s = s / m * peak
    fade = int(SR * 0.02)
    s[-fade:] *= np.linspace(1, 0, fade)
    return s


def v():
    """파일마다 ±10~20% 다르게"""
    return rng.uniform(0.85, 1.15)


SOUNDS = {
    # 톡 펴기: 힘에 따라 알갱이 3 → 7 → 12개
    "s_hit1": lambda: mix(0.22, (0.0, grains(0.2, 3, 0, 0.012), 0.9), (0.0, body(0.2, 170 * v(), 55), 0.5)),
    "s_hit2": lambda: mix(0.24, (0.0, grains(0.22, 7, 0, 0.016), 0.9), (0.0, body(0.22, 160 * v(), 55), 0.55)),
    "s_hit3": lambda: mix(0.26, (0.0, grains(0.24, 12, 0, 0.02), 0.95), (0.0, body(0.24, 175 * v(), 52), 0.6)),
    "s_crit": lambda: mix(0.32, (0.0, grains(0.3, 12, 0, 0.025, 1500, 6500), 1.0), (0.0, body(0.3, 190, 50, 0.09), 0.7),
                          (0.06, pluck(N("G5"), 0.25, d=0.1), 0.18)),
    "s_kill": lambda: mix(0.32, (0.0, swoosh(0.3, 700, 4500, 0.3, 0.04), 0.9), (0.0, grains(0.12, 4, 0, 0.01), 0.4)),
    "s_coin": lambda: mix(0.3, (0.0, grains(0.08, 3, 0, 0.006, 2500, 7000), 0.5), (0.02, pluck(N("E6"), 0.26, d=0.1), 0.45)),
    "s_level": lambda: mix(0.9, (0.0, pluck(N("G5"), 0.4, d=0.18), 0.5), (0.09, pluck(N("A5"), 0.4, d=0.18), 0.5),
                           (0.18, pluck(N("B5"), 0.4, d=0.18), 0.5), (0.27, pluck(N("D6"), 0.6, d=0.3), 0.6),
                           (0.0, flutter(0.9, 0.3, 6), 1.0)),
    "s_skill": lambda: mix(0.45, (0.0, swoosh(0.4, 500, 3500, 0.35, 0.08), 0.8), (0.12, grains(0.3, 9, 0, 0.02), 0.6),
                           (0.12, body(0.25, 150, 50), 0.4)),
    "s_boss": lambda: mix(0.7, (0.0, grains(0.6, 30, 0.05, 0.12, 1200, 5000), 0.8), (0.0, body(0.5, 120, 40, 0.15), 0.7)),
    "s_fever": lambda: mix(1.3, (0.0, wind(1.25), 0.8), (0.3, flutter(1.0, 0.0, 7, 0.22), 1.0)),
    "s_down": lambda: mix(0.4, (0.0, swoosh(0.2, 300, 1800, 0.4, 0.05), 0.4), (0.12, body(0.25, 120, 60, 0.06), 0.7),
                          (0.12, grains(0.05, 2, 0, 0.005, 1000, 3000), 0.3)),
    "s_slam": lambda: mix(0.4, (0.0, grains(0.35, 16, 0, 0.03, 1200, 5500), 0.9), (0.0, body(0.35, 200, 45, 0.11), 0.85)),
    "s_goal": lambda: mix(0.8, (0.0, pluck(N("D6"), 0.4, d=0.2), 0.5), (0.1, pluck(N("G6"), 0.6, d=0.3), 0.55),
                          (0.0, swoosh(0.3, 800, 4000, 0.3, 0.05), 0.25)),
    "s_shot": lambda: mix(0.22, (0.0, swoosh(0.2, 1200, 5500, 0.25, 0.03), 0.8)),
    # 덧대기: 테이프 '착' + 맑은 음
    "s_enh_ok": lambda: mix(0.4, (0.0, grains(0.06, 5, 0, 0.004, 800, 4000), 0.7), (0.0, body(0.12, 140, 70, 0.04), 0.4),
                            (0.05, pluck(N("E6"), 0.3, d=0.12), 0.45), (0.12, pluck(N("B6"), 0.3, d=0.15), 0.45)),
    "s_enh_big": lambda: mix(1.0, (0.0, grains(0.08, 6, 0, 0.005, 800, 4000), 0.7), (0.0, body(0.3, 150, 50, 0.1), 0.6),
                             (0.05, pluck(N("G5"), 0.5, d=0.2), 0.45), (0.12, pluck(N("B5"), 0.5, d=0.2), 0.45),
                             (0.19, pluck(N("D6"), 0.5, d=0.22), 0.45), (0.26, pluck(N("G6"), 0.75, d=0.35), 0.55),
                             (0.0, flutter(1.0, 0.3, 7), 1.0)),
    "s_enh_fail": lambda: mix(0.5, (0.0, swoosh(0.2, 300, 1500, 0.4, 0.04), 0.5), (0.05, pluck(N("E5"), 0.25, d=0.1), 0.35),
                              (0.18, pluck(N("B4"), 0.3, d=0.14), 0.4)),
    "s_enh_break": lambda: mix(0.8, (0.0, tear(0.45), 0.9), (0.4, body(0.3, 110, 50, 0.08), 0.5),
                               (0.45, pluck(N("D5"), 0.3, d=0.12), 0.25), (0.55, pluck(N("A4"), 0.3, d=0.14), 0.25)),
    "s_ward": lambda: mix(0.55, (0.0, tear(0.12), 0.45), (0.1, grains(0.06, 5, 0, 0.004, 800, 4000), 0.5),
                          (0.12, pluck(N("A5"), 0.4, d=0.18), 0.45), (0.12, pluck(N("E6"), 0.4, d=0.16), 0.3)),
    "s_drop_rare": lambda: mix(0.7, (0.0, pluck(N("A6"), 0.6, d=0.28), 0.6), (0.0, pluck(N("E6"), 0.6, d=0.22), 0.3),
                               (0.0, flutter(0.7, 0.05, 3), 1.0)),
    "s_drop_epic": lambda: mix(1.0, (0.0, pluck(N("D6"), 0.5, d=0.22), 0.5), (0.1, pluck(N("E6"), 0.5, d=0.22), 0.5),
                               (0.2, pluck(N("A6"), 0.8, d=0.38), 0.6), (0.0, flutter(1.0, 0.2, 7), 1.0)),
    "s_drop_leg": lambda: mix(1.5, (0.0, chord([N("G4"), N("B4"), N("D5"), N("G5")], 1.4, 0.3, 0.5), 0.55),
                              (0.15, pluck(N("G6"), 0.6, d=0.25), 0.35), (0.27, pluck(N("A6"), 0.6, d=0.25), 0.35),
                              (0.39, pluck(N("B6"), 0.6, d=0.25), 0.35), (0.51, pluck(N("D7"), 0.9, d=0.4), 0.45),
                              (0.0, flutter(1.5, 0.4, 12), 1.0)),
    # 큰 구김 펴짐: 펼침 '촥' 뒤 해방 화음 + 조각 비
    "s_boss_win": lambda: mix(1.4, (0.0, swoosh(0.4, 500, 4500, 0.35, 0.05), 0.7),
                              (0.15, chord([N("C4"), N("E4"), N("G4"), N("C5"), N("E5")], 1.2, 0.35, 0.5), 0.75),
                              (0.2, flutter(1.2, 0.0, 12, 0.2), 1.0)),
    # 콤보 맑은 층: 392Hz 한 음 (Sfx가 5음계 비율로 재생 속도를 올린다)
    "s_combo": lambda: mix(0.45, (0.0, pluck(392.0, 0.45, d=0.18, bright=0.4), 1.0)),
}


def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    out_dir = os.path.join(root, "assets", "idlewarrior", "snd")
    only = set(sys.argv[1:])
    for name, fn in SOUNDS.items():
        if only and name not in only:
            continue
        s = finish(fn())
        pcm = (s * 32767).astype("<i2")
        with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
            wav = tmp.name
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        dst = os.path.join(out_dir, name + ".ogg")
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "3", dst], check=True)
        os.remove(wav)
        print(name, f"{len(s) / SR:.2f}s", os.path.getsize(dst), "bytes")


if __name__ == "__main__":
    main()
