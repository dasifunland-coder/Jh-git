package com.jh.idlewarrior;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * 게임 전체가 함께 쓰는 UI 색과 틀. 리뉴얼(여백이) 뒤로는 스크랩북: 크라프트 판 위 크림 종이, 단추·탭은 마스킹테이프 알약,
 * 칸은 오린 종이 카드, 구분선은 점선 오림선. 색은 Paper World 파스텔(남색 잉크·코랄·버터·하늘·민트·라일락).
 * (예전 도트 나무 테두리·무쇠 모드는 리뉴얼 때 지웠다)
 */
public final class Ui {
    private Ui() { }

    /** 예전 도트·무쇠 모드 자리. 이제 늘 종이라 아무 뜻이 없다(옛 코드가 값을 넣어도 무시) */
    public static boolean pixel, iron;
    static int wdk() { return NIGHT; }
    static int wmd() { return KRAFT; }
    static int wlt() { return KRAFT_LT; }
    static int sdk() { return 0xFFB9A7E8; }
    static int slt() { return 0xFFFFFFFF; }

    // ---------- 색 체계 ----------
    /** 남색 밤 종이(머리띠), 크라프트 판(창 테두리) */
    public static final int NIGHT = 0xFF3B3D97, KRAFT = 0xFFD9C4A3, KRAFT_LT = 0xFFE8D9BF, KRAFT_DK = 0xFFB89F7C;
    public static final int OUTLINE = 0xFF2A2160;
    public static final int WOOD_DK = NIGHT, WOOD = KRAFT, WOOD_LT = KRAFT_LT;
    // 크림 종이 (창 안쪽·설명 칸)
    public static final int PARCH = 0xFFFFF8EC, PARCH_DK = 0xFFF3EEFC, PARCH_EDGE = 0xFFC9BCEB, PARCH_LT = 0xFFFFFDF8;
    // 강조(예전 금 장식 자리): 버터 노랑
    public static final int GOLD = 0xFFFFD34D, GOLD_LT = 0xFFFFE9B0, GOLD_DK = 0xFFE0A93A;
    // 글자: 남색 잉크 세 단계 + 강조
    public static final int INK = 0xFF33325A, INK2 = 0xFF5D5F86, MUTED = 0xFF8C88A8, CREAM = 0xFFFFF6E6,
            GOLD_TXT = 0xFFB0702A, RED_TXT = 0xFFD9605A, BLUE_TXT = 0xFF3F6FB0;
    public static final int CORAL = 0xFFFF7A6B;
    // 단추(마스킹테이프) 색: 쓰임새별로 하나씩
    public static final int BTN = 0xFFF3E6CF,      // 기본 (크라프트 테이프)
            BTN_GOLD = 0xFFFBE38E,                   // 색종이 조각을 쓰는 핵심 동작 (버터)
            BTN_STEEL = 0xFFDDE3EA,                  // 회색 테이프
            BTN_MOSS = 0xFFBFE6CB,                   // 켜고 끄기 (민트)
            BTN_ARCANE = 0xFFD9CCF5,                 // 종이 옷 (라일락)
            BTN_EMBER = 0xFFFFC2B5,                  // 새로 오리기·뽑기 (코랄)
            BTN_ROSE = 0xFFF6B8C6,                   // 초기화 같은 조심할 일 (분홍)
            BTN_SKY = 0xFFC2DDF3;                    // 바탕화면 (하늘)

    public static final int PANEL = 0, CARD = 1, BUTTON = 2, TAB_ON = 3, TAB_OFF = 4, BANNER = 5, RIBBON = 6, SLOT = 7, RULE = 8, PLAQUE = 9;

