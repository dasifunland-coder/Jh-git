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
    /** 바탕: 밤의 선술집 같은 어두운 나무색 */
    private static final int BG = 0xFF2A1C13;
    private TextView status, overlayBtn, notiBtn, toggleBtn, pixelBtn;
    private LinearLayout root;
    private Boolean pixel;   // 지금 화면에 적용된 그림 방식 (처음엔 아직 없음)
    private BattleView preview;
    private LinearLayout dex;
    private TextView dexHead, resetBtn;
    private long resetAskedAt;
    private float d;
    // 라이브 배경화면판이면 '다른 앱 위에 표시' 대신 배경화면 설정·사진 고르기·메뉴 단추를 보여 준다
    private boolean wall;
    private TextView photoBtn, plainBtn, bandBtn, lockBtn, widgetBtn, shareBtn, stepsBtn, themeBtn, liteBtn, campBtn;
    private static final int PICK_PHOTO = 7;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        wall = WarriorWall.available(this);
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
                if (wall) { WarriorWall.pick(MainActivity.this); return; }
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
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
                if (wall) startActivity(new Intent(MainActivity.this, WallMenuActivity.class));
                else toggle();
            }
        });
        if (wall) {
            photoBtn = button(root, Ui.BTN_MOSS);
            photoBtn.setTextSize(14);
            photoBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), PICK_PHOTO);
                    } catch (RuntimeException e) { status.setText("사진을 고를 앱을 찾지 못했어요"); }
                }
            });
            shareBtn = button(root, Ui.BTN_GOLD);
            shareBtn.setText("📸 자랑하기 (내 전투 카드 공유)");
            shareBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String err = ShareCard.share(MainActivity.this, Game.state(MainActivity.this));
                    if (err != null) status.setText(err);
                }
            });
            stepsBtn = button(root, Ui.BTN_MOSS);
            stepsBtn.setTextSize(14);
            stepsBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED)
                        requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, 2);
                    else status.setText("걸음 수가 연결돼 있어요. 걸은 만큼 배경화면을 켤 때 여행 골드가 들어와요 (1,000보 = 스테이지 하나)");
                }
            });
            themeBtn = button(root, Ui.BTN_SKY);
            themeBtn.setTextSize(14);
            themeBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    // 자동(페이지마다) → 모은 테마를 하나씩 고정 → 다시 자동
                    android.content.SharedPreferences pr = Game.prefs(MainActivity.this);
                    int seen = pr.getInt("themesSeen", 1), cur = pr.getInt("wallTheme", -1), next = -1;
                    for (int i = cur + 1; i < WallBack.REGION.length; i++) if ((seen & (1 << i)) != 0) { next = i; break; }
                    pr.edit().putInt("wallTheme", next).apply();
                    WarriorWall.photoGen++;
                    refresh();
                    status.setText(next < 0 ? "페이지마다 다른 지역이 나와요 (철마다 행사 테마도 끼어들어요)" : "배경을 '" + WallBack.REGION[next] + "'으로 고정했어요");
                }
            });
            campBtn = button(root, Ui.BTN_MOSS);
            campBtn.setTextSize(13);
            campBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    android.content.SharedPreferences pr = Game.prefs(MainActivity.this);
                    pr.edit().putBoolean("nightCamp", !pr.getBoolean("nightCamp", true)).apply();
                    refresh();
                }
            });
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
            widgetBtn = button(root, Ui.BTN_SKY);
            widgetBtn.setTextSize(14);
            widgetBtn.setText("홈 화면에 현황 위젯 놓기");
            widgetBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    android.appwidget.AppWidgetManager am = getSystemService(android.appwidget.AppWidgetManager.class);
                    boolean ok = false;
                    try {
                        ok = am != null && am.isRequestPinAppWidgetSupported()
                                && am.requestPinAppWidget(new android.content.ComponentName(MainActivity.this, WarriorWidget.class), null, null);
                    } catch (RuntimeException ignored) { }
                    status.setText(ok ? "홈 화면에 놓을지 묻는 창에서 '추가'를 눌러 주세요" : "홈 화면을 길게 누르고 위젯 > 떠돌이 전사에서 놓아 주세요");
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
            plainBtn = button(root, Ui.BTN_MOSS);
            plainBtn.setTextSize(13);
            plainBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new java.io.File(getFilesDir(), WallScene.PHOTO).delete();
                    WarriorWall.photoGen++;
                    refresh();
                    status.setText("기본 들판 배경으로 돌아왔어요");
                }
            });
        }

        pixelBtn = button(root, Ui.BTN_ARCANE);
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

        TextView tip = text(wall ? "게임이 움직이는 배경화면이 돼요. 권한은 필요 없어요.\n"
                + "전사는 배경화면 위에서 알아서 몬스터와 싸워요. 빈 곳을 톡 치면 가까운 몬스터를 베고, 싸움이 없을 땐 그쪽으로 달려가요. 위쪽 상태 막대를 누르면 메뉴가 열려요.\n"
                + "홈 화면 페이지를 넘기면 전장도 옆으로 이어져요. 다른 앱을 쓰는 동안엔 멈추고, 돌아오면 그동안의 보상이 쌓여 있어요(최대 8시간)." : "전사는 화면 위에서 알아서 몬스터와 싸워요. 전사를 누르면 먹이기·훈련·장비 메뉴가 나오고, 끌어서 옮길 수도 있어요.\n"
                + "몬스터 무리를 잡으면 보스가 나오고, 보스를 이기면 다음 스테이지로 가요. 화면을 꺼 둬도 최대 8시간치 보상이 쌓이고 스테이지도 올라가요.", 13, Ui.INK2, false);
        tip.setGravity(Gravity.CENTER);
        tip.setBackground(new Ui.Frame(Ui.PLAQUE, Ui.PARCH, dp(2)));
        tip.setPadding(dp(14), dp(12), dp(14), dp(12));
        root.addView(tip, lp(-1, 20));

        resetBtn = button(root, Ui.BTN_ROSE);
        resetBtn.setTextSize(13);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { reset(); }
        });

        dexHead = text("", 17, Ui.GOLD_LT, true);
        dexHead.setShadowLayer(0.01f, dp(1), dp(1), Ui.OUTLINE);
        dexHead.setBackground(new Ui.Frame(Ui.BANNER, Ui.WOOD_DK, dp(2)));
        dexHead.setGravity(Gravity.CENTER);
        dexHead.setPadding(dp(8), dp(8), dp(8), dp(10));
        root.addView(dexHead, lp(-1, 28));
        dex = new LinearLayout(this);
        dex.setOrientation(LinearLayout.VERTICAL);
        root.addView(dex, lp(-1, 8));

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
        if (wall) { wallRefresh(s); fillDex(s); return; }
        overlayBtn.setText(overlay ? "① 다른 앱 위에 표시: 허용됨 ✓" : "① 다른 앱 위에 표시 허용하기");
        overlayBtn.setAlpha(overlay ? 0.5f : 1f);
        notiBtn.setText(notiOk() ? "② 알림: 허용됨 ✓" : "② 알림 허용하기");
        notiBtn.setAlpha(notiOk() ? 0.5f : 1f);
        toggleBtn.setText(WarriorService.running ? "전사 숨기기" : "전사 화면에 불러내기");
        toggleBtn.setAlpha(overlay ? 1f : 0.5f);
        pixelBtn.setText(s.pixel ? "도트 그래픽: 켜짐 (누르면 원래 그림)" : "도트 그래픽: 꺼짐 (누르면 도트로)");
        Ui.pixel = s.pixel;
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
            row.setBackground(new Ui.Frame(Ui.PLAQUE, seen ? Ui.PARCH : 0xFF4A3828, dp(2)));
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            android.widget.ImageView iv = new android.widget.ImageView(this);
            int px = pixel ? getResources().getIdentifier("px_m_" + Goals.DEX_KEY[i], "drawable", getPackageName()) : 0;
            if (px != 0) {
                // 도트 그림은 흐리게 늘리지 않고 칸을 그대로 키운다
                android.graphics.drawable.BitmapDrawable bd = (android.graphics.drawable.BitmapDrawable) getDrawable(px);
                bd.setFilterBitmap(false);
                bd.setAntiAlias(false);
                iv.setImageDrawable(bd);
            } else iv.setImageResource(id);
            if (!seen) { iv.setColorFilter(0xFF1C110A); iv.setAlpha(0.55f); }
            row.addView(iv, new LinearLayout.LayoutParams(dp(52), dp(52)));
            TextView t = text(seen ? Goals.DEX_NAME[i] + "\n" + Goals.DEX_DESC[i] + ("?".equals(Goals.DEX_WEAK[i]) ? "" : "\n약점: " + Goals.DEX_WEAK[i])
                    : "???\n아직 만나지 못했어요", 13, seen ? Ui.INK : 0xFFB89A74, false);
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
            resetBtn.setText("정말 처음부터 다시 할까요? 레벨·영혼석·유물·수련·업적·도감이 모두 지워져요(설정·사진 배경은 남아요).\n한 번 더 누르면 초기화합니다");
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

    /** 배경화면판의 단추 글자 */
    private void wallRefresh(GameState s) {
        boolean set = WarriorWall.isSet(this);
        overlayBtn.setText(set ? "① 배경화면: 설정됨 ✓ (다시 고르기)" : "▶ 배경화면으로 시작하기\n(누르고 '배경화면 설정' 한 번이면 끝)");
        overlayBtn.setAlpha(set ? 0.6f : 1f);
        if (!set && !s.hasPending()) status.setText("처음이세요? 위 미리보기처럼 전사가 내 배경화면에서 싸워요.\n아래 금색 단추 하나만 누르면 시작돼요!");
        android.content.SharedPreferences pr = Game.prefs(this);
        boolean stepsOk = Build.VERSION.SDK_INT < 29 || checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
        stepsBtn.setText(stepsOk ? "👟 걸음 수: 연결됨 ✓ (걸은 만큼 여행 골드)" : "👟 걸음 수 연결하기 (걸은 만큼 여행 골드)");
        stepsBtn.setAlpha(stepsOk ? 0.6f : 1f);
        int seen = pr.getInt("themesSeen", 1), fixed = pr.getInt("wallTheme", -1);
        themeBtn.setText("🎨 배경 테마: " + (fixed < 0 ? "자동 (페이지마다)" : WallBack.REGION_ICON[fixed] + " " + WallBack.REGION[fixed]) + "  ·  수집 " + Integer.bitCount(seen) + "/" + WallBack.REGION.length);
        campBtn.setText(pr.getBoolean("nightCamp", true) ? "🏕 밤 쉼터: 켬 (0~6시엔 모닥불 곁에서 쉬어요)" : "🏕 밤 쉼터: 끔 (밤에도 싸워요)");
        liteBtn.setText(pr.getBoolean("liteGfx", false) ? "🔋 절전 그래픽: 늘 켬 (누르면 자동)" : "🔋 절전 그래픽: 자동 (절전 모드·발열 때만)");
        notiBtn.setText(notiOk() ? "② 알림: 허용됨 ✓" : "② 알림 허용하기");
        notiBtn.setAlpha(notiOk() ? 0.5f : 1f);
        toggleBtn.setText("메뉴 열기 (훈련·장비·유물)");
        boolean has = new java.io.File(getFilesDir(), WallScene.PHOTO).exists();
        photoBtn.setText(has ? "배경 사진 바꾸기" : "배경 사진 고르기 (지금은 기본 들판)");
        plainBtn.setVisibility(has ? View.VISIBLE : View.GONE);
        plainBtn.setText("사진 빼고 기본 들판으로");
        bandBtn.setText("전장 높이: 화면 " + WallScene.BAND_NAME[Game.prefs(this).getInt("wallBand", 1)] + " (누르면 바꾸기)");
        pixelBtn.setText(s.pixel ? "도트 그래픽: 켜짐 (누르면 원래 그림)" : "도트 그래픽: 꺼짐 (누르면 도트로)");
        Ui.pixel = s.pixel;
        if (pixel == null || pixel != s.pixel) { pixel = s.pixel; redraw(root); }
        if (resetAskedAt == 0 || android.os.SystemClock.uptimeMillis() - resetAskedAt > 5000) resetBtn.setText("처음부터 다시 하기 (테스트용 초기화)");
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != PICK_PHOTO || result != RESULT_OK || data == null || data.getData() == null) return;
        // 고른 사진을 앱 안에 줄여서 복사해 둔다 (원본 접근 권한이 사라져도 계속 쓰게)
        try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            byte[] buf = readAll(in);
            o.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeByteArray(buf, 0, buf.length, o);
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= 2400) sample *= 2;
            o = new android.graphics.BitmapFactory.Options();
            o.inSampleSize = sample;
            android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeByteArray(buf, 0, buf.length, o);
            if (b == null) throw new java.io.IOException("not an image");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(getFilesDir(), WallScene.PHOTO))) {
                b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out);
            }
            b.recycle();
            WarriorWall.photoGen++;
            refresh();
            status.setText("배경 사진을 바꿨어요!");
        } catch (Exception e) {
            refresh();
            status.setText("사진을 읽지 못했어요");
        }
    }

    private static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        return bo.toByteArray();
    }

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
