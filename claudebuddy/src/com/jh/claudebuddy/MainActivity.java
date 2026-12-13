package com.jh.claudebuddy;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 설정 화면: 미리보기, 배경화면 지정, PC와 잇는 주제 이름, 시험 신호, 가짜 상태 보기. */
public class MainActivity extends Activity {
    EditText topicEt, serverEt;
    CheckBox demoCb;
    Preview preview;

    static final int BG = 0xFF1E2233, CARD = 0xFF2A2F45, INK = 0xFFF3ECE6, DIM = 0xFFA9A3B8, ACCENT = 0xFFD97757;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        col.setPadding(pad, dp(24), pad, dp(32));
        sv.addView(col);

        TextView title = text("작업 친구", 26, INK, true);
        col.addView(title);
        col.addView(text("PC의 Claude Code가 지금 하는 일을 폰 배경화면의 도트 친구가 보여 줘요.", 14, DIM, false));

        preview = new Preview(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(220), dp(440));
        plp.gravity = Gravity.CENTER_HORIZONTAL;
        plp.topMargin = dp(16);
        col.addView(preview, plp);

        col.addView(button("배경화면으로 지정", true, v -> setWallpaper()));
        col.addView(text("지정할 때 \"홈 화면 및 잠금 화면\"을 고르면 두 곳 모두에 나와요.", 12, DIM, false));

        col.addView(section("1. PC와 잇기"));
        col.addView(text("주제 이름 (PC 스크립트에도 같은 이름을 넣어요. 이 이름을 아는 사람은 소식을 볼 수 있으니 길게 두세요)", 13, DIM, false));
        topicEt = field(Prefs.topic(this));
        col.addView(topicEt);
        LinearLayout row = new LinearLayout(this);
        row.addView(button("새 이름", false, v -> { topicEt.setText(Prefs.newTopic()); save(); }), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(button("이름 복사", false, v -> copy(topicEt.getText().toString().trim(), "주제 이름을 복사했어요")), new LinearLayout.LayoutParams(0, -2, 1));
        col.addView(row);
        col.addView(button("PC에 보낼 설정 문장 공유", false, v -> share()));
        col.addView(text("카톡·메일 등으로 PC에 보낸 뒤, PC의 Claude Code에 그대로 붙여 넣으면 설치해 줘요.", 12, DIM, false));

        col.addView(section("2. 확인하기"));
        col.addView(button("시험 신호 보내기", false, v -> testSignal()));
        col.addView(text("폰에서 중계 서버로 \"파일 고치는 중\" 소식을 보내요. 위 미리보기 친구가 바뀌면 연결이 된 거예요.", 12, DIM, false));
        demoCb = new CheckBox(this);
        demoCb.setText("가짜 상태로 움직여 보기 (PC 없이)");
        demoCb.setTextColor(INK);
        demoCb.setChecked(Prefs.demo(this));
        demoCb.setOnCheckedChangeListener((c, on) -> save());
        col.addView(demoCb);

        col.addView(section("3. 중계 서버 (보통 그대로)"));
        serverEt = field(Prefs.server(this));
        serverEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        col.addView(serverEt);
        col.addView(text("기본은 무료 ntfy.sh. 집 밖에서도 보이지만 파일 이름 같은 짧은 작업 문구가 그 서버를 거쳐요. 직접 띄운 ntfy 주소로 바꿔도 돼요.", 12, DIM, false));

        View.OnFocusChangeListener saver = (v, has) -> { if (!has) save(); };
        topicEt.setOnFocusChangeListener(saver);
        serverEt.setOnFocusChangeListener(saver);

        setContentView(sv);
    }

    @Override
    protected void onResume() { super.onResume(); preview.restart(); }

    @Override
    protected void onPause() { save(); preview.stop(); super.onPause(); }

    void save() {
        String t = topicEt.getText().toString().trim();
        String s = serverEt.getText().toString().trim();
        if (t.isEmpty()) t = Prefs.newTopic();
        if (s.isEmpty()) s = Prefs.DEFAULT_SERVER;
        boolean changed = !t.equals(Prefs.topic(this)) || !s.equals(Prefs.server(this)) || demoCb.isChecked() != Prefs.demo(this);
        if (changed) {
            Prefs.set(this, s, t, demoCb.isChecked());
            if (preview != null) preview.restart();
        }
    }

