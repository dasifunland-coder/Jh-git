package com.jh.bricks;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.SystemClock;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 소리 재생. PaperSound가 만든 소리를 처음 한 번 캐시 폴더에 WAV로 써 두고 SoundPool로 튼다.
 * 휴대폰이 무음·진동이면 소리를 내지 않는다.
 * 설정: prefs "sfx"(톡 소리, 기본 켬), "auto"(저절로 찢기는 소리, 기본 끔 — 홈 화면에서 계속 소리가 나면 거슬리니까)
 */
final class BrickAudio {
    private static BrickAudio inst;
    private static final String VER = "p3";

    private final Context app;
    private final AudioManager am;
    private SoundPool pool;
    private final int[] sTap = new int[3], sTear = new int[3], sHit = new int[3];
    private int sLayer, nextTap, nextTear;
    private long lastTear, lastHit;
    private int nextHit;
    private final boolean[] loaded = new boolean[48];
    /** v8 소리: 0 종이학 1 딱지 2 종이별 3 물 얼룩 4 압정, 변형 둘씩 */
    private final int[][] sFx = new int[5][2];
    private final int[] nextFx = new int[5];
    private final long[] lastFx = new long[5];

    static synchronized BrickAudio get(Context c) {
        if (inst == null) inst = new BrickAudio(c.getApplicationContext());
        return inst;
    }

    private BrickAudio(Context app) {
        this.app = app;
        this.am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
    }

