package com.jh.garden;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 소리 재생. GardenSound가 만든 소리를 처음 한 번 캐시 폴더에 WAV로 써 두고(파일 이름 앞에 게임 id) SoundPool로 튼다.
 * 휴대폰이 무음·진동이면 내지 않는다. 설정 prefs "sfx"(톡 소리, 기본 켬). 저절로 나는 소리는 기본 끔(연결 규칙 3번).
 */
public final class GardenAudio {
    private static GardenAudio inst;
    private static final String VER = "t1";

    private final Context app;
    private final AudioManager am;
    private final Handler h = new Handler(Looper.getMainLooper());
    private SoundPool pool;
    private final int[][] sTap = new int[GardenSound.LEVELS][3];
    private int sChime, sRelease, nextTap;
    private final boolean[] loaded = new boolean[64];

    public static synchronized GardenAudio get(Context c) {
        if (inst == null) inst = new GardenAudio(c.getApplicationContext());
        return inst;
    }

    private GardenAudio(Context app) {
        this.app = app;
        this.am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
    }

    static boolean sfxOn(Context c) { return Store.prefs(c).getBoolean("sfx", true); }

    private boolean audible() { return am == null || am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL; }

    private void ensure() {
        if (pool != null) return;
        pool = new SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        pool.setOnLoadCompleteListener((sp, id, status) -> {
            if (status == 0 && id < loaded.length) loaded[id] = true;
        });
        for (int lv = 0; lv < GardenSound.LEVELS; lv++)
            for (int v = 0; v < 3; v++) sTap[lv][v] = pool.load(file("tap" + lv + v, GardenSound.tap(lv, v)), 1);
        sChime = pool.load(file("chime", GardenSound.chime()), 1);
        sRelease = pool.load(file("release", GardenSound.release()), 1);
    }

    private String file(String name, short[] pcm) {
        File f = new File(app.getCacheDir(), "garden_snd_" + name + "_" + VER + ".wav");
        if (!f.exists()) {
            try (FileOutputStream o = new FileOutputStream(f)) {
                o.write(GardenSound.wav(pcm));
            } catch (Exception ignored) { }
        }
        return f.getAbsolutePath();
    }

    private boolean ready(int id) { return id > 0 && id < loaded.length && loaded[id]; }

    private static float[] pan(float pan, float vol) {
        pan = Math.max(0, Math.min(1, pan));
        return new float[]{Math.min(1, vol * (float) Math.cos(pan * Math.PI / 2) * 1.41f), Math.min(1, vol * (float) Math.sin(pan * Math.PI / 2) * 1.41f)};
    }

    /** 보이기 시작할 때 미리 불러 두기(7 입력 즉시) */
    public synchronized void warm() { if (sfxOn(app)) ensure(); }

    /** 톡 소리. x = 화면 가로 위치 0~1(좌우감). 콤보가 오를수록 세지고 맑은 층이 쌓인다 */
    public synchronized void tap(int combo, float x) {
        if (!sfxOn(app) || !audible()) return;
        ensure();
        int[] set = sTap[GardenSound.level(combo)];
        int id = set[nextTap];
        nextTap = (nextTap + 1) % set.length;
        float[] lr = pan(x, 0.65f);
        // 5 매번 다름: ±12%
        if (ready(id)) pool.play(id, lr[0], lr[1], 1, 0, 0.88f + (float) Math.random() * 0.24f);
        int layers = GardenSound.layers(combo);
        if (layers > 0 && ready(sChime)) {
            float[] cl = pan(x, 0.22f + 0.04f * layers);
            pool.play(sChime, cl[0], cl[1], 1, 0, GardenSound.noteRate(Math.max(0, combo - 1) % 10));
        }
        if (Garden.isRelease(combo)) h.postDelayed(this::release, 90);
    }

    /** 해방음 */
    public synchronized void release() {
        if (!sfxOn(app) || !audible()) return;
        ensure();
        if (ready(sRelease)) pool.play(sRelease, 0.7f, 0.7f, 2, 0, 1f);
    }
}
