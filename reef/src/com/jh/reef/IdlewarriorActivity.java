package com.jh.reef;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * 떠돌이 전사 게임 화면. idlewarrior/ 원래 화면을 그대로 쓰고 두 가지만 덧댄다:
 *  - 오른쪽 위 "Paper World 지도" 단추(지도 화면으로)
 *  - 원래 화면의 "배경화면으로 지정하기"·"잠금화면에도 쓰기"는 idlewarrior 자체 서비스(WarriorWall)를 가리키므로, 이 앱의 배경화면(ReefWall)을 열게 바꿈
 */
public class IdlewarriorActivity extends com.jh.idlewarrior.MainActivity {
    private static final String SET_LABEL = com.jh.idlewarrior.MainActivity.SET_LABEL, LOCK_LABEL = "잠금화면에도 쓰기";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        float d = getResources().getDisplayMetrics().density;
        Button shelf = new Button(this);
        shelf.setText(MainActivity.SHELF_LABEL);
        shelf.setAllCaps(false);
        shelf.setTextSize(13);
        shelf.setTypeface(Font.get(this));
        shelf.setTextColor(0xFF5B4B3A);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFF6DD8E);
        g.setCornerRadius(16 * d);
        shelf.setBackground(g);
        shelf.setStateListAnimator(null);
        shelf.setPadding((int) (12 * d), 0, (int) (12 * d), 0);
        shelf.setOnClickListener(v -> MainActivity.openShelf(this));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (int) (36 * d), Gravity.TOP | Gravity.END);
        lp.topMargin = (int) (18 * d);
        lp.rightMargin = (int) (18 * d);
        addContentView(shelf, lp);
        View content = findViewById(android.R.id.content);
        content.getViewTreeObserver().addOnGlobalLayoutListener(() -> patch(content));
    }

    /** 화면이 다시 그려질 때마다 원래 '지정하기' 단추를 이 앱의 배경화면으로 돌린다 */
    private void patch(View v) {
        if (v instanceof TextView && (SET_LABEL.contentEquals(((TextView) v).getText()) || LOCK_LABEL.contentEquals(((TextView) v).getText()))) {
            v.setOnClickListener(x -> ReefWall.pick(this));
        } else if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) patch(vg.getChildAt(i));
        }
    }
}
