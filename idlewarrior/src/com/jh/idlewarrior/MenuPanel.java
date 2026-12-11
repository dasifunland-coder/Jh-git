package com.jh.idlewarrior;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 전사를 눌렀을 때 뜨는 카드. 상태, 돌봄, 훈련, 장비를 보여준다. */
public class MenuPanel extends LinearLayout {
    public interface Host {
        void act(int id);
        void close();
    }

    public static final int FEED = 0, CHEER = 1, UP_ATK = 2, UP_HP = 3, UP_CRIT = 4, REBIRTH = 5;

    private final Host host;
    private final float d;
    private final TextView title, gold, stats, care, msg;
    private final TextView feedBtn, cheerBtn, rebirthBtn, rebirthInfo;
    private final TextView[] upBtn = new TextView[3], item = new TextView[3];
    private final ImageView[] icon = new ImageView[3];

    public MenuPanel(Context c, Host h) {
        super(c);
        host = h;
        d = c.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        int p = dp(16);
        setPadding(p, p, p, p);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFFBF5);
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(2), 0xFFD8DEF0);
        setBackground(bg);
        setElevation(dp(8));

        LinearLayout head = row();
        title = label(17, 0xFF2B2540, true);
        head.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView x = label(18, 0xFF8A8399, true);
        x.setText("✕");
        x.setPadding(dp(12), dp(4), dp(4), dp(4));
        x.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { host.close(); }
        });
        head.addView(x);
        addView(head);

        gold = label(15, 0xFFB8791A, true);
        addView(gold, top(4));
        stats = label(13, 0xFF4A4460, false);
        addView(stats, top(2));
        care = label(13, 0xFF4A4460, false);
        addView(care, top(2));

        msg = label(13, 0xFF3F6BD9, true);
        msg.setGravity(Gravity.CENTER);
        msg.setMinHeight(dp(36));
        addView(msg, top(6));

        addView(section("돌봄"), top(2));
        LinearLayout r1 = row();
        feedBtn = button(r1, FEED, 0xFFFFE9B8);
        cheerBtn = button(r1, CHEER, 0xFFFFE9B8);
        addView(r1, top(4));

        addView(section("훈련 (골드 사용)"), top(10));
        LinearLayout r2 = row();
        upBtn[0] = button(r2, UP_ATK, 0xFFE3ECFF);
        upBtn[1] = button(r2, UP_HP, 0xFFE3ECFF);
        upBtn[2] = button(r2, UP_CRIT, 0xFFE3ECFF);
        addView(r2, top(4));

        addView(section("환생 (처음부터 다시 시작하고 영구 보너스를 받아요)"), top(10));
        LinearLayout r3 = row();
        ImageView emblem = new ImageView(c);
        emblem.setImageResource(getResources().getIdentifier("i_rebirth", "drawable", c.getPackageName()));
        r3.addView(emblem, new LayoutParams(dp(40), dp(40)));
        rebirthInfo = label(12, 0xFF4A4460, false);
        LayoutParams il = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.3f);
        il.leftMargin = dp(8);
        r3.addView(rebirthInfo, il);
        rebirthBtn = button(r3, REBIRTH, 0xFFFFD9C7);
        addView(r3, top(4));

        addView(section("장비 (더 좋은 것을 주우면 자동으로 바꿔요)"), top(10));
        for (int i = 0; i < 3; i++) {
            item[i] = label(13, 0xFF2B2540, true);
            icon[i] = new ImageView(c);
            LinearLayout ir = row();
            ir.addView(icon[i], new LayoutParams(dp(34), dp(34)));
            LayoutParams tl = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            tl.leftMargin = dp(8);
            ir.addView(item[i], tl);
            addView(ir, top(3));
        }
    }

    public void refresh(GameState s, String message) {
        title.setText("Lv." + s.level + " 떠돌이 전사 · " + GameState.ZONE[s.zone()] + " " + s.stage);
        gold.setText("💰 " + GameState.fmt(s.gold) + " G     경험치 " + (int) (100 * s.exp / s.expNeed()) + "%");
        stats.setText("공격력 " + GameState.fmt(s.atk()) + "  ·  체력 " + GameState.fmt(s.maxHp())
                + "  ·  치명타 " + Math.round(s.critChance() * 100) + "%");
        care.setText("포만감 " + Math.round(s.hunger) + "%" + (s.hungerMult() < 1 ? " (공격력 감소!)" : "")
                + "  ·  사기 " + Math.round(s.mood) + "%" + (s.moodMult() > 1 ? " (보상 +20%)" : s.moodMult() < 1 ? " (보상 감소!)" : ""));
        String m = message != null ? message : s.need();
        msg.setText(m != null ? m : "열심히 싸우는 중이에요 ⚔️");
        feedBtn.setText("🍖 먹이기\n" + GameState.fmt(s.feedCost()) + " G");
        cheerBtn.setText("📣 응원하기\n무료");
        upBtn[0].setText("⚔️ 공격 " + s.atkUp + "\n" + GameState.fmt(s.upCost(0)) + " G");
        upBtn[1].setText("❤️ 체력 " + s.hpUp + "\n" + GameState.fmt(s.upCost(1)) + " G");
        upBtn[2].setText(s.critUp >= 45 ? "🎯 치명타\n최대" : "🎯 치명타 " + s.critUp + "\n" + GameState.fmt(s.upCost(2)) + " G");
        for (int i = 0; i < 3; i++) {
            upBtn[i].setAlpha(s.gold >= s.upCost(i) && !(i == 2 && s.critUp >= 45) ? 1f : 0.45f);
            item[i].setText(s.itemText(i));
            int rar = s.itemRarity(i);
            item[i].setTextColor(rar < 0 ? 0xFF8A8399 : GameState.RARITY_COLOR[rar]);
            int id = rar < 0 ? 0 : getResources().getIdentifier("i_" + "wac".charAt(i) + rar, "drawable", getContext().getPackageName());
            icon[i].setImageResource(id);
            icon[i].setAlpha(rar < 0 ? 0f : 1f);
        }
        feedBtn.setAlpha(s.gold >= s.feedCost() ? 1f : 0.45f);
        int gain = s.rebirthGain();
        rebirthInfo.setText("영혼석 " + s.souls + "개 (능력치·골드 +" + (s.souls * 5) + "%)\n동료 펫 " + s.pets() + "/" + GameState.PET.length
                + (s.pets() > 0 ? " · " + GameState.PET[s.pets() - 1] : ""));
        rebirthBtn.setText(gain > 0 ? "환생하기\n영혼석 +" + gain : "환생\n스테이지 " + GameState.REBIRTH_STAGE + "부터");
        rebirthBtn.setAlpha(gain > 0 ? 1f : 0.45f);
    }

    // ---------- 뷰 만들기 ----------

    private int dp(float v) { return Math.round(v * d); }

    private LayoutParams top(int m) {
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(m);
        return lp;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(getContext());
        l.setOrientation(HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private TextView label(int sp, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView section(String s) {
        TextView t = label(12, 0xFF8A8399, true);
        t.setText(s);
        return t;
    }

    private TextView button(LinearLayout parent, final int id, int color) {
        TextView b = label(13, 0xFF2B2540, true);
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(14));
        b.setBackground(g);
        b.setPadding(dp(4), dp(10), dp(4), dp(10));
        b.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { host.act(id); }
        });
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = lp.rightMargin = dp(3);
        parent.addView(b, lp);
        return b;
    }
}
