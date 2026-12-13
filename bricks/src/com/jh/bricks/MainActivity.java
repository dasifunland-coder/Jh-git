package com.jh.bricks;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Build;
import android.provider.MediaStore;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 앱 화면(시제품): 배경화면 지정, 종이공 강화(공 수·힘·속도), 소리 설정. 화면은 코드로만 만든다.
 * 열려 있는 동안 1초마다 숫자·단추를 갱신한다(벌이는 배경화면이 보일 때만).
 */
public class MainActivity extends Activity {
    static final int BG = 0xFFF3ECDD, CARD = 0xFFFBF8F1, INK = 0xFF5B4B3A, SUB = 0xFF8A7A66, PINK = 0xFFF6B7C4, MINT = 0xFFB5E0CB, BUTTER = 0xFFF6DD8E, LAV = 0xFFCFC2EE;
    private LinearLayout root;
    private float d;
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
        root.setPadding(pad, pad, pad, pad * 2);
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

    private void build() {
        root.removeAllViews();
        live.clear();
        Bricks g = Store.bricks(this);

        root.addView(text("벽지 벗기기", 26, INK, true));
        root.addView(text("시제품 · 그림과 소리는 모두 코드로 만든 임시예요", 12, SUB, false));
        gap(12);

        if (!BrickWall.isSet(this)) {
            root.addView(button("배경화면으로 지정하기", PINK, v -> BrickWall.pick(this)));
            root.addView(text("홈 화면 벽지가 칸칸이 잘려요. 종이공이 저절로 튀며 벽지를 찢고, 빈 곳을 톡 하면 공을 하나 더 쏴요. 위쪽 꼬리표를 톡 하면 이 화면이 열려요.", 13, SUB, false));
            gap(14);
        }

        LinearLayout st = card();
        TextView layer = text("", 16, INK, true);
        TextView scraps = text("", 22, INK, true);
        TextView rate = text("", 13, SUB, false);
        st.addView(layer);
        st.addView(scraps);
        st.addView(rate);
        live.add(() -> {
            layer.setText(Bricks.layerName(g.layer) + (Bricks.isBoss(g.layer) ? "" : "  ·  " + g.boardName()) + "  ·  " + g.torn + "/" + Bricks.quota(g.layer) + "칸");
            scraps.setText("벽지 껍질 " + Bricks.fmt(g.scraps));
            rate.setText("보일 때 1분에 약 " + Bricks.fmt(g.rate * 60) + "장  ·  꺼져 있으면 절반(최대 8시간)");
        });
        root.addView(st);
        gap(14);

        LinearLayout up = card();
        up.addView(text("종이공 강화", 18, INK, true));
        upgrade(up, g, 0, "공 하나 더", MINT, () -> "지금 " + g.balls() + "개");
        upgrade(up, g, 1, "단단하게 구기기", BUTTER, () -> "힘 ×" + String.format(java.util.Locale.US, "%.2f", g.power()));
        upgrade(up, g, 2, "빠르게 튀기", LAV, () -> "속도 ×" + String.format(java.util.Locale.US, "%.2f", g.speedMul()));
        root.addView(up);
        gap(14);

        LinearLayout en = card();
        en.addView(text("벽지 껍질로 +7 강화", 18, INK, true));
        en.addView(text("+7까지는 늘 성공해요. 단계가 오를수록 빛과 깃발 색이 바뀌어요(민트 → 라벤더 → 금박).", 13, SUB, false));
        enhance(en, g, 0, "종이공 강화", PINK, () -> "종이공 +" + g.ballEnh + " · 힘 ×" + String.format(java.util.Locale.US, "%.2f", g.enhPower()));
        enhance(en, g, 1, "종이배 강화", MINT, () -> "종이배 +" + g.boatEnh + " · 배 넓이 ×" + String.format(java.util.Locale.US, "%.2f", g.boatWide())
                + " · 껍질 ×" + String.format(java.util.Locale.US, "%.2f", g.boatGain()));
        root.addView(en);
        gap(14);

        LinearLayout kd = card();
        kd.addView(text("공 종류", 18, INK, true));
        kd.addView(text("편 종류는 두 번째 공부터 차례로 섞여 날아요.", 13, SUB, false));
        for (int k = 1; k < Bricks.KINDS; k++) kind(kd, g, k, k == 1 ? PINK : k == 2 ? LAV : BUTTER);
        root.addView(kd);
        gap(14);

        root.addView(dex(g));
        gap(14);

        LinearLayout ph = card();
        ph.addView(text("블럭 뒤 사진", 18, INK, true));
        boolean has = Photo.has(this);
        ph.addView(text(has ? "벽지를 찢으면 고른 사진이 드러나요." : "사진을 고르면 벽지를 찢은 자리 뒤로 그 사진이 보여요. 안 고르면 밑에 바른 옛 벽지가 보여요.", 13, SUB, false));
        ph.addView(button(has ? "다른 사진으로 바꾸기" : "사진 고르기", PINK, v -> pickPhoto()));
        if (has) ph.addView(button("사진 빼기(옛 벽지로)", 0xFFEDE4D3, v -> { Photo.clear(this); build(); }));
        root.addView(ph);
        gap(14);

        LinearLayout snd = card();
        snd.addView(text("소리", 18, INK, true));
        snd.addView(toggle("톡 소리", "sfx", true));
        snd.addView(toggle("저절로 찢기는 소리(홈 화면에서 계속 나요)", "auto", false));
        snd.addView(toggle("확인 모드(fps·배터리·톡 반응 표시)", "probe", false));
        root.addView(snd);

        for (Runnable r : live) r.run();
        if (!Store.prefs(this).getBoolean("guide", false)) guide(0);
    }