    public static int mix(int a, int b, float k) {
        int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * k));
        int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * k));
        int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * k));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static Paint grain;

    /** 종이 결 무늬(96칸 바둑판을 반복). 밝은 섬유와 어두운 얼룩이 반투명으로 섞여 어느 색 위에도 얹힌다. */
    static Paint grainPaint() {
        if (grain != null) return grain;
        int n = 96;
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            int v = Paper.hash(x, y, 1) - 128 + (Paper.hash(x / 6, y, 3) - 128) / 2;
            px[y * n + x] = v > 0 ? ((v * 22 / 192) << 24) | 0xFFFFFF : ((-v * 20 / 192) << 24) | 0x2A2160;
        }
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888);
        grain = new Paint();
        grain.setShader(new android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT));
        return grain;
    }

    /** 틀 하나. kind는 위 상수, color는 바탕색, unit은 기준 한 칸(dp 2쯤)의 픽셀 크기. */
    public static final class Frame extends Drawable {
        private final int kind, unit;
        public int color, edge;
        public boolean sel;
        private boolean pressed;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final Path path = new Path();

        public Frame(int kind, int color, int unit) { this(kind, color, 0, unit); }

        /** edge: 테두리 색 (0이면 바탕색에서 만든다). 장비 등급 색 등에 쓴다. */
        public Frame(int kind, int color, int edge, int unit) {
            this.kind = kind; this.color = color; this.edge = edge; this.unit = Math.max(1, unit);
        }

        @Override public boolean isStateful() { return kind == BUTTON || kind == SLOT; }

        @Override protected boolean onStateChange(int[] st) {
            boolean pr = false;
            for (int s : st) if (s == android.R.attr.state_pressed) pr = true;
            if (pr == pressed) return false;
            pressed = pr;
            invalidateSelf();
            return true;
        }

        /** 번지는 그림자 + 종이 한 장(둥근 네모) */
        private void sheet(Canvas c, float l, float t, float r, float b, float rad, int col, float lift) {
            if (r <= l || b <= t) return;
            if (lift > 0) {
                p.setShader(null);
                p.setColor(0x262A2160);
                rf.set(l + lift * 0.3f, t + lift, r + lift * 0.3f, b + lift);
                c.drawRoundRect(rf, rad, rad, p);
            }
            p.setColor(col);
            rf.set(l, t, r, b);
            c.drawRoundRect(rf, rad, rad, p);
        }

        /** 마스킹테이프 알약: 양 끝이 톱니로 찢긴 반투명 띠 */
        private void tape(Canvas c, float l, float t, float r, float b, int col, float lift) {
            if (r <= l || b <= t) return;
            float h = b - t, z = Math.max(2f, h / 7f);
            path.reset();
            path.moveTo(l + z, t);
            path.lineTo(r - z, t);
            int n = Math.max(3, (int) (h / (z * 1.4f)));
            for (int i = 1; i <= n; i++) path.lineTo(i % 2 == 1 ? r : r - z, t + h * i / n);
            path.lineTo(l + z, b);
            for (int i = 1; i <= n; i++) path.lineTo(i % 2 == 1 ? l : l + z, b - h * i / n);
            path.close();
            p.setShader(null);
            if (lift > 0) {
                p.setColor(0x222A2160);
                c.save();
                c.translate(lift * 0.3f, lift);
                c.drawPath(path, p);
                c.restore();
            }
            p.setColor(col);
            c.drawPath(path, p);
            // 테이프 결: 위 밝은 띠, 가는 세로 섬유
            p.setColor(0x33FFFFFF);
            c.drawRect(l + z, t + 1, r - z, t + h * 0.32f, p);
        }

        private void dashed(Canvas c, float l, float r, float y, int col) {
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, unit * 0.7f));
            p.setColor(col);
            p.setPathEffect(new DashPathEffect(new float[]{unit * 3, unit * 2}, 0));
            c.drawLine(l, y, r, y, p);
            p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);
        }

        @Override public void draw(Canvas c) {
            drawFrame(c);
            Rect b = getBounds();
            float u = unit;
            if (kind == PANEL || kind == CARD || kind == PLAQUE) c.drawRect(b.left + u, b.top + u, b.right - u, b.bottom - u, grainPaint());
            // 큰 창은 위 두 귀퉁이를 마스킹테이프로 붙인다
            if (kind == PANEL) {
                Paper.tape(c, p, path, b.left + 7 * u, b.top + 5 * u, 34 * u, 11 * u, -38, Paper.TAPE_LAV);
                Paper.tape(c, p, path, b.right - 7 * u, b.top + 5 * u, 34 * u, 11 * u, 38, Paper.TAPE_BUTTER);
                p.setShader(null);
            }
        }

        private void drawFrame(Canvas c) {
            Rect b = getBounds();
            float l = b.left, t = b.top, r = b.right, bt = b.bottom, u = unit;
            switch (kind) {
                case PANEL: {   // 스크랩북: 크라프트 판 + 크림 속지, 속지 가장자리는 살짝 들뜬 그림자
                    sheet(c, l, t, r, bt, 6 * u, KRAFT, 3 * u);
                    p.setColor(0x14000000);
                    for (float y = t + 3 * u; y < bt - 3 * u; y += 5 * u) c.drawRect(l + 2 * u, y, r - 2 * u, y + 0.5f * u, p);   // 판 골판지 결
                    sheet(c, l + 5 * u, t + 5 * u, r - 5 * u, bt - 5 * u, 3 * u, color, 1.5f * u);
                    break;
                }
                case CARD: {   // 오린 종이 카드
                    int e = edge != 0 ? edge : mix(color, PARCH_EDGE, 0.6f);
                    sheet(c, l, t, r, bt, 2.5f * u, sel ? CORAL : e, 1.2f * u);
                    sheet(c, l + u, t + u, r - u, bt - u, 2 * u, color, 0);
                    break;
                }
                case BUTTON: {   // 마스킹테이프 알약
                    int col = pressed ? mix(color, OUTLINE, 0.12f) : color;
                    float o = pressed ? u * 0.8f : 0;
                    tape(c, l + u, t + u + o, r - u, bt - 2 * u + o, col, pressed ? 0 : 1.6f * u);
                    if (sel) {
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeWidth(u * 1.2f);
                        p.setColor(CORAL);
                        rf.set(l + 2 * u, t + 1.5f * u, r - 2 * u, bt - 2.5f * u);
                        c.drawRoundRect(rf, 2 * u, 2 * u, p);
                        p.setStyle(Paint.Style.FILL);
                    }
                    break;
                }
                case TAB_ON: {   // 고른 탭: 코랄 테이프가 위로 살짝 솟음
                    tape(c, l, t, r, bt, color == PARCH || color == 0 ? 0xFFFFB3A8 : color, 1.4f * u);
                    break;
                }
                case TAB_OFF: {   // 안 고른 탭: 남색 종이 테이프(크림 글자)
                    tape(c, l, t + 2 * u, r, bt, 0xFF6E70B0, 0.8f * u);
                    break;
                }
                case BANNER: {   // 머리띠: 남색 밤 종이 띠 + 흰 점선 바느질
                    sheet(c, l, t, r, bt, 3 * u, NIGHT, 1.5f * u);
                    p.setColor(0x22FFFFFF);
                    c.drawRect(l + 2 * u, t + u, r - 2 * u, t + (bt - t) * 0.35f, p);
                    dashed(c, l + 4 * u, r - 4 * u, bt - 2.2f * u, 0x88FFFFFF);
                    break;
                }
                case RIBBON: {   // 쪽지: 버터 테이프 띠
                    tape(c, l, t, r, bt, color, 1.2f * u);
                    break;
                }
                case SLOT: {   // 칸: 둥근 종이 딱지
                    int e = edge != 0 ? edge : 0xFFC9BCEB;
                    sheet(c, l, t, r, bt, 3 * u, sel ? CORAL : e, 1.2f * u);
                    sheet(c, l + 1.5f * u, t + 1.5f * u, r - 1.5f * u, bt - 1.5f * u, 2.5f * u, color, 0);
                    p.setColor(0x26FFFFFF);
                    c.drawRect(l + 2 * u, t + 2 * u, r - 2 * u, t + (bt - t) * 0.4f, p);
                    break;
                }
                case RULE: {   // 점선 오림선
                    dashed(c, l, r, bt - 1.5f * u, PARCH_EDGE);
                    break;
                }
                case PLAQUE: {   // 크림 카드
                    sheet(c, l, t, r, bt, 3 * u, edge != 0 ? edge : PARCH_EDGE, 1.5f * u);
                    sheet(c, l + u, t + u, r - u, bt - u, 2.5f * u, color, 0);
                    break;
                }
            }
        }

        @Override public void getOutline(Outline o) {
            o.setRoundRect(getBounds(), unit * 3f);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
