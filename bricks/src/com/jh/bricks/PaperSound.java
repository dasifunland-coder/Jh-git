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
        double pos = 0;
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
        int[] notes = {0, 4, 7, 12};
        for (int k = 0; k < notes.length; k++) {
            int st = (int) (RATE * (0.62 + 0.08 * k));
            double hz = 660 * Math.pow(2, notes[k] / 12.0), ph = 0;
            for (int i = 0; st + i < n; i++) {
                double t = (double) i / RATE;
                ph += 2 * Math.PI * hz / RATE;
                a[st + i] += (float) (Math.sin(ph) * Math.min(1, t / 0.003) * Math.exp(-t / 0.18) * 0.32);
            }
        }
        return pcm(a, 0.8f);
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
