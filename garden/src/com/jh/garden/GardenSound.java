package com.jh.garden;

import java.util.Random;

/**
 * 소리를 코드로 합성한다(순수 자바, 소리 파일 없음). 16비트 모노 PCM 22050Hz.
 * Paper World 공용 '왁뿌 느낌' 7성질(숫자는 reef/HANDOFF.md):
 *  1 겉 바삭: 2~16ms 짧은 알갱이, 1.5~6kHz
 *  2 속 둔탁: 170→55Hz로 떨어지는 몸통
 *  3 귀 앞 건조: 잔향 0.04~0.12초 아주 짧게
 *  4 힘 비례: 세게(콤보 높게) 칠수록 알갱이 3→12개
 *  5 매번 다름: 변형 여러 벌 + 재생 속도 ±10~20%
 *  6 잘할수록 맑아짐: 5음계(392Hz부터) 층이 콤보 2마다 하나, 최대 5층, 해방음은 화음
 *  7 입력 즉시: 머리 0ms, 미리 만들어 SoundPool에 올려 둔다
 * 종이 정원 재질: 종이 바삭 알갱이 + 둔탁 몸통 + 작은 물방울 '똑'(물 주기). 꽃비 = 해방음.
 */
final class GardenSound {
    static final int RATE = 22050;
    static final int LEVELS = 3, MAX_LAYERS = 5;
    private static final int[] PENTA = {0, 2, 4, 7, 9};

    private GardenSound() { }

    /** 콤보 → 세기 단계 0..LEVELS-1 */
    static int level(int combo) { return Math.min(LEVELS - 1, Math.max(0, combo - 1) / 4); }

    /** 콤보 → 맑은 층 수(콤보 2마다 1층, 최대 5) */
    static int layers(int combo) { return Math.min(MAX_LAYERS, Math.max(0, combo) / 2); }

    /** 5음계 k번째 음의 재생 속도(392Hz 기준 음을 만들어 두고 SoundPool rate로 올린다, 0.5~2.0) */
    static float noteRate(int k) {
        int semi = PENTA[k % 5] + 12 * (k / 5);
        return (float) Math.min(2.0, Math.pow(2, semi / 12.0));
    }

