package com.jh.garden;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.jh.paperkit.PaperKit;

import java.util.ArrayList;
import java.util.List;

/**
 * 도감: 본 품종을 종이 표본첩처럼 한 칸씩(테이프로 붙인 꽃 카드 + 이름). 코드로만 그린다.
 * 줄마다 COLS칸, 높이는 품종 수에 맞춘다(스크롤은 바깥 ScrollView).
 */
final class BookView extends View {
    static final int COLS = 3;
    private final List<Integer> kinds = new ArrayList<>();
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path path = new android.graphics.Path();
    private final FlowerArt art;
    private final RectF r = new RectF();

    BookView(Context c, Garden g) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        kinds.addAll(g.book);
        art = new FlowerArt(p, d);
        tp.setTypeface(Font.get(c));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setColor(MainActivity.INK);
    }

    private float cellH() { return 150 * d; }

    @Override
    protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws);
        int rows = Math.max(1, (kinds.size() + COLS - 1) / COLS);
        setMeasuredDimension(w, (int) (rows * cellH() + 8 * d));
    }

    @Override
    protected void onDraw(Canvas c) {
        float cw = getWidth() / (float) COLS, ch = cellH();
        for (int i = 0; i < kinds.size(); i++) {
            float x = (i % COLS) * cw, y = (i / COLS) * ch;
            r.set(x + 5 * d, y + 6 * d, x + cw - 5 * d, y + ch - 4 * d);
            // 카드: 그림자 + 종이 + 위쪽 테이프
            p.setColor(0x1F000000);
            c.drawRoundRect(r.left + d, r.top + 2.5f * d, r.right + d, r.bottom + 2.5f * d, 8 * d, 8 * d, p);
            p.setColor(MainActivity.CARD);
            c.drawRoundRect(r, 8 * d, 8 * d, p);
            float deg = (i * 37 % 7) - 3;
            PaperKit.tape(c, p, path, d, r.centerX(), r.top + 2 * d, 38 * d, 12 * d, deg, 0xB3F6DD8E);
            Garden.Gene g = Garden.Gene.ofKind(kinds.get(i));
            Garden.Flower f = new Garden.Flower(g, 1);
            art.draw(c, f, r.centerX(), r.bottom - 30 * d, ch * 0.62f, 0, 0, 0);
            String name = g.name();
            float ts = 12 * d;
            tp.setTextSize(ts);
            while (tp.measureText(name) > r.width() - 8 * d && ts > 8 * d) tp.setTextSize(ts -= 0.5f * d);
            c.drawText(name, r.centerX(), r.bottom - 10 * d, tp);
        }
    }

    /** 모은 성질 수: 색·모양·무늬·꽃잎 수 */
    static int[] traits(Garden g) {
        java.util.Set<Integer> col = new java.util.HashSet<>(), sh = new java.util.HashSet<>(), pat = new java.util.HashSet<>(), pet = new java.util.HashSet<>();
        for (int k : g.book) {
            Garden.Gene x = Garden.Gene.ofKind(k);
            col.add(x.color());
            sh.add(x.shape());
            pat.add(x.pattern());
            pet.add(x.petals());
        }
        return new int[]{col.size(), sh.size(), pat.size(), pet.size()};
    }
}
