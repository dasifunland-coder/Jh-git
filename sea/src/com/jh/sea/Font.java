package com.jh.sea;

import android.content.Context;
import android.graphics.Typeface;

/**
 * 글꼴: 주아체(OFL, licenses/Jua-OFL.md). R 없이 assets/sea/font/jua.ttf 를 이름으로 읽는다(종이 벽지 연결 규칙).
 * 이 게임이 쓰는 글자만 남긴 부분 글꼴(tools/subset_jua.py). 새 문구를 넣으면 스크립트를 다시 돌린다. 못 읽으면 기본 굵은 글꼴.
 */
public final class Font {
    private static Typeface face;

    private Font() { }

    public static synchronized Typeface get(Context c) {
        if (face == null) {
            try {
                face = Typeface.createFromAsset(c.getApplicationContext().getAssets(), "sea/font/jua.ttf");
            } catch (RuntimeException e) {
                face = Typeface.DEFAULT_BOLD;
            }
        }
        return face;
    }

    /** 이미 읽어 둔 글꼴(장면 그리기용, 아직이면 기본 굵은 글꼴) */
    public static synchronized Typeface loaded() { return face != null ? face : Typeface.DEFAULT_BOLD; }

    /** 주아체 알림: 종이 쪽지 모양 크림색 바탕(시스템 토스트는 기기 글꼴이라 섞임) */
    @SuppressWarnings("deprecation")
    static void toast(Context c, String s, boolean longer) {
        float d = c.getResources().getDisplayMetrics().density;
        android.widget.TextView t = new android.widget.TextView(c);
        t.setText(s);
        t.setTypeface(get(c));
        t.setTextSize(14);
        t.setTextColor(0xFF5B4B3A);
        t.setPadding((int) (16 * d), (int) (10 * d), (int) (16 * d), (int) (11 * d));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(0xF2FFFBF2);
        g.setCornerRadius(10 * d);
        g.setStroke((int) Math.max(1, d), 0x33705A44);
        t.setBackground(g);
        android.widget.Toast to = new android.widget.Toast(c.getApplicationContext());
        to.setView(t);
        to.setDuration(longer ? android.widget.Toast.LENGTH_LONG : android.widget.Toast.LENGTH_SHORT);
        to.show();
    }
}
