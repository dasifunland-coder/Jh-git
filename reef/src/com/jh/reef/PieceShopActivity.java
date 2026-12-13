package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 풀단지 가게 화면: 종이 조각으로 지도 꾸미기·장소 선물을 산다(규칙 PieceShop, reef/WORLD.md 15절).
 * 맨 위에 가게 주인 풀단지(지도장이 책상 위 풀단지)와 한마디, 접힌 땅이 남아 있으면 펼치기를 먼저 권한다.
 * 실제 돈 결제·광고는 여기 없다.
 */
public class PieceShopActivity extends Activity {
    private static final int PAPER = MainActivity.PAPER, CARD = MainActivity.CARD, INK = MainActivity.INK, SUB = MainActivity.SUB;
    private LinearLayout root;
    private float d;
    private String say;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        ScrollView sv = new ScrollView(this);
        sv.setBackground(PaperUi.background(d, PAPER, 0));
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * d);
        root.setPadding(pad, (int) (18 * d), pad, (int) (28 * d));
        sv.addView(root);
        setContentView(sv);
        getWindow().setStatusBarColor(PAPER);
        getWindow().setNavigationBarColor(PAPER);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        Papers.settle(this);
        build();
    }

    private void build() {
        root.removeAllViews();
        int have = Pieces.balance(this);
        Paper land = nextLand();
        if (say == null) {
            say = land != null && have < land.unfoldCost() + 6
                    ? "어서 와요, 벽지기. 접힌 땅부터 펴는 걸 권해요. 남는 조각은 여기서 붙이고요."
                    : "어서 와요, 벽지기. 찢긴 데는 내가 붙여 둘게요. 오늘은 뭘 붙여 볼까요?";
        }
        root.addView(new Keeper(this, say, have), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (150 * d)));
        gap(10);

        if (land != null) {
            LinearLayout c = card(0xB0E0566F);
            c.addView(text("먼저: 접힌 땅 펼치기", 16, INK));
            c.addView(sub("지도의 접힌 땅은 종이 조각 " + land.unfoldCost() + "개로 펼쳐요. 새 장소가 그 자리에 와요. (지금 " + have + "개)"));
            c.addView(button(have >= land.unfoldCost() ? "지도로 가서 펼치기" : "지도 보기", have >= land.unfoldCost() ? 0xFFFFE08A : MainActivity.LINE, v -> MainActivity.openShelf(this)));
            root.addView(c);
            gap(16);
        }

        root.addView(head("지도 꾸미기", 0x669FE3CF));
        root.addView(sub("한 번 사면 계속 써요. 테이프는 하나만 붙고, 스티커·테두리는 붙였다 뗄 수 있어요."));
        gap(6);
        for (PieceShop.Item i : PieceShop.DECOR) { root.addView(row(i)); gap(8); }

        gap(10);
        root.addView(head("장소 선물", 0x66FFE08A));
        root.addView(sub("조각 사이 가장자리를 건너 장소로 보내요. 장소마다 하루 한 번씩 살 수 있어요."));
        gap(6);
        for (PieceShop.Item i : PieceShop.gifts(this)) { root.addView(row(i)); gap(8); }

        gap(10);
        root.addView(head("곧 들어와요", 0x66B9A7E8));
        LinearLayout soon = card(0);
        soon.addView(sub("· 벽지 골목: 옛 무늬 종이공 하나 더\n· 전사의 언덕: 떠돌이 전사 인형 카드(다른 장소에 손님으로)\n· 스크랩북 빈 페이지: 모든 장소 도감을 한 권에\n· 종이배 나루가 펼쳐지면: 장소끼리 선물 배"));
        root.addView(soon);
    }

    /** 맨 앞 아직 접힌 땅(없으면 null) */
    private Paper nextLand() {
        for (Paper p : Papers.ALL) if (p.land() != null && !Papers.open(this, p)) return p;
        return null;
    }

    private View row(PieceShop.Item i) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setBackground(PaperUi.row(d, CARD));
        c.setPadding((int) (10 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
        c.addView(new Icon(this, i), new LinearLayout.LayoutParams((int) (54 * d), (int) (54 * d)));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding((int) (10 * d), 0, (int) (8 * d), 0);
        mid.addView(text(i.place != null ? i.name + " · " + i.place : i.name, 14.5f, INK));
        TextView ds = sub(i.desc);
        ds.setTextSize(12);
        mid.addView(ds);
        c.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        String label;
        int col;
        boolean enabled = true;
        int have = Pieces.balance(this);
        if (i.kind == PieceShop.KIND_GIFT) {
            boolean done = PieceShop.boughtToday(this, i);
            label = done ? "내일 또" : i.price + "조각";
            col = done ? MainActivity.LINE : have >= i.price ? 0xFFFFE08A : MainActivity.LINE;
            enabled = !done;
        } else if (!PieceShop.owned(this, i)) {
            label = i.price + "조각";
            col = have >= i.price ? 0xFFFFE08A : MainActivity.LINE;
        } else if (i.kind == PieceShop.KIND_TAPE) {
            boolean on = PieceShop.tapeOn(this, i);
            label = on ? "붙어 있음" : "붙이기";
            col = on ? 0xFFF6A6B8 : MainActivity.MINT;
            enabled = !on;
        } else {
            boolean on = PieceShop.on(this, i);
            label = on ? "떼기" : "붙이기";
            col = on ? 0xFFF6A6B8 : MainActivity.MINT;
        }
        Button b = button(label, col, v -> act(i));
        b.setEnabled(enabled);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (88 * d), (int) (40 * d));
        c.addView(b, lp);
        return c;
    }

    private void act(PieceShop.Item i) {
        if (i.kind != PieceShop.KIND_GIFT && PieceShop.owned(this, i)) {
            if (i.kind == PieceShop.KIND_TAPE) PieceShop.useTape(this, i); else PieceShop.toggle(this, i);
            say = "꾹 눌러 붙였어요. 지도에서 확인해 봐요.";
            build();
            return;
        }
        switch (PieceShop.buy(this, i)) {
            case PieceShop.OK:
                say = i.kind == PieceShop.KIND_GIFT ? i.place + "에 " + i.name + "을(를) 보냈어요. 가서 봐요!" : i.name + ", 지도에 붙여 뒀어요.";
                break;
            case PieceShop.NO_PIECES:
                say = "조각이 " + (i.price - Pieces.balance(this)) + "개 모자라요. 장소에서 놀다 오면 금방이에요.";
                break;
            case PieceShop.CANT:
                say = i.place + "이(가) 꽉 차서 지금은 못 보내요. 조각은 그대로예요.";
                break;
            default:
                say = "그건 벌써 있어요.";
        }
        build();
    }

    // ── 가게 주인 풀단지 + 말풍선 + 잔고 ──
    static final class Keeper extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String say;
        private final int have;
        private final float d;

        Keeper(Context c, String say, int have) {
            super(c);
            this.say = say;
            this.have = have;
            d = c.getResources().getDisplayMetrics().density;
            tp.setTypeface(Font.get(c));
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            // 풀단지: 크림색 단지 + 나무 뚜껑 + 꽂힌 풀솔 + 펀치 구멍 눈
            float cx = 54 * d, by = h - 14 * d, jw = 70 * d, jh = 74 * d;
            p.setColor(0x26000000);
            c.drawOval(cx - jw * 0.55f, by - 6 * d, cx + jw * 0.6f, by + 6 * d, p);
            p.setColor(0xFFB0805A);
            c.save();
            c.rotate(14, cx, by - jh);
            c.drawRoundRect(cx + 6 * d, by - jh - 34 * d, cx + 12 * d, by - jh + 6 * d, 3 * d, 3 * d, p);
            p.setColor(0xFFF3D9A4);
            c.drawRoundRect(cx + 3 * d, by - jh - 46 * d, cx + 15 * d, by - jh - 30 * d, 4 * d, 4 * d, p);
            c.restore();
            Path jar = new Path();
            jar.moveTo(cx - jw * 0.36f, by - jh);
            jar.cubicTo(cx - jw * 0.62f, by - jh * 0.6f, cx - jw * 0.58f, by, cx - jw * 0.3f, by);
            jar.lineTo(cx + jw * 0.3f, by);
            jar.cubicTo(cx + jw * 0.58f, by, cx + jw * 0.62f, by - jh * 0.6f, cx + jw * 0.36f, by - jh);
            jar.close();
            c.save();
            c.translate(2 * d, 3 * d);
            p.setColor(0x2A1B2A3A);
            c.drawPath(jar, p);
            c.restore();
            p.setColor(0xFFFFFBF2);
            c.drawPath(jar, p);
            p.setColor(0xFFF6A6B8);
            c.drawRect(cx - jw * 0.5f, by - jh * 0.42f, cx + jw * 0.5f, by - jh * 0.30f, p);
            p.setColor(0xFFC9A27A);
            c.drawRoundRect(cx - jw * 0.42f, by - jh - 8 * d, cx + jw * 0.42f, by - jh + 4 * d, 4 * d, 4 * d, p);
            p.setColor(0xFF14304A);
            c.drawCircle(cx - 11 * d, by - jh * 0.62f, 3.2f * d, p);
            c.drawCircle(cx + 11 * d, by - jh * 0.62f, 3.2f * d, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.8f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawArc(new RectF(cx - 6 * d, by - jh * 0.6f, cx + 6 * d, by - jh * 0.48f), 20, 140, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x66F6A6B8);
            c.drawCircle(cx - 19 * d, by - jh * 0.52f, 4 * d, p);
            c.drawCircle(cx + 19 * d, by - jh * 0.52f, 4 * d, p);
            // 풀 방울
            p.setColor(0xFFFFFBF2);
            c.drawOval(cx + jw * 0.28f, by - jh - 2 * d, cx + jw * 0.40f, by - jh + 12 * d, p);

            // 이름표
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTextSize(11 * d);
            tp.setColor(0xFF8A7A66);
            c.drawText("풀단지 가게", cx, 14 * d, tp);

            // 말풍선
            RectF bub = new RectF(112 * d, 22 * d, w - 4 * d, h - 30 * d);
            p.setColor(0x22000000);
            c.drawRoundRect(bub.left + 2 * d, bub.top + 3 * d, bub.right + 2 * d, bub.bottom + 3 * d, 14 * d, 14 * d, p);
            p.setColor(0xFFFFFBF2);
            c.drawRoundRect(bub, 14 * d, 14 * d, p);
            Path tail = new Path();
            tail.moveTo(bub.left, bub.bottom - 26 * d);
            tail.lineTo(bub.left - 14 * d, bub.bottom - 10 * d);
            tail.lineTo(bub.left + 4 * d, bub.bottom - 12 * d);
            tail.close();
            c.drawPath(tail, p);
            tp.setTextAlign(Paint.Align.LEFT);
            tp.setTextSize(13.5f * d);
            tp.setColor(0xFF14304A);
            float y = bub.top + 24 * d;
            for (String line : wrap(say, bub.width() - 26 * d)) {
                c.drawText(line, bub.left + 13 * d, y, tp);
                y += 19 * d;
            }
            // 잔고 알약
            String s = "종이 조각 " + have + "개";
            tp.setTextSize(13 * d);
            float pw = tp.measureText(s) + 40 * d, py = h - 24 * d;
            RectF pill = new RectF(w - 4 * d - pw, py, w - 4 * d, py + 24 * d);
            p.setColor(0xFFFFE08A);
            c.drawRoundRect(pill, 12 * d, 12 * d, p);
            WorldMap.scrapIcon(c, p, pill.left + 15 * d, pill.centerY(), 7 * d, d);
            tp.setColor(0xFF14304A);
            c.drawText(s, pill.left + 28 * d, pill.centerY() + 4.5f * d, tp);
        }

        private java.util.List<String> wrap(String s, float max) {
            java.util.List<String> out = new java.util.ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : s.split(" ")) {
                String t = line.length() == 0 ? word : line + " " + word;
                if (tp.measureText(t) > max && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); }
                else line = new StringBuilder(t);
            }
            if (line.length() > 0) out.add(line.toString());
            return out;
        }
    }

    // ── 상품 아이콘: 테이프 두 줄·스티커·테두리 조각·선물 꾸러미 ──
    static final class Icon extends View {
        private final PieceShop.Item i;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Icon(Context c, PieceShop.Item i) { super(c); this.i = i; }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight();
            p.setColor(0xFFF7ECD3);
            c.drawRoundRect(0, 0, w, h, 6 * d, 6 * d, p);
            switch (i.kind) {
                case PieceShop.KIND_TAPE:
                    PaperUi.tape(c, p, path, d, w * 0.5f, h * 0.36f, w * 0.8f, 13 * d, -12, i.look[0] | 0xFF000000);
                    PaperUi.tape(c, p, path, d, w * 0.5f, h * 0.66f, w * 0.8f, 13 * d, 10, i.look[1] | 0xFF000000);
                    break;
                case PieceShop.KIND_STICKER:
                    WorldMap.sticker(c, p, i.look[0], i.look[1], w / 2, h / 2, Math.min(w, h) * 0.34f, d);
                    break;
                case PieceShop.KIND_FRAME:
                    WorldMap.frameStrip(c, p, new RectF(4 * d, 4 * d, w - 4 * d, h - 4 * d), i.look, d);
                    break;
                default:
                    gift(c, w, h, d);
            }
        }

        private void gift(Canvas c, float w, float h, float d) {
            // 오린 종이 꾸러미 + 끈 매듭(지도 선물)
            RectF r = new RectF(w * 0.2f, h * 0.32f, w * 0.8f, h * 0.84f);
            p.setColor(0x22000000);
            c.drawRect(r.left + 2 * d, r.top + 3 * d, r.right + 2 * d, r.bottom + 3 * d, p);
            boolean sea = i.id.startsWith("reef");
            p.setColor(sea ? 0xFF9FD0F5 : 0xFFF6C9D2);
            c.drawRect(r, p);
            p.setColor(0xFFE0566F);
            c.drawRect(r.centerX() - 2 * d, r.top, r.centerX() + 2 * d, r.bottom, p);
            c.drawRect(r.left, r.centerY() - 2 * d, r.right, r.centerY() + 2 * d, p);
            c.drawOval(r.centerX() - 10 * d, r.top - 7 * d, r.centerX(), r.top + 2 * d, p);
            c.drawOval(r.centerX(), r.top - 7 * d, r.centerX() + 10 * d, r.top + 2 * d, p);
        }
    }

    // ── 화면 도구 ──
    private LinearLayout card(int tape) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(PaperUi.card(d, CARD, tape, false, 0));
        c.setPadding((int) (16 * d), (int) (14 * d), (int) (16 * d), (int) (14 * d));
        return c;
    }

    private TextView head(String s, int marker) {
        TextView t = text(s, 18, INK);
        t.setBackground(PaperUi.marker(d, marker));
        t.setPadding((int) (2 * d), 0, (int) (4 * d), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = (int) (4 * d);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Font.get(this));
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private TextView sub(String s) {
        TextView t = text(s, 12.5f, SUB);
        t.setPadding(0, (int) (4 * d), 0, (int) (2 * d));
        return t;
    }

    private Button button(String s, int color, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(INK);
        b.setTextSize(13);
        b.setTypeface(Font.get(this));
        b.setBackground(PaperUi.button(d, color));
        b.setOnClickListener(l);
        b.setStateListAnimator(null);
        b.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (44 * d));
        lp.topMargin = (int) (8 * d);
        b.setLayoutParams(lp);
        return b;
    }

    private void gap(float dp) {
        View v = new View(this);
        root.addView(v, new LinearLayout.LayoutParams(1, (int) (dp * d)));
    }
}
