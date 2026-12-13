package com.jh.sea;

import java.util.Random;

/**
 * 소리를 코드로 합성한다(순수 자바, 소리 파일 없음). 16비트 모노 PCM, 44.1kHz.
 *
 * 기준은 사용자가 정한 "왁뿌 느낌" 7성질(겉은 바삭, 속은 둔탁, 잘할수록 맑아짐)을 종이 바다에 맞게 옮긴 것:
 *  1 겉은 바삭: 4~16ms 높은 알갱이(1.5~6kHz 띠) 3+9s개가 22+80s ms 안에 앞쪽으로 몰려 흩어짐 → 종이 바스락
 *  2 속은 둔탁: 170Hz→55Hz 짧은 사인(90~170ms) + 900Hz 아래 잡음 '퍽'(20~50ms) → 젖은 종이를 톡 친 몸통. 그 위에 작은 물방울 '퐁'
 *  3 귀 바로 앞: 알갱이·몸통엔 아주 짧은 울림(0.04~0.12)만. 큰 울림은 맑은 층과 해방음에만
 *  4 힘에 비례: 세기 s(0~1)가 알갱이 수·흩어짐 폭·밝기·몸통 크기를 함께 키움. 약하면 '톡', 세면 '빠삭'
 *  5 매번 다름: 세기 4단계 × 변형 4개를 미리 만들어 돌려 쓰고, 재생할 때 높이 ±12% 무작위
 *  6 잘하면 맑아짐: 콤보 2마다 맑은 층 하나(최대 5층). 5음계(도레미솔라) 기준 392Hz.
 *    1층 삼각파 음, 2층 고역 '칙', 3층 5도 위 음, 4층 한 옥타브 아래 받침, 5층 반짝 4음. 물빛 소나기는 해방음 화음
 *  7 즉시: SoundPool에 미리 올려 두고 톡한 그 순간 튼다
 * 정겨움: 과장된 '뿅'·전자음 없이 작고 가볍고 따뜻하게. 실제 게임 소리는 흉내 내지 않고 숫자·원칙만 씀.
 */
final class ReefSound {
    static final int RATE = 44100;

    private ReefSound() { }

    /** 5음계 반음(도레미솔라) */
    static final int[] PENTA = {0, 2, 4, 7, 9};
    /** 기준음 392Hz(솔) */
    static final float BASE_HZ = 392f;
    static final int TAP_LEVELS = 4, TAP_VARIANTS = 4;
    static final int MAX_LAYERS = 5;

    // ── 톡 세기·층 규칙(재생 쪽에서 씀) ──

    /** 콤보 → 세기 0.35(톡) ~ 1.0(빠삭). 20콤보에서 가장 셈 */
    static float strength(int combo) {
        return 0.35f + 0.65f * Math.min(1f, Math.max(0, combo - 1) / (float) Reef.COMBO_CAP);
    }

    /** 세기 → 미리 만든 단계(0~3) */
    static int level(float s) { return Math.max(0, Math.min(TAP_LEVELS - 1, Math.round((s - 0.35f) / 0.65f * (TAP_LEVELS - 1)))); }

    /** 단계 → 세기 */
    static float levelStrength(int lv) { return 0.35f + 0.65f * lv / (TAP_LEVELS - 1); }

    /** 콤보 2마다 맑은 층 하나, 최대 5층 */
    static int layers(int combo) { return Math.min(MAX_LAYERS, Math.max(0, combo) / 2); }

    /** 콤보 n의 맑은 음 높이: 솔라시레미솔(392Hz부터 5음계 한 옥타브)을 따라 오르고 다시 돈다. SoundPool 속도 한계 2배 안 */
    static float noteRate(int combo) {
        int[] steps = {0, 2, 4, 7, 9, 12};
        int k = Math.max(0, combo - 2) / 2 % steps.length;
        return (float) Math.pow(2, steps[k] / 12.0);
    }

    /** 해방음 등급 0~3: 손님 친구 0, 10콤보 1, 20콤보 2, 30콤보 이상 3 */
    static int releaseGrade(int combo) { return Math.min(3, Math.max(0, combo) / Reef.COMBO_SHOWER); }

