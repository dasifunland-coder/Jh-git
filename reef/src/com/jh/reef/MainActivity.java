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
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 앱 입구이자 Paper World 지도(벽지 고르기) 화면. 벽지 하나 = 지도 위 장소 하나.
 * 처음 켤 때만 고르기 화면을 보여 주고, 그 뒤로는 지금 고른 벽지의 게임 화면으로 바로 간다.
 * 게임 화면의 "Paper World 지도" 단추(openShelf)로 다시 들어온다.
 * 런처 아이콘·배경화면 설정 단추가 이 화면을 가리키므로 이름을 바꾸지 않는다.
 */
public class MainActivity extends Activity {
    static final String EXTRA_SHELF = "shelf";
    /** 게임 화면에서 이 지도로 돌아오는 단추 글자(게임 화면들이 같이 씀) */
    public static final String SHELF_LABEL = "Paper World 지도";
    static final int PAPER = 0xFFFFF4DE, CARD = 0xFFFFFBF2, INK = 0xFF14304A, SUB = 0xFF6B7F8E, PINK = 0xFFF6A6B8, MINT = 0xFF9FE3CF, TAPE = 0xFFF3D9A4, LINE = 0xFFE6D6B8;
    private LinearLayout root;
    private float d;

    public static void openShelf(Activity a) {
        a.startActivity(new Intent(a, MainActivity.class).putExtra(EXTRA_SHELF, true));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Dev.installCrashLog(this);
        if (!getIntent().getBooleanExtra(EXTRA_SHELF, false) && Papers.chosenOnce(this)) {
            openPaper(Papers.current(this));
            finish();
            return;
        }
        d = getResources().getDisplayMetrics().density;
        ScrollView sv = new ScrollView(this);
        sv.setBackground(PaperUi.background(d, PAPER, 0));
        sv.setClipToPadding(false);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, (int) (28 * d));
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

    private LinearLayout body;
    private WorldMap map;

