package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 앱 입구이자 "종이 벽지 고르기" 화면.
 * 처음 켤 때만 고르기 화면을 보여 주고, 그 뒤로는 지금 고른 벽지의 게임 화면으로 바로 간다.
 * 게임 화면의 "종이 벽지 고르기" 단추(openShelf)로 다시 들어온다.
 * 런처 아이콘·배경화면 설정 단추가 이 화면을 가리키므로 이름을 바꾸지 않는다.
 */
public class MainActivity extends Activity {
    static final String EXTRA_SHELF = "shelf";
    static final int PAPER = 0xFFFFF4DE, CARD = 0xFFFFFBF2, INK = 0xFF14304A, SUB = 0xFF6B7F8E, PINK = 0xFFF6A6B8, MINT = 0xFF9FE3CF, TAPE = 0xFFF3D9A4, LINE = 0xFFE6D6B8;
    private LinearLayout root;
    private float d;

    static void openShelf(Activity a) {
        a.startActivity(new Intent(a, MainActivity.class).putExtra(EXTRA_SHELF, true));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!getIntent().getBooleanExtra(EXTRA_SHELF, false) && Papers.chosenOnce(this)) {
            openPaper(Papers.current(this));
            finish();
            return;
        }
        d = getResources().getDisplayMetrics().density;
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(PAPER);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * d);
        root.setPadding(pad, pad, pad, pad * 2);
        sv.addView(root);
        setContentView(sv);
        getWindow().setStatusBarColor(PAPER);
        getWindow().setNavigationBarColor(PAPER);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (root != null) build();
    }

    private void openPaper(Paper p) {
        startActivity(new Intent(this, p.screen()));
    }

    private void build() {
        root.removeAllViews();
        root.addView(text("종이 벽지", 26, INK, true));
        root.addView(text("홈 화면에 붙일 종이를 골라요. 벽지를 바꿔도 배경화면을 다시 설정할 필요 없어요.", 13, SUB, false));
        gap(14);

        if (!ReefWall.isSet(this)) {
            root.addView(button("배경화면으로 설정하기", PINK, v -> ReefWall.pick(this)));
            gap(14);
        }

        String cur = Papers.current(this).id;
        for (Paper p : Papers.ALL) {
            root.addView(card(p, p.id.equals(cur)));
            gap(14);
        }
        root.addView(text("새 벽지는 업데이트로 이 목록에 붙어요. 벽지마다 진행은 따로 저장돼요.", 12, SUB, false));
    }

    private View card(Paper p, boolean using) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        int pd = (int) (12 * d);
        c.setPadding(pd, pd, pd, pd);
        GradientDrawable bg = round(CARD, 16);
        bg.setStroke((int) Math.max(1, 1.5f * d), using ? PINK : LINE);
        c.setBackground(bg);
        c.setElevation(2 * d);

        View thumb;
        if (p.thumb != 0) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(p.thumb);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 10 * d); }
            });
            iv.setClipToOutline(true);
            thumb = iv;
        } else {
            thumb = new BlankPaper(this);
        }
        c.addView(thumb, new LinearLayout.LayoutParams((int) (84 * d), (int) (150 * d)));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding((int) (12 * d), 0, 0, 0);
        TextView tag = text(using ? "붙여 둔 벽지" : p.comingSoon() ? "곧 나와요" : !Shop.owned(this, p) ? "영구 해금" : "고를 수 있어요", 11, INK, true);
        tag.setPadding((int) (8 * d), (int) (2 * d), (int) (8 * d), (int) (2 * d));
        tag.setBackground(round(using ? PINK : TAPE, 4));
        mid.addView(tag, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        mid.addView(text(p.title, 18, INK, true));
        mid.addView(text(p.blurb, 12, SUB, false));
        String st = p.comingSoon() ? null : p.status(this);
        if (st != null) mid.addView(text(st, 12, INK, false));

        if (using) {
            // 처음 켰을 때 지금 벽지를 여는 것도 '고름'으로 친다(다음부터 바로 게임 화면)
            mid.addView(button("열기", MINT, v -> { Papers.choose(this, p); openPaper(p); }));
        } else if (p.comingSoon()) {
            // 고를 수 없음: 단추 없음
        } else if (!Shop.owned(this, p)) {
            mid.addView(button("영구 해금", TAPE, v -> Shop.buy(this, p, this::build)));
        } else {
            mid.addView(button("이 벽지로 바꾸기", PINK, v -> {
                if (Papers.choose(this, p)) {
                    if (ReefWall.isSet(this)) toast("홈 화면으로 나가면 " + p.title + "(으)로 바뀌어요");
                    openPaper(p);
                }
            }));
        }
        c.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        return c;
    }

    /** 아직 그림이 없는 벽지 자리: 점선 테두리의 빈 종이 */
    static final class BlankPaper extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        BlankPaper(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas c) {
            float dd = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight(), in = 2 * dd;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFF7ECD6);
            c.drawRoundRect(in, in, w - in, h - in, 10 * dd, 10 * dd, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * dd);
            p.setColor(0xFFC9B48C);
            p.setPathEffect(new DashPathEffect(new float[]{6 * dd, 5 * dd}, 0));
            c.drawRoundRect(in, in, w - in, h - in, 10 * dd, 10 * dd, p);
            p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(28 * dd);
            p.setColor(0xFFC9B48C);
            c.drawText("?", w / 2, h / 2 + 10 * dd, p);
        }
    }

    // ── 화면 도구 ──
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
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(round(color, 20));
        b.setOnClickListener(l);
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (42 * d));
        lp.topMargin = (int) (8 * d);
        b.setLayoutParams(lp);
        return b;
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

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }
}
