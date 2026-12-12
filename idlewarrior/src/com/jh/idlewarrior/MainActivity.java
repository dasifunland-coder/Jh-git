package com.jh.idlewarrior;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 권한을 받고 전사를 화면에 불러내거나 숨기는 설정 화면. */
public class MainActivity extends Activity {
    private TextView status, overlayBtn, notiBtn, toggleBtn, pixelBtn;
    private LinearLayout root;
    private Boolean pixel;   // 지금 화면에 적용된 그림 방식 (처음엔 아직 없음)
    private BattleView preview;
    private LinearLayout dex;
    private TextView dexHead, resetBtn;
    private long resetAskedAt;
    private float d;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        Game.channels(this);
        Game.schedule(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(0xFFE6ECFA);
        root.setFitsSystemWindows(true);
        int p = dp(24);
        root.setPadding(p, p, p, p);

        TextView title = text("떠돌이 전사", 28, 0xFF2B2540, true);
        root.addView(title, lp(-2, 16));
        preview = new BattleView(this);
        root.addView(preview, new LinearLayout.LayoutParams(dp(300), dp(180)));
        status = text("", 16, 0xFF2B2540, false);
        status.setGravity(Gravity.CENTER);
        root.addView(status, lp(-1, 8));

        overlayBtn = button(root, 0xFFFFE9B8);
        overlayBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            }
        });
        notiBtn = button(root, 0xFFFFE9B8);
        notiBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Build.VERSION.SDK_INT >= 33 && !isFinishing()
                        && shouldAskNoti()) {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                } else {
                    startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                }
            }
        });
        toggleBtn = button(root, 0xFF9DB7F5);
        toggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle(); }
        });

        pixelBtn = button(root, 0xFFD8F0D2);
        pixelBtn.setTextSize(14);
        pixelBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                GameState s = Game.state(MainActivity.this);
                s.pixel = !s.pixel;
                Game.save(MainActivity.this);
                preview.invalidate();
                refresh();
            }
        });

        TextView tip = text("전사는 화면 위에서 알아서 몬스터와 싸워요. 전사를 누르면 먹이기·훈련·장비 메뉴가 나오고, 끌어서 옮길 수도 있어요.\n"
                + "몬스터 무리를 잡으면 보스가 나오고, 보스를 이기면 다음 스테이지로 가요. 화면을 꺼 둬도 최대 8시간치 보상이 쌓이고 스테이지도 올라가요.", 13, 0xFF6B6480, false);
        tip.setGravity(Gravity.CENTER);
        root.addView(tip, lp(-1, 20));

        resetBtn = button(root, 0xFFF3D6D6);
        resetBtn.setTextSize(13);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { reset(); }
        });

        dexHead = text("", 18, 0xFF2B2540, true);
        root.addView(dexHead, lp(-1, 28));
        dex = new LinearLayout(this);
        dex.setOrientation(LinearLayout.VERTICAL);
        root.addView(dex, lp(-1, 8));

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setBackgroundColor(0xFFE6ECFA);
        sv.setFitsSystemWindows(true);
        root.setFitsSystemWindows(false);
        sv.addView(root);
        setContentView(sv);
    }

    private boolean shouldAskNoti() {
        // 처음이거나, 한 번 거절했지만 다시 물을 수 있을 때만 시스템 창을 띄운다
        boolean asked = Game.prefs(this).getBoolean("askedNoti", false);
        Game.prefs(this).edit().putBoolean("askedNoti", true).apply();
        return !asked || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!WarriorService.fighting) Game.catchUp(this);
        if (!Game.state(this).ready) Game.state(this).update(0);
        preview.state = Game.state(this);
        preview.invalidate();
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        refresh();
    }

    private boolean notiOk() {
        return Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void refresh() {
        GameState s = Game.state(this);
        boolean overlay = Settings.canDrawOverlays(this);
        String need = s.need();
        status.setText("Lv." + s.level + " · STAGE " + s.stage + " · " + GameState.fmt(s.gold) + "G\n"
                + (s.hasPending() ? s.takePending() : need != null ? need : "열심히 싸우는 중이에요 ⚔️"));
        overlayBtn.setText(overlay ? "① 다른 앱 위에 표시: 허용됨 ✓" : "① 다른 앱 위에 표시 허용하기");
        overlayBtn.setAlpha(overlay ? 0.5f : 1f);
        notiBtn.setText(notiOk() ? "② 알림: 허용됨 ✓" : "② 알림 허용하기");
        notiBtn.setAlpha(notiOk() ? 0.5f : 1f);
        toggleBtn.setText(WarriorService.running ? "전사 숨기기" : "전사 화면에 불러내기");
        toggleBtn.setAlpha(overlay ? 1f : 0.5f);
        pixelBtn.setText(s.pixel ? "도트 그래픽: 켜짐 (누르면 원래 그림)" : "도트 그래픽: 꺼짐 (누르면 도트로)");
        if (pixel == null || pixel != s.pixel) { pixel = s.pixel; redraw(root); }
        if (resetAskedAt == 0 || android.os.SystemClock.uptimeMillis() - resetAskedAt > 5000) resetBtn.setText("처음부터 다시 하기 (테스트용 초기화)");
        fillDex(s);
    }

    /** 만난 몬스터는 그림과 설명을, 아직 못 만난 몬스터는 그림자만 보여준다. */
    private void fillDex(GameState s) {
        dexHead.setText("몬스터 도감 " + s.seenCount() + "/" + Goals.DEX_KEY.length + "   ·   업적 " + s.achDone() + "/" + s.achTotal());
        dex.removeAllViews();
        for (int i = 0; i < Goals.DEX_KEY.length; i++) {
            int id = getResources().getIdentifier("m_" + Goals.DEX_KEY[i], "drawable", getPackageName());
            if (id == 0) continue;   // 그림이 없는 몬스터는 게임에 나오지 않는다
            boolean seen = s.hasSeen(Goals.DEX_KEY[i]);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(new Box(seen ? 0xFFFFFFFF : 0xFFDDE3F2, 14, false));
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
            android.widget.ImageView iv = new android.widget.ImageView(this);
            int px = pixel ? getResources().getIdentifier("px_m_" + Goals.DEX_KEY[i], "drawable", getPackageName()) : 0;
            if (px != 0) {
                // 도트 그림은 흐리게 늘리지 않고 칸을 그대로 키운다
                android.graphics.drawable.BitmapDrawable bd = (android.graphics.drawable.BitmapDrawable) getDrawable(px);
                bd.setFilterBitmap(false);
                bd.setAntiAlias(false);
                iv.setImageDrawable(bd);
            } else iv.setImageResource(id);
            if (!seen) { iv.setColorFilter(0xFF2B2540); iv.setAlpha(0.25f); }
            row.addView(iv, new LinearLayout.LayoutParams(dp(52), dp(52)));
            TextView t = text(seen ? Goals.DEX_NAME[i] + "\n" + Goals.DEX_DESC[i] + ("?".equals(Goals.DEX_WEAK[i]) ? "" : "\n약점: " + Goals.DEX_WEAK[i])
                    : "???\n아직 만나지 못했어요", 13, seen ? 0xFF2B2540 : 0xFF8A8399, false);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.leftMargin = dp(10);
            row.addView(t, tl);
            dex.addView(row, lp(-1, 6));
        }
    }

    /** 테스트용 초기화. 되돌릴 수 없으므로 5초 안에 두 번 눌러야 한다. */
    private void reset() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - resetAskedAt > 5000) {
            resetAskedAt = now;
            resetBtn.setText("정말 처음부터 다시 할까요? 레벨·영혼석·업적·도감이 모두 지워져요.\n한 번 더 누르면 초기화합니다");
            return;
        }
        resetAskedAt = 0;
        // 떠 있는 전사는 옛 기록을 들고 있으므로 내렸다가 새 기록으로 다시 띄운다
        boolean was = WarriorService.running;
        Intent i = new Intent(this, WarriorService.class);
        if (was) { stopService(i); WarriorService.running = false; }
        Game.reset(this);
        Game.state(this).update(0);
        preview.state = Game.state(this);
        preview.invalidate();
        if (was && Settings.canDrawOverlays(this)) { startForegroundService(i); WarriorService.running = true; }
        refresh();
        status.setText("처음부터 다시 시작했어요! Lv.1 · STAGE 1");
    }

    private void toggle() {
        if (!Settings.canDrawOverlays(this)) {
            status.setText("먼저 ①번 권한을 허용해 주세요!");
            return;
        }
        Intent i = new Intent(this, WarriorService.class);
        if (WarriorService.running) {
            stopService(i);
            WarriorService.running = false;
            Game.prefs(this).edit().putBoolean("enabled", false).apply();
        } else {
            startForegroundService(i);
            WarriorService.running = true;
            Game.prefs(this).edit().putBoolean("enabled", true).apply();
        }
        refresh();
    }

    // ---------- 뷰 만들기 ----------

    private void font(TextView t) {
        boolean bold = Boolean.TRUE.equals(t.getTag());
        t.setTypeface(Boolean.TRUE.equals(pixel) ? Game.pixelFont(this, bold) : bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    /** 도트 방식이 바뀌면 글꼴과 배경을 다시 그린다. 도감 그림은 fillDex 가 새로 만든다. */
    private void redraw(View v) {
        if (v instanceof TextView) font((TextView) v);
        v.invalidate();
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) redraw(g.getChildAt(i));
        }
    }

    /** 카드·버튼 배경. 보통은 둥근 모서리, 도트 모드에서는 모서리가 계단진 도트 테두리 (메뉴 창과 같은 모양). */
    private final class Box extends android.graphics.drawable.Drawable {
        private final int color;
        private final boolean raised;
        private final GradientDrawable soft = new GradientDrawable();
        private final android.graphics.Paint p = new android.graphics.Paint();

        Box(int color, float radiusDp, boolean raised) {
            this.color = color; this.raised = raised;
            soft.setColor(color);
            soft.setCornerRadius(dp(radiusDp));
        }

        @Override protected void onBoundsChange(android.graphics.Rect b) { soft.setBounds(b); }

        @Override public void draw(android.graphics.Canvas c) {
            if (!Boolean.TRUE.equals(pixel)) { soft.draw(c); return; }
            android.graphics.Rect b = getBounds();
            int u = dp(2);   // 도트 한 칸
            p.setColor(mix(color, 0xFF2B2540, 0.45f));
            c.drawRect(b.left + u, b.top, b.right - u, b.bottom, p);
            c.drawRect(b.left, b.top + u, b.right, b.bottom - u, p);
            p.setColor(color);
            c.drawRect(b.left + u, b.top + u, b.right - u, b.bottom - u, p);
            if (raised) {
                p.setColor(mix(color, 0xFFFFFFFF, 0.6f));
                c.drawRect(b.left + u, b.top + u, b.right - u, b.top + 2 * u, p);
                p.setColor(mix(color, 0xFF2B2540, 0.2f));
                c.drawRect(b.left + u, b.bottom - 3 * u, b.right - u, b.bottom - u, p);
            }
        }

        @Override public void setAlpha(int a) { soft.setAlpha(a); p.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private static int mix(int a, int b, float k) {
        int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * k));
        int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * k));
        int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * k));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private int dp(float v) { return Math.round(v * d); }

    private LinearLayout.LayoutParams lp(int w, int topDp) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, -2);
        l.topMargin = dp(topDp);
        return l;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTag(bold);   // 도트 글꼴과 기본 글꼴을 오갈 때 굵기를 기억해 둔다
        font(t);
        return t;
    }

    private TextView button(LinearLayout root, int color) {
        TextView t = text("", 16, 0xFF2B2540, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(new Box(color, 18, true));
        t.setPadding(dp(12), dp(16), dp(12), dp(16));
        root.addView(t, lp(-1, 12));
        return t;
    }
}
