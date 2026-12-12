package com.jh.yard;

import android.content.Context;
import android.content.SharedPreferences;

/** 앱 전체가 함께 쓰는 마당 하나와 저장. 배경화면·앱 화면·위젯이 같은 객체를 본다. */
final class Yard {
    private static Farm farm;

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("yard", Context.MODE_PRIVATE);
    }

    static synchronized Farm farm(Context c) {
        if (farm == null) farm = Farm.load(prefs(c).getString("farm", null));
        return farm;
    }

    static synchronized void save(Context c) {
        if (farm != null) prefs(c).edit().putString("farm", farm.save()).apply();
    }

    /** 켤 때 정산 (고양이 수확·새 주문·요약) 후 저장 */
    static synchronized String catchUp(Context c) {
        String r = farm(c).catchUp(System.currentTimeMillis());
        save(c);
        return r;
    }
}
