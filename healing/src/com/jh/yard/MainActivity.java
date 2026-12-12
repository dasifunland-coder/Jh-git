package com.jh.yard;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 앱 화면(시제품): 배경화면으로 설정, 심을 씨앗 고르기, 창고·팔기, 짐마차 주문 3건.
 * 화면은 코드로만 만든다(레이아웃 파일 없음).
 */
public class MainActivity extends Activity {
    private static final int BG = 0xFFFBF6E6, INK = 0xFF1F2A20, GREEN = 0xFF2F5D3A, BUTTER = 0xFFF6E3A1, TOM = 0xFFE2553F;
    private LinearLayout root;
    private float d;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * d);
        root.setPadding(pad, pad, pad, pad);
        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Yard.catchUp(this);
        build();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Yard.save(this);
        YardWidget.update(this);
    }

    private void build() {
        root.removeAllViews();
        Farm f = Yard.farm(this);
        long now = System.currentTimeMillis();
        TextView title = text("은퇴한 전사의 마당", 26, GREEN, true);
        root.addView(title);
        root.addView(text("시제품 · 그림은 코드로 그린 임시 그림이에요", 13, 0xFF6B7563, false));
        gap(10);

        if (!YardWall.isSet(this)) {
            root.addView(button("배경화면으로 설정하기", GREEN, Color.WHITE, v -> YardWall.pick(this)));
            root.addView(text("홈 화면 아래쪽에 마당이 생겨요. 빈 밭을 톡 하면 심고, 익으면 톡 해서 거둬요.", 14, INK, false));
            gap(12);
        }

        // 내 상태
        LinearLayout card = card();
        card.addView(text("Lv" + f.level() + "   동전 " + f.coins + "   별조각 " + f.stars, 18, INK, true));
        int toNext = f.xpToNext();
        card.addView(text(toNext > 0 ? "다음 레벨까지 경험치 " + toNext : "최고 레벨", 13, 0xFF6B7563, false));
        card.addView(text(helperLine(f), 14, INK, false));
        card.addView(text(f.status(now), 14, GREEN, false));
        root.addView(card);
        gap(12);

        // 씨앗 고르기
        root.addView(text("빈 밭에 심을 씨앗", 17, INK, true));
        LinearLayout seeds = new LinearLayout(this);
        seeds.setOrientation(LinearLayout.HORIZONTAL);
        for (int c = 0; c < Farm.CROP.length; c++) {
            final int k = c;
            boolean on = f.seed == c, open = f.unlocked(c);
            String label = Farm.CROP[c] + "\n" + (open ? Farm.SEED[c] + "동전 · " + Farm.leftText(f.growMs(c)) : "Lv" + Farm.UNLOCK[c] + " 해금");
            Button b = button(label, on ? GREEN : open ? 0xFFE6EFD6 : 0xFFE3DED0, on ? Color.WHITE : INK, v -> {
                if (f.unlocked(k)) { f.seed = k; Yard.save(this); build(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (64 * d), 1);
            lp.setMargins((int) (3 * d), 0, (int) (3 * d), 0);
            seeds.addView(b, lp);
        }
        root.addView(seeds);
        gap(14);

        // 창고
        root.addView(text("창고 " + f.barnTotal() + "/" + Farm.BARN_CAP, 17, INK, true));
        StringBuilder sb = new StringBuilder();
        int worth = 0;
        for (int c = 0; c < Farm.CROP.length; c++) {
            if (f.barn[c] == 0) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(Farm.CROP[c]).append(' ').append(f.barn[c]);
            worth += f.barn[c] * Farm.SELL[c];
        }
        root.addView(text(sb.length() == 0 ? "비어 있어요" : sb.toString(), 15, INK, false));
        if (worth > 0) {
            final int w = worth;
            root.addView(button("모두 팔기 (+" + w + " 동전)", BUTTER, INK, v -> { f.sellAll(); Yard.save(this); build(); }));
        }
        gap(14);

        // 짐마차 주문
        root.addView(text("오늘의 짐마차 주문", 17, INK, true));
        root.addView(text("매일 아침 6시에 새로 와요. 판매가의 1.6배와 별조각을 줘요.", 13, 0xFF6B7563, false));
        for (int o = 0; o < 3; o++) {
            final int k = o;
            LinearLayout row = card();
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            String what = Farm.CROP[f.oCrop[o]] + " " + f.oQty[o] + "개  (" + f.barn[f.oCrop[o]] + "/" + f.oQty[o] + ")\n보상 " + f.oCoin[o] + "동전 · 별조각 " + f.oStar[o];
            TextView tv = text(what, 15, f.oDone[o] ? 0xFF9AA296 : INK, false);
            row.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            Button b = button(f.oDone[o] ? "끝" : "내기", f.oDone[o] ? 0xFFE3DED0 : f.canDeliver(o) ? TOM : 0xFFE3DED0,
                    f.canDeliver(o) ? Color.WHITE : 0xFF6B7563, v -> { if (f.deliver(k)) { Yard.save(this); build(); } });
            b.setEnabled(f.canDeliver(o));
            row.addView(b, new LinearLayout.LayoutParams((int) (76 * d), (int) (48 * d)));
            root.addView(row);
            gap(6);
        }
        gap(10);
        root.addView(text("지금까지 거둔 작물 " + f.harvested + " (고양이 " + f.catHarvested + ") · 낸 주문 " + f.delivered, 13, 0xFF6B7563, false));
    }

    static String helperLine(Farm f) {
        String duck = f.duck() ? "오리: 물 주기로 자라는 시간 20% 줄임" : "오리: Lv" + Farm.DUCK_LV + "에 와요 (물 주기)";
        String cat = f.cat() ? "고양이: 익으면 알아서 거둬요" : "고양이: Lv" + Farm.CAT_LV + "에 와요 (자동 수확)";
        return duck + "\n" + cat;
    }

    private TextView text(String s, float sp, int col, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(col);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, (int) (3 * d), 0, (int) (3 * d));
        return t;
    }

    private Button button(String s, int bg, int fg, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setTextSize(14);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(14 * d);
        b.setBackground(g);
        b.setOnClickListener(l);
        b.setMinHeight((int) (48 * d));
        return b;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (14 * d);
        l.setPadding(p, p, p, p);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFFFFDF4);
        g.setStroke((int) d, 0xFFD9D2B8);
        g.setCornerRadius(14 * d);
        l.setBackground(g);
        return l;
    }

    private void gap(int dp) {
        View v = new View(this);
        root.addView(v, new LinearLayout.LayoutParams(1, (int) (dp * d)));
    }
}
