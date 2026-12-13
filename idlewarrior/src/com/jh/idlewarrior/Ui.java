package com.jh.idlewarrior;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * 게임 전체가 함께 쓰는 UI 색과 틀. 도트 판타지 RPG 느낌으로 나무 테두리·양피지·청동 칸·금 장식을 그린다.
 * 도트 모드에서는 모서리가 계단진 칸 단위로, 아니면 같은 색으로 둥글게 그린다.
 */
public final class Ui {
    private Ui() { }

    /** 지금 도트 모드인지. 메뉴·메인 화면이 새로 그릴 때 맞춰 준다. */
    public static boolean pixel = true;
    /** 어두운 중세 모드: 나무 테두리 대신 무쇠·돌 테두리, 금 징 대신 은 징 */
    public static boolean iron = true;
    static int wdk() { return iron ? 0xFF1E2024 : WOOD_DK; }
    static int wmd() { return iron ? 0xFF41454C : WOOD; }
    static int wlt() { return iron ? 0xFF6E747D : WOOD_LT; }
    static int sdk() { return iron ? 0xFF5A5F68 : GOLD_DK; }
    static int slt() { return iron ? 0xFFE2E6EC : GOLD_LT; }

    // ---------- 색 체계 ----------
    // 나무 (창 테두리·꺼진 탭·머리띠)
    public static final int OUTLINE = 0xFF1C110A, WOOD_DK = 0xFF3E2716, WOOD = 0xFF6B4329, WOOD_LT = 0xFF94623A;
    // 양피지 (창 안쪽·설명 칸)
    public static final int PARCH = 0xFFF2E2BC, PARCH_DK = 0xFFE4CD9C, PARCH_EDGE = 0xFFB48E5C, PARCH_LT = 0xFFFBF1D8;
    // 금 장식
    public static final int GOLD = 0xFFE9B543, GOLD_LT = 0xFFFFE491, GOLD_DK = 0xFF9A6418;
    // 글자: 잉크 세 단계 + 강조
    public static final int INK = 0xFF3A2414, INK2 = 0xFF5E4229, MUTED = 0xFF8C7052, CREAM = 0xFFFFF3D6,
            GOLD_TXT = 0xFF9A5A00, RED_TXT = 0xFFA4322A, BLUE_TXT = 0xFF2F5C9A;
    // 단추 바탕: 쓰임새별로 색을 하나씩 정해 둔다
    public static final int BTN = 0xFFE8D2A2,      // 기본 (양피지빛)
            BTN_GOLD = 0xFFF1C462,                   // 돈을 쓰는 핵심 동작
            BTN_STEEL = 0xFFC9D0D6,                  // 강철 단추
            BTN_MOSS = 0xFFBFD198,                   // 켜고 끄기
            BTN_ARCANE = 0xFFCDBDE6,                 // 전직·도트
            BTN_EMBER = 0xFFEFAE7A,                  // 환생·뽑기
            BTN_ROSE = 0xFFE7B3A6,                   // 초기화 같은 위험한 일
            BTN_SKY = 0xFFB9CDE6;                    // 바탕화면 전장

    public static final int PANEL = 0, CARD = 1, BUTTON = 2, TAB_ON = 3, TAB_OFF = 4, BANNER = 5, RIBBON = 6, SLOT = 7, RULE = 8, PLAQUE = 9;

