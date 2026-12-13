package com.jh.reef;

import android.content.Context;
import android.graphics.Typeface;

/**
 * Paper World 글꼴: 주아체(OFL, reef/licenses/Jua-OFL.md). 제목·단추·본문·배경화면 글자 전부 이것 하나.
 * R 없이 assets/reef/font/jua.ttf 를 이름으로 읽는다. 공통부·종이 바다가 쓰는 글자만 남긴 부분 글꼴(reef/tools/subset_jua.py).
 * 새 문구에 없는 글자가 생기면 스크립트를 다시 돌린다(없는 글자는 시스템 글꼴로 대신 보임). 못 읽으면 기본 굵은 글꼴.
 * 벽지 벗기기는 자기 글꼴(assets/bricks/font, com.jh.bricks.Font)을 쓴다.
 */
public final class Font {
    private static Typeface face;

    private Font() { }

    public static synchronized Typeface get(Context c) {
        if (face == null) {
            try {
                face = Typeface.createFromAsset(c.getApplicationContext().getAssets(), "reef/font/jua.ttf");
            } catch (RuntimeException e) {
                face = Typeface.DEFAULT_BOLD;
            }
        }
        return face;
    }

    /**
     * 주아체 알림(시스템 토스트는 기기 글꼴로 나와서 글꼴이 섞인다). 종이 쪽지 모양 크림색 바탕에 주아체.
     * 앱 화면이 떠 있을 때 쓰는 것(배경화면 위 알림은 각 장면이 직접 그린다)
     */
    @SuppressWarnings("deprecation")
    public static void toast(Context c, String s, boolean longer) {
        float d = c.getResources().getDisplayMetrics().density;
        android.widget.TextView t = new android.widget.TextView(c);
        t.setText(s);
        t.setTypeface(get(c));
        t.setTextSize(14);
        t.setTextColor(0xFF5B4B3A);
        t.setPadding((int) (16 * d), (int) (10 * d), (int) (16 * d), (int) (11 * d));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(0xF2FFFBF2);
        g.setCornerRadius(12 * d);
        g.setStroke(Math.max(1, (int) d), 0x26201008);
        t.setBackground(g);
        android.widget.Toast to = new android.widget.Toast(c.getApplicationContext());
        to.setView(t);
        to.setDuration(longer ? android.widget.Toast.LENGTH_LONG : android.widget.Toast.LENGTH_SHORT);
        to.show();
    }

    /** 이미 읽어 둔 글꼴(아직이면 기본 굵은 글꼴). Context 없는 그림 코드에서 씀 */
    public static synchronized Typeface loaded() { return face != null ? face : Typeface.DEFAULT_BOLD; }
}
