package com.jh.idlewarrior;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;

import java.util.Random;

/**
 * 효과음과 손맛 진동. 전투가 모아 둔 신호(GameState.sfx)를 한 번에 꺼내 소리와 진동으로 바꾼다.
 * 배경화면(WarriorWall)·메뉴(WallMenuActivity)가 함께 쓴다.
 *
 * 규칙
 *  - 소리는 GameState.sound가 켜져 있고 폰이 무음·진동 모드가 아닐 때만.
 *  - 진동은 GameState.haptic가 켜져 있고 폰이 무음 모드가 아닐 때만.
 *  - 배경화면(ambient)에서는 타격·처치 같은 잦은 소리는 사용자가 막 톡 쳤을 때만 낸다.
 *    강화·득템·보스 처치·레벨업처럼 드문 소리만 늘 낸다. 화면이 안 보이면 부르는 쪽이 아예 부르지 않는다.
 */
final class Sfx {
    private Sfx() { }

    // 소리 번호 (NAMES 순서)
    static final int HIT1 = 0, HIT2 = 1, HIT3 = 2, CRIT = 3, KILL = 4, COIN = 5, LEVEL = 6, SKILL = 7, BOSS = 8, FEVER = 9,
            DOWN = 10, SLAM = 11, GOAL = 12, SHOT = 13, ENH_OK = 14, ENH_BIG = 15, ENH_FAIL = 16, ENH_BREAK = 17, WARD = 18,
            RARE = 19, EPIC = 20, LEGEND = 21, BOSS_WIN = 22, COMBO = 23;
    static final String[] NAMES = {"s_hit1", "s_hit2", "s_hit3", "s_crit", "s_kill", "s_coin", "s_level", "s_skill", "s_boss",
            "s_fever", "s_down", "s_slam", "s_goal", "s_shot", "s_enh_ok", "s_enh_big", "s_enh_fail", "s_enh_break", "s_ward",
            "s_drop_rare", "s_drop_epic", "s_drop_leg", "s_boss_win", "s_combo"};
    /** 콤보 맑은 층: 392Hz(솔)에서 5음계로 한 층씩 (솔 라 시 레 미) */
    static final float[] PENTA = {1f, 9 / 8f, 5 / 4f, 3 / 2f, 5 / 3f};

    /** 잦은 전투 소리 (배경화면에선 톡 친 직후에만) */
    static final int BUSY = GameState.SFX_HIT | GameState.SFX_CRIT | GameState.SFX_KILL | GameState.SFX_SHOT | GameState.SFX_SLAM;

    private static SoundPool pool;
    private static final int[] ids = new int[NAMES.length];
    private static final Random rnd = new Random();
    private static long lastHit, lastEnh, tapAt;

    /** 사용자가 직접 톡 친 때 (배경화면에서 잦은 소리를 이 뒤 2.5초만 낸다) */
    static void tapped() { tapAt = SystemClock.uptimeMillis(); }

    static void load(Context c) {
        if (pool != null) return;
        Context a = c.getApplicationContext();
        pool = new SoundPool.Builder().setMaxStreams(6)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .build();
        for (int i = 0; i < NAMES.length; i++) {
            ids[i] = Res.sound(pool, a, NAMES[i]);
        }
    }

    private static void play(int i, float vol, boolean wobble) {
        if (pool != null && ids[i] != 0) pool.play(ids[i], vol, vol, 1, 0, wobble ? 0.92f + rnd.nextFloat() * 0.16f : 1f);
    }

    private static int ringer(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        return am == null ? AudioManager.RINGER_MODE_NORMAL : am.getRingerMode();
    }

    /**
     * 모인 신호를 꺼내 소리·진동을 낸다. 신호는 늘 비운다(꺼 두었을 때 쌓였다가 한꺼번에 나지 않게).
     * @param ambient 배경화면처럼 사용자가 보고만 있을 수 있는 곳
     * @return 진동을 냈으면 true (부르는 쪽의 누름 진동과 겹치지 않게)
     */
    static boolean flush(Context c, GameState s, boolean ambient) {
        int f = s.sfx;
        s.sfx = 0;
        if (f == 0) return false;
        long now = SystemClock.uptimeMillis();
        if (ambient && now - tapAt > 2500) f &= ~BUSY;
        if (f == 0) return false;
        int mode = ringer(c);
        if (s.sound && mode == AudioManager.RINGER_MODE_NORMAL) sounds(c, f, now, s.tapCombo);
        return s.haptic && mode != AudioManager.RINGER_MODE_SILENT && buzz(c, f);
    }