    public static int mix(int a, int b, float k) {
        int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * k));
        int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * k));
        int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * k));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static Paint grain;

    /** 종이 결 무늬(64칸 바둑판을 반복). 밝은 섬유와 어두운 얼룩이 반투명으로 섞여 어느 색 위에도 얹힌다. */
    static Paint grainPaint() {
        if (grain != null) return grain;
        int n = 96;
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            int v = Paper.hash(x, y, 1) - 128 + (Paper.hash(x / 6, y, 3) - 128) / 2;
            px[y * n + x] = v > 0 ? ((v * 24 / 192) << 24) | 0xFFF6E8 : ((-v * 28 / 192) << 24) | 0x3A2414;
        }
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888);
        grain = new Paint();
        grain.setShader(new android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT));
        return grain;
    }

    /** 틀 하나. kind는 위 상수, color는 바탕색, unit은 도트 한 칸의 픽셀 크기. */
    public static final class Frame extends Drawable {
        private final int kind, unit;
        public int color, edge;
        public boolean sel;
        private boolean pressed;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final android.graphics.Path tapePath = new android.graphics.Path();
        private boolean px;

        public Frame(int kind, int color, int unit) { this(kind, color, 0, unit); }

        /** edge: 테두리 색 (0이면 바탕색에서 만든다). 장비 등급·수련 갈래 색에 쓴다. */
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

        /** 계단 모서리 네모 (cut칸만큼 깎음). 도트가 아니면 둥근 네모. */
        private void box(Canvas c, float l, float t, float r, float b, int cut, int col) {
            if (r <= l || b <= t) return;
            p.setColor(col);
            float u = unit;
            if (!px) {
                rf.set(l, t, r, b);
                float rad = cut * u * 1.8f;
                c.drawRoundRect(rf, rad, rad, p);
                return;
            }
            p.setAntiAlias(false);
            if (cut <= 0) { c.drawRect(l, t, r, b, p); p.setAntiAlias(true); return; }
            for (int k = 0; k <= cut; k++) {
                float dx = (cut - k) * u, dy = k * u;
                if (k == cut) dx = 0;
                c.drawRect(l + dx, t + dy, r - dx, b - dy, p);
                if (k == cut) break;
            }
            // 계단 사이를 메운다: cut=2면 (2,0)(1,1)(0,2) 세 겹
            p.setAntiAlias(true);
        }

        private void hline(Canvas c, float l, float r, float y, int col) {
            if (r <= l) return;
            p.setColor(col);
            p.setAntiAlias(!px);
            c.drawRect(l, y, r, y + unit, p);
            p.setAntiAlias(true);
        }

        private void stud(Canvas c, float x, float y) {
            float u = unit;
            if (px) {
                box(c, x - u, y - u, x + u, y + u, 0, sdk());
                box(c, x - u, y - u, x, y, 0, slt());
            } else {
                p.setColor(sdk());
                c.drawCircle(x, y, u * 1.3f, p);
                p.setColor(slt());
                c.drawCircle(x - u * 0.35f, y - u * 0.35f, u * 0.6f, p);
            }
        }

        @Override public void draw(Canvas c) {
            drawFrame(c);
            // 페이퍼 모드: 틀 위에 종이 결을 얇게 덮는다(테두리 한 칸 안쪽만)
            if (Paper.ON && kind != RULE) {
                Rect b = getBounds();
                c.drawRect(b.left + unit, b.top + unit, b.right - unit, b.bottom - unit, grainPaint());
            }
            // 큰 창은 위 두 귀퉁이를 마스킹테이프로 붙인다
            if (Paper.ON && kind == PANEL) {
                Rect b = getBounds();
                float u = unit;
                Paper.tape(c, p, tapePath, b.left + 7 * u, b.top + 5 * u, 34 * u, 11 * u, -38, Paper.TAPE_LAV);
                Paper.tape(c, p, tapePath, b.right - 7 * u, b.top + 5 * u, 34 * u, 11 * u, 38, Paper.TAPE_BUTTER);
                p.setShader(null);
            }
        }

        private void drawFrame(Canvas c) {
            px = Ui.pixel;
            Rect b = getBounds();
            float l = b.left, t = b.top, r = b.right, bt = b.bottom, u = unit;
            switch (kind) {
                case PANEL: {
                    box(c, l, t, r, bt, 2, OUTLINE);
                    box(c, l + u, t + u, r - u, bt - u, 2, wmd());
                    // 나무 결: 위는 밝게, 아래는 어둡게, 띠 안쪽에 결 줄
                    hline(c, l + 3 * u, r - 3 * u, t + u, wlt());
                    hline(c, l + 3 * u, r - 3 * u, bt - 2 * u, wdk());
                    for (int k = 0; k * 23 * u < r - l - 12 * u; k++) {
                        float gx = l + 8 * u + k * 23 * u;
                        hline(c, gx, Math.min(r - 6 * u, gx + (6 + (k * 7) % 9) * u), t + 3 * u, wdk());
                        hline(c, gx + 9 * u, Math.min(r - 6 * u, gx + (15 + (k * 5) % 7) * u), bt - 4 * u, wdk());
                    }
                    box(c, l + 4 * u, t + 4 * u, r - 4 * u, bt - 4 * u, 1, OUTLINE);
                    box(c, l + 5 * u, t + 5 * u, r - 5 * u, bt - 5 * u, 1, color);
                    hline(c, l + 6 * u, r - 6 * u, t + 5 * u, mix(color, wdk(), 0.22f));
                    // 양피지 얼룩: 드문드문 조금 어두운 점
                    if (px) {
                        int spot = mix(color, PARCH_EDGE, 0.28f);
                        for (float y = t + 10 * u; y < bt - 10 * u; y += 9 * u)
                            for (float x = l + 10 * u; x < r - 10 * u; x += 11 * u) {
                                int h = (int) (x * 31 + y * 17) * 1103515245 + 12345;
                                if (((h >>> 16) & 7) == 0) { p.setColor(spot); p.setAntiAlias(false); c.drawRect(x, y, x + u, y + u, p); }
                            }
                        p.setAntiAlias(true);
                    }
                    stud(c, l + 2.5f * u, t + 2.5f * u); stud(c, r - 2.5f * u, t + 2.5f * u);
                    stud(c, l + 2.5f * u, bt - 2.5f * u); stud(c, r - 2.5f * u, bt - 2.5f * u);
                    break;
                }
                case CARD: {
                    int e = edge != 0 ? edge : mix(color, INK, 0.38f);
                    box(c, l, t, r, bt, 1, e);
                    box(c, l + u, t + u, r - u, bt - u, 0, color);
                    hline(c, l + u, r - u, t + u, mix(color, INK, 0.12f));   // 살짝 파인 느낌
                    hline(c, l + u, r - u, bt - 2 * u, mix(color, 0xFFFFFFFF, 0.35f));
                    if (sel) { box(c, l, t, r, bt, 1, GOLD_DK); box(c, l + u, t + u, r - u, bt - u, 0, color); }
                    break;
                }
                case BUTTON: {
                    int e = edge != 0 ? edge : mix(color, OUTLINE, 0.62f);
                    box(c, l, t, r, bt, 1, sel ? GOLD_DK : e);
                    float in = sel ? 2 * u : u;
                    if (sel) box(c, l + u, t + u, r - u, bt - u, 0, GOLD);
                    if (pressed) {
                        box(c, l + in, t + in, r - in, bt - in, 0, mix(color, OUTLINE, 0.18f));
                        hline(c, l + in, r - in, t + in, mix(color, OUTLINE, 0.38f));
                    } else {
                        box(c, l + in, t + in, r - in, bt - in, 0, mix(color, OUTLINE, 0.3f));        // 아래 그림자 두 줄
                        box(c, l + in, t + in, r - in, bt - in - 2 * u, 0, color);
                        hline(c, l + in, r - in, t + in, mix(color, 0xFFFFFFFF, 0.55f));            // 윗빛
                        p.setColor(mix(color, 0xFFFFFFFF, 0.55f));
                        if (px) { p.setAntiAlias(false); c.drawRect(l + in, t + in, l + in + u, bt - in - 3 * u, p); p.setAntiAlias(true); }
                    }
                    break;
                }
                case TAB_ON: {
                    box(c, l, t, r, bt + 2 * u, 1, OUTLINE);
                    box(c, l + u, t + u, r - u, bt + 2 * u, 0, color);
                    hline(c, l + 2 * u, r - 2 * u, t + u, GOLD);
                    hline(c, l + 2 * u, r - 2 * u, t + 2 * u, GOLD_LT);
                    break;
                }
                case TAB_OFF: {
                    box(c, l, t + 2 * u, r, bt, 1, OUTLINE);
                    box(c, l + u, t + 3 * u, r - u, bt - u, 0, wmd());
                    hline(c, l + u, r - u, t + 3 * u, wlt());
                    hline(c, l + u, r - u, bt - 2 * u, wdk());
                    break;
                }
                case BANNER: {
                    box(c, l, t, r, bt, 1, OUTLINE);
                    box(c, l + u, t + u, r - u, bt - u, 0, wdk());
                    hline(c, l + u, r - u, t + u, wmd());
                    hline(c, l + 2 * u, r - 2 * u, bt - 2 * u, GOLD_DK);
                    break;
                }
                case RIBBON: {
                    box(c, l, t, r, bt, 1, GOLD_DK);
                    box(c, l + u, t + u, r - u, bt - u, 0, color);
                    hline(c, l + 2 * u, r - 2 * u, t + u, mix(color, 0xFFFFFFFF, 0.5f));
                    float cy = (t + bt) / 2;
                    // 양 끝 금 마름모
                    for (float x : new float[]{l + 4 * u, r - 4 * u}) {
                        box(c, x - u, cy - 2 * u, x + u, cy + 2 * u, 0, GOLD_DK);
                        box(c, x - 2 * u, cy - u, x + 2 * u, cy + u, 0, GOLD_DK);
                        box(c, x - u, cy - u, x + u, cy + u, 0, GOLD_LT);
                    }
                    break;
                }
                case SLOT: {
                    int e = edge != 0 ? edge : 0xFF7A5A34;
                    box(c, l, t, r, bt, 1, sel ? GOLD : e);
                    box(c, l + u, t + u, r - u, bt - u, 0, sel ? GOLD_LT : mix(e, 0xFFFFFFFF, 0.25f));
                    box(c, l + 2 * u, t + 2 * u, r - 2 * u, bt - 2 * u, 0, color);
                    hline(c, l + 2 * u, r - 2 * u, t + 2 * u, mix(color, OUTLINE, 0.35f));
                    break;
                }
                case RULE: {
                    float y = bt - 2 * u;
                    hline(c, l, r, y, PARCH_EDGE);
                    hline(c, l, r, y + u, mix(PARCH_EDGE, 0xFFFFFFFF, 0.55f));
                    break;
                }
                case PLAQUE: {
                    // 어두운 바탕에 얹는 양피지 판 (메인 화면 도감 줄)
                    box(c, l, t, r, bt, 1, OUTLINE);
                    box(c, l + u, t + u, r - u, bt - u, 0, edge != 0 ? edge : wlt());
                    box(c, l + 2 * u, t + 2 * u, r - 2 * u, bt - 2 * u, 0, color);
                    hline(c, l + 2 * u, r - 2 * u, t + 2 * u, mix(color, 0xFFFFFFFF, 0.45f));
                    break;
                }
            }
        }

        @Override public void getOutline(Outline o) {
            Rect b = getBounds();
            if (Ui.pixel) o.setRect(b); else o.setRoundRect(b, unit * 2f);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
