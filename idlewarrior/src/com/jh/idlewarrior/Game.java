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
    private static android.graphics.Typeface jua;

    /**
     * 게임 글꼴: 주아체 하나(OFL, licenses/Jua-OFL.md, Paper World 공통). 쓰는 글자만 남긴 부분 글꼴 assets/idlewarrior/font/jua.ttf
     * (tools/subset_jua.py). 굵기는 한 가지라 bold는 무시. 이름은 예전 도트 글꼴 때 그대로. 못 읽으면 기본 굵은 글꼴
     */
    public static synchronized android.graphics.Typeface pixelFont(Context c, boolean bold) {
        if (jua == null) {
            jua = Res.font(c, "jua");
            if (jua == null) jua = android.graphics.Typeface.DEFAULT_BOLD;
        }
        return jua;
    }

    /** 이미 읽은 글꼴(아직이면 기본 굵은 글꼴). Context 없는 곳에서 */
    static synchronized android.graphics.Typeface font() { return jua != null ? jua : android.graphics.Typeface.DEFAULT_BOLD; }

    static final String CH_CARE = "care", CH_SERVICE = "service";
    static final int NOTI_CARE = 2, NOTI_SERVICE = 1;
    private static GameState state;

    private Game() {}

    /** 저장 파일 이름 = 게임 id (종이 벽지 연결 규칙 2-4: 모음 앱 안에서도 다른 벽지와 섞이지 않게) */
    public static final String ID = "idlewarrior";
    /** v42까지 쓰던 저장 파일 이름. 처음 한 번 새 이름으로 옮긴다 */
    static final String OLD_PREFS = "game";

    static SharedPreferences prefs(Context c) {
        Context a = c.getApplicationContext();
        SharedPreferences p = a.getSharedPreferences(ID, Context.MODE_PRIVATE);
        if (!p.getBoolean("_moved", false)) migrate(a, p);
        return p;
    }

    /** 예전 "game" 저장을 "idlewarrior"로 옮긴다 (덮어 설치해도 레벨·골드가 이어지게). 옛 파일은 비운다 */
    private static synchronized void migrate(Context a, SharedPreferences p) {
        if (p.getBoolean("_moved", false)) return;
        SharedPreferences old = a.getSharedPreferences(OLD_PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor e = p.edit();
        if (!p.contains("lastSeen")) {
            for (java.util.Map.Entry<String, ?> en : old.getAll().entrySet()) {
                Object v = en.getValue();
                String k = en.getKey();
                if (v instanceof String) e.putString(k, (String) v);
                else if (v instanceof Integer) e.putInt(k, (Integer) v);
                else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
                else if (v instanceof Long) e.putLong(k, (Long) v);
                else if (v instanceof Float) e.putFloat(k, (Float) v);
                else if (v instanceof java.util.Set) {
                    @SuppressWarnings("unchecked") java.util.Set<String> set = (java.util.Set<String>) v;
                    e.putStringSet(k, set);
                }
            }
        }
        e.putBoolean("_moved", true);
        e.commit();
        if (!old.getAll().isEmpty()) old.edit().clear().commit();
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
        int ev = s.events & GameState.EV_BANK_FULL;
        s.events &= ~GameState.EV_BANK_FULL;
        long now = GameState.wallNow(), id = GameState.fbId(now);
        boolean fb = s.fbWaiting() && s.fbNoti != id;
        if (fb) s.fbNoti = id;
        int top = s.offTop;
        save(c);
        if ((ev & GameState.EV_BANK_FULL) != 0) notifyCare(c, "방치 보상이 8시간치 가득 찼어요! 들어와서 받아 가세요 💰");
        if (top >= GameState.EPIC) notifyCare(c, "자리 비운 사이 [" + GameState.RARITY[top] + "] 장비가 떨어졌어요! ✨");
        if (fb) notifyCare(c, "떠돌이 큰 구김 「" + GameState.fbName(id) + "」 출현! " + GameState.FB_MIN + "분 안에 화면을 켜면 직접 펴 줘요 (보상 ×" + GameState.FB_LIVE + ")");
    }

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel care = new NotificationChannel(CH_CARE, "여백이 알림", NotificationManager.IMPORTANCE_HIGH);
        care.setDescription("방치 보상이 가득 찼을 때, 떠돌이 큰 구김이 나왔을 때, 좋은 장비가 떨어졌을 때 알려줘요");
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

    /** 알림 아이콘(res의 ic_stat)을 이름으로 찾는다. 모음 앱처럼 없으면 0 → 알림을 보내지 않는다 (코드에서 R을 쓰지 않는 규칙) */
    static int notiIcon(Context c) {
        return c.getResources().getIdentifier("ic_stat", "drawable", c.getPackageName());
    }

    static void notifyCare(Context c, String text) {
        int icon = notiIcon(c);
        if (icon == 0) return;
        channels(c);
        Notification n = new Notification.Builder(c, CH_CARE)
                .setSmallIcon(icon)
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
        if (!state(c).haptic || !canVibrate(c)) return;   // 메뉴의 '진동 끔'
        android.media.AudioManager am = c.getSystemService(android.media.AudioManager.class);
        if (am != null && am.getRingerMode() == android.media.AudioManager.RINGER_MODE_SILENT) return;
        Vibrator v = c.getSystemService(Vibrator.class);
        if (v != null && v.hasVibrator()) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    /** 진동 권한이 있는 앱인지. 모음 앱(Paper World)은 권한을 안 받으므로 진동 없이 소리만 */
    static boolean canVibrate(Context c) {
        return c.checkSelfPermission(android.Manifest.permission.VIBRATE) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    /** 앱이 꺼져 있어도 15분마다 상태를 확인하도록 예약한다. 알림을 안 쓰는 곳(모음 앱)에선 예약하지 않는다 */
    static void schedule(Context c) {
        if (notiIcon(c) == 0) return;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, new Intent(c, AlarmReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 15 * 60000L, pi);
    }
}
