package com.jh.reef;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 소리 재생. ReefSound가 만든 소리를 처음 한 번 캐시 폴더에 WAV로 써 두고 SoundPool로 튼다.
 * 휴대폰이 무음·진동이면 소리를 내지 않는다. 물소리는 배경화면이 보이는 동안만.
 * 설정: prefs "sfx"(톡 소리, 기본 켬), "sea"(물소리, 기본 끔 — 홈 화면에서 갑자기 소리가 나면 놀라니까)
 */
final class ReefAudio {
    private static ReefAudio inst;
    private static final String VER = "v2";

    private final Context app;
    private final AudioManager am;
    private SoundPool pool;
    private final int[] sTap = new int[3];
    private int sShower, sSea, nextTap;
    private int seaStream;
    private int seaUsers;
    private final boolean[] loaded = new boolean[16];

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

    private void ensure() {
        if (pool != null) return;
        pool = new SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        pool.setOnLoadCompleteListener((sp, id, status) -> {
            if (status == 0 && id < loaded.length) loaded[id] = true;
            if (id == sSea && seaUsers > 0 && seaStream == 0) startSeaNow();
        });
        for (int v = 0; v < sTap.length; v++) sTap[v] = pool.load(file("tap" + v, ReefSound.tap(760, v)), 1);
        sShower = pool.load(file("shower", ReefSound.shower()), 1);
        sSea = pool.load(file("sea", ReefSound.sea(12)), 1);
    }

    private String file(String name, short[] pcm) {
        File f = new File(app.getCacheDir(), "snd_" + name + "_" + VER + ".wav");
        if (!f.exists()) {
            try (FileOutputStream o = new FileOutputStream(f)) {
                o.write(ReefSound.wav(pcm));
            } catch (Exception ignored) { }
        }
        return f.getAbsolutePath();
    }

    private boolean ready(int id) { return id > 0 && id < loaded.length && loaded[id]; }

    /**
     * 톡 소리(ASMR). combo가 오를수록 높아지고, shower면 아르페지오를 덧붙인다.
     * pan 0~1: 톡한 가로 위치 → 이어폰에서 그쪽 귀에 더 가깝게. 변형 3개를 돌려 써서 같은 소리 반복을 피함
     */
    synchronized void tap(int combo, boolean shower, float pan) {
        if (!sfxOn(app) || !audible()) return;
        ensure();
        pan = Math.max(0, Math.min(1, pan));
        float vol = 0.6f, l = vol * (float) Math.cos(pan * Math.PI / 2) * 1.41f, r = vol * (float) Math.sin(pan * Math.PI / 2) * 1.41f;
        int id = sTap[nextTap];
        nextTap = (nextTap + 1) % sTap.length;
        if (ready(id)) pool.play(id, Math.min(1, l), Math.min(1, r), 1, 0, ReefSound.comboRate(combo));
        if (shower && ready(sShower)) pool.play(sShower, 0.55f, 0.55f, 2, 0, 1f);
    }

    /** 배경화면이 보이기 시작함 */
    synchronized void seaStart() {
        seaUsers++;
        if (sfxOn(app) || seaOn(app)) ensure(); // 첫 톡 전에 미리 불러 두기
        if (seaOn(app) && audible()) { ensure(); if (seaStream == 0) startSeaNow(); }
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
        if (!ready(sSea) || !seaOn(app)) return;
        seaStream = pool.play(sSea, 0.32f, 0.32f, 0, -1, 1f);
    }

    private void stopSeaNow() {
        if (pool != null && seaStream != 0) pool.stop(seaStream);
        seaStream = 0;
    }
}