    static boolean sfxOn(Context c) { return Store.prefs(c).getBoolean("sfx", true); }
    static boolean autoOn(Context c) { return Store.prefs(c).getBoolean("auto", false); }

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
        });
        for (int v = 0; v < 3; v++) sTap[v] = pool.load(file("tap" + v, PaperSound.tap(v)), 1);
        for (int v = 0; v < 3; v++) sTear[v] = pool.load(file("tear" + v, PaperSound.tear(v)), 1);
        sLayer = pool.load(file("layer", PaperSound.layer()), 1);
        for (int v = 0; v < 3; v++) sHit[v] = pool.load(file("hit" + v, PaperSound.hit(v)), 1);
        for (int v = 0; v < 2; v++) {
            sFx[0][v] = pool.load(file("crane" + v, PaperSound.crane(v)), 1);
            sFx[1][v] = pool.load(file("ddakji" + v, PaperSound.ddakji(v)), 1);
            sFx[2][v] = pool.load(file("star" + v, PaperSound.star(v)), 1);
            sFx[3][v] = pool.load(file("water" + v, PaperSound.water(v)), 1);
            sFx[4][v] = pool.load(file("pin" + v, PaperSound.pin(v)), 1);
        }
    }

    private String file(String name, short[] pcm) {
        File f = new File(app.getCacheDir(), "bricks_snd_" + name + "_" + VER + ".wav");
        if (!f.exists()) {
            try (FileOutputStream o = new FileOutputStream(f)) {
                o.write(PaperSound.wav(pcm));
            } catch (Exception ignored) { }
        }
        return f.getAbsolutePath();
    }

    private boolean ready(int id) { return id > 0 && id < loaded.length && loaded[id]; }

    private static float[] pan(float pan, float vol) {
        pan = Math.max(0, Math.min(1, pan));
        return new float[]{Math.min(1, vol * (float) Math.cos(pan * Math.PI / 2) * 1.41f), Math.min(1, vol * (float) Math.sin(pan * Math.PI / 2) * 1.41f)};
    }

    /** 보이기 시작할 때 미리 불러 두기 */
    synchronized void warm() {
        if (sfxOn(app) || autoOn(app)) ensure();
    }

    /** 톡 소리. 콤보가 오를수록 음이 높아짐 */
    synchronized void tap(int combo, float x) {
        if (!sfxOn(app) || !audible()) return;
        ensure();
        int id = sTap[nextTap];
        nextTap = (nextTap + 1) % sTap.length;
        float[] lr = pan(x, 0.6f);
        if (ready(id)) pool.play(id, lr[0], lr[1], 1, 0, PaperSound.comboRate(combo));
        // 톡한 뒤 1.5초는 찢김 소리도 들리게(자동 소리를 꺼 둬도)
        tapAt = SystemClock.uptimeMillis();
    }

    synchronized void tear(int count, float x) { tear(count, x, 0); }

    /** 칸이 찢김(저절로). 0.25초에 한 번까지, 여러 칸이면 조금 크게, 연달아 찢을수록(combo) 음이 올라감 */
    synchronized void tear(int count, float x, int combo) {
        long now = SystemClock.uptimeMillis();
        if (now - lastTear < 250) return;
        if (!(autoOn(app) || sfxOn(app) && now - lastTapAt() < 1500) || !audible()) return;
        lastTear = now;
        ensure();
        int id = sTear[nextTear];
        nextTear = (nextTear + 1) % sTear.length;
        float[] lr = pan(x, Math.min(0.7f, 0.35f + count * 0.08f));
        float rate = combo >= 2 ? PaperSound.comboRate(combo) * 1.1f : 0.9f + (float) Math.random() * 0.25f;
        if (ready(id)) pool.play(id, lr[0], lr[1], 1, 0, Math.min(2f, rate));
    }

    /** 새 공·특수 칸 소리. 같은 소리는 0.12초에 한 번까지, 힘(power 0~1)만큼 크게, 높이 조금씩 다르게 */
    synchronized void fx(int kind, float x, float power) {
        long now = SystemClock.uptimeMillis();
        if (kind < 0 || kind >= sFx.length || now - lastFx[kind] < 120) return;
        if (!(autoOn(app) || sfxOn(app) && now - lastTapAt() < 1500) || !audible()) return;
        lastFx[kind] = now;
        ensure();
        int id = sFx[kind][nextFx[kind]];
        nextFx[kind] = (nextFx[kind] + 1) % 2;
        float[] lr = pan(x, Math.min(0.75f, 0.3f + 0.4f * power));
        if (ready(id)) pool.play(id, lr[0], lr[1], 1, 0, 0.92f + (float) Math.random() * 0.16f);
    }

    /** 장면이 이번 프레임에 알린 일을 한꺼번에 소리로(엔진·모음 앱 다리가 한 줄로 부름) */
    void frame(BrickScene s) {
        if (s.locked) return;
        float pan = (float) (s.b.boatX / Math.max(1, s.w));
        if (s.tornNow > 0) tear(s.tornNow, pan, s.tearCombo);
        else if (s.hitNow > 0) hit(pan);
        if (s.layerNow) layer();
        float fp = s.fxPan >= 0 ? s.fxPan : pan;
        if (s.pinNow) fx(4, fp, 1f);
        else if (s.waterNow) fx(3, fp, 0.8f);
        if (s.thudNow) fx(1, fp, 0.9f);
        if (s.splitNow) fx(2, fp, 0.6f);
        if (s.pierceNow) fx(0, fp, 0.5f);
        if (s.cutNow) fx(4, fp, 0.7f);
        if (s.stormNow) { fx(2, 0.5f, 1f); layer(); }
    }

    /** 칸을 맞혔는데 안 찢어짐. 0.09초에 한 번까지, 찢김 소리와 같은 조건 */
    synchronized void hit(float x) {
        long now = SystemClock.uptimeMillis();
        if (now - lastHit < 90 || now - lastTear < 60) return;
        if (!(autoOn(app) || sfxOn(app) && now - lastTapAt() < 1500) || !audible()) return;
        lastHit = now;
        ensure();
        int id = sHit[nextHit];
        nextHit = (nextHit + 1) % sHit.length;
        float[] lr = pan(x, 0.32f);
        if (ready(id)) pool.play(id, lr[0], lr[1], 1, 0, 0.92f + (float) Math.random() * 0.2f);
    }

    private long tapAt;
    private long lastTapAt() { return tapAt; }

    /** 한 겹 벗김 */
    synchronized void layer() {
        if (!(sfxOn(app) || autoOn(app)) || !audible()) return;
        ensure();
        if (ready(sLayer)) pool.play(sLayer, 0.6f, 0.6f, 2, 0, 1f);
    }
}
