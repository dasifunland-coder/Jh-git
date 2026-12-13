package com.jh.ferry;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

/**
 * 초점 흐림 층. PaperKit.Focus처럼 k배 작은 캔버스에 그리지만, 키울 때 한 번에 1/k배로 늘리지 않고
 * 2배로 그린 것을 k배로 줄인 뒤 두 배씩 여러 번 키운다(이중선형을 거듭 → 부드러운 흐림). 한 번에 6배 넘게 키우면 비스듬한 윤곽이
 * 원래 픽셀 크기의 계단으로 보인다(밤 먼 언덕에서 확인). 마지막 단계(절반 크기)는 begin 때 한 번만 만들고,
 * draw는 그것을 두 배로 붙이기만 한다.
 */
final class SoftFocus {
    private Bitmap small, half;
    private float k, hk;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Rect src = new Rect(), dst = new Rect();
    private int w, h;

    /** w×h 영역을 k배로 작게 그릴 캔버스(원래 좌표로 그리면 된다). 다 그린 뒤 finish() */
    Canvas begin(int w, int h, float k) {
        this.w = w; this.h = h; this.k = k;
        // 2배로 그려 두고 finish에서 k배로 줄인다(1픽셀보다 가는 테두리 빛이 구슬처럼 끊겨 보이지 않게)
        int bw = Math.max(1, (int) (w * k * 2)), bh = Math.max(1, (int) (h * k * 2));
        if (small == null || small.getWidth() != bw || small.getHeight() != bh) small = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        else small.eraseColor(0);
        Canvas c = new Canvas(small);
        c.scale(k * 2, k * 2);
        return c;
    }

    /** 작은 그림을 두 배씩 키워 절반 크기까지 만든다 */
    void finish() {
        Bitmap cur = up(small, Math.max(1, (int) (w * k)), Math.max(1, (int) (h * k)), null);
        float s = k;
        while (s * 2 < 0.5f + 1e-3f) {
            s *= 2;
            cur = up(cur, Math.max(1, (int) (w * s)), Math.max(1, (int) (h * s)), cur);
        }
        hk = Math.min(0.5f, s * 2);
        Bitmap last = up(cur, Math.max(1, (int) (w * hk)), Math.max(1, (int) (h * hk)), null);
        cur.recycle();
        if (half != null && half != last) half.recycle();
        half = last;
    }

    private Bitmap up(Bitmap from, int tw, int th, Bitmap recycle) {
        Bitmap to = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
        src.set(0, 0, from.getWidth(), from.getHeight());
        dst.set(0, 0, tw, th);
        new Canvas(to).drawBitmap(from, src, dst, paint);
        if (recycle != null) recycle.recycle();
        return to;
    }

    /** 흐린 그림을 (x,y)에 원래 크기로 붙인다. alpha 0~1 */
    void draw(Canvas c, float x, float y, float alpha) {
        if (half == null) return;
        c.save();
        c.translate(x, y);
        c.scale(1 / hk, 1 / hk);
        paint.setAlpha((int) (255 * alpha));
        c.drawBitmap(half, 0, 0, paint);
        paint.setAlpha(255);
        c.restore();
    }
}
