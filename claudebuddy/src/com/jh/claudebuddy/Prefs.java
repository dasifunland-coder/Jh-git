package com.jh.claudebuddy;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;

/** 설정: 중계 서버 주소, 주제 이름(PC와 폰이 같은 이름을 써야 이어짐), 가짜 상태 보기. */
public final class Prefs {
    public static final String DEFAULT_SERVER = "https://ntfy.sh";

    private Prefs() {}

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("buddy", Context.MODE_PRIVATE); }

    public static String server(Context c) { return sp(c).getString("server", DEFAULT_SERVER); }

    /** 처음엔 남이 못 맞힐 긴 이름을 만들어 둔다(주제 이름을 아는 사람은 누구나 소식을 볼 수 있다). */
    public static String topic(Context c) {
        String t = sp(c).getString("topic", null);
        if (t == null) { t = newTopic(); sp(c).edit().putString("topic", t).apply(); }
        return t;
    }

    public static boolean demo(Context c) { return sp(c).getBoolean("demo", false); }

    public static void set(Context c, String server, String topic, boolean demo) {
        sp(c).edit().putString("server", server).putString("topic", topic).putBoolean("demo", demo).apply();
    }

    public static String newTopic() {
        String abc = "abcdefghijkmnpqrstuvwxyz23456789";
        SecureRandom r = new SecureRandom();
        StringBuilder b = new StringBuilder("buddy-");
        for (int i = 0; i < 16; i++) b.append(abc.charAt(r.nextInt(abc.length())));
        return b.toString();
    }
}
