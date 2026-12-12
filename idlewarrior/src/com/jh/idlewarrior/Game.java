package com.jh.idlewarrior;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** 상태 저장, 방치 보상 계산, 알림, 진동을 한곳에서 처리한다. */
public final class Game {
    private static android.graphics.Typeface[] pixelFont;

    /** 도트 글꼴 (갈무리11, OFL). 불러오지 못하면 기본 글꼴을 돌려준다. */
    public static android.graphics.Typeface pixelFont(Context c, boolean bold) {
        if (pixelFont == null) {
            pixelFont = new android.graphics.Typeface[2];
            for (int i = 0; i < 2; i++) {
                try {
                    int id = c.getResources().getIdentifier(i == 0 ? "galmuri11" : "galmuri11_bold", "font", c.getPackageName());
                    pixelFont[i] = c.getResources().getFont(id);
                } catch (RuntimeException e) {
                    pixelFont[i] = i == 0 ? android.graphics.Typeface.DEFAULT : android.graphics.Typeface.DEFAULT_BOLD;
                }
            }
        }
        return pixelFont[bold ? 1 : 0];
    }

    static final String CH_CARE = "care", CH_SERVICE = "service";
    static final int NOTI_CARE = 2, NOTI_SERVICE = 1;
    private static GameState state;

    private Game() {}

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("game", Context.MODE_PRIVATE);
    }

    public static synchronized GameState state(Context c) {
        if (state == null) {
            state = new GameState();
            SharedPreferences p = prefs(c);
            if (p.contains("lastSeen")) state.load(p.getAll());
            else { state.lastSeen = System.currentTimeMillis(); save(c); }
        }
        return state;
    }

    /** 생긴 순서대로 1씩 오르는 초기화 번호 (테스트·화면 갱신용) */
    static int resetGen;

    /**
     * 모든 진행을 지우고 처음부터 다시 시작한다.
     * 지금 메모리의 GameState를 그 자리에서 비우므로, 실행 중인 배경화면·떠 있는 창·메뉴도 곧바로 새 게임을 본다
     * (예전에는 새 객체를 만들어 배경화면 엔진이 옛 객체로 계속 싸웠다).
     * 창 위치·배경화면 띠·권한 관련 설정과 사진 배경, 도트/소리 같은 설정은 남긴다.
     */
    public static synchronized void reset(Context c) {
        SharedPreferences p = prefs(c);
        SharedPreferences.Editor e = p.edit();
        for (String k : p.getAll().keySet()) if (GameState.isStateKey(k)) e.remove(k);
        e.commit();
        if (state == null) state = new GameState();
        state.resetProgress();
        state.lastSeen = System.currentTimeMillis();
        resetGen++;
        save(c);
        try { WarriorWidget.update(c); } catch (RuntimeException ignored) { }
    }

    public static synchronized void save(Context c) {
        final SharedPreferences.Editor e = prefs(c).edit();
        state(c).save(new GameState.Sink() {
            @Override public void put(String k, String v) { e.putString(k, v); }
        });
        e.apply();
    }

    /** 화면이 꺼져 있던 시간만큼 방치 보상을 쌓고, 알릴 일이 있으면 알림을 보낸다. */
    public static synchronized void catchUp(Context c) {
        GameState s = state(c);
        s.catchUp(System.currentTimeMillis());
        s.sfx = 0;   // 안 보던 동안 생긴 소리 신호는 버린다 (돌아오자마자 한꺼번에 울리지 않게)
        int ev = s.events & (GameState.EV_HUNGRY | GameState.EV_BANK_FULL);
        s.events &= ~(GameState.EV_HUNGRY | GameState.EV_BANK_FULL);
        long now = GameState.wallNow(), id = GameState.fbId(now);
        boolean fb = s.fbWaiting() && s.fbNoti != id;
        if (fb) s.fbNoti = id;
        int top = s.offTop;
        save(c);
        Online.auto(c);   // 랭킹·공성 피해는 10분에 한 번 조용히 올린다
        if ((ev & GameState.EV_BANK_FULL) != 0) notifyCare(c, "방치 보상이 8시간치 가득 찼어요! 들어와서 받아 가세요 💰");
        if (top >= GameState.EPIC) notifyCare(c, "자리 비운 사이 [" + GameState.RARITY[top] + "] 장비가 떨어졌어요! ✨");
        if (fb) notifyCare(c, "필드 보스 「" + GameState.fbName(id) + "」 출현! " + GameState.FB_MIN + "분 안에 화면을 켜면 직접 잡아요 (보상 ×" + GameState.FB_LIVE + ")");
    }

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel care = new NotificationChannel(CH_CARE, "전사 알림", NotificationManager.IMPORTANCE_HIGH);
        care.setDescription("방치 보상이 가득 찼을 때, 필드 보스가 나왔을 때, 좋은 장비가 떨어졌을 때 알려줘요");
        care.enableVibration(true);
        care.setVibrationPattern(new long[]{0, 120, 80, 120});
        nm.createNotificationChannel(care);
        NotificationChannel svc = new NotificationChannel(CH_SERVICE, "화면에 떠 있는 동안", NotificationManager.IMPORTANCE_MIN);
        svc.setShowBadge(false);
        nm.createNotificationChannel(svc);
    }

    static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void notifyCare(Context c, String text) {
        channels(c);
        Notification n = new Notification.Builder(c, CH_CARE)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("떠돌이 전사")
                .setContentText(text)
                .setContentIntent(openApp(c))
                .setAutoCancel(true)
                .build();
        try {
            c.getSystemService(NotificationManager.class).notify(NOTI_CARE, n);
        } catch (SecurityException ignored) {
        }
    }

    static void clearIfFine(Context c) {
        c.getSystemService(NotificationManager.class).cancel(NOTI_CARE);
    }

    static void vibrate(Context c, long ms) {
        if (!state(c).haptic) return;   // 메뉴의 '진동 끔'
        android.media.AudioManager am = c.getSystemService(android.media.AudioManager.class);
        if (am != null && am.getRingerMode() == android.media.AudioManager.RINGER_MODE_SILENT) return;
        Vibrator v = c.getSystemService(Vibrator.class);
        if (v != null && v.hasVibrator()) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    /** 앱이 꺼져 있어도 15분마다 상태를 확인하도록 예약한다. */
    static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, new Intent(c, AlarmReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 15 * 60000L, pi);
    }
}
