package com.jh.garden;

import android.content.Context;
import android.graphics.Typeface;

/**
 * 글꼴: 주아체(OFL, licenses/Jua-OFL.md). R 없이 assets/garden/font/jua.ttf 를 이름으로 읽는다(종이 벽지 연결 규칙).
 * 이 게임이 쓰는 글자만 남긴 부분 글꼴(tools/subset_jua.py). 새 문구를 넣으면 스크립트를 다시 돌린다. 못 읽으면 기본 굵은 글꼴.
 */
public final class Font {
    private static Typeface face;

    private Font() { }

    public static synchronized Typeface get(Context c) {
        if (face == null) {
            try {
                face = Typeface.createFromAsset(c.getApplicationContext().getAssets(), "garden/font/jua.ttf");
            } catch (RuntimeException e) {
                face = Typeface.DEFAULT_BOLD;
            }
        }
        return face;
    }

    /** 이미 읽어 둔 글꼴(아직이면 기본 굵은 글꼴). Context 없는 장면에서 씀 */
    static synchronized Typeface loaded() { return face != null ? face : Typeface.DEFAULT_BOLD; }
}