    // ── 톡 = 바삭 알갱이 + 둔탁 몸통 + 작은 물방울 ──

    static short[] tap(float s, int variant) {
        Random g = new Random(1000 + variant * 7919L + Math.round(s * 100));
        int n = (int) (RATE * 0.26);
        float[] a = new float[n];
        // 1 겉은 바삭: 종이 알갱이
        int grains = 3 + Math.round(9 * s);
        double spread = 0.022 + 0.080 * s;
        for (int k = 0; k < grains; k++) {
            double u = g.nextDouble();
            int at = (int) (RATE * spread * u * u);                         // 앞쪽으로 몰림
            int len = (int) (RATE * (0.004 + g.nextDouble() * 0.012));      // 4~16ms
            double hz = 1500 + g.nextDouble() * (2200 + 2300 * s);           // 셀수록 밝게(최대 6kHz)
            double q = 1.2 + g.nextDouble() * 2.8;
            float gain = (float) ((0.35 + 0.65 * g.nextDouble()) * (0.8 + 0.8 * s) * (k == 0 ? 1.3 : 1));
            bandGrain(a, at, len, hz, q, gain, g);
        }
        // 2 속은 둔탁: 170→55Hz 사인 + 저역 잡음 '퍽'
        float body = 0.45f + 0.55f * s;
        sweep(a, 0, 0.090 + 0.080 * s, 170, 55, 0.035, body * 0.9f);
        lowNoise(a, 0, 0.020 + 0.030 * s, 900, body * 0.55f, g);
        // 물방울 '퐁'(종이 바다의 물): 작게, 높이 변형
        float dropHz = 700 + g.nextFloat() * 260;
        addScaled(a, drop(dropHz), (int) (RATE * (0.006 + g.nextDouble() * 0.01)), 0.32f - 0.08f * s);
        // 3 귀 바로 앞: 아주 짧은 울림만
        reverb(a, 0.04f + 0.08f * s, 0.10f);
        return pcm(a, 0.85f);
    }

    // ── 맑은 층(콤보 2마다) ──

    /** 1층: 392Hz 삼각파 음. 재생 속도로 5음계 높이를 정함 */
    static short[] chime() {
        float[] a = new float[(int) (RATE * 0.9)];
        tone(a, 0, BASE_HZ, 0.55, 0.65f, 0.004);
        reverb(a, 0.16f, 0.25f);
        return pcm(a, 0.7f);
    }

    /** 2층: 6.5kHz 고역 '칙' 12ms */
    static short[] tick() {
        float[] a = new float[(int) (RATE * 0.05)];
        bandGrain(a, 0, (int) (RATE * 0.012), 6500, 2.5, 1f, new Random(3));
        return pcm(a, 0.6f);
    }

    /** 3층: 5도 위(392 × 1.5) */
    static short[] fifth() {
        float[] a = new float[(int) (RATE * 0.9)];
        tone(a, 0.03, BASE_HZ * 1.5f, 0.5, 0.5f, 0.006);
        reverb(a, 0.32f, 0.25f);
        return pcm(a, 0.6f);
    }

    /** 4층: 한 옥타브 아래 받침 */
    static short[] sub() {
        float[] a = new float[(int) (RATE * 1.1)];
        tone(a, 0, BASE_HZ / 2, 0.8, 0.6f, 0.01);
        reverb(a, 0.40f, 0.3f);
        return pcm(a, 0.6f);
    }

    /** 5층: 높은 5음계 반짝 4음 */
    static short[] sparkle() {
        float[] a = new float[(int) (RATE * 0.9)];
        int[] semi = {12, 16, 19, 24};
        for (int k = 0; k < semi.length; k++) tone(a, 0.045 * k, BASE_HZ * Math.pow(2, semi[k] / 12.0), 0.28, 0.35f, 0.002);
        reverb(a, 0.48f, 0.3f);
        return pcm(a, 0.55f);
    }

    // ── 해방음(물빛 소나기·손님 친구) ──

