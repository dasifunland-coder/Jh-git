package com.jh.sea;

import android.content.Context;
import android.content.SharedPreferences;

/** 앱 전체가 함께 쓰는 바다 하나와 저장. 배경화면·앱 화면이 같은 객체를 본다. */
final class Store {
    private static Reef reef;

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("reef", Context.MODE_PRIVATE);
    }

    static synchronized Reef reef(Context c) {
        if (reef == null) {
            String saved = prefs(c).getString("reef", null);
            reef = Reef.load(saved);
            if (saved == null) Reef.welcome(reef);   // 처음: 빈 바다 대신 첫 물고기 한 마리 선물
        }
        return reef;
    }

    static synchronized void save(Context c) {
        if (reef != null) prefs(c).edit().putString("reef", reef.save()).apply();
    }

    /** 배경화면 프레임(25 기본, 배터리 비교용 15) */
    static int fps(Context c) { return prefs(c).getInt("fps", 25); }

    /** 켤 때 정산 후 저장. 요약 한 줄(없으면 null) */
    static synchronized String catchUp(Context c) {
        String s = reef(c).catchUp(System.currentTimeMillis());
        save(c);
        return s;
    }
}
