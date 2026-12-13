package com.jh.garden;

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
 * 종이 정원 게임 화면(연결 규칙 6번): public·final 아님, onCreate에서 setContentView 한 번, 지정 단추 글자 "배경화면으로 지정하기".
 * 모음 앱은 이 클래스를 상속(GardenActivity)해 'Paper World 지도' 단추를 덧대고 지정 단추를 자기 배경화면으로 돌린다.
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
        Garden g = Store.garden(this);
        root.addView(text("종이 정원", 26, INK));
        root.addView(text("시제품 · 꽃 그림과 소리는 모두 코드로 만들어요", 12, SUB));
        gap(12);
        if (!GardenWall.isSet(this)) {
            root.addView(button(SET_LABEL, PINK, v -> GardenWall.pick(this)));
            root.addView(text("오린 종이 꽃과 나무가 홈 화면에서 자라요. 빈 곳을 톡 하면 물을 주고, 콤보가 오르면 꽃이 종이 접기처럼 피어나요.", 13, SUB));
            gap(14);
        }
        LinearLayout st = card();
        TextView pts = text("", 22, INK);
        TextView sub = text("", 13, SUB);
        st.addView(pts);
        st.addView(sub);
        live.add(() -> {
            pts.setText("꽃잎 " + Garden.fmt(g.petals) + "장");
            sub.setText("도감 " + g.book.size() + "종 · 지금 핀 꽃 " + g.blooming() + "송이");
        });
        root.addView(st);
        gap(14);
        LinearLayout bed = card();
        String[] stage = {"씨앗·싹", "봉오리", "피는 중", "활짝"};
        bed.addView(text("꽃밭 " + g.open + "칸", 18, INK));
        for (int i = 0; i < g.open; i++) {
            final int k = i;
            TextView row = text("", 14, INK);
            bed.addView(row);
            live.add(() -> {
                Garden.Flower f = g.slots[k];
                String name = f.grow < 0.25 ? "어떤 꽃일까요?" : f.gene.name();
                row.setText((k + 1) + ". " + name + " · " + stage[f.stage()] + " " + Math.round(f.grow * 100) + "%");
            });
        }
        bed.addView(text("활짝 핀 꽃은 3분 뒤 이웃 꽃과 섞인 씨앗을 남겨요. 처음 보는 품종은 도감에 남아요.", 12, SUB));
        if (g.nextSlotCost() > 0) {
            Button more = button("", MINT, v -> {
                if (g.buySlot()) {
                    Store.save(this);
                    build();
                }
            });
            bed.addView(more);
            live.add(() -> {
                int cost = g.nextSlotCost();
                if (cost < 0) return;
                boolean ok = g.petals >= cost;
                more.setText("꽃밭 칸 늘리기 · 꽃잎 " + Garden.fmt(cost) + "장"
                        + (ok ? "" : " (" + Garden.fmt(Math.ceil(cost - g.petals)) + "장 더)"));
                more.setAlpha(ok ? 1f : 0.55f);
            });
        } else {
            bed.addView(text("꽃밭이 가득 찼어요.", 12, SUB));
        }
        root.addView(bed);
        for (Runnable r : live) r.run();
        gap(14);
        LinearLayout snd = card();
        snd.addView(text("소리", 18, INK));
        Switch sw = new Switch(this);
        sw.setText("톡 소리");
        sw.setTypeface(Font.get(this));
        sw.setTextColor(INK);
        sw.setChecked(GardenAudio.sfxOn(this));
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