    // ── 첫 실행 안내: 테이프로 붙인 쪽지 3장, 넘기면 다음 장 ──
    static final String[][] GUIDE = {
            {"1 / 3 · 벽지가 칸칸이 잘려요", "홈 화면 가운데 띠의 벽지를 종이공이 저절로 튀며 찢어요. 정해진 칸 수를 찢으면 그 겹이 통째로 벗겨지고 밑의 옛 벽지가 나와요."},
            {"2 / 3 · 톡 해 보세요", "빈 곳을 톡 하면 종이배에서 공을 하나 더 쏘고, 칸을 톡 하면 직접 찢어요. 빠르게 이어 톡 하면 콤보! 위쪽 꼬리표를 톡 하면 이 화면이 열려요."},
            {"3 / 3 · 벽지 껍질로 키워요", "찢은 칸마다 벽지 껍질이 모여요. 공을 늘리고 +7까지 강화하고, 종이학·딱지·종이별을 펴 보세요. 10겹째마다 크레용 낙서 대장과 기념 도장이 기다려요."}};
    private View guideView;

    private void guide(int page) {
        android.widget.FrameLayout content = findViewById(android.R.id.content);
        if (guideView != null) content.removeView(guideView);
        if (page >= GUIDE.length) {
            Store.prefs(this).edit().putBoolean("guide", true).apply();
            guideView = null;
            return;
        }
        android.widget.FrameLayout dim = new android.widget.FrameLayout(this);
        dim.setBackgroundColor(0x66201008);
        dim.setClickable(true);
        LinearLayout note = new LinearLayout(this);
        note.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (20 * d);
        note.setPadding(p, (int) (26 * d), p, p);
        GradientDrawable bg = round(0xFFFFF7D6, 3);
        note.setBackground(bg);
        note.setElevation(8 * d);
        note.setRotation(page == 1 ? 1.5f : -1.5f);
        note.addView(text(GUIDE[page][0], 18, INK, true));
        TextView body = text(GUIDE[page][1], 14, SUB, false);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bl.topMargin = (int) (8 * d);
        note.addView(body, bl);
        note.addView(button(page < GUIDE.length - 1 ? "다음 쪽지" : "알겠어요", page == 0 ? PINK : page == 1 ? MINT : BUTTER, v -> guide(page + 1)));
        if (page < GUIDE.length - 1) {
            TextView skip = text("건너뛰기", 13, SUB, false);
            skip.setGravity(android.view.Gravity.CENTER);
            skip.setPadding(0, (int) (10 * d), 0, 0);
            skip.setOnClickListener(v -> guide(GUIDE.length));
            note.addView(skip);
        }
        android.widget.FrameLayout.LayoutParams nl = new android.widget.FrameLayout.LayoutParams(Math.min((int) (320 * d), getResources().getDisplayMetrics().widthPixels - (int) (40 * d)),
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, android.view.Gravity.CENTER);
        dim.addView(note, nl);
        // 쪽지 위 마스킹 테이프
        View tape = new View(this);
        tape.setBackground(round(page == 1 ? 0xAA9FE3CF : 0xAAF6A6B8, 1));
        tape.setRotation(-4);
        android.widget.FrameLayout.LayoutParams tl = new android.widget.FrameLayout.LayoutParams((int) (80 * d), (int) (20 * d), android.view.Gravity.CENTER);
        dim.addView(tape, tl);
        tape.setElevation(9 * d);
        note.post(() -> tape.setTranslationY(-note.getHeight() / 2f));
        guideView = dim;
        content.addView(dim, new android.widget.FrameLayout.LayoutParams(-1, -1));
        note.setAlpha(0);
        note.setTranslationY(30 * d);
        note.animate().alpha(1).translationY(0).setDuration(260).start();
    }

