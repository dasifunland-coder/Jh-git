package com.jh.bricks;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.Toast;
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
            layer.setText(Bricks.layerName(g.layer) + "  ·  " + g.torn + "/" + Bricks.quota(g.layer) + "칸");
            scraps.setText("종이 조각 " + Bricks.fmt(g.scraps));
            rate.setText("보일 때 1분에 약 " + Bricks.fmt(g.rate * 60) + "개  ·  꺼져 있으면 절반(최대 8시간)");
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
        snd.addView(toggle("확인 모드(톡 경로·fps 표시)", "probe", false));
        root.addView(snd);

        for (Runnable r : live) r.run();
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
                Toast.makeText(this, "사진 고르기 화면을 열 수 없어요", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PHOTO || res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri uri = data.getData();
        Toast.makeText(this, "사진을 붙이는 중…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            boolean ok = Photo.importFrom(getApplicationContext(), uri);
            runOnUiThread(() -> {
                Toast.makeText(this, ok ? "사진을 붙였어요. 홈 화면에서 벽지를 찢어 보세요" : "사진을 읽지 못했어요", Toast.LENGTH_SHORT).show();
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
            bt.setText(cost < 0 ? name + " · 최대" : name + " · 조각 " + Bricks.fmt(cost));
            bt.setEnabled(cost >= 0 && g.scraps >= cost);
            bt.setAlpha(bt.isEnabled() ? 1 : 0.5f);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (10 * d);
        info.setLayoutParams(lp);
        parent.addView(info);
        parent.addView(bt);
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
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private Button button(String s, int color, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(INK);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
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
