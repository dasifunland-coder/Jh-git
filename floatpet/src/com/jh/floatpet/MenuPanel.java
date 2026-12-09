package com.jh.floatpet;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Random;

/** 펫을 눌렀을 때 뜨는 카드. 상태 표시, 돌봄 버튼, 미니게임을 담는다. */
public class MenuPanel extends LinearLayout {
    public interface Host {
        void act(int id);
        void gameDone(boolean won);
        void close();
    }

    public static final int FEED = 0, SNACK = 1, PLAY = 2, CLEAN = 3, MEDICINE = 4, LIGHT = 5, NEW_EGG = 6;

    private final Host host;
    private final float d;
    private final TextView title, hunger, happy, info, msg;
    private final LinearLayout actions, game;
    private final TextView gameText, lightBtn;
    private final View newEgg;
    private final View[] careBtns;
    private final Random rnd = new Random();
    private int round, wins;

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
        bg.setStroke(dp(2), 0xFFE5D8F5);
        setBackground(bg);
        setElevation(dp(8));

        LinearLayout head = row();
        title = label(18, 0xFF2B2540, true);
        head.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView x = label(18, 0xFF8A8399, true);
        x.setText("✕");
        x.setPadding(dp(12), dp(4), dp(4), dp(4));
        x.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { host.close(); }
        });
        head.addView(x);
        addView(head);

        hunger = label(15, 0xFF2B2540, false);
        happy = label(15, 0xFF2B2540, false);
        info = label(13, 0xFF8A8399, false);
        addView(hunger, top(8));
        addView(happy, top(2));
        addView(info, top(4));

        msg = label(14, 0xFF7A5AD6, true);
        msg.setGravity(Gravity.CENTER);
        msg.setMinHeight(dp(40));
        addView(msg, top(8));

        actions = new LinearLayout(c);
        actions.setOrientation(VERTICAL);
        LinearLayout r1 = row(), r2 = row();
        View b0 = button(r1, "🍚", "밥", FEED), b1 = button(r1, "🍬", "간식", SNACK),
                b2 = button(r1, "🎮", "놀기", PLAY);
        View b3 = button(r2, "🧹", "청소", CLEAN), b4 = button(r2, "💊", "약", MEDICINE),
                b5 = button(r2, "💡", "불", LIGHT);
        lightBtn = (TextView) ((LinearLayout) b5).getChildAt(1);
        careBtns = new View[]{b0, b1, b2, b3, b4, b5};
        actions.addView(r1);
        actions.addView(r2, top(8));
        LinearLayout r3 = row();
        newEgg = button(r3, "🥚", "새 알 받기", NEW_EGG);
        actions.addView(r3);
        addView(actions, top(4));

        game = new LinearLayout(c);
        game.setOrientation(VERTICAL);
        gameText = label(15, 0xFF2B2540, true);
        gameText.setGravity(Gravity.CENTER);
        game.addView(gameText);
        LinearLayout gr = row();
        pick(gr, "◀ 왼쪽", 0);
        pick(gr, "오른쪽 ▶", 1);
        game.addView(gr, top(10));
        game.setVisibility(GONE);
        addView(game, top(4));
    }

    public void refresh(PetState s, String message) {
        title.setText(s.name() + " · " + s.ageText());
        boolean egg = s.stage == PetState.EGG;
        hunger.setText(egg || s.dead ? "" : "배고픔  " + hearts(s.hunger));
        happy.setText(egg || s.dead ? "" : "행복     " + hearts(s.happy));
        if (s.dead) info.setText(s.deathCause == 1 ? "아픈 걸 돌봐주지 못했어요…" : "너무 오래 굶었어요…");
        else if (egg) info.setText("알은 5분 뒤에 태어나요");
        else info.setText("몸무게 " + s.weight + "g" + (s.sick ? "  ·  아픔 🤒" : "") + (s.asleep ? "  ·  자는 중 💤" : ""));
        String m = message != null ? message : s.need();
        msg.setText(m != null ? m : "오늘도 기분이 좋아요 ♪");
        for (View b : careBtns) b.setVisibility(s.dead ? GONE : VISIBLE);
        newEgg.setVisibility(s.dead ? VISIBLE : GONE);
        lightBtn.setText(s.lightsOff ? "불 켜기" : "불 끄기");
    }

    public void showActions() {
        game.setVisibility(GONE);
        actions.setVisibility(VISIBLE);
    }

    public void startGame() {
        round = 0; wins = 0;
        actions.setVisibility(GONE);
        game.setVisibility(VISIBLE);
        gameText.setText("⭐ 별은 어느 쪽에 있을까요? (1/5)");
        msg.setText("5번 중 3번 맞히면 이겨요!");
    }

    private void guess(int side) {
        boolean hit = rnd.nextInt(2) == side;
        if (hit) wins++;
        round++;
        msg.setText(hit ? "딩동댕! ⭐" : "땡! 반대쪽이었어요");
        if (round >= 5) {
            showActions();
            host.gameDone(wins >= 3);
        } else {
            gameText.setText("⭐ 별은 어느 쪽에 있을까요? (" + (round + 1) + "/5)  맞힌 수 " + wins);
        }
    }

    // ---------- 뷰 만들기 ----------

    private static String hearts(int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < PetState.MAX; i++) b.append(i < n ? "❤️" : "🤍");
        return b.toString();
    }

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

    private GradientDrawable pill(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(16));
        return g;
    }

    private View button(LinearLayout parent, String emoji, String name, final int id) {
        LinearLayout b = new LinearLayout(getContext());
        b.setOrientation(VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(pill(0xFFF1E9FF));
        b.setPadding(dp(4), dp(10), dp(4), dp(10));
        TextView e = label(24, 0xFF000000, false);
        e.setText(emoji);
        e.setGravity(Gravity.CENTER);
        TextView n = label(13, 0xFF2B2540, true);
        n.setText(name);
        n.setGravity(Gravity.CENTER);
        b.addView(e);
        b.addView(n);
        b.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { host.act(id); }
        });
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = lp.rightMargin = dp(4);
        parent.addView(b, lp);
        return b;
    }

    private void pick(LinearLayout parent, String name, final int side) {
        TextView b = label(16, 0xFF2B2540, true);
        b.setText(name);
        b.setGravity(Gravity.CENTER);
        b.setBackground(pill(0xFFFFE9B8));
        b.setPadding(dp(8), dp(18), dp(8), dp(18));
        b.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { guess(side); }
        });
        LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = lp.rightMargin = dp(4);
        parent.addView(b, lp);
    }
}
