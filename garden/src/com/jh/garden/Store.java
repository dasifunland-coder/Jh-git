package com.jh.garden;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 진행 하나와 저장. 배경화면·게임 화면·모음 앱 다리가 같은 객체를 본다.
 * 저장 파일 이름 = 게임 id "garden"(연결 규칙 4번, 절대 "reef" 금지).
 */
public final class Store {
    private static Garden game;

    private Store() { }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("garden", Context.MODE_PRIVATE);
    }

    public static synchronized Garden garden(Context c) {
        if (game == null) game = Garden.load(prefs(c).getString("garden", null));
        return game;
    }

    public static synchronized void save(Context c) {
        if (game != null) prefs(c).edit().putString("garden", game.save()).apply();
    }

    /** 배경화면 프레임(25 기본, 배터리 비교용 15) */
    static int fps(Context c) { return prefs(c).getInt("fps", 25); }

    /** 켤 때 밀린 시간 정산 후 저장. 요약 한 줄(없으면 null) */
    public static synchronized String catchUp(Context c) {
        String s = garden(c).catchUp(System.currentTimeMillis());
        save(c);
        return s;
    }
}
