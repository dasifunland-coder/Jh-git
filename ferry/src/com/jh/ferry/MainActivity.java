package com.jh.ferry;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 게임 화면(연결 규칙 6번): public·final 아님, onCreate에서 setContentView 한 번, 지정 단추 글자 "배경화면으로 지정하기".
 * 모음 앱은 이 클래스를 상속(FerryActivity)해 'Paper World 지도' 단추를 덧대고 지정 단추를 자기 배경화면으로 돌린다.
 * 화면은 코드로만 만든다(R 안 씀). 열려 있는 동안 1초마다 숫자를 갱신.
 */
public class MainActivity extends Activity {
    static final int BG = 0xFFF7ECD3, CARD = 0xFFFFFBF2, INK = 0xFF5B4B3A, SUB = 0xFF8A7A66, PINK = 0xFFF6B7C4, MINT = 0xFFB5E0CB;
    public static final String SET_LABEL = "배경화면으로 지정하기";
    protected LinearLayout root;
    protected float d;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<Runnable> live = new ArrayList<>();
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            for (Runnable r : live) r.run();
            h.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * d);
        root.setPadding(pad, pad * 3, pad, pad * 2);
        sv.addView(root);
        setContentView(sv);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
        h.postDelayed(tick, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
        Store.save(this);
    }

    protected void build() {
        root.removeAllViews();
        live.clear();
        Ferry g = Store.ferry(this);
        root.addView(text("종이배 나루", 26, INK));
        root.addView(text("강나루 · 시제품 v1 · 그림과 소리는 모두 코드로 만들어요", 12, SUB));
        gap(12);
        if (!FerryWall.isSet(this)) {
            root.addView(button(SET_LABEL, PINK, v -> FerryWall.pick(this)));
            root.addView(text("접어 띄운 종이배가 강을 따라 떠났다가, 다른 조각들의 짐과 쪽지를 싣고 돌아와요. 빈 곳을 톡 하면 입김 물결.", 13, SUB));
            gap(14);
        }
        LinearLayout st = card();
        TextView pts = text("", 22, INK), fleet = text("", 14, SUB), log = text("", 14, SUB);
        st.addView(pts);
        st.addView(fleet);
        st.addView(log);
        live.add(() -> {
            pts.setText("물결표 " + Ferry.fmt(g.marks));
            fleet.setText("접는 중 " + g.board.size() + "척 · 물길 위 " + g.sailing() + "척 · 돌아온 배 " + g.homecomings + "척");
            log.setText("선단 일지 " + g.kinds() + "종 · 쪽지 " + g.notes() + "/" + Ferry.NOTE_COUNT + "장");
        });
        live.get(0).run();
        root.addView(st);
        gap(14);
        LinearLayout snd = card();
        snd.addView(text("소리", 18, INK));
        Switch sw = new Switch(this);
        sw.setText("톡 소리");
        sw.setTypeface(Font.get(this));
        sw.setTextColor(INK);
        sw.setChecked(FerryAudio.sfxOn(this));
        sw.setOnCheckedChangeListener((v, on) -> Store.prefs(this).edit().putBoolean("sfx", on).apply());
        snd.addView(sw);
        root.addView(snd);
    }

    protected TextView text(String s, float sp, int col) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(col);
        t.setTypeface(Font.get(this));
        t.setPadding(0, (int) (3 * d), 0, (int) (3 * d));
        return t;
    }

    protected Button button(String s, int col, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTypeface(Font.get(this));
        b.setTextColor(INK);
        b.setTextSize(16);
        GradientDrawable g = new GradientDrawable();
        g.setColor(col);
        g.setCornerRadius(14 * d);
        b.setBackground(g);
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (52 * d));
        lp.topMargin = (int) (6 * d);
        b.setLayoutParams(lp);
        return b;
    }

    protected LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(14 * d);
        c.setBackground(g);
        int pad = (int) (14 * d);
        c.setPadding(pad, pad, pad, pad);
        return c;
    }

    protected void gap(int dp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, (int) (dp * d)));
        root.addView(v);
    }
}