    void setWallpaper() {
        save();
        try {
            Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, BuddyWallpaper.class));
            startActivity(i);
        } catch (Exception e) {
            startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
        }
    }

    String setupText() {
        return "Claude Code가 도구를 쓸 때마다 내 폰 배경화면 앱 \"작업 친구\"로 상태를 보내도록 훅을 설치해 줘.\n"
                + "설치 방법과 스크립트는 저장소 dasifunland-coder/jh-git 브랜치 ccr-077fec4d-ffuwm2 의 claudebuddy/pc/README.md 에 있어.\n"
                + "중계 서버: " + serverEt.getText().toString().trim() + "\n"
                + "주제 이름: " + topicEt.getText().toString().trim() + "\n"
                + "설치가 끝나면 시험 소식을 하나 보내 줘.";
    }

    void share() {
        save();
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, setupText());
        startActivity(Intent.createChooser(i, "PC로 보내기"));
    }

    void copy(String s, String msg) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("buddy", s));
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    void testSignal() {
        save();
        String server = Prefs.server(this), topic = Prefs.topic(this);
        new Thread(() -> {
            boolean ok = Feed.send(server, topic, "{\"e\":\"tool\",\"t\":\"Edit\",\"d\":\"시험.txt\"}");
            runOnUiThread(() -> Toast.makeText(this, ok ? "보냈어요. 미리보기를 보세요" : "보내지 못했어요. 인터넷과 서버 주소를 확인해 주세요", Toast.LENGTH_LONG).show());
        }).start();
    }

    // ---------------- 화면 조각 ----------------
    int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    TextView section(String s) {
        TextView t = text(s, 17, INK, true);
        t.setPadding(0, dp(22), 0, dp(4));
        return t;
    }

    EditText field(String v) {
        EditText e = new EditText(this);
        e.setText(v);
        e.setTextColor(INK);
        e.setSingleLine(true);
        e.setTextSize(15);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(10));
        e.setBackground(g);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        return e;
    }

    Button button(String s, boolean main, View.OnClickListener l) {
        Button bt = new Button(this);
        bt.setText(s);
        bt.setAllCaps(false);
        bt.setTextColor(main ? Color.WHITE : INK);
        bt.setTextSize(15);
        GradientDrawable g = new GradientDrawable();
        g.setColor(main ? ACCENT : CARD);
        g.setCornerRadius(dp(12));
        bt.setBackground(g);
        bt.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.setMargins(dp(3), dp(10), dp(3), 0);
        bt.setLayoutParams(lp);
        return bt;
    }

    /** 설정 화면 미리보기: 배경화면과 같은 그림·같은 연결. */
    static class Preview extends View {
        final Brain brain = new Brain();
        final Scene scene = new Scene(brain);
        Feed feed;
        boolean demo, running;

        Preview(Context c) {
            super(c);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(24);
            setClipToOutline(true);
            setBackground(g);
        }

        void restart() {
            stop();
            demo = Prefs.demo(getContext());
            feed = new Feed(Prefs.server(getContext()), Prefs.topic(getContext()),
                    (body, when) -> post(() -> brain.onMessage(body, Math.min(when, System.currentTimeMillis()))));
            if (!demo) feed.start();
            running = true;
            invalidate();
        }

        void stop() {
            running = false;
            if (feed != null) feed.stop();
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) { scene.size(w, h); }

        @Override
        protected void onDraw(Canvas c) {
            long now = System.currentTimeMillis();
            if (demo) brain.demoTick(now);
            scene.draw(c, now, demo || (feed != null && feed.connected()));
            if (running) postInvalidateDelayed(100);
        }

        @Override
        public boolean performClick() { scene.tap(); return super.performClick(); }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            if (e.getAction() == android.view.MotionEvent.ACTION_UP) performClick();
            return true;
        }
    }
}
