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
    /** 배경화면 설정 단추 글자. 모음 앱 규칙으로 통일(바꾸지 말 것) */
    public static final String SET_LABEL = "배경화면으로 지정하기";
    /** 바탕: 밤의 선술집 같은 어두운 나무색 */
    private static final int BG = 0xFF2A1C13;
    private TextView status, overlayBtn, notiBtn, toggleBtn;
    private LinearLayout root;
    private Boolean pixel;   // 지금 화면에 적용된 그림 방식 (처음엔 아직 없음)
    private BattleView preview;
    private TextView resetBtn;
    private long resetAskedAt;
    private float d;
    // 라이브 배경화면판이면 '다른 앱 위에 표시' 대신 배경화면 설정·사진 고르기·메뉴 단추를 보여 준다
    private TextView bandBtn, lockBtn, liteBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        new java.io.File(getFilesDir(), "wall_photo.jpg").delete();   // 사진 배경은 다이어트 v35에서 뺌: 앱 안에 복사해 둔 사진을 지운다
        d = getResources().getDisplayMetrics().density;
        Game.channels(this);
        Game.schedule(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        int p = dp(24);
        root.setPadding(p, p, p, p);

        // 제목: 금빛 글자에 검은 그림자, 아래에 금 장식 줄
        TextView title = text("떠돌이 전사", 30, Ui.GOLD_LT, true);
        title.setShadowLayer(0.01f, dp(2), dp(2), Ui.OUTLINE);
        root.addView(title, lp(-2, 12));
        TextView sub = text("◆ 바탕화면 방치형 RPG ◆", 12, Ui.GOLD, true);
        root.addView(sub, lp(-2, 2));
        // 전투 미리보기는 나무·금 테두리 액자 안에
        android.widget.FrameLayout pic = new android.widget.FrameLayout(this);
        pic.setBackground(new Ui.Frame(Ui.PLAQUE, 0xFF1B140E, Ui.GOLD_DK, dp(2)));
        pic.setPadding(dp(6), dp(6), dp(6), dp(6));
        preview = new BattleView(this);
        // 미리보기 바탕: 해 질 녘 하늘에서 풀밭으로
        preview.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF3A4568, 0xFF6A7396, 0xFFB08C78, 0xFF5E7A44}));
        pic.addView(preview, new android.widget.FrameLayout.LayoutParams(dp(300), dp(180)));
        root.addView(pic, lp(-2, 14));
        status = text("", 15, Ui.CREAM, false);
        status.setGravity(Gravity.CENTER);
        root.addView(status, lp(-1, 8));

        overlayBtn = button(root, Ui.BTN_GOLD);
        overlayBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                WarriorWall.pick(MainActivity.this);
            }
        });
        notiBtn = button(root, Ui.BTN_GOLD);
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
        toggleBtn = button(root, Ui.BTN_SKY);
        toggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, WallMenuActivity.class));
            }
        });
        {
            liteBtn = button(root, Ui.BTN_MOSS);
            liteBtn.setTextSize(13);
            liteBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    android.content.SharedPreferences pr = Game.prefs(MainActivity.this);
                    pr.edit().putBoolean("liteGfx", !pr.getBoolean("liteGfx", false)).apply();
                    refresh();
                }
            });
            lockBtn = button(root, Ui.BTN_SKY);
            lockBtn.setTextSize(14);
            lockBtn.setText("잠금화면에도 쓰기");
            lockBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    WarriorWall.pick(MainActivity.this);
                    status.setText("적용할 때 '홈 화면 및 잠금화면'을 고르면 폰을 켜자마자 전사가 보여요. 그 선택지가 없으면 이 폰은 잠금화면에 움직이는 배경화면을 못 써요");
                }
            });
            bandBtn = button(root, Ui.BTN_SKY);
            bandBtn.setTextSize(14);
            bandBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int b = (Game.prefs(MainActivity.this).getInt("wallBand", 1) + 1) % 3;
                    Game.prefs(MainActivity.this).edit().putInt("wallBand", b).apply();
                    WarriorWall.photoGen++;
                    refresh();
                    status.setText("전장을 화면 " + WallScene.BAND_NAME[b] + "으로 옮겼어요. 아이콘이 적은 쪽을 고르세요");
                }
            });
        }


        TextView tip = text("게임이 움직이는 배경화면이 돼요. 권한은 필요 없어요.\n"
                + "전사는 배경화면 위에서 알아서 몬스터와 싸워요. 빈 곳을 톡 치면 가까운 몬스터를 베고, 싸움이 없을 땐 그쪽으로 달려가요. 위쪽 상태 막대를 누르면 메뉴가 열려요.\n"
                + "홈 화면 페이지를 넘기면 전장도 옆으로 이어져요. 다른 앱을 쓰는 동안엔 멈추고, 돌아오면 그동안의 보상이 쌓여 있어요(최대 8시간).", 13, Ui.INK2, false);
        tip.setGravity(Gravity.CENTER);
        tip.setBackground(new Ui.Frame(Ui.PLAQUE, Ui.PARCH, dp(2)));
        tip.setPadding(dp(14), dp(12), dp(14), dp(12));
        root.addView(tip, lp(-1, 20));

        resetBtn = button(root, Ui.BTN_ROSE);
        resetBtn.setTextSize(13);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { reset(); }
        });

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setBackgroundColor(BG);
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
        Game.catchUp(this);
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
        String need = s.need();
        status.setText("Lv." + s.level + " · STAGE " + s.stage + " · " + GameState.fmt(s.gold) + "G\n"
                + (s.hasPending() ? s.takePending() : need != null ? need : "열심히 싸우는 중이에요 ⚔️"));
        wallRefresh(s);
    }

    /** 테스트용 초기화. 되돌릴 수 없으므로 5초 안에 두 번 눌러야 한다. */
    private void reset() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - resetAskedAt > 5000) {
            resetAskedAt = now;
            resetBtn.setText("정말 처음부터 다시 할까요? 레벨·영혼석·엘릭서·카드가 모두 지워져요(설정은 남아요).\n한 번 더 누르면 초기화합니다");
            return;
        }
        resetAskedAt = 0;
        Game.reset(this);
        Game.state(this).update(0);
        preview.state = Game.state(this);
        preview.invalidate();
        refresh();
        status.setText("처음부터 다시 시작했어요! Lv.1 · STAGE 1");
    }

    // ---------- 뷰 만들기 ----------

    /** 배경화면판의 단추 글자 */
    private void wallRefresh(GameState s) {
        boolean set = WarriorWall.isSet(this);
        overlayBtn.setText(SET_LABEL);   // 글자는 늘 같게: 모음 앱이 이 단추를 찾아 자기 배경화면으로 돌린다(종이 벽지 연결 규칙 2-6)
        overlayBtn.setAlpha(set ? 0.6f : 1f);
        if (set && !s.hasPending() && status.getText().length() == 0) status.setText("배경화면으로 지정돼 있어요 ✓ 홈 화면에서 전사가 싸우는 중이에요");
        if (!set && !s.hasPending()) status.setText("처음이세요? 위 미리보기처럼 전사가 내 배경화면에서 싸워요.\n아래 금색 단추 하나만 누르면 시작돼요!");
        android.content.SharedPreferences pr = Game.prefs(this);
        liteBtn.setText(pr.getBoolean("liteGfx", false) ? "🔋 절전 그래픽: 늘 켬 (누르면 자동)" : "🔋 절전 그래픽: 자동 (절전 모드·발열 때만)");
        notiBtn.setVisibility(Game.notiIcon(this) != 0 ? View.VISIBLE : View.GONE);   // 알림 아이콘이 없는 곳(모음 앱)에선 알림을 안 쓴다
        notiBtn.setText(notiOk() ? "② 알림: 허용됨 ✓" : "② 알림 허용하기");
        notiBtn.setAlpha(notiOk() ? 0.5f : 1f);
        toggleBtn.setText("메뉴 열기 (성장·장비·사냥)");
        bandBtn.setText("전장 높이: 화면 " + WallScene.BAND_NAME[Game.prefs(this).getInt("wallBand", 1)] + " (누르면 바꾸기)");
        Ui.pixel = s.pixel;
        if (pixel == null || pixel != s.pixel) { pixel = s.pixel; redraw(root); }
        if (resetAskedAt == 0 || android.os.SystemClock.uptimeMillis() - resetAskedAt > 5000) resetBtn.setText("처음부터 다시 하기 (테스트용 초기화)");
    }

    private void font(TextView t) {
        boolean bold = Boolean.TRUE.equals(t.getTag());
        t.setTypeface(Boolean.TRUE.equals(pixel) ? Game.pixelFont(this, bold) : bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    /** 도트 방식이 바뀌면 글꼴과 배경을 다시 그린다. */
    private void redraw(View v) {
        if (v instanceof TextView) font((TextView) v);
        v.invalidate();
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) redraw(g.getChildAt(i));
        }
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
        TextView t = text("", 16, Ui.INK, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(new Ui.Frame(Ui.BUTTON, color, dp(2)));
        t.setPadding(dp(12), dp(16), dp(12), dp(16));
        root.addView(t, lp(-1, 12));
        return t;
    }
}
