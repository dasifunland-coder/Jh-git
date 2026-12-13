package com.jh.ferry;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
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
        root.addView(text("강나루 · 시제품 v2 · 그림과 소리는 모두 코드로 만들어요", 12, SUB));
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
        root.addView(dock(g));
        gap(14);
        root.addView(fleetLog(g));
        gap(14);
        root.addView(noteBox(g));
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

    // ───────────────────────────── 나루 키우기(기획 2절 시설표)

    static final String[] UP_NAME = {"접기 판 칸 늘리기", "돌다리", "깃발대", "색종이 상자", "등대"};

    static String upNote(Ferry g, int what) {
        switch (what) {
            case Ferry.UP_SLOT: return "지금 " + g.slots() + "칸 · 칸마다 배 한 척씩 접어요(최대 " + Ferry.SLOT_MAX + "칸)";
            case Ferry.UP_BRIDGE: return g.bridge ? "다리가 놓여 큰 배가 나와요" : "큰 배가 나와요(90분 항해, 짐 20)";
            case Ferry.UP_FLAG: return g.flagpole ? "깃발 단 배는 짐이 25% 더 많아요" : "배에 깃발이 달려요(짐 +25%)";
            case Ferry.UP_BOX: return "색 " + g.colorsOpen() + "가지" + (g.boxLv < Ferry.BOX_COST.length ? " → " + Ferry.BOX_COLORS[g.boxLv + 1] + "가지" : " · 다 열렸어요");
            default: return g.lighthouse ? "밤 귀항이 10% 빨라요 · 밤 강에 빛 줄기" : "밤 귀항 10% 빨라짐, 밤 강에 빛 줄기";
        }
    }

    private LinearLayout dock(Ferry g) {
        LinearLayout c = card();
        c.addView(text("나루 키우기", 18, INK));
        c.addView(text("물결표로 나루를 고쳐요. 종이학 나루지기가 맡아 줘요.", 12, SUB));
        for (int i = 0; i < UP_NAME.length; i++) {
            final int what = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, (int) (6 * d), 0, (int) (6 * d));
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            TextView name = text(UP_NAME[i], 15, INK), note = text("", 12, SUB);
            words.addView(name);
            words.addView(note);
            row.addView(words, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            Button b = button("", MINT, v -> {
                if (g.buy(what)) { Store.save(this); build(); }
            });
            b.setTextSize(14);
            row.addView(b, new LinearLayout.LayoutParams((int) (104 * d), (int) (44 * d)));
            Runnable up = () -> {
                int cost = g.cost(what);
                note.setText(upNote(g, what));
                if (cost < 0) { b.setText(what == Ferry.UP_SLOT || what == Ferry.UP_BOX ? "다 늘렸어요" : "있어요"); b.setEnabled(false); tint(b, 0xFFEFE6D6); }
                else { b.setText("물결표 " + cost); b.setEnabled(g.marks >= cost); tint(b, g.marks >= cost ? PINK : 0xFFEFE6D6); }
            };
            up.run();
            live.add(up);
            c.addView(row);
        }
        return c;
    }

    private void tint(Button b, int col) {
        ((GradientDrawable) b.getBackground()).setColor(col);
        b.setTextColor(b.isEnabled() ? INK : SUB);
    }

    // ───────────────────────────── 선단 일지(열린 성질)

    private LinearLayout fleetLog(Ferry g) {
        LinearLayout c = card();
        c.addView(text("선단 일지", 18, INK));
        TextView kinds = text("", 14, INK), traits = text("", 13, SUB);
        c.addView(kinds);
        c.addView(traits);
        String[] names = {"뱃머리", "돛", "깃발", "무늬", "색", "크기"};
        Runnable up = () -> {
            kinds.setText("모은 배 " + g.kinds() + "종");
            int[][] o = g.openCounts();
            StringBuilder s = new StringBuilder("열린 접는 법  ");
            for (int i = 0; i < names.length; i++) {
                if (i > 0) s.append(" · ");
                s.append(names[i]).append(' ').append(o[i][0]).append('/').append(o[i][1]);
            }
            traits.setText(s);
        };
        up.run();
        live.add(up);
        return c;
    }

    // ───────────────────────────── 쪽지함 24장

    private LinearLayout noteBox(Ferry g) {
        LinearLayout c = card();
        c.addView(text("쪽지함 " + g.notes() + "/" + Ferry.NOTE_COUNT, 18, INK));
        c.addView(text("돌아온 배에 가끔 쪽지가 실려 와요. 접는 법 쪽지를 받으면 새 배 모양이 열려요.", 12, SUB));
        String[] heads = {"접는 법", "그림 메모", "지도장이 쪽지"};
        int[] from = {0, 12, 20}, to = {12, 20, 24};
        for (int k = 0; k < 3; k++) {
            int got = 0;
            for (int i = from[k]; i < to[k]; i++) if (g.hasNote(i)) got++;
            TextView h = text(heads[k] + "  " + got + "/" + (to[k] - from[k]), 15, INK);
            h.setPadding(0, (int) (10 * d), 0, (int) (2 * d));
            c.addView(h);
            for (int i = from[k]; i < to[k]; i++) if (g.hasNote(i)) c.addView(noteRow(g, i));
            int left = to[k] - from[k] - got;
            if (left > 0) {
                String more = k == 2 && !g.hasNote(23) && left == 1 && got == 3 ? "· · · 마지막 한 장이 강 너머에" : "· · · 아직 강 너머에 " + left + "장";
                c.addView(text(more, 13, 0xFFB7A894));
            }
        }
        return c;
    }

    /** 마지막 글자에 받침이 있으면 true(조사 이/가) */
    static boolean batchim(String s) {
        char ch = s.charAt(s.length() - 1);
        return ch >= 0xAC00 && ch <= 0xD7A3 && (ch - 0xAC00) % 28 != 0;
    }

    private View noteRow(Ferry g, int i) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (8 * d);
        r.setPadding(pad, pad / 2, pad, pad / 2);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(8 * d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (4 * d);
        r.setLayoutParams(lp);
        bg.setColor(Ferry.noteKind(i) == 2 ? 0xFFFDEFF2 : 0xFFFFFFFF);
        r.setBackground(bg);
        String title = Ferry.noteKind(i) == 2 ? "“" + Ferry.NOTE_TITLES[i] + "”" : Ferry.NOTE_TITLES[i];
        r.addView(text(title, 14, INK));
        String body = Ferry.NOTE_BODY[i];
        String opens = Ferry.recipeOpens(i);
        if (opens != null) body += " 이제 새 배에 " + opens + (batchim(opens) ? "이" : "가") + " 나와요.";
        if (i == 5 || i == 6) { if (!g.flagpole) body += " (깃발대를 놓으면)"; }
        r.addView(text(body, 12, SUB));
        return r;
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
