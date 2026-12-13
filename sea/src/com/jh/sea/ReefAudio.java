package com.jh.sea;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;

/**
 * 소리 재생. ReefSound가 만든 소리를 처음 한 번 캐시 폴더에 WAV로 써 두고 SoundPool로 튼다.
 * 휴대폰이 무음·진동이면 소리를 내지 않는다. 물소리는 배경화면이 보이는 동안만.
 * 설정: prefs "sfx"(톡 소리, 기본 켬), "sea"(물소리, 기본 끔 — 홈 화면에서 갑자기 소리가 나면 놀라니까)
 */
final class ReefAudio {
    private static ReefAudio inst;
    /** 소리를 바꾸면 올린다(캐시 WAV를 새로 씀) */
    private static final String VER = "v3wak";

    private final Context app;
    private final AudioManager am;
    private final Random rnd = new Random();
    private SoundPool pool;
    private final int[][] sTap = new int[ReefSound.TAP_LEVELS][ReefSound.TAP_VARIANTS];
    private final int[] sRelease = new int[4];
    private int sChime, sTick, sFifth, sSub, sSparkle, sSea, sEat, sUnfold;
    private long lastEatAt;
    private int seaStream, lastVariant = -1;
    private int seaUsers;
    private final java.util.Set<Integer> loaded = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    static synchronized ReefAudio get(Context c) {
        if (inst == null) inst = new ReefAudio(c.getApplicationContext());
        return inst;
    }

    private ReefAudio(Context app) {
        this.app = app;
        this.am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
    }

    static boolean sfxOn(Context c) { return Store.prefs(c).getBoolean("sfx", true); }
    static boolean seaOn(Context c) { return Store.prefs(c).getBoolean("sea", false); }

    private boolean audible() {
        return am == null || am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
    }

    /** 처음 한 번: 소리를 합성해 캐시에 쓰고 SoundPool에 올린다(합성은 뒤 스레드에서) */
    private void ensure() {
        if (pool != null) return;
        pool = new SoundPool.Builder()
                .setMaxStreams(12)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        final SoundPool sp = pool;
        sp.setOnLoadCompleteListener((p, id, status) -> {
            if (status == 0) loaded.add(id);
            synchronized (ReefAudio.this) {
                if (id == sSea && seaUsers > 0 && seaStream == 0) startSeaNow();
            }
        });
        new Thread(() -> {
            // 톡부터(가장 먼저 필요)
            int mid = ReefSound.level(ReefSound.strength(1));
            for (int v = 0; v < ReefSound.TAP_VARIANTS; v++) { final int vv = v; sTap[mid][v] = sp.load(file("tap" + mid + v, () -> ReefSound.tap(ReefSound.levelStrength(mid), vv)), 1); }
            for (int lv = 0; lv < ReefSound.TAP_LEVELS; lv++) {
                if (lv == mid) continue;
                final int l = lv;
                for (int v = 0; v < ReefSound.TAP_VARIANTS; v++) { final int vv = v; sTap[lv][v] = sp.load(file("tap" + lv + v, () -> ReefSound.tap(ReefSound.levelStrength(l), vv)), 1); }
            }
            sEat = sp.load(file("eat", ReefSound::eat), 1);
            sUnfold = sp.load(file("unfold", ReefSound::unfold), 1);
            sChime = sp.load(file("chime", ReefSound::chime), 1);
            sTick = sp.load(file("tick", ReefSound::tick), 1);
            sFifth = sp.load(file("fifth", ReefSound::fifth), 1);
            sSub = sp.load(file("sub", ReefSound::sub), 1);
            sSparkle = sp.load(file("sparkle", ReefSound::sparkle), 1);
            for (int gr = 0; gr < sRelease.length; gr++) { final int g = gr; sRelease[gr] = sp.load(file("release" + gr, () -> ReefSound.release(g)), 1); }
            int sea = sp.load(file("sea", () -> ReefSound.sea(8)), 1);
            synchronized (ReefAudio.this) { sSea = sea; }
        }, "reef-sound").start();
    }

    private interface Gen { short[] make(); }

    private String file(String name, Gen g) {
        File f = new File(app.getCacheDir(), "snd_" + name + "_" + VER + ".wav");
        if (!f.exists()) {
            File tmp = new File(f.getPath() + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(ReefSound.wav(g.make()));
            } catch (Exception ignored) { }
            tmp.renameTo(f);
        }
        return f.getAbsolutePath();
    }

    private boolean ready(int id) { return id > 0 && loaded.contains(id); }

