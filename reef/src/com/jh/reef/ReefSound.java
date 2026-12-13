package com.jh.reef;

import java.util.Random;

/**
 * 소리를 코드로 합성한다(순수 자바, 소리 파일 없음). 16비트 모노 PCM.
 * - drop: 물방울 '퐁'. 거품이 터질 때처럼 높이가 빠르게 올라가는 사인파 + 짧은 감쇠
 * - shower: 콤보 소나기·손님 친구 때의 물방울 아르페지오(5음계)
 * - sea: 잔잔한 물소리 고리. 거른 잡음에 느린 파도 숨결, 이음매 없이 돌게 끝을 겹쳐 놓는다
 */
final class ReefSound {
    static final int RATE = 22050;

    private ReefSound() { }

    /** 5음계 반음 간격. 콤보가 오를수록 이 순서로 높아진다 */
    private static final int[] PENTA = {0, 2, 4, 7, 9};

    /** 콤보 n번째 톡의 재생 속도(SoundPool rate 0.5~2.0) */
    static float comboRate(int combo) {
        int k = Math.max(0, combo - 1) % 10;
        int semi = PENTA[k % 5] + 12 * (k / 5);
        return (float) Math.min(2.0, Math.pow(2, semi / 12.0) * 0.84);
    }

    static short[] drop(float baseHz) {
        int n = (int) (RATE * 0.20);
        float[] a = new float[n];
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            double f = baseHz * (1 + 1.6 * (1 - Math.exp(-t / 0.025)));
            ph += 2 * Math.PI * f / RATE;
            double env = Math.min(1, t / 0.002) * Math.exp(-t / 0.045);
            // 아주 짧은 '톡' 머리
            double click = Math.exp(-t / 0.003) * Math.sin(2 * Math.PI * 180 * t) * 0.25;
            a[i] = (float) (Math.sin(ph) * env * 0.9 + Math.sin(ph * 2) * env * env * 0.12 + click);
        }
        return pcm(a, 0.8f);
    }

    /**
     * 톡 소리(ASMR): 귀 바로 옆에서 나는 것처럼 또렷하게.
     * 물방울 '퐁' + 종이 바스락 알갱이 + 뒤따르는 작은 거품 톡톡. variant마다 알갱이 배치가 달라 반복해도 덜 질린다
     */
    static short[] tap(float baseHz) { return tap(baseHz, 0); }

    static short[] tap(float baseHz, int variant) {
        int n = (int) (RATE * 0.32);
        float[] a = new float[n];
        short[] d = drop(baseHz * (1 + 0.04f * (variant - 1)));
        for (int i = 0; i < d.length; i++) a[i] = d[i] / 32767f * 0.85f;
        Random g = new Random(9 + variant * 31);
        // 종이 바스락: 짧은 잡음 알갱이 8~11개, 점점 작아짐
        int grains = 8 + g.nextInt(4);
        double pos = 0;
        for (int k = 0; k < grains; k++) {
            int at = (int) (RATE * pos);
            pos += 0.004 + g.nextDouble() * 0.012;
            crackle(a, at, (int) (RATE * (0.003 + g.nextDouble() * 0.007)), (float) (0.38 * Math.pow(0.80, k)), 0.5 + g.nextDouble() * 0.3, g);
        }
        // 뒤따르는 작은 거품 2~3개(높고 작게)
        int bubbles = 2 + g.nextInt(2);
        for (int k = 0; k < bubbles; k++) {
            int at = (int) (RATE * (0.06 + k * 0.035 + g.nextDouble() * 0.02));
            short[] b = drop(baseHz * (1.7f + g.nextFloat() * 0.9f));
            float gain = 0.22f / (k + 1);
            for (int i = 0; i < b.length && at + i < n; i++) a[at + i] += b[i] / 32767f * gain * (i < b.length / 2 ? 1 : 0.6f);
        }
        return pcm(a, 0.85f);
    }

    /** 띠로 거른 짧은 잡음 알갱이(종이·물 튀김 질감). bright 0~1: 클수록 사각사각 */
    static void crackle(float[] a, int at, int len, float gain, double bright, Random g) {
        double hp = 0, lp = 0, prev = 0;
        for (int i = 0; i < len && at + i < a.length; i++) {
            double x = g.nextDouble() * 2 - 1;
            hp = 0.85 * (hp + x - prev); prev = x;   // 저음 깎기
            lp += (hp - lp) * bright;                 // 쇳소리 깎기
            double env = Math.sin(Math.PI * i / len);
            a[at + i] += (float) (lp * env * env * gain);
        }
    }

    static short[] shower() {
        int n = (int) (RATE * 0.9);
        float[] a = new float[n];
        int[] notes = {0, 4, 7, 12, 16};
        for (int k = 0; k < notes.length; k++) {
            int start = (int) (RATE * 0.07 * k);
            short[] d = drop((float) (820 * Math.pow(2, notes[k] / 12.0)));
            float g = 0.75f - k * 0.08f;
            for (int i = 0; i < d.length && start + i < n; i++) a[start + i] += d[i] / 32767f * g;
        }
        return pcm(a, 0.8f);
    }

    /** 잔잔한 물소리 고리(seconds 초). 파도 숨결 주기는 고리 길이를 나누어 떨어지게 */
    static short[] sea(int seconds) {
        int n = RATE * seconds;
        int fade = RATE; // 1초 겹치기
        float[] a = new float[n + fade];
        Random g = new Random(5);
        double lp1 = 0, lp2 = 0, brown = 0;
        double w1 = 2 * Math.PI / (seconds / 2.0), w2 = 2 * Math.PI / (seconds / 3.0);
        for (int i = 0; i < a.length; i++) {
            double t = (double) i / RATE;
            double white = g.nextDouble() * 2 - 1;
            brown = (brown + white * 0.02) * 0.998;
            lp1 += (white - lp1) * 0.08;   // 쏴아(밝은 결)
            lp2 += (lp1 - lp2) * 0.08;
            double swell = 0.55 + 0.30 * Math.sin(w1 * t) + 0.15 * Math.sin(w2 * t + 1.3);
            a[i] = (float) (brown * 3.0 + lp2 * 1.4 * swell * swell);
        }
        // ASMR 층 1: 가까이서 사각거리는 잔 알갱이(산호초의 톡톡 소리 같은)
        float[] fine = new float[a.length];
        for (int k = 0; k < seconds * 14; k++) {
            int at = (int) (g.nextDouble() * (n - RATE / 10));
            crackle(fine, at, (int) (RATE * (0.001 + g.nextDouble() * 0.003)), (float) (0.05 + g.nextDouble() * 0.10), 0.6 + g.nextDouble() * 0.3, g);
        }
        // ASMR 층 2: 보글보글 거품 줄기(짧게 이어지는 높은 물방울 3~6개)
        for (int k = 0; k < seconds / 3; k++) {
            int at = (int) (g.nextDouble() * (n - RATE));
            int cnt = 3 + g.nextInt(4);
            float hz = 900 + g.nextFloat() * 600;
            for (int j = 0; j < cnt; j++) {
                short[] d = drop(hz * (1 + j * 0.08f));
                int st = at + (int) (RATE * (j * 0.05 + g.nextDouble() * 0.03));
                for (int i = 0; i < d.length && st + i < fine.length; i++) fine[st + i] += d[i] / 32767f * 0.10f;
            }
        }
        // 멀리서 큰 거품 몇 개
        for (int k = 0; k < seconds / 2; k++) {
            int at = (int) (g.nextDouble() * (n - RATE / 4));
            short[] d = drop(500 + g.nextFloat() * 500);
            for (int i = 0; i < d.length; i++) a[at + i] += d[i] / 32767f * 0.08f;
        }
        // 바닥 물소리는 정규화해서 섞고, 가까운 층은 그 위에 또렷하게
        float m = 1e-6f;
        for (float v : a) m = Math.max(m, Math.abs(v));
        for (int i = 0; i < a.length; i++) a[i] = a[i] / m * 0.55f + fine[i];
        // 끝 1초를 처음 1초에 섞어 이음매 없앰
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            if (i < fade) {
                float k = (float) i / fade;
                out[i] = a[i] * k + a[n + i] * (1 - k);
            } else out[i] = a[i];
        }
        return pcm(out, 0.55f);
    }

    /** 최고값을 peak로 맞춰 16비트로 */
    static short[] pcm(float[] a, float peak) {
        float m = 1e-6f;
        for (float v : a) m = Math.max(m, Math.abs(v));
        short[] s = new short[a.length];
        for (int i = 0; i < a.length; i++) s[i] = (short) Math.round(a[i] / m * peak * 32767);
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
