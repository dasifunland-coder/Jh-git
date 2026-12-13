package com.jh.tmpl;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 진행 하나와 저장. 배경화면·게임 화면·모음 앱 다리가 같은 객체를 본다.
 * 저장 파일 이름 = 게임 id "tmpl"(연결 규칙 4번, 절대 "reef" 금지).
 */
public final class Store {
    private static Tmpl game;

    private Store() { }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("tmpl", Context.MODE_PRIVATE);
    }

    public static synchronized Tmpl tmpl(Context c) {
        if (game == null) game = Tmpl.load(prefs(c).getString("tmpl", null));
        return game;
    }

    public static synchronized void save(Context c) {
        if (game != null) prefs(c).edit().putString("tmpl", game.save()).apply();
    }

    /** 배경화면 프레임(25 기본, 배터리 비교용 15) */
    static int fps(Context c) { return prefs(c).getInt("fps", 25); }

    /** 켤 때 밀린 시간 정산 후 저장. 요약 한 줄(없으면 null) */
    public static synchronized String catchUp(Context c) {
        String s = tmpl(c).catchUp(System.currentTimeMillis());
        save(c);
        return s;
    }
}