    /** 화음 3+등급 개(0,4,7,11,14,16 반음) + 낮은 받침 2.5초, 울림 0.7. 등급 1 이상은 높은 5음계 반짝 6개 + 종이 와르르 */
    static short[] release(int grade) {
        int n = (int) (RATE * 2.8);
        float[] a = new float[n];
        int[] semi = {0, 4, 7, 11, 14, 16};
        int cnt = Math.min(semi.length, 3 + grade);
        for (int k = 0; k < cnt; k++) tone(a, 0.025 * k, BASE_HZ * Math.pow(2, semi[k] / 12.0), 1.6, 0.42f / (1 + k * 0.15f), 0.008);
        tone(a, 0, BASE_HZ / 2, 2.5, 0.38f, 0.03);
        if (grade >= 1) {
            for (int k = 0; k < 6; k++) tone(a, 0.12 + 0.07 * k, BASE_HZ * 2 * Math.pow(2, PENTA[k % 5] / 12.0 + k / 5), 0.3, 0.18f, 0.002);
        }
        reverb(a, 0.7f, 0.55f);
        // 종이 와르르(마른 알갱이는 울림 없이 앞에)
        if (grade >= 1) {
            Random g = new Random(77 + grade);
            int pieces = 10 + 6 * grade;
            for (int k = 0; k < pieces; k++) {
                int at = (int) (RATE * (k >= pieces - 4 ? 0.25 + g.nextDouble() * 0.5 : g.nextDouble() * 0.22));
                bandGrain(a, at, (int) (RATE * (0.003 + g.nextDouble() * 0.01)), 1500 + g.nextDouble() * 4000, 1.5 + g.nextDouble() * 2, 0.25f, g);
            }
        }
        return pcm(a, 0.8f);
    }

    // ── 잔잔한 물소리 고리 ──