    private void build() {
        root.removeAllViews();
        // 장소마다 게임 진행을 보고 종이 조각을 정산(지도 오른쪽 위 잔고, 새로 모은 만큼 +N)
        Papers.settle(this);
        String cur = Papers.current(this).id;
        // Paper World 지도: 벽지 하나 = 장소 하나. 장소를 톡 하면 들어가거나 그곳을 홈 화면에 붙인다. 접힌 땅은 조각으로 펼친다
        map = new WorldMap(this, Papers.ALL, cur, this::act);
        if (Dev.allowed(this)) map.setOnSecret(() -> { toast("개발자 모드가 켜졌어요"); build(); });
        root.addView(map);
        Pieces.markSeen(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * d);
        body.setPadding(pad, (int) (6 * d), pad, 0);
        root.addView(body);

        TextView intro = text("가고 싶은 곳을 톡 하면 그곳이 홈 화면 벽지가 돼요. 바꿔도 배경화면을 다시 지정할 필요 없어요.", 13, SUB, false);
        intro.setGravity(Gravity.CENTER);
        body.addView(intro, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        gap(12);

        if (!ReefWall.isSet(this)) {
            body.addView(button("배경화면으로 지정하기", PINK, v -> ReefWall.pick(this)));
            gap(16);
        }

        body.addView(piecesCard());
        gap(16);

        int ready = 0;
        for (Paper p : Papers.ALL) if (!p.comingSoon() && Papers.open(this, p)) ready++;
        body.addView(title("갈 수 있는 곳 " + ready + "곳", 0x66FFE08A));
        gap(8);

        int i = 0;
        for (Paper p : Papers.ALL) {
            body.addView(card(p, p.id.equals(cur), i++));
            gap(10);
        }
        if (Dev.on(this)) {
            // 개발자 모드(디버그 빌드만): 나침반 7번 톡으로 켠 뒤에만 보인다
            body.addView(button("개발자 도구", 0xFFB9A7E8, v -> startActivity(new Intent(this, DevActivity.class))));
            gap(12);
        }
        TextView foot = text("Paper World는 원래 한 장의 커다란 종이 지도였어요. 바람에 찢겨 접힌 땅을 종이 조각으로 하나씩 펼치면, 업데이트마다 그 자리에 새 장소가 와요. 장소마다 진행은 따로 저장돼요.", 12, SUB, false);
        foot.setGravity(Gravity.CENTER);
        body.addView(foot, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private static final int[] TAPES = {0xB0F6A6B8, 0xB09FE3CF, 0xB0B9A7E8, 0xB0F3D9A4};

    private View card(Paper p, boolean using, int idx) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        boolean folded = !Papers.open(this, p);
        boolean soon = p.comingSoon() || folded;
        c.setBackground(PaperUi.card(d, soon ? 0xFFF8EEDB : CARD, soon ? 0 : TAPES[idx % TAPES.length], using, using ? 0x99E58FA6 : 0));

        // 썸네일: 흰 테두리 사진처럼, 살짝 기울여 테이프로 붙임
        FrameLayout pol = new FrameLayout(this);
        pol.setBackground(PaperUi.card(d, 0xFFFFFFFF, soon ? 0 : 0xA0F3D9A4, false, 0));
        pol.setPadding((int) (8 * d), (int) (10 * d), (int) (10 * d), (int) (14 * d));
        pol.setRotation(idx % 2 == 0 ? -2.2f : 2f);
        View thumb;
        if (p.thumb != 0) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(p.thumb);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 3 * d); }
            });
            iv.setClipToOutline(true);
            thumb = iv;
        } else {
            thumb = new BlankPaper(this);
        }
        pol.addView(thumb, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        c.addView(pol, new LinearLayout.LayoutParams((int) (100 * d), (int) (178 * d)));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding((int) (12 * d), (int) (4 * d), 0, 0);
        String where = folded ? (p.comingSoon() ? "접힌 땅" : p.place() + "(접힘)") : p.comingSoon() ? "새 장소 터" : p.place();
        TextView tag = text(where + " · " + (using ? "지금 홈 화면" : folded ? "종이 조각 " + p.unfoldCost() + "개로 펼쳐요" : soon ? "펼쳤어요 · 곧 와요" : !Shop.owned(this, p) ? "영구 해금" : "갈 수 있어요"), 11, INK, true);
        tag.setPadding((int) (12 * d), (int) (3 * d), (int) (12 * d), (int) (4 * d));
        tag.setBackground(PaperUi.tapeLabel(d, using ? 0xCCF6A6B8 : soon ? 0x99D9CBB0 : 0xCCF3D9A4));
        mid.addView(tag, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView tt = text(p.title, 19, soon ? SUB : INK, true);
        tt.setPadding(0, (int) (6 * d), 0, (int) (2 * d));
        mid.addView(tt);
        mid.addView(text(p.blurb, 12.5f, SUB, false));
        String st = soon ? null : p.status(this);
        if (!soon && p.earnHow() != null) st = (st == null ? "" : st + "\n") + "조각 버는 법: " + p.earnHow();
        if (st != null) {
            TextView sv = text(st, 12, INK, true);
            sv.setPadding(0, (int) (6 * d), 0, 0);
            mid.addView(sv);
        }

        if (using) {
            // 처음 켰을 때 지금 벽지를 여는 것도 '고름'으로 친다(다음부터 바로 게임 화면)
            mid.addView(button("들어가기", MINT, v -> act(p)));
        } else if (folded) {
            int have = Pieces.balance(this), cost = p.unfoldCost();
            mid.addView(button(have >= cost ? "종이 조각 " + cost + "개로 펼치기" : "조각 " + have + "/" + cost + " 모으는 중", have >= cost ? 0xFFFFE08A : LINE, v -> act(p)));
        } else if (soon) {
            // 펼쳤지만 아직 게임이 없음: 단추 없음
        } else if (!Shop.owned(this, p)) {
            mid.addView(button("영구 해금", TAPE, v -> act(p)));
        } else {
            mid.addView(button("여기를 홈 화면에 붙이기", PINK, v -> act(p)));
        }
        c.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return c;
    }

    /** 장소(벽지) 하나를 골랐을 때: 지금 곳이면 들어가고, 다른 곳이면 홈 화면 벽지를 바꾼 뒤 들어간다 */
    private void act(Paper p) {
        if (map != null && map.animating()) return;
        if (!Papers.open(this, p)) { unfold(p); return; }
        if (p.comingSoon()) { toast("펼친 땅이에요. 다음 업데이트에 이 자리로 새 장소가 와요"); return; }
        if (!Shop.owned(this, p)) { Shop.buy(this, p, this::build); return; }
        boolean moved = !p.id.equals(Papers.current(this).id);
        // 처음 켰을 때 지금 곳에 들어가는 것도 '고름'으로 친다(다음부터 바로 게임 화면)
        if (!Papers.choose(this, p)) return;
        if (moved && ReefWall.isSet(this)) toast("홈 화면으로 나가면 " + p.place() + "(" + p.title + ")로 바뀌어요");
        openPaper(p);
    }

    /** 접힌 땅 펼치기: 조각이 넉넉하면 내고 지도에서 펼치는 연출, 모자라면 얼마나 더 필요한지 */
    private void unfold(Paper p) {
        int have = Pieces.balance(this), cost = p.unfoldCost();
        if (have < cost) {
            toast("종이 조각이 " + (cost - have) + "개 더 필요해요. 장소에서 놀면 조각이 모여요");
            return;
        }
        if (!Pieces.unfold(this, p.land(), cost)) return;
        map.playUnfold(p);
        toast("접힌 땅을 펼쳤어요!");
        // 연출이 끝나면 목록도 새로 그린다
        map.postDelayed(() -> { if (!isFinishing()) build(); }, WorldMap.UNFOLD_MS + 250);
    }

    /** 종이 조각 안내 카드: 잔고 + 장소마다 버는 법 + 쓰는 곳 */
    private View piecesCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(PaperUi.card(d, CARD, 0xB09FE3CF, false, 0));
        c.setPadding((int) (16 * d), (int) (14 * d), (int) (16 * d), (int) (14 * d));
        c.addView(text("종이 조각 " + Pieces.balance(this) + "개", 17, INK, true));
        StringBuilder sb = new StringBuilder();
        for (Paper p : Papers.ALL) {
            if (p.earnHow() == null || !Papers.open(this, p)) continue;
            if (sb.length() > 0) sb.append("\n");
            sb.append("· ").append(p.place()).append(": ").append(p.earnHow());
        }
        TextView how = text(sb.toString(), 12.5f, SUB, false);
        how.setPadding(0, (int) (6 * d), 0, (int) (6 * d));
        c.addView(how);
        c.addView(text("모은 조각으로 지도의 접힌 땅을 펼치고, 풀단지 가게에서 지도 꾸미기·장소 선물을 살 수 있어요. 장소마다 하루 " + Pieces.DAILY_CAP + "개까지 모여요.", 12, SUB, false));
        c.addView(button("풀단지 가게", 0xFFFFE08A, v -> startActivity(new Intent(this, PieceShopActivity.class))));
        return c;
    }

    private TextView title(String s, int marker) {
        TextView t = text(s, 18, INK, true);
        t.setBackground(PaperUi.marker(d, marker));
        t.setPadding((int) (2 * d), 0, (int) (4 * d), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = (int) (4 * d);
        t.setLayoutParams(lp);
        return t;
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
            c.drawRoundRect(in, in, w - in, h - in, 3 * dd, 3 * dd, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * dd);
            p.setColor(0xFFC9B48C);
            p.setPathEffect(new DashPathEffect(new float[]{6 * dd, 5 * dd}, 0));
            c.drawRoundRect(in + 4 * dd, in + 4 * dd, w - in - 4 * dd, h - in - 4 * dd, 3 * dd, 3 * dd, p);
            p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);
            // 가운데 작은 가위(오려 낼 자리)
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.6f * dd);
            float cx = w / 2, cy = h / 2, s = 9 * dd;
            c.drawCircle(cx - s * 0.9f, cy - s * 0.4f, s * 0.4f, p);
            c.drawCircle(cx - s * 0.9f, cy + s * 0.4f, s * 0.4f, p);
            c.drawLine(cx - s * 0.55f, cy - s * 0.22f, cx + s * 1.5f, cy + s * 0.4f, p);
            c.drawLine(cx - s * 0.55f, cy + s * 0.22f, cx + s * 1.5f, cy - s * 0.4f, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    // ── 화면 도구 ──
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
        b.setTextSize(14);
        b.setTypeface(Font.get(this));
        b.setBackground(PaperUi.button(d, color));
        b.setOnClickListener(l);
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (48 * d));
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
        body.addView(v, new LinearLayout.LayoutParams(1, (int) (dp * d)));
    }

    private void toast(String s) {
        Font.toast(this, s, false);
    }
}