    private void play(int id, float vol, float pan, int pri, float rate) {
        if (!ready(id)) return;
        float l = vol * (float) Math.cos(pan * Math.PI / 2) * 1.41f, r = vol * (float) Math.sin(pan * Math.PI / 2) * 1.41f;
        pool.play(id, Math.min(1, l), Math.min(1, r), pri, 0, Math.max(0.5f, Math.min(2f, rate)));
    }

    /**
     * 톡 소리("왁뿌 느낌"). 콤보가 오를수록 세지고(알갱이·몸통), 콤보 2마다 맑은 층이 하나씩 겹친다(최대 5층).
     * shower면 해방음 화음. pan 0~1: 톡한 가로 위치 → 그쪽 귀에 가깝게. 맑은 층은 가운데 쪽으로 반쯤 모은다
     */
    synchronized void tap(int combo, boolean shower, float pan) {
        if (!sfxOn(app) || !audible()) return;
        ensure();
        pan = Math.max(0, Math.min(1, pan));
        float s = ReefSound.strength(Math.max(1, combo));
        int lv = ReefSound.level(s);
        int v = rnd.nextInt(ReefSound.TAP_VARIANTS);
        if (v == lastVariant) v = (v + 1 + rnd.nextInt(ReefSound.TAP_VARIANTS - 1)) % ReefSound.TAP_VARIANTS;
        lastVariant = v;
        play(sTap[lv][v], 0.55f + 0.25f * s, pan, 1, 0.88f + rnd.nextFloat() * 0.24f);
        int layers = ReefSound.layers(combo);
        float note = ReefSound.noteRate(combo), cp = 0.5f + (pan - 0.5f) * 0.5f;
        if (layers >= 1) play(sChime, 0.32f, cp, 1, note);
        if (layers >= 2) play(sTick, 0.22f, pan, 1, 1f);
        if (layers >= 3) play(sFifth, 0.22f, cp, 1, note);
        if (layers >= 4) play(sSub, 0.25f, 0.5f, 1, note);
        if (layers >= 5) play(sSparkle, 0.2f, cp, 1, 1f);
        if (shower) play(sRelease[combo <= 0 ? 0 : ReefSound.releaseGrade(combo)], 0.6f, 0.5f, 2, 1f);
    }

    /** 물고기가 사료를 먹음: 작고 부드러운 '뽁'(겹치지 않게 90ms 간격, 높이·크기 조금씩 다르게) */
    synchronized void eat(float pan) {
        if (!sfxOn(app) || !audible()) return;
        ensure();
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastEatAt < 90) return;
        lastEatAt = now;
        play(sEat, 0.16f + rnd.nextFloat() * 0.08f, Math.max(0, Math.min(1, pan)), 0, 0.85f + rnd.nextFloat() * 0.4f);
    }

    /** 새끼가 태어남·다 자람: 맑은 층 두 음(392 + 5도). 알에서 깼으면 종이 펴는 '촥'을 먼저 */
    synchronized void baby() {
        boolean unfold = ReefScene.takeUnfold(), party = ReefScene.takeCelebrate();
        if (!sfxOn(app) || !audible()) return;
        ensure();
        if (unfold) play(sUnfold, 0.5f, 0.5f, 1, 0.95f + rnd.nextFloat() * 0.1f);
        if (party) {   // 특별한 순간: 소나기 해방음 화음 + 반짝이(조금 높게)
            play(sRelease[2], 0.55f, 0.5f, 2, 1.06f);
            play(sSparkle, 0.3f, 0.5f, 1, 1.2f);
            return;
        }
        play(sChime, 0.3f, 0.5f, 1, 1.5f);
        play(sFifth, 0.25f, 0.5f, 1, 1.5f);
        play(sSparkle, 0.18f, 0.5f, 1, 1f);
    }

    /** 배경화면이 보이기 시작함 */
    synchronized void seaStart() {
        seaUsers++;
        if (sfxOn(app) || seaOn(app)) ensure(); // 첫 톡 전에 미리 불러 두기
        if (seaOn(app) && audible() && seaStream == 0) startSeaNow();
    }

    /** 배경화면이 안 보이게 됨 */
    synchronized void seaStop() {
        seaUsers = Math.max(0, seaUsers - 1);
        if (seaUsers == 0) stopSeaNow();
    }

    /** 설정을 바꿨을 때 바로 반영 */
    synchronized void refresh() {
        if (seaUsers > 0 && seaOn(app) && audible()) { ensure(); if (seaStream == 0) startSeaNow(); }
        else stopSeaNow();
    }

    private void startSeaNow() {
        if (pool == null || !ready(sSea) || !seaOn(app)) return;
        seaStream = pool.play(sSea, 0.32f, 0.32f, 0, -1, 1f);
    }

    private void stopSeaNow() {
        if (pool != null && seaStream != 0) pool.stop(seaStream);
        seaStream = 0;
    }
}
