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

    /** 이미 읽어 둔 글꼴(아직이면 기본 굵은 글꼴). Context 없는 그림 코드에서 씀 */
    public static synchronized Typeface loaded() { return face != null ? face : Typeface.DEFAULT_BOLD; }
}
