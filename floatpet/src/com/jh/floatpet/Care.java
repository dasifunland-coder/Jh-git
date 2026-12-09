package com.jh.floatpet;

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

/** 상태 저장, 시간 진행, 알림, 진동을 한곳에서 처리한다. */
public final class Care {
    static final String CH_CARE = "care", CH_SERVICE = "service";
    static final int NOTI_CARE = 2, NOTI_SERVICE = 1;
    private static PetState state;

    private Care() {}

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("pet", Context.MODE_PRIVATE);
    }

    public static synchronized PetState state(Context c) {
        if (state == null) {
            state = new PetState();
            SharedPreferences p = prefs(c);
            if (p.contains("lastSim")) state.load(p.getAll());
            else { state.reset(System.currentTimeMillis()); save(c); }
        }
        return state;
    }

    public static synchronized void save(Context c) {
        final SharedPreferences.Editor e = prefs(c).edit();
        state(c).save(new PetState.Sink() {
            @Override public void put(String k, String v) { e.putString(k, v); }
        });
        e.apply();
    }

    /** 시간을 진행하고, 새 사건이 있으면 알림을 보낸다. */
    public static synchronized int tick(Context c) {
        PetState s = state(c);
        int ev = s.simulate(System.currentTimeMillis());
        if (ev != 0) {
            save(c);
            int alert = PetState.EV_HUNGRY | PetState.EV_SAD | PetState.EV_POOP | PetState.EV_SICK
                    | PetState.EV_SLEEP | PetState.EV_DEAD | PetState.EV_GROW;
            if ((ev & alert) != 0) notifyCare(c, s, ev);
        }
        return ev;
    }

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel care = new NotificationChannel(CH_CARE, "돌봄 알림", NotificationManager.IMPORTANCE_HIGH);
        care.setDescription("몽글이가 배고프거나 아플 때 알려줘요");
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

    static void notifyCare(Context c, PetState s, int ev) {
        channels(c);
        String text = s.need();
        if (text == null) {
            if ((ev & PetState.EV_GROW) != 0) text = "쑥쑥 자라서 " + s.name() + "(이)가 되었어요! ✨";
            else return;
        }
        Notification n = new Notification.Builder(c, CH_CARE)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("몽글이")
                .setContentText(text)
                .setContentIntent(openApp(c))
                .setAutoCancel(true)
                .build();
        try {
            c.getSystemService(NotificationManager.class).notify(NOTI_CARE, n);
        } catch (SecurityException ignored) {
        }
    }

    /** 돌봄이 끝났으면 떠 있던 알림을 지운다. */
    static void clearIfFine(Context c) {
        if (state(c).need() == null) c.getSystemService(NotificationManager.class).cancel(NOTI_CARE);
    }

    static void vibrate(Context c, long ms) {
        Vibrator v = c.getSystemService(Vibrator.class);
        if (v != null && v.hasVibrator()) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    static void vibrateAlert(Context c) {
        Vibrator v = c.getSystemService(Vibrator.class);
        if (v != null && v.hasVibrator()) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 120, 80, 120}, -1));
    }

    /** 앱이 꺼져 있어도 15분마다 상태를 확인하도록 예약한다. */
    static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, new Intent(c, AlarmReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 15 * 60000L, pi);
    }
}