    private static void sounds(Context c, int f, long now, int combo) {
        load(c);
        if ((f & GameState.SFX_COMBO) != 0 && pool != null && ids[COMBO] != 0)
            pool.play(ids[COMBO], 0.45f, 0.45f, 2, 0, PENTA[Math.max(0, Math.min(4, combo / 2 - 1))]);
        // 타격음은 너무 촘촘하면 시끄러우므로 0.11초에 한 번까지만
        if ((f & (GameState.SFX_HIT | GameState.SFX_CRIT)) != 0 && now - lastHit > 110) {
            lastHit = now;
            if ((f & GameState.SFX_CRIT) != 0) play(CRIT, 0.5f, true); else play(rnd.nextInt(3), 0.35f, true);
        }
        if ((f & GameState.SFX_KILL) != 0 && rnd.nextInt(2) == 0) play(KILL, 0.35f, true);   // 펴짐 '촥'
        if ((f & GameState.SFX_SHOT) != 0 && rnd.nextInt(2) == 0) play(SHOT, 0.25f, true);
        if ((f & GameState.SFX_SLAM) != 0) play(SLAM, 0.45f, true);
        if ((f & GameState.SFX_SKILL) != 0) play(SKILL, 0.5f, true);
        if ((f & GameState.SFX_FEVER) != 0) play(FEVER, 0.6f, false);
        if ((f & GameState.SFX_DOWN) != 0) play(DOWN, 0.6f, false);
        if ((f & GameState.SFX_GOAL) != 0) play(GOAL, 0.7f, false);
        if ((f & GameState.SFX_LEVEL) != 0) play(LEVEL, 0.6f, false);
        // 보스 처치 팡파르가 나면 동전·등장 소리는 묻히므로 뺀다
        if ((f & GameState.SFX_BOSS_WIN) != 0) play(BOSS_WIN, 0.75f, false);
        else {
            if ((f & GameState.SFX_COIN) != 0) play(COIN, 0.5f, true);
            if ((f & GameState.SFX_BOSS) != 0) play(BOSS, 0.6f, false);
        }
        // 득템: 가장 높은 등급 하나만
        if ((f & GameState.SFX_LEGEND) != 0) play(LEGEND, 0.85f, false);
        else if ((f & GameState.SFX_EPIC) != 0) play(EPIC, 0.75f, false);
        else if ((f & GameState.SFX_RARE) != 0) play(RARE, 0.6f, false);
        // 강화: 누르고 있어서 연달아 오를 때는 0.09초에 한 번까지만
        if ((f & GameState.SFX_ENH_BREAK) != 0) play(ENH_BREAK, 0.8f, false);
        else if ((f & GameState.SFX_WARD) != 0) play(WARD, 0.7f, false);
        else if ((f & GameState.SFX_ENH_FAIL) != 0) play(ENH_FAIL, 0.65f, false);
        else if ((f & GameState.SFX_ENH_BIG) != 0) play(ENH_BIG, 0.8f, false);
        else if ((f & GameState.SFX_ENH_OK) != 0 && now - lastEnh > 90) { lastEnh = now; play(ENH_OK, 0.55f, true); }
    }

    // ---------- 진동 ----------
    // 짧고 드물게: 가장 센 신호 하나만 낸다. {쉼, 울림, 쉼, 울림 …}(ms)과 세기(1~255)

    static final long[] V_ENH_OK = {0, 12}, V_ENH_BIG = {0, 25, 50, 30, 50, 70}, V_ENH_FAIL = {0, 45},
            V_ENH_BREAK = {0, 110, 60, 60}, V_WARD = {0, 20, 40, 20}, V_RARE = {0, 25}, V_EPIC = {0, 30, 60, 55},
            V_LEGEND = {0, 35, 50, 35, 50, 130}, V_BOSS = {0, 70, 40, 35};
    static final int[] A_ENH_OK = {0, 90}, A_ENH_BIG = {0, 120, 0, 170, 0, 255}, A_ENH_FAIL = {0, 110},
            A_ENH_BREAK = {0, 255, 0, 140}, A_WARD = {0, 200, 0, 200}, A_RARE = {0, 140}, A_EPIC = {0, 170, 0, 230},
            A_LEGEND = {0, 180, 0, 210, 0, 255}, A_BOSS = {0, 255, 0, 150};

    /** 신호 중 가장 센 진동 하나 (없으면 null). 테스트용으로 따로 둔다 */
    static long[] pattern(int f) {
        if ((f & GameState.SFX_LEGEND) != 0) return V_LEGEND;
        if ((f & GameState.SFX_ENH_BREAK) != 0) return V_ENH_BREAK;
        if ((f & GameState.SFX_ENH_BIG) != 0) return V_ENH_BIG;
        if ((f & GameState.SFX_BOSS_WIN) != 0) return V_BOSS;
        if ((f & GameState.SFX_EPIC) != 0) return V_EPIC;
        if ((f & GameState.SFX_WARD) != 0) return V_WARD;
        if ((f & GameState.SFX_ENH_FAIL) != 0) return V_ENH_FAIL;
        if ((f & GameState.SFX_RARE) != 0) return V_RARE;
        if ((f & GameState.SFX_ENH_OK) != 0) return V_ENH_OK;
        return null;
    }

    private static int[] amps(long[] p) {
        return p == V_LEGEND ? A_LEGEND : p == V_ENH_BREAK ? A_ENH_BREAK : p == V_ENH_BIG ? A_ENH_BIG : p == V_BOSS ? A_BOSS
                : p == V_EPIC ? A_EPIC : p == V_WARD ? A_WARD : p == V_ENH_FAIL ? A_ENH_FAIL : p == V_RARE ? A_RARE : A_ENH_OK;
    }

    private static long lastBuzz;

    private static boolean buzz(Context c, int f) {
        long[] p = pattern(f);
        if (p == null) return false;
        long now = SystemClock.uptimeMillis();
        // 누르고 있어서 연달아 오르는 +1 강화는 0.15초에 한 번만 톡
        if (p == V_ENH_OK && now - lastBuzz < 150) return true;
        Vibrator v = c.getSystemService(Vibrator.class);
        if (v == null || !v.hasVibrator()) return false;
        lastBuzz = now;
        try {
            if (v.hasAmplitudeControl()) v.vibrate(VibrationEffect.createWaveform(p, amps(p), -1));
            else v.vibrate(VibrationEffect.createWaveform(p, -1));
        } catch (RuntimeException ignored) { }
        return true;
    }
}
