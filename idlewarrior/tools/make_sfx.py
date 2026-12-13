#!/usr/bin/env python3
"""손맛 효과음을 코드로 합성한다 (외부 소리 파일 없음 → 저작권 걱정 없음).

    python3 tools/make_sfx.py        # assets/idlewarrior/snd/s_*.ogg 를 만든다 (ffmpeg libvorbis 필요)

모노 22050Hz. 이름과 쓰임:
  s_enh_ok     강화 성공 (+7까지)          짧은 두 음 '띵-딩'
  s_enh_big    강화 성공 (+8 이상)          올라가는 아르페지오 + 반짝임 + 쿵
  s_enh_fail   강화 실패 (그대로)           내려가는 두 음 '뿌웅'
  s_enh_break  강화 실패 (+7로 떨어짐)      유리 깨짐(잡음) + 무너지는 저음
  s_ward       수호 주문서가 막음           방패 '챙' 금속음
  s_drop_rare  희귀 득템                    맑은 종 한 번
  s_drop_epic  영웅 득템                    종 세 음 + 반짝임
  s_drop_leg   전설 득템                    화음이 부풀며 종이 쏟아짐
  s_boss_win   보스 처치                    쿵 + 짧은 팡파르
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


def env(n, a=0.005, d=0.3):
    """빠른 어택 + 지수 감쇠"""
    x = np.arange(n) / SR
    e = np.exp(-x / max(1e-4, d))
    na = max(1, int(SR * a))
    e[:na] *= np.linspace(0, 1, na)
    return e


def bell(f, sec, d=0.35, bright=1.0):
    """종·실로폰 같은 소리: 비정수배 배음"""
    x = t(sec)
    parts = [(1.0, 1.0), (2.76, 0.45 * bright), (5.4, 0.22 * bright), (8.93, 0.1 * bright)]
    s = sum(a * np.sin(2 * np.pi * f * r * x) * np.exp(-x / (d / (1 + 0.6 * i))) for i, (r, a) in enumerate(parts))
    na = int(SR * 0.003)
    s[:na] *= np.linspace(0, 1, na)
    return s


def square(f, sec, d=0.2, duty=0.5):
    x = t(sec)
    ph = (f * x) % 1.0
    s = np.where(ph < duty, 1.0, -1.0) * 0.5
    return s * env(len(x), 0.003, d)


def tri(f, sec, d=0.3, slide=0.0):
    x = t(sec)
    freq = f * (1 + slide * x / max(1e-6, sec))
    ph = np.cumsum(freq) / SR
    s = 2 * np.abs(2 * (ph % 1.0) - 1) - 1
    return s * env(len(x), 0.004, d)


def noise(sec, d=0.1, hp=False):
    x = t(sec)
    n = rng.standard_normal(len(x))
    if hp:
        n = np.diff(n, prepend=0)
    return n * env(len(x), 0.001, d)


def thump(sec=0.35, f0=110, f1=40):
    x = t(sec)
    freq = f1 + (f0 - f1) * np.exp(-x / 0.06)
    ph = np.cumsum(freq) / SR
    return np.sin(2 * np.pi * ph) * np.exp(-x / 0.12)


def mix(total, *items):
    out = np.zeros(int(SR * total))
    for at, sig, vol in items:
        i = int(SR * at)
        j = min(len(out), i + len(sig))
        out[i:j] += sig[: j - i] * vol
    return out


def sparkle(total, start, count, lo=2200, hi=4200, vol=0.12):
    items = []
    for k in range(count):
        at = start + k * (total - start - 0.15) / max(1, count) + rng.uniform(0, 0.03)
        items.append((at, bell(rng.uniform(lo, hi), 0.15, d=0.05, bright=0.3), vol))
    return mix(total, *items)


def N(name):
    """음 이름 → 주파수 (C5 = 523.25)"""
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


SOUNDS = {
    "s_enh_ok": lambda: mix(0.4,
                            (0.0, bell(N("E6"), 0.3, d=0.12), 0.6),
                            (0.07, bell(N("B6"), 0.33, d=0.16), 0.7),
                            (0.0, square(N("E5"), 0.12, d=0.05, duty=0.25), 0.15)),
    "s_enh_big": lambda: mix(1.0,
                             (0.0, thump(0.4, 140, 45), 0.8),
                             (0.0, bell(N("C6"), 0.5, d=0.2), 0.45),
                             (0.07, bell(N("E6"), 0.5, d=0.2), 0.45),
                             (0.14, bell(N("G6"), 0.5, d=0.22), 0.45),
                             (0.21, bell(N("C7"), 0.75, d=0.35), 0.6),
                             (0.21, tri(N("C5"), 0.7, d=0.3), 0.25),
                             (0.0, sparkle(1.0, 0.25, 9), 1.0)),
    "s_enh_fail": lambda: mix(0.55,
                              (0.0, tri(N("E4"), 0.22, d=0.12, slide=-0.05), 0.6),
                              (0.16, tri(N("B3"), 0.38, d=0.18, slide=-0.18), 0.7),
                              (0.16, square(N("B2"), 0.3, d=0.12, duty=0.3), 0.15)),
    "s_enh_break": lambda: mix(0.9,
                               (0.0, noise(0.5, d=0.12, hp=True), 0.55),
                               (0.0, sparkle(0.5, 0.0, 10, 3000, 6000, 0.25), 1.0),
                               (0.02, thump(0.6, 160, 35), 0.9),
                               (0.12, tri(N("G3"), 0.7, d=0.3, slide=-0.45), 0.45)),
    "s_ward": lambda: mix(0.6,
                          (0.0, noise(0.06, d=0.015, hp=True), 0.4),
                          (0.0, bell(N("A5") * 1.01, 0.55, d=0.22, bright=1.6), 0.55),
                          (0.0, bell(N("D6") * 0.99, 0.55, d=0.18, bright=1.4), 0.4),
                          (0.0, thump(0.25, 220, 90), 0.35)),
    "s_drop_rare": lambda: mix(0.7,
                               (0.0, bell(N("A6"), 0.65, d=0.3), 0.7),
                               (0.0, bell(N("E6"), 0.65, d=0.25), 0.3),
                               (0.0, sparkle(0.7, 0.1, 3, vol=0.08), 1.0)),
    "s_drop_epic": lambda: mix(1.1,
                               (0.0, bell(N("D6"), 0.5, d=0.22), 0.5),
                               (0.1, bell(N("F#6"), 0.5, d=0.22), 0.5),
                               (0.2, bell(N("A6"), 0.9, d=0.4), 0.65),
                               (0.2, tri(N("D5"), 0.8, d=0.35), 0.2),
                               (0.0, sparkle(1.1, 0.25, 8), 1.0)),
    "s_drop_leg": lambda: mix(1.6,
                              (0.0, thump(0.5, 120, 40), 0.7),
                              # 부풀어 오르는 화음 (C 장조 + 9도)
                              (0.0, swell([N("C4"), N("G4"), N("C5"), N("E5"), N("D6")], 1.5), 0.5),
                              (0.15, bell(N("C6"), 0.6, d=0.25), 0.4),
                              (0.27, bell(N("E6"), 0.6, d=0.25), 0.4),
                              (0.39, bell(N("G6"), 0.6, d=0.25), 0.4),
                              (0.51, bell(N("C7"), 1.0, d=0.45), 0.55),
                              (0.0, sparkle(1.6, 0.5, 14, vol=0.13), 1.0)),
    "s_boss_win": lambda: mix(1.2,
                              (0.0, thump(0.6, 150, 38), 1.0),
                              (0.0, noise(0.3, d=0.08), 0.35),
                              (0.18, square(N("G4"), 0.14, d=0.09, duty=0.25), 0.35),
                              (0.30, square(N("G4"), 0.14, d=0.09, duty=0.25), 0.35),
                              (0.42, square(N("C5"), 0.7, d=0.35, duty=0.25), 0.4),
                              (0.42, bell(N("C6"), 0.7, d=0.3), 0.4),
                              (0.42, tri(N("E4"), 0.7, d=0.35), 0.3)),
}


def swell(freqs, sec):
    x = t(sec)
    e = np.minimum(1, x / 0.35) * np.exp(-np.maximum(0, x - 0.35) / 0.45)
    s = sum(np.sin(2 * np.pi * f * x + 0.3 * np.sin(2 * np.pi * 5 * x)) for f in freqs) / len(freqs)
    return s * e


def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    out_dir = os.path.join(root, "res", "raw")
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
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", dst], check=True)
        os.remove(wav)
        print(name, f"{len(s) / SR:.2f}s", os.path.getsize(dst), "bytes")


if __name__ == "__main__":
    main()