    private static final int REQ_PHOTO = 7;

    /** 시스템 사진 선택기(안드로이드 13+), 없으면 파일 고르기. 권한 필요 없음 */
    private void pickPhoto() {
        Intent i;
        if (Build.VERSION.SDK_INT >= 33) {
            i = new Intent(MediaStore.ACTION_PICK_IMAGES);
        } else {
            i = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        }
        try {
            startActivityForResult(i, REQ_PHOTO);
        } catch (ActivityNotFoundException e) {
            try {
                startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), REQ_PHOTO);
            } catch (ActivityNotFoundException e2) {
                Font.toast(this, "사진 고르기 화면을 열 수 없어요");
            }
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PHOTO || res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri uri = data.getData();
        Font.toast(this, "사진을 붙이는 중…");
        new Thread(() -> {
            boolean ok = Photo.importFrom(getApplicationContext(), uri);
            runOnUiThread(() -> {
                Font.toast(this, ok ? "사진을 붙였어요. 홈 화면에서 벽지를 찢어 보세요" : "사진을 읽지 못했어요");
                if (!isFinishing()) build();
            });
        }).start();
    }

    private interface Label { String get(); }

    private void upgrade(LinearLayout parent, Bricks g, int which, String name, int color, Label now) {
        TextView info = text("", 13, SUB, false);
        Button bt = button("", color, null);
        bt.setOnClickListener(v -> {
            if (g.buy(which)) { Store.save(this); for (Runnable r : live) r.run(); }
        });
        live.add(() -> {
            long cost = which == 0 ? g.ballCost() : which == 1 ? g.powCost() : g.spdCost();
            info.setText(now.get());
            bt.setText(cost < 0 ? name + " · 최대" : name + " · 껍질 " + Bricks.fmt(cost));
            bt.setEnabled(cost >= 0 && g.scraps >= cost);
            bt.setAlpha(bt.isEnabled() ? 1 : 0.5f);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (10 * d);
        info.setLayoutParams(lp);
        parent.addView(info);
        parent.addView(bt);
    }

    private void enhance(LinearLayout parent, Bricks g, int which, String name, int color, Label now) {
        TextView info = text("", 13, SUB, false);
        Button bt = button("", color, null);
        bt.setOnClickListener(v -> {
            if (g.enhance(which)) {
                Store.save(this);
                int e = which == 0 ? g.ballEnh : g.boatEnh;
                Font.toast(this, name.replace(" 강화", "") + " +" + e + " 강화 성공!");
                for (Runnable r : live) r.run();
            }
        });
        live.add(() -> {
            long cost = g.enhCost(which);
            info.setText(now.get());
            bt.setText(cost < 0 ? name + " · +7 최대" : name + " · 껍질 " + Bricks.fmt(cost));
            bt.setEnabled(cost >= 0 && g.scraps >= cost);
            bt.setAlpha(bt.isEnabled() ? 1 : 0.5f);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (10 * d);
        info.setLayoutParams(lp);
        parent.addView(info);
        parent.addView(bt);
    }

    private void kind(LinearLayout parent, Bricks g, int k, int color) {
        TextView info = text(Bricks.KIND_NAME[k] + " · " + Bricks.KIND_INFO[k], 13, SUB, false);
        Button bt = button("", color, null);
        bt.setOnClickListener(v -> {
            if (g.unlock(k)) {
                Store.save(this);
                Font.toast(this, Bricks.KIND_NAME[k] + (k == 2 ? "를" : "을") + " 폈어요. 홈 화면에서 날아요");
                for (Runnable r : live) r.run();
            }
        });
        live.add(() -> {
            if (g.hasKind(k)) bt.setText(Bricks.KIND_NAME[k] + " · 펼침");
            else if (!g.kindOpen(k)) bt.setText((Bricks.kindNeed(k) + 1) + "겹째까지 가면 펼 수 있어요");
            else bt.setText(Bricks.KIND_NAME[k] + " 펴기 · 껍질 " + Bricks.fmt(Bricks.kindCost(k)));
            bt.setEnabled(!g.hasKind(k) && g.kindOpen(k) && g.scraps >= Bricks.kindCost(k));
            bt.setAlpha(bt.isEnabled() || g.hasKind(k) ? 1 : 0.5f);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (10 * d);
        info.setLayoutParams(lp);
        parent.addView(info);
        parent.addView(bt);
    }

    private Patterns pat;

    /** 벗긴 벽지 도감: 끝까지 벗겨 본 무늬는 견본이 붙고, 아직이면 물음표 */
    private View dex(Bricks g) {
        if (pat == null) pat = new Patterns(d);
        LinearLayout box = card();
        int n = 0;
        for (int i = 0; i < Bricks.PATTERNS; i++) if (g.seenPattern(i)) n++;
        box.addView(text("벗긴 벽지 도감 · " + n + "/" + Bricks.PATTERNS, 18, INK, true));
        box.addView(text(g.bossDown > 0 ? "크레용 낙서 대장을 " + g.bossDown + "번 찢었어요" : "10겹째마다 크레용 낙서 대장이 나와요", 13, SUB, false));
        LinearLayout row = null;
        for (int i = 0; i < Bricks.PATTERNS; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rl.topMargin = (int) (10 * d);
                box.addView(row, rl);
            }
            boolean seen = g.seenPattern(i);
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            View sw = new View(this);
            if (seen) {
                android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), pat.tile(i));
                bd.setTileModeXY(android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
                sw.setBackground(bd);
            } else {
                GradientDrawable kraft = round(0xFFE2D3BA, 3);
                kraft.setStroke(Math.max(1, (int) d), 0x33000000);
                sw.setBackground(kraft);
            }
            sw.setRotation(((i * 37) % 5 - 2) * 0.8f);
            cell.addView(sw, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (56 * d)));
            String nm = seen ? Bricks.PATTERN[i] + (g.seenDay[i] > 0 ? "\n" + Bricks.day(g.seenDay[i]) : "") : "?";
            TextView name = text(nm, 12, seen ? INK : SUB, false);
            name.setGravity(android.view.Gravity.CENTER);
            cell.addView(name);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            int m = (int) (4 * d);
            cl.setMargins(m, 0, m, 0);
            row.addView(cell, cl);
        }
        // 10겹마다 받은 기념 도장(날짜)
        TextView st = text("기념 도장 · " + g.stamps() + "개", 15, INK, true);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sl.topMargin = (int) (14 * d);
        box.addView(st, sl);
        if (g.stamps() == 0) box.addView(text("10겹째를 넘으면 첫 도장이 찍혀요", 13, SUB, false));
        else {
            LinearLayout sr = new LinearLayout(this);
            sr.setOrientation(LinearLayout.HORIZONTAL);
            int shown = Math.min(5, g.stamps());
            for (int i = g.stamps() - shown; i < g.stamps(); i++) {
                TextView sv = text((i + 1) * 10 + "겹\n" + Bricks.day(g.stampDay.get(i)), 12, 0xFFD9576B, false);
                sv.setGravity(android.view.Gravity.CENTER);
                GradientDrawable ring = new GradientDrawable();
                ring.setShape(GradientDrawable.OVAL);
                ring.setColor(0xFFFFF7EC);
                ring.setStroke((int) (2.5f * d), 0xCCD9576B);
                sv.setBackground(ring);
                sv.setRotation(-12 + (i % 3) * 6);
                LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams((int) (56 * d), (int) (56 * d));
                vl.setMargins((int) (4 * d), (int) (8 * d), (int) (4 * d), 0);
                sr.addView(sv, vl);
            }
            box.addView(sr);
        }
        return box;
    }

    private View toggle(String label, String key, boolean def) {
        Button b = button("", CARD, null);
        b.setBackground(round(0xFFEDE4D3, 14));
        Runnable sync = () -> b.setText((Store.prefs(this).getBoolean(key, def) ? "켜짐 · " : "꺼짐 · ") + label);
        b.setOnClickListener(v -> {
            Store.prefs(this).edit().putBoolean(key, !Store.prefs(this).getBoolean(key, def)).apply();
            sync.run();
        });
        sync.run();
        return b;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Font.get(this));
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private Button button(String s, int color, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(INK);
        b.setTextSize(15);
        b.setTypeface(Font.get(this));
        b.setBackground(round(color, 10));
        if (l != null) b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (48 * d));
        lp.topMargin = (int) (8 * d);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (14 * d);
        l.setPadding(p, p, p, p);
        GradientDrawable gd = round(CARD, 6);
        gd.setStroke(Math.max(1, (int) d), 0x22000000);
        l.setBackground(gd);
        return l;
    }

    private GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r * d);
        return g;
    }

    private void gap(float dp) {
        View v = new View(this);
        root.addView(v, new LinearLayout.LayoutParams(1, (int) (dp * d)));
    }
}
