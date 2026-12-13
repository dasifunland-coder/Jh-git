package com.jh.bricks;

import android.content.Context;
import android.graphics.Typeface;

/**
 * 앱 글꼴: 주아체(OFL, licenses/Jua-OFL.md). R 없이 assets/bricks/font/jua.ttf 를 이름으로 읽는다(종이 벽지 연결 규칙).
 * 앱이 쓰는 글자만 남긴 부분 글꼴이라 작다(tools/subset_jua.py). 못 읽으면 기본 굵은 글꼴.
 */
public final class Font {
    private static Typeface face;

    private Font() { }

    public static synchronized Typeface get(Context c) {
        if (face == null) {
            try {
                face = Typeface.createFromAsset(c.getApplicationContext().getAssets(), "bricks/font/jua.ttf");
            } catch (RuntimeException e) {
                face = Typeface.DEFAULT_BOLD;
            }
        }
        return face;
    }

    /**
     * 시스템 토스트 대신(기기 글꼴이라 안 씀) 화면 아래에 주아체 종이 쪽지를 잠깐 띄운다.
     * 액티비티 내용 맨 위(android.R.id.content)에 얹어서 화면 구조를 안 바꾼다.
     */
    public static void toast(android.app.Activity a, String msg) {
        if (a == null || a.isFinishing()) return;
        android.view.ViewGroup root = a.findViewById(android.R.id.content);
        if (root == null) return;
        float d = a.getResources().getDisplayMetrics().density;
        android.widget.TextView t = new android.widget.TextView(a);
        t.setText(msg);
        t.setTextSize(14);
        t.setTextColor(0xFF5B4B3A);
        t.setTypeface(get(a));
        t.setGravity(android.view.Gravity.CENTER);
        int px = (int) (16 * d), py = (int) (10 * d);
        t.setPadding(px, py, px, py);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFFFFF7D6);
        bg.setCornerRadius(4 * d);
        bg.setStroke(Math.max(1, (int) d), 0x33201008);
        t.setBackground(bg);
        t.setElevation(6 * d);
        t.setRotation(-1.5f);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = (int) (56 * d);
        lp.leftMargin = lp.rightMargin = (int) (24 * d);
        t.setAlpha(0);
        root.addView(t, lp);
        t.animate().alpha(1).setDuration(160).start();
        t.postDelayed(() -> t.animate().alpha(0).setDuration(260).withEndAction(() -> root.removeView(t)).start(), 2400);
    }

    /** 이미 읽어 둔 글꼴(아직이면 기본 굵은 글꼴). Context 없는 장면에서 씀 */
    static synchronized Typeface loaded() { return face != null ? face : Typeface.DEFAULT_BOLD; }
}
