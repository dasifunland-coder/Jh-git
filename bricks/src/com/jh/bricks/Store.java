package com.jh.bricks;

import android.content.Context;
import android.content.SharedPreferences;

/** 앱 전체가 함께 쓰는 진행 하나와 저장. 배경화면·앱 화면이 같은 객체를 본다. */
final class Store {
    private static Bricks bricks;

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("bricks", Context.MODE_PRIVATE);
    }

    static synchronized Bricks bricks(Context c) {
        if (bricks == null) bricks = Bricks.load(prefs(c).getString("bricks", null));
        return bricks;
    }

    static synchronized void save(Context c) {
        if (bricks != null) prefs(c).edit().putString("bricks", bricks.save()).apply();
    }

    /** 배경화면 프레임(25 기본, 배터리 비교용 15) */
    static int fps(Context c) { return prefs(c).getInt("fps", 25); }

    /** 켤 때 정산 후 저장. 요약 한 줄(없으면 null) */
    static synchronized String catchUp(Context c) {
        String s = bricks(c).catchUp(System.currentTimeMillis());
        save(c);
        return s;
    }
}