    /** 톡: 세기 lv(0..2), 변형 variant. 바삭 알갱이 + 둔탁 몸통 + 짧은 건조 잔향 */
    static short[] tap(int lv, int variant) {
        float s = (lv + 1f) / LEVELS;
        int n = (int) (RATE * 0.26);
        float[] a = new float[n];
        Random g = new Random(11 + lv * 31 + variant * 7);
        // 2 속 둔탁: 170→55Hz 사인 몸통
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            double hz = 55 + 115 * Math.exp(-t / 0.035);
            ph += 2 * Math.PI * hz / RATE;
            a[i] += (float) (Math.sin(ph) * Math.min(1, t / 0.0015) * Math.exp(-t / 0.06) * (0.5 + 0.3 * s));
        }
        body(a, 0, (int) (RATE * 0.05), 0.35f, 0.07, 0.014, g);
        // 1·4 겉 바삭: 알갱이 3→12개
        int grains = 3 + Math.round(9 * s) + g.nextInt(2);
        double pos = 0;
        for (int k = 0; k < grains; k++) {
            int len = (int) (RATE * (0.002 + g.nextDouble() * 0.014));
            crackle(a, (int) (RATE * pos), len, (float) (0.55 * Math.pow(0.85, k)), 0.55 + g.nextDouble() * 0.4, g);
            pos += 0.003 + g.nextDouble() * 0.01;
        }
        // 물방울 '똑': 위로 휘는 짧은 사인(세게 칠수록 조금 높게)
        drop(a, (int) (RATE * (0.006 + g.nextDouble() * 0.01)), 650 + 250 * s + g.nextInt(120), 0.35f + 0.15f * s);
        // 3 귀 앞 건조 잔향
        dryVerb(a, 0.04 + 0.08 * g.nextDouble(), 0.18f);
        return pcm(a, 0.8f);
    }

    /** 물방울 하나: hz에서 두 배 가까이 빠르게 올라가며 사라지는 사인 */
    static void drop(float[] a, int at, double hz, float gain) {
        double ph = 0;
        int len = (int) (RATE * 0.05);
        for (int i = 0; i < len && at + i < a.length; i++) {
            double t = (double) i / RATE;
            ph += 2 * Math.PI * hz * (1 + 0.9 * (1 - Math.exp(-t / 0.012))) / RATE;
            a[at + i] += (float) (Math.sin(ph) * Math.min(1, t / 0.001) * Math.exp(-t / 0.014) * gain);
        }
    }

    /** 맑은 층 한 음(392Hz 사인 + 배음, 짧게). noteRate로 높이를 바꿔 튼다 */
    static short[] chime() {
        int n = (int) (RATE * 0.5);
        float[] a = new float[n];
        double ph = 0, ph2 = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            ph += 2 * Math.PI * 392 / RATE;
            ph2 += 2 * Math.PI * 392 * 1.004 / RATE;
            double v = Math.sin(ph) + 0.22 * Math.sin(2 * ph) + 0.06 * Math.sin(3 * ph) + 0.4 * Math.sin(ph2);
            a[i] += (float) (v * Math.min(1, t / 0.002) * Math.exp(-t / 0.16));
        }
        dryVerb(a, 0.07, 0.15f);
        return pcm(a, 0.5f);
    }

    /** 해방음: 5음계 화음이 차례로 번지는 소리 */
    static short[] release() {
        int n = (int) (RATE * 1.4);
        float[] a = new float[n];
        int[] notes = {0, 4, 7, 12, 16};
        for (int k = 0; k < notes.length; k++) {
            int st = (int) (RATE * 0.05 * k);
            double hz = 392 * Math.pow(2, notes[k] / 12.0), ph = 0;
            for (int i = 0; st + i < n; i++) {
                double t = (double) i / RATE;
                ph += 2 * Math.PI * hz / RATE;
                a[st + i] += (float) ((Math.sin(ph) + 0.2 * Math.sin(2 * ph)) * Math.min(1, t / 0.003) * Math.exp(-t / 0.45) * 0.3);
            }
        }
        Random g = new Random(5);
        for (int k = 0; k < 14; k++) crackle(a, (int) (RATE * (0.01 + k * 0.03)), (int) (RATE * 0.006), 0.25f, 0.7, g);
        dryVerb(a, 0.11, 0.2f);
        return pcm(a, 0.75f);
    }

    /** 짧은 메아리 두 번(귀 앞처럼 건조하게) */
    static void dryVerb(float[] a, double sec, float gain) {
        int d1 = (int) (RATE * sec), d2 = (int) (RATE * sec * 1.7);
        for (int i = a.length - 1; i >= 0; i--) {
            if (i >= d1) a[i] += a[i - d1] * gain;
            if (i >= d2) a[i] += a[i - d2] * gain * 0.5f;
        }
    }

    /** 낮게 거른 잡음 덩어리(몸통·바람). lp 작을수록 둔하게, decay(초)로 줄어듦 */
    static void body(float[] a, int at, int len, float gain, double lp, double decay, Random g) {
        double y = 0, y2 = 0;
        for (int i = 0; i < len && at + i < a.length; i++) {
            double t = (double) i / RATE;
            y += (g.nextDouble() * 2 - 1 - y) * lp;
            y2 += (y - y2) * lp;
            double env = Math.min(1, t / 0.002) * Math.exp(-t / decay);
            a[at + i] += (float) (y2 * env * gain * 6);
        }
    }

    /** 띠로 거른 짧은 잡음 알갱이. bright 0~1: 클수록 사각사각(1.5~6kHz 쪽) */
    static void crackle(float[] a, int at, int len, float gain, double bright, Random g) {
        double hp = 0, lp = 0, prev = 0;
        for (int i = 0; i < len && at + i < a.length; i++) {
            double x = g.nextDouble() * 2 - 1;
            hp = 0.85 * (hp + x - prev);
            prev = x;
            lp += (hp - lp) * bright;
            double env = Math.sin(Math.PI * i / Math.max(1, len));
            a[at + i] += (float) (lp * env * env * gain);
        }
    }

    static short[] pcm(float[] a, float peak) {
        float m = 1e-6f;
        for (float v : a) m = Math.max(m, Math.abs(v));
        short[] s = new short[a.length];
        for (int i = 0; i < a.length; i++) s[i] = (short) Math.round(a[i] / m * peak * 32767);
        return s;
    }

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
