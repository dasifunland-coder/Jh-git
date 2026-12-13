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
    static final int BG = 0xFFF7ECD3, CARD = 0xFFFFFBF2, INK = 0xFF5B4B3A, SUB = 0xFF8A7A66, PINK = 0xFFF6B7C4, MINT = 0xFFB5E0CB, CARD2 = 0xFFF3E6CF;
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

    /** 도감 화면을 보는 중인지, 씨앗 고르기로 고른 두 칸 */
    private boolean bookMode;
    private int pickA = -1, pickB = -1;
    private String note;

    @Override
    public void onBackPressed() {
        if (bookMode) {
            bookMode = false;
            build();
            return;
        }
        super.onBackPressed();
    }

    protected void build() {
        root.removeAllViews();
        live.clear();
        Garden g = Store.garden(this);
        if (bookMode) {
            buildBook(g);
            return;
        }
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
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int m = cal.get(java.util.Calendar.MONTH) + 1;
        boolean winter = m == 12 || m <= 2;
        boolean rain = Garden.weather(cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.DAY_OF_YEAR)) == 1;
        st.addView(text(rain ? "오늘은 " + (winter ? "함박눈" : "비") + " 오는 날 · 꽃이 1.5배 빨리 자라요" : "오늘은 맑은 날 · 가끔 비가 오면 꽃이 더 빨리 자라요", 13, SUB));
        st.addView(button("도감 보기", PINK, v -> {
            bookMode = true;
            build();
        }));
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
            int pad = (int) (6 * d);
            row.setPadding(pad, pad, pad, pad);
            row.setOnClickListener(v -> {
                if (!g.slots[k].full()) return;
                if (pickA == k) { pickA = pickB; pickB = -1; }
                else if (pickB == k) pickB = -1;
                else if (pickA < 0) pickA = k;
                else pickB = k;
                note = null;
                for (Runnable r : live) r.run();
            });
            bed.addView(row);
            live.add(() -> {
                Garden.Flower f = g.slots[k];
                if (!f.full() && (pickA == k || pickB == k)) {
                    if (pickA == k) { pickA = pickB; pickB = -1; } else pickB = -1;
                }
                String name = f.grow < 0.25 ? "어떤 꽃일까요?" : f.gene.name();
                String mark = pickA == k ? "  [첫째]" : pickB == k ? "  [둘째]" : "";
                row.setText((k + 1) + ". " + name + " · " + stage[f.stage()] + " " + Math.round(f.grow * 100) + "%" + mark);
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(10 * d);
                bg.setColor(pickA == k || pickB == k ? 0xFFFBDDE3 : 0x00000000);
                row.setBackground(bg);
            });
        }
        bed.addView(text("활짝 핀 꽃은 3분 뒤 이웃 꽃과 섞인 씨앗을 남겨요. 처음 보는 품종은 도감에 남아요.", 12, SUB));
        gap(6);
        // 씨앗 고르기: 핀 꽃 두 송이를 골라 직접 교배
        bed.addView(text("씨앗 고르기", 16, INK));
        bed.addView(text("활짝 핀 꽃 두 송이를 톡 해서 고르면, 둘을 섞은 씨앗을 첫째 꽃 자리에 심어요. 성질을 반씩 물려받고 가끔 새 성질이 튀어나와요.", 12, SUB));
        TextView noteView = text("", 13, 0xFFD9667F);
        Button cross = button("", PINK, v -> {
            Garden.Gene child = g.crossPick(pickA, pickB);
            if (child == null) return;
            note = (pickA + 1) + "번 자리에 새 씨앗을 심었어요. 어떤 꽃이 필까요?";
            pickA = pickB = -1;
            Store.save(this);
            for (Runnable r : live) r.run();
        });
        bed.addView(cross);
        bed.addView(noteView);
        live.add(() -> {
            boolean ok = g.canCross(pickA, pickB);
            int picked = (pickA >= 0 ? 1 : 0) + (pickB >= 0 ? 1 : 0);
            cross.setText("씨앗 고르기 " + picked + "/2 · 꽃잎 " + Garden.CROSS_COST + "장");
            cross.setAlpha(ok ? 1f : 0.55f);
            noteView.setText(note == null ? "" : note);
            noteView.setVisibility(note == null ? View.GONE : View.VISIBLE);
        });
        gap(6);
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
        gap(14);
        // 꾸미기: 울타리·화분
        LinearLayout deco = card();
        deco.addView(text("꾸미기", 18, INK));
        deco.addView(text("한 번 사면 언제든 바꿔 낄 수 있어요.", 12, SUB));
        for (int kind = 0; kind < 2; kind++) {
            deco.addView(text(kind == 0 ? "울타리" : "화분", 15, INK));
            String[] names = kind == 0 ? Garden.FENCES : Garden.POTS;
            int[] cost = kind == 0 ? Garden.FENCE_COST : Garden.POT_COST;
            for (int k = 0; k < names.length; k++) {
                final int kd = kind, kk = k;
                Button b = button("", CARD2, v -> {
                    if (g.deco(kd, kk)) {
                        Store.save(this);
                        for (Runnable r : live) r.run();
                    }
                });
                b.setTextSize(14);
                b.getLayoutParams().height = (int) (44 * d);
                deco.addView(b);
                live.add(() -> {
                    boolean on = (kd == 0 ? g.fence : g.pot) == kk, own = g.owns(kd, kk);
                    b.setText(names[kk] + " · " + (on ? "쓰는 중" : own ? "바꾸기" : "꽃잎 " + Garden.fmt(cost[kk]) + "장"));
                    ((GradientDrawable) b.getBackground()).setColor(on ? MINT : CARD2);
                    b.setAlpha(on || own || g.petals >= cost[kk] ? 1f : 0.55f);
                });
            }
        }
        root.addView(deco);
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

    /** 도감 화면: 모은 성질 요약 + 표본 카드 */
    private void buildBook(Garden g) {
        root.addView(text("꽃 도감", 26, INK));
        int[] tr = BookView.traits(g);
        root.addView(text("모은 품종 " + g.book.size() + "종 · 색 " + tr[0] + "/12 · 모양 " + tr[1] + "/4 · 무늬 " + tr[2] + "/4 · 꽃잎 수 " + tr[3] + "/6", 13, SUB));
        root.addView(button("정원으로 돌아가기", PINK, v -> {
            bookMode = false;
            build();
        }));
        gap(10);
        if (g.book.isEmpty()) {
            root.addView(text("아직 핀 꽃이 없어요. 꽃이 활짝 피면 여기에 붙어요.", 14, SUB));
            return;
        }
        root.addView(new BookView(this, g));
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
