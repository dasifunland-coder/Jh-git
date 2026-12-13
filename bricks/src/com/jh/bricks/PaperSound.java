package com.jh.bricks;

import java.util.Random;

/**
 * 종이 소리를 코드로 합성한다(순수 자바, 소리 파일 없음). 16비트 모노 PCM.
 * - tap: 구긴 종이공이 '톡' 튀는 소리. 짧은 둔탁한 머리 + 바스락 알갱이
 * - tear: 벽지가 '쫘악' 찢기는 소리. 잘게 이어지는 거른 잡음 알갱이가 점점 빨라졌다 멎음
 * - layer: 한 겹을 통째로 벗길 때 길게 쭉 + 끝에 5음계 '띵'
 */
final class PaperSound {
    static final int RATE = 22050;

    private PaperSound() { }

    private static final int[] PENTA = {0, 2, 4, 7, 9};

    /** 콤보 n번째 톡의 재생 속도(SoundPool rate 0.5~2.0) */
    static float comboRate(int combo) {
        int k = Math.max(0, combo - 1) % 10;
        int semi = PENTA[k % 5] + 12 * (k / 5);
        return (float) Math.min(2.0, Math.pow(2, semi / 12.0) * 0.84);
    }

    static short[] tap(int variant) {
        int n = (int) (RATE * 0.22);
        float[] a = new float[n];
        Random g = new Random(3 + variant * 17);
        double ph = 0;
        float hz = 230 + variant * 25;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            ph += 2 * Math.PI * hz * (1 + 0.6 * Math.exp(-t / 0.01)) / RATE;
            a[i] += (float) (Math.sin(ph) * Math.exp(-t / 0.028) * 0.55);
        }
        // 종이공 몸통이 부딪는 둔탁한 '퍽'(낮게 거른 잡음)
        body(a, 0, (int) (RATE * 0.06), 0.55f, 0.06, 0.012, g);
        int grains = 6 + g.nextInt(4);
        double pos = 0.002;
        for (int k = 0; k < grains; k++) {
            crackle(a, (int) (RATE * pos), (int) (RATE * (0.003 + g.nextDouble() * 0.008)), (float) (0.45 * Math.pow(0.78, k)), 0.45 + g.nextDouble() * 0.35, g);
            pos += 0.005 + g.nextDouble() * 0.014;
        }
        return pcm(a, 0.8f);
    }

    static short[] tear(int variant) {
        float len = 0.30f + variant * 0.05f;
        int n = (int) (RATE * len);
        float[] a = new float[n];
        Random g = new Random(41 + variant * 7);
        // 처음 '툭' 끊어지는 소리 + 찢기는 동안 깔리는 '쉬익' 몸통
        crackle(a, 0, (int) (RATE * 0.006), 1.1f, 0.35, g);
        body(a, (int) (RATE * 0.004), (int) (RATE * (len - 0.03)), 0.32f, 0.10, len * 0.35, g);
        double pos = 0.004;
        while (pos < len - 0.01) {
            double k = pos / len;
            // 앞쪽은 촘촘하고 크게, 끝으로 갈수록 성기고 작게
            double env = Math.sin(Math.PI * Math.min(1, k * 1.6 + 0.08)) * (1 - k * 0.6);
            crackle(a, (int) (RATE * pos), (int) (RATE * (0.002 + g.nextDouble() * 0.005)), (float) (env * (0.4 + g.nextDouble() * 0.6)), 0.55 + g.nextDouble() * 0.35, g);
            pos += 0.0018 + g.nextDouble() * 0.004 + k * 0.006;
        }
        return pcm(a, 0.75f);
    }

    static short[] layer() {
        int n = (int) (RATE * 1.3);
        float[] a = new float[n];
        Random g = new Random(77);
        double pos = 0;
        while (pos < 0.75) {
            double env = Math.sin(Math.PI * pos / 0.75);
            crackle(a, (int) (RATE * pos), (int) (RATE * (0.002 + g.nextDouble() * 0.006)), (float) (env * 0.5), 0.5 + g.nextDouble() * 0.35, g);
            pos += 0.0015 + g.nextDouble() * 0.003;
        }
        body(a, 0, (int) (RATE * 0.8), 0.35f, 0.07, 0.3, g);
        // 큰 종이가 '휘릭' 넘어가는 바람 소리
        body(a, (int) (RATE * 0.55), (int) (RATE * 0.35), 0.3f, 0.025, 0.12, g);
        // 오르골 같은 4음(배음 조금, 살짝 어긋난 두 줄로 따뜻하게)
        int[] notes = {0, 4, 7, 12};
        for (int k = 0; k < notes.length; k++) {
            int st = (int) (RATE * (0.66 + 0.09 * k));
            double hz = 784 * Math.pow(2, notes[k] / 12.0), ph = 0, ph2 = 0;
            for (int i = 0; st + i < n; i++) {
                double t = (double) i / RATE;
                ph += 2 * Math.PI * hz / RATE;
                ph2 += 2 * Math.PI * hz * 1.003 / RATE;
                double v = Math.sin(ph) + 0.25 * Math.sin(2 * ph) + 0.08 * Math.sin(3 * ph) + 0.5 * Math.sin(ph2);
                a[st + i] += (float) (v * Math.min(1, t / 0.002) * Math.exp(-t / 0.22) * 0.2);
            }
        }
        return pcm(a, 0.8f);
    }

    /** 칸을 맞혔는데 안 찢어짐: 짧고 묵직한 '툭' + 바스락 두어 알 */
    static short[] hit(int variant) {
        int n = (int) (RATE * 0.12);
        float[] a = new float[n];
        Random g = new Random(9 + variant * 23);
        body(a, 0, (int) (RATE * 0.05), 0.8f, 0.09 + variant * 0.02, 0.01, g);
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            ph += 2 * Math.PI * (150 + variant * 20) * (1 + Math.exp(-t / 0.006)) / RATE;
            a[i] += (float) (Math.sin(ph) * Math.exp(-t / 0.018) * 0.4);
        }
        for (int k = 0; k < 3; k++) crackle(a, (int) (RATE * (0.004 + k * 0.011)), (int) (RATE * 0.004), 0.3f, 0.6, g);
        return pcm(a, 0.6f);
    }

    // ── v8: 새 공·특수 칸 소리('왁뿌' 7성질: 겉 바삭·속 둔탁·건조·힘 비례·매번 다름·잘할수록 맑게·즉시) ──

    /** 종이학이 칸을 뚫음: 짧게 '휙' 스치는 높은 바람 + 날개 파닥 두 번 */
    static short[] crane(int variant) {
        int n = (int) (RATE * 0.16);
        float[] a = new float[n];
        Random g = new Random(101 + variant * 13);
        body(a, 0, (int) (RATE * 0.12), 0.35f, 0.35 + variant * 0.08, 0.05, g);
        for (int k = 0; k < 2; k++) crackle(a, (int) (RATE * (0.01 + k * 0.045)), (int) (RATE * 0.012), 0.55f, 0.75, g);
        return pcm(a, 0.55f);
    }

    /** 딱지가 칸을 침: 바닥에 '딱!' 내리친 듯 낮고 단단한 몸통 + 날카로운 머리 */
    static short[] ddakji(int variant) {
        int n = (int) (RATE * 0.16);
        float[] a = new float[n];
        Random g = new Random(131 + variant * 29);
        crackle(a, 0, (int) (RATE * 0.004), 1.4f, 0.8, g);
        body(a, 0, (int) (RATE * 0.09), 1.0f, 0.05 + variant * 0.01, 0.022, g);
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            ph += 2 * Math.PI * (95 + variant * 12) * (1 + 1.5 * Math.exp(-t / 0.005)) / RATE;
            a[i] += (float) (Math.sin(ph) * Math.exp(-t / 0.03) * 0.7);
        }
        return pcm(a, 0.85f);
    }

    /** 종이별이 갈라짐: '찰랑' 5음계 두 음 + 사각 알갱이 */
    static short[] star(int variant) {
        int n = (int) (RATE * 0.4);
        float[] a = new float[n];
        Random g = new Random(151 + variant * 31);
        crackle(a, 0, (int) (RATE * 0.006), 0.6f, 0.85, g);
        int[] nt = variant == 0 ? new int[]{0, 7} : new int[]{4, 9};
        for (int k = 0; k < 2; k++) {
            int st = (int) (RATE * 0.03 * k);
            double hz = 1046 * Math.pow(2, nt[k] / 12.0), ph = 0;
            for (int i = 0; st + i < n; i++) {
                double t = (double) i / RATE;
                ph += 2 * Math.PI * hz / RATE;
                a[st + i] += (float) ((Math.sin(ph) + 0.2 * Math.sin(3 * ph)) * Math.min(1, t / 0.002) * Math.exp(-t / 0.12) * 0.3);
            }
        }
        return pcm(a, 0.5f);
    }

    /** 물 얼룩 터짐: '촵' 물방울(음이 쭉 내려감) + 젖은 종이 '푹' */
    static short[] water(int variant) {
        int n = (int) (RATE * 0.3);
        float[] a = new float[n];
        Random g = new Random(171 + variant * 37);
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            double hz = (520 + variant * 60) * Math.exp(-t / 0.04) + 240;
            ph += 2 * Math.PI * hz / RATE;
            a[i] += (float) (Math.sin(ph) * Math.min(1, t / 0.003) * Math.exp(-t / 0.06) * 0.6);
        }
        body(a, (int) (RATE * 0.01), (int) (RATE * 0.12), 0.45f, 0.04, 0.04, g);
        for (int k = 0; k < 3; k++) {
            int st = (int) (RATE * (0.08 + k * 0.05 + g.nextDouble() * 0.02));
            double hz = 900 + g.nextDouble() * 500, p2 = 0;
            for (int i = 0; st + i < n && i < RATE * 0.04; i++) {
                double t = (double) i / RATE;
                p2 += 2 * Math.PI * hz * (1 + t * 8) / RATE;
                a[st + i] += (float) (Math.sin(p2) * Math.exp(-t / 0.012) * 0.18);
            }
        }
        return pcm(a, 0.6f);
    }

    /** 압정 튕김: 쇠붙이 '팅'(어긋난 배음) + 둘레가 뜯기는 '쫙' */
    static short[] pin(int variant) {
        int n = (int) (RATE * 0.5);
        float[] a = new float[n];
        Random g = new Random(191 + variant * 41);
        double[] ratio = {1, 2.76, 5.4};
        double base = 1760 + variant * 140;
        for (int k = 0; k < ratio.length; k++) {
            double ph = 0;
            for (int i = 0; i < n; i++) {
                double t = (double) i / RATE;
                ph += 2 * Math.PI * base * ratio[k] / RATE;
                a[i] += (float) (Math.sin(ph) * Math.min(1, t / 0.001) * Math.exp(-t / (0.16 / (k + 1))) * 0.22 / (k + 1));
            }
        }
        double pos = 0.01;
        while (pos < 0.2) {
            crackle(a, (int) (RATE * pos), (int) (RATE * (0.002 + g.nextDouble() * 0.004)), (float) (0.7 * (1 - pos / 0.2)), 0.6, g);
            pos += 0.003 + g.nextDouble() * 0.004;
        }
        return pcm(a, 0.7f);
    }

    /** 낮게 거른 잡음 덩어리(종이 몸통·바람). lp 작을수록 둔하게, decay(초)로 줄어듦 */
    static void body(float[] a, int at, int len, float gain, double lp, double decay, Random g) {
        double y = 0, y2 = 0;
        for (int i = 0; i < len && at + i < a.length; i++) {
            double t = (double) i / RATE;
            y += (g.nextDouble() * 2 - 1 - y) * lp;
            y2 += (y - y2) * lp;
            double env = Math.min(1, t / 0.002) * Math.exp(-t / decay);
            if (i > len - RATE * 0.01) env *= (len - i) / (RATE * 0.01);
            a[at + i] += (float) (y2 * env * gain * 6);
        }
    }

    /** 띠로 거른 짧은 잡음 알갱이. bright 0~1: 클수록 사각사각 */
    static void crackle(float[] a, int at, int len, float gain, double bright, Random g) {
        double hp = 0, lp = 0, prev = 0;
        for (int i = 0; i < len && at + i < a.length; i++) {
            double x = g.nextDouble() * 2 - 1;
            hp = 0.85 * (hp + x - prev); prev = x;
            lp += (hp - lp) * bright;
            double env = Math.sin(Math.PI * i / len);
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
