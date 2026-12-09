package com.jh.floatpet;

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

/** 권한을 받고 펫을 화면에 불러내거나 숨기는 설정 화면. */
public class MainActivity extends Activity {
    private TextView status, overlayBtn, notiBtn, toggleBtn;
    private PetView preview;
    private float d;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        Care.channels(this);
        Care.schedule(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(0xFFF1E4FF);
        root.setFitsSystemWindows(true);
        int p = dp(24);
        root.setPadding(p, p, p, p);

        TextView title = text("몽글이", 28, 0xFF2B2540, true);
        root.addView(title, lp(-2, 16));
        preview = new PetView(this);
        root.addView(preview, new LinearLayout.LayoutParams(dp(220), dp(220)));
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
        toggleBtn = button(root, 0xFFB9A4F0);
        toggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle(); }
        });

        TextView tip = text("화면에 떠 있는 몽글이를 누르면 밥 주기·놀기·청소 같은 메뉴가 나와요. 끌어서 옮길 수도 있어요.\n"
                + "밤 10시에 자고 아침 8시에 일어나요. 오래 굶기거나 아픈 채로 두면 하늘나라로 떠나요.", 13, 0xFF6B6480, false);
        tip.setGravity(Gravity.CENTER);
        root.addView(tip, lp(-1, 20));
        setContentView(root);
    }

    private boolean shouldAskNoti() {
        // 처음이거나, 한 번 거절했지만 다시 물을 수 있을 때만 시스템 창을 띄운다
        boolean asked = Care.prefs(this).getBoolean("askedNoti", false);
        Care.prefs(this).edit().putBoolean("askedNoti", true).apply();
        return !asked || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Care.tick(this);
        preview.state = Care.state(this);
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
        PetState s = Care.state(this);
        boolean overlay = Settings.canDrawOverlays(this);
        String need = s.need();
        status.setText(s.name() + " · " + s.ageText() + "\n" + (need != null ? need : "잘 지내고 있어요 ♪"));
        overlayBtn.setText(overlay ? "① 다른 앱 위에 표시: 허용됨 ✓" : "① 다른 앱 위에 표시 허용하기");
        overlayBtn.setAlpha(overlay ? 0.5f : 1f);
        notiBtn.setText(notiOk() ? "② 알림: 허용됨 ✓" : "② 알림 허용하기");
        notiBtn.setAlpha(notiOk() ? 0.5f : 1f);
        toggleBtn.setText(PetService.running ? "몽글이 숨기기" : "몽글이 화면에 불러내기");
        toggleBtn.setAlpha(overlay ? 1f : 0.5f);
    }

    private void toggle() {
        if (!Settings.canDrawOverlays(this)) {
            status.setText("먼저 ①번 권한을 허용해 주세요!");
            return;
        }
        Intent i = new Intent(this, PetService.class);
        if (PetService.running) {
            stopService(i);
            PetService.running = false;
            Care.prefs(this).edit().putBoolean("enabled", false).apply();
        } else {
            startForegroundService(i);
            PetService.running = true;
            Care.prefs(this).edit().putBoolean("enabled", true).apply();
        }
        refresh();
    }

    // ---------- 뷰 만들기 ----------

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
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView button(LinearLayout root, int color) {
        TextView t = text("", 16, 0xFF2B2540, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(18));
        t.setBackground(g);
        t.setPadding(dp(12), dp(16), dp(12), dp(16));
        root.addView(t, lp(-1, 12));
        return t;
    }
}
