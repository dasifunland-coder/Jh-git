package com.jh.reef;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 개발자 도구 화면(Dev). 디버그 빌드에서 나침반 7번 톡으로 켠 뒤에만 들어올 수 있다(출시 빌드는 열자마자 닫힘).
 * 지우는 단추는 두 번 눌러야 한다(첫 번째 누름은 "한 번 더 누르면 …"으로 바뀌고 3초 뒤 돌아감).
 */
public class DevActivity extends Activity {
    private static final int INK = MainActivity.INK, SUB = MainActivity.SUB, CARD = MainActivity.CARD;
    private static final int PINK = MainActivity.PINK, MINT = MainActivity.MINT, TAPE = MainActivity.TAPE, LILAC = 0xFFB9A7E8, RED = 0xFFF28B82;
    private static final long HOUR = 3600_000L;
    private LinearLayout body;
    private float d;
    private String say;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Dev.on(this)) { finish(); return; }
        d = getResources().getDisplayMetrics().density;
        ScrollView sv = new ScrollView(this);
        sv.setBackground(PaperUi.background(d, MainActivity.PAPER, 0));
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * d);
        body.setPadding(pad, (int) (20 * d), pad, (int) (32 * d));
        sv.addView(body);
        setContentView(sv);
        getWindow().setStatusBarColor(MainActivity.PAPER);
        getWindow().setNavigationBarColor(MainActivity.PAPER);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (body != null) build();
    }

    private void build() {
        body.removeAllViews();
        TextView h = text("개발자 도구", 24, INK);
        body.addView(h);
        body.addView(text("디버그 빌드에서만 보여요. 출시 빌드에는 이 화면이 없어요.", 12, SUB));
        if (say != null) {
            TextView s = text(say, 14, INK);
            s.setBackground(PaperUi.button(d, 0xFFFFF0B8));
            s.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = (int) (10 * d);
            body.addView(s, lp);
        }

        // 1. 지금 상태
        LinearLayout info = section("지금 상태");
        info.addView(text("버전 " + Dev.version(this), 13, INK));
        info.addView(text("기기 " + Build.MANUFACTURER + " " + Build.MODEL + " · 안드로이드 " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")", 13, INK));
        StringBuilder today = new StringBuilder();
        for (String[] t : Pieces.devToday(this)) {
            Paper pp = Papers.byId(t[0]);
            today.append(today.length() > 0 ? " · " : "").append(pp != null ? pp.place() : t[0]).append(" ").append(t[1]);
        }
        info.addView(text("종이 조각 " + Pieces.balance(this) + "개 · 오늘 번 양 " + (today.length() > 0 ? today : "없음")
                + (Dev.noCap(this) ? " · 하루 상한 무시 중" : ""), 13, INK));
        info.addView(text("고른 벽지 " + Papers.current(this).title + " · 배경화면 " + (ReefWall.isSet(this) ? "지정됨" : "안 됨") + " · 프레임 " + App.fps(this), 13, INK));
        for (Paper p : Papers.ALL) {
            if (p.comingSoon()) continue;
            String st;
            try { st = p.status(this); } catch (RuntimeException e) { st = "읽기 실패 " + e.getClass().getSimpleName(); }
            info.addView(text("· " + p.place() + (Papers.open(this, p) ? "" : "(접힘)") + " — " + (st != null ? st : "-"), 12, SUB));
        }

        // 2. 리셋
        LinearLayout reset = section("리셋 (지운 뒤 앱을 다시 켜요)");
        reset.addView(danger("모든 게임 리셋 (처음 깐 상태로)", () -> { Dev.resetAll(this); Dev.restart(this); }));
        reset.addView(danger("공통부만 리셋 (조각·접힌 땅·가게·고른 벽지)", () -> { Dev.resetCommon(this); Dev.restart(this); }));
        LinearLayout row = null;
        int n = 0;
        for (Paper p : Papers.ALL) {
            if (p.comingSoon()) continue;
            if (n++ % 2 == 0) { row = row(); reset.addView(row); }
            row.addView(danger(p.place() + " 리셋", () -> { Dev.resetPlace(this, p); Dev.restart(this); }), half());
        }
        reset.addView(button("첫 화면 다시 보기 (벽지 고르기부터)", TAPE, () -> {
            App.prefs(this).edit().remove("paperChosen").commit();
            Dev.restart(this);
        }));

        // 3. 종이 조각
        LinearLayout pc = section("종이 조각");
        pc.addView(pair(button("+10", MINT, () -> { Pieces.devGrant(this, 10); done("조각 10개 줬어요"); }),
                button("+100", MINT, () -> { Pieces.devGrant(this, 100); done("조각 100개 줬어요"); })));
        pc.addView(pair(button("잔고 0으로", TAPE, () -> { Pieces.devZero(this); done("잔고를 0으로 맞췄어요"); }),
                button("오늘 번 양 비우기", TAPE, () -> { Pieces.devNewDay(this); done("오늘 번 양을 비웠어요. 장소마다 다시 30개까지"); })));
        boolean nc = Dev.noCap(this);
        pc.addView(button(nc ? "하루 상한 무시: 켜짐" : "하루 상한 무시: 꺼짐", nc ? PINK : CARD, () -> {
            Dev.setNoCap(this, !nc);
            done(!nc ? "이제 하루 30개 상한 없이 쌓여요" : "다시 하루 30개 상한이에요");
        }));

        // 4. 지도·가게
        LinearLayout map = section("지도·풀단지 가게");
        map.addView(pair(button("접힌 땅 모두 펼치기", MINT, () -> { Pieces.devUnfoldAll(this, true); done("접힌 땅을 모두 펼쳤어요"); }),
                button("모두 다시 접기", TAPE, () -> { Pieces.devUnfoldAll(this, false); done("접힌 땅을 모두 다시 접었어요"); })));
        map.addView(pair(button("꾸미기 다 갖기", MINT, () -> { PieceShop.devOwnAll(this); done("꾸미기 9종을 다 가졌어요"); }),
                button("오늘 선물 다시 사기", MINT, () -> { PieceShop.devGiftsAgain(this); done("장소 선물을 오늘 다시 살 수 있어요"); })));
        map.addView(danger("가게 초기화 (산 것 전부 지우기)", () -> { PieceShop.devReset(this); done("가게를 처음 상태로 돌렸어요"); }));

        // 5. 시간
        LinearLayout time = section("시간 빨리 감기 (다음에 장소를 켤 때 정산)");
        time.addView(pair(button("+1시간", LILAC, () -> skip(HOUR)), button("+3시간", LILAC, () -> skip(3 * HOUR))));
        time.addView(pair(button("+8시간", LILAC, () -> skip(8 * HOUR)), button("+1일", LILAC, () -> skip(24 * HOUR))));
        time.addView(button("새 날처럼 (조각 하루 상한·선물 하루 한 번 풀기)", TAPE, () -> {
            Pieces.devNewDay(this);
            PieceShop.devGiftsAgain(this);
            done("오늘이 새 날인 것처럼 바꿨어요");
        }));
        time.addView(text("게임 재화 듬뿍", 13, SUB));
        row = null;
        n = 0;
        for (Paper p : Papers.ALL) {
            if (p.comingSoon()) continue;
            if (n++ % 2 == 0) { row = row(); time.addView(row); }
            row.addView(button(p.place(), MINT, () -> {
                String r = safeDev(p, Dev.CMD_RICH, 0);
                done(p.place() + ": " + (r != null ? r : "아직 지원 안 해요"));
            }), half());
        }

        // 6. 배경화면 점검
        LinearLayout wall = section("배경화면 점검 (홈 화면에 돌아가면 바로 적용)");
        boolean probe = App.prefs(this).getBoolean("probe", false);
        wall.addView(button(probe ? "확인 표시: 켜짐 (fps·프레임 시간·배터리)" : "확인 표시: 꺼짐", probe ? PINK : CARD, () -> {
            App.prefs(this).edit().putBoolean("probe", !probe).commit();
            done(!probe ? "홈 화면 위쪽에 fps·프레임 시간·배터리가 보여요" : "확인 표시를 껐어요");
        }));
        int fps = App.fps(this);
        LinearLayout fr = row();
        for (int f : new int[]{15, 25, 60}) {
            fr.addView(button(f + "fps", f == fps ? PINK : CARD, () -> {
                App.prefs(this).edit().putInt("fps", f).commit();
                done("배경화면 프레임 " + f);
            }), third());
        }
        wall.addView(fr);
        if (!ReefWall.isSet(this)) wall.addView(button("배경화면으로 지정하기", PINK, () -> ReefWall.pick(this)));

        // 7. 로그
        LinearLayout log = section("로그");
        String crash = Dev.lastCrash(this);
        if (crash != null) {
            TextView ct = text("마지막 크래시\n" + crash, 11, 0xFF9A2A2A);
            ct.setTextIsSelectable(true);
            log.addView(ct);
            log.addView(pair(button("크래시 공유", TAPE, () -> share("Paper World 크래시", crash)),
                    button("크래시 기록 지우기", CARD, () -> { Dev.clearCrash(this); done("크래시 기록을 지웠어요"); })));
        } else {
            log.addView(text("크래시 기록 없음", 13, SUB));
        }
        log.addView(pair(button("최근 로그 보기", MINT, () -> {
            say = null;
            String l = Dev.log(200);
            build();
            TextView lt = text(l.isEmpty() ? "로그가 비어 있어요" : l, 10, INK);
            lt.setTextIsSelectable(true);
            body.addView(lt);
        }), button("로그 공유", TAPE, () -> share("Paper World 로그", Dev.version(this) + "\n" + Dev.log(500)))));

        LinearLayout off = section("개발자 모드");
        off.addView(button("개발자 모드 끄기", CARD, () -> { Dev.setOn(this, false); finish(); }));
    }

    private void skip(long ms) {
        StringBuilder sb = new StringBuilder("+" + (ms >= 24 * HOUR ? ms / (24 * HOUR) + "일" : ms / HOUR + "시간") + " 감았어요");
        for (Paper p : Papers.ALL) {
            if (p.comingSoon()) continue;
            String r = safeDev(p, Dev.CMD_SKIP, ms);
            sb.append("\n· ").append(p.place()).append(": ").append(r != null ? r : "아직 지원 안 해요");
        }
        done(sb.toString());
    }

    private String safeDev(Paper p, String cmd, long arg) {
        try { return p.dev(this, cmd, arg); } catch (RuntimeException e) { return "실패 " + e.getClass().getSimpleName(); }
    }

    private void done(String s) {
        say = s;
        build();
    }

    private void share(String title, String textBody) {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, textBody);
        try { startActivity(Intent.createChooser(i, title)); } catch (RuntimeException e) { Font.toast(this, "공유할 앱이 없어요", false); }
    }

    // ── 화면 조각 ──

    private LinearLayout section(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(PaperUi.button(d, CARD));
        int p = (int) (12 * d);
        c.setPadding(p, p, p, p);
        TextView t = text(title, 16, INK);
        c.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (14 * d);
        body.addView(c, lp);
        return c;
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Font.get(this));
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, (int) (2 * d), 0, (int) (2 * d));
        return t;
    }

    private Button button(String s, int color, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(INK);
        b.setTextSize(13);
        b.setTypeface(Font.get(this));
        b.setBackground(PaperUi.button(d, color));
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (44 * d));
        lp.topMargin = (int) (6 * d);
        b.setLayoutParams(lp);
        return b;
    }

    /** 두 번 눌러야 하는 단추(지우기). 첫 누름은 3초 동안 "한 번 더 누르면 …" */
    private Button danger(String s, Runnable r) {
        final long[] armed = {0};
        Button b = button(s, RED, null);
        b.setOnClickListener(v -> {
            long now = SystemClock.uptimeMillis();
            if (now - armed[0] < 3000) { r.run(); return; }
            armed[0] = now;
            b.setText("한 번 더 누르면 지워요");
            b.postDelayed(() -> b.setText(s), 3000);
        });
        return b;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout pair(View a, View b) {
        LinearLayout l = row();
        l.addView(a, half());
        l.addView(b, half());
        return l;
    }

    private LinearLayout.LayoutParams half() { return weighted(); }

    private LinearLayout.LayoutParams third() { return weighted(); }

    private LinearLayout.LayoutParams weighted() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (44 * d), 1);
        lp.topMargin = (int) (6 * d);
        lp.leftMargin = lp.rightMargin = (int) (3 * d);
        return lp;
    }
}