    /** 잔잔한 물소리 고리(seconds 초). 파도 숨결 주기는 고리 길이를 나누어 떨어지게 */
    static short[] sea(int seconds) {
        int n = RATE * seconds;
        int fade = RATE; // 1초 겹치기
        float[] a = new float[n + fade];
        Random g = new Random(5);
        double lp1 = 0, lp2 = 0, brown = 0;
        double w1 = 2 * Math.PI / (seconds / 2.0), w2 = 2 * Math.PI / (seconds / 4.0);
        double k1 = 0.08 * 22050 / RATE;
        for (int i = 0; i < a.length; i++) {
            double t = (double) i / RATE;
            double white = g.nextDouble() * 2 - 1;
            brown = (brown + white * 0.02) * 0.999;
            lp1 += (white - lp1) * k1;
            lp2 += (lp1 - lp2) * k1;
            double swell = 0.55 + 0.30 * Math.sin(w1 * t) + 0.15 * Math.sin(w2 * t + 1.3);
            a[i] = (float) (brown * 3.0 + lp2 * 1.4 * swell * swell);
        }
        float m = 1e-6f;
        for (float v : a) m = Math.max(m, Math.abs(v));
        for (int i = 0; i < a.length; i++) a[i] = a[i] / m * 0.55f;
        // 가까이서 사각거리는 잔 알갱이
        for (int k = 0; k < seconds * 14; k++) {
            int at = (int) (g.nextDouble() * (n - RATE / 10));
            bandGrain(a, at, (int) (RATE * (0.002 + g.nextDouble() * 0.004)), 1800 + g.nextDouble() * 3500, 2, (float) (0.04 + g.nextDouble() * 0.08), g);
        }
        // 보글보글 거품 줄기
        for (int k = 0; k < seconds / 3; k++) {
            int at = (int) (g.nextDouble() * (n - RATE));
            int cnt = 3 + g.nextInt(4);
            float hz = 900 + g.nextFloat() * 600;
            for (int j = 0; j < cnt; j++) addScaled(a, drop(hz * (1 + j * 0.08f)), at + (int) (RATE * (j * 0.05 + g.nextDouble() * 0.03)), 0.10f);
        }
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            if (i < fade) {
                float k = (float) i / fade;
                out[i] = a[i] * k + a[n + i] * (1 - k);
            } else out[i] = a[i];
        }
        return pcm(out, 0.55f);
    }

    /** 사료 먹는 소리: 낮은 물방울 '뽁' + 아주 짧은 종이 바삭 알갱이 하나(왁뿌의 축소판) */
    static short[] eat() {
        short[] dr = drop(520);
        float[] a = new float[(int) (RATE * 0.16)];
        addScaled(a, dr, 0, 0.7f);
        bandGrain(a, (int) (RATE * 0.004), (int) (RATE * 0.006), 3200, 2.0, 0.25f, new Random(5));
        return pcm(a, 0.6f);
    }

    /**
     * 알이 깰 때 종이 펴는 '촥': 네 귀가 차례로 펴지는 바삭 알갱이 넷(0.12초 간격, 점점 밝게) + 펼쳐질 때의 부드러운 종이 쓸림 + 작은 둔탁 몸통
     */
    static short[] unfold() {
        float[] a = new float[(int) (RATE * 0.75)];
        Random g = new Random(23);
        for (int k = 0; k < 4; k++) {
            int at = (int) (RATE * (0.02 + k * 0.12));
            for (int j = 0; j < 5; j++) bandGrain(a, at + (int) (RATE * j * 0.007), (int) (RATE * (0.006 + g.nextDouble() * 0.006)), 2600 + k * 450 + g.nextDouble() * 900, 1.6, 0.22f + 0.04f * k, g);
            bandGrain(a, at, (int) (RATE * 0.07), 1500 + k * 200, 0.7, 0.07f, g);   // 쓸림
            lowNoise(a, at / (double) RATE, 0.05, 260, 0.10f, g);
        }
        reverb(a, 0.18f, 0.5f);
        return pcm(a, 0.6f);
    }

    // ── 재료 ──

    /** 물방울 '퐁': 높이가 빠르게 올라가는 사인 + 짧은 감쇠 */
    static short[] drop(float baseHz) {
        int n = (int) (RATE * 0.20);
        float[] a = new float[n];
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            double f = baseHz * (1 + 1.6 * (1 - Math.exp(-t / 0.025)));
            ph += 2 * Math.PI * f / RATE;
            double env = Math.min(1, t / 0.002) * Math.exp(-t / 0.045);
            a[i] = (float) (Math.sin(ph) * env * 0.9 + Math.sin(ph * 2) * env * env * 0.12);
        }
        return pcm(a, 0.8f);
    }

    /** 띠 거름(2극 밴드패스) 잡음 알갱이, 해닝 창 */
    static void bandGrain(float[] a, int at, int len, double hz, double q, float gain, Random g) {
        double w0 = 2 * Math.PI * Math.min(hz, RATE * 0.45) / RATE, alpha = Math.sin(w0) / (2 * q);
        double b0 = alpha, b2 = -alpha, a0 = 1 + alpha, a1 = -2 * Math.cos(w0), a2 = 1 - alpha;
        double x1 = 0, x2 = 0, y1 = 0, y2 = 0;
        for (int i = 0; i < len && at + i < a.length; i++) {
            double x = g.nextDouble() * 2 - 1;
            double y = (b0 * x + b2 * x2 - a1 * y1 - a2 * y2) / a0;
            x2 = x1; x1 = x; y2 = y1; y1 = y;
            double env = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / Math.max(1, len - 1));
            a[at + i] += (float) (y * env * gain * 2.2);
        }
    }

    /** f0→f1로 떨어지는 사인(지수 미끄럼), 빠른 어택·감쇠 */
    static void sweep(float[] a, double delay, double len, double f0, double f1, double glide, float gain) {
        int st = (int) (RATE * delay), n = (int) (RATE * len);
        double ph = 0;
        for (int i = 0; i < n && st + i < a.length; i++) {
            double t = (double) i / RATE;
            double f = f1 + (f0 - f1) * Math.exp(-t / glide);
            ph += 2 * Math.PI * f / RATE;
            double env = Math.min(1, t / 0.0015) * Math.pow(1 - (double) i / n, 2);
            a[st + i] += (float) (Math.sin(ph) * env * gain);
        }
    }

    /** cutoff 아래 저역 잡음 '퍽' */
    static void lowNoise(float[] a, double delay, double len, double cutoff, float gain, Random g) {
        int st = (int) (RATE * delay), n = (int) (RATE * len);
        double k = 1 - Math.exp(-2 * Math.PI * cutoff / RATE), lp = 0, lp2 = 0;
        for (int i = 0; i < n && st + i < a.length; i++) {
            lp += ((g.nextDouble() * 2 - 1) - lp) * k;
            lp2 += (lp - lp2) * k;
            double env = Math.min(1, i / (RATE * 0.001)) * Math.pow(1 - (double) i / n, 1.5);
            a[st + i] += (float) (lp2 * env * gain * 4);
        }
    }

    /** 삼각파 음(따뜻하게), 어택 후 지수 감쇠 */
    static void tone(float[] a, double delay, double hz, double len, float gain, double attack) {
        int st = (int) (RATE * delay), n = (int) (RATE * len);
        for (int i = 0; i < n && st + i < a.length; i++) {
            double t = (double) i / RATE;
            double ph = (t * hz) % 1.0;
            double tri = 4 * Math.abs(ph - 0.5) - 1;
            double env = Math.min(1, t / attack) * Math.exp(-t / (len * 0.35)) * (1 - (double) i / n);
            a[st + i] += (float) (tri * env * gain);
        }
    }

    /** 작은 울림(빗살 4개 + 올패스 2개). mix 0~1, size 0~1 */
    static void reverb(float[] a, float mix, float size) {
        if (mix <= 0) return;
        int[] cd = {1116, 1188, 1277, 1356};
        int[] ad = {556, 441};
        float sc = RATE / 44100f * (0.5f + size);
        float fb = 0.70f + 0.20f * size, damp = 0.3f;
        float[] wet = new float[a.length];
        for (int cdl : cd) {
            int d = Math.max(1, (int) (cdl * sc));
            float[] buf = new float[d];
            float store = 0;
            int p = 0;
            for (int i = 0; i < a.length; i++) {
                float out = buf[p];
                store = out * (1 - damp) + store * damp;
                buf[p] = a[i] + store * fb;
                p = (p + 1) % d;
                wet[i] += out * 0.25f;
            }
        }
        for (int d0 : ad) {
            int d = Math.max(1, (int) (d0 * sc));
            float[] buf = new float[d];
            int p = 0;
            for (int i = 0; i < wet.length; i++) {
                float bo = buf[p];
                float out = -wet[i] + bo;
                buf[p] = wet[i] + bo * 0.5f;
                p = (p + 1) % d;
                wet[i] = out;
            }
        }
        for (int i = 0; i < a.length; i++) a[i] = a[i] * (1 - mix * 0.5f) + wet[i] * mix;
    }

    static void addScaled(float[] a, short[] s, int at, float gain) {
        for (int i = 0; i < s.length && at + i < a.length; i++) a[at + i] += s[i] / 32767f * gain;
    }

    /** 최고값을 peak로 맞춰 16비트로(찢어짐 없게 0.98 안) */
    static short[] pcm(float[] a, float peak) {
        float m = 1e-6f;
        for (float v : a) m = Math.max(m, Math.abs(v));
        short[] s = new short[a.length];
        float k = Math.min(peak, 0.98f) / m * 32767;
        for (int i = 0; i < a.length; i++) s[i] = (short) Math.round(a[i] * k);
        return s;
    }

    /** WAV 파일 바이트(헤더 44바이트 + PCM) */
    static byte[] wav(short[] s) {
        int data = s.length * 2;
        byte[] b = new byte[44 + data];
        put(b, 0, "RIFF"); le32(b, 4, 36 + data); put(b, 8, "WAVE");
        put(b, 12, "fmt "); le32(b, 16, 16); le16(b, 20, 1); le16(b, 22, 1);
        le32(b, 24, RATE); le32(b, 28, RATE * 2); le16(b, 32, 2); le16(b, 34, 16);
        put(b, 36, "data"); le32(b, 40, data);
        for (int i = 0; i < s.length; i++) le16(b, 44 + i * 2, s[i]);
        return b;
    }

    private static void put(byte[] b, int o, String s) { for (int i = 0; i < 4; i++) b[o + i] = (byte) s.charAt(i); }
    private static void le16(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); }
    private static void le32(byte[] b, int o, int v) { le16(b, o, v); le16(b, o + 2, v >> 16); }
}
