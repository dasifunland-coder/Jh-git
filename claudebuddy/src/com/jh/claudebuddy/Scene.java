package com.jh.claudebuddy;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.text.TextPaint;

import java.util.Calendar;

/**
 * 도트 방 한 칸과 작업 친구(로봇)를 그린다.
 * 작은 비트맵(가로 72칸)에 점으로 그린 뒤 흐림 없이 크게 늘리고, 말풍선 글자만 큰 화면에 바로 쓴다.
 *
 * 방 배치(왼쪽→오른쪽): 책상과 노트북(일할 때) · 가운데(생각·읽기·부르기·기뻐하기) · 방석(잘 때).
 * 자세가 바뀌면 친구가 그 자리로 걸어간다.
 */
public class Scene {
    public static final int LW = 72;          // 작은 그림 가로 칸 수

    final Brain brain;
    int w, h, lh, s;                           // 화면 크기, 작은 그림 세로 칸, 한 칸 크기(px)
    int floorY;                                // 바닥 줄(작은 그림 좌표)
    Bitmap low;
    Canvas lc;
    final Paint p = new Paint();
    final Paint up = new Paint();              // 늘릴 때(흐림 없이)
    final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final TextPaint sp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);

    // 친구 위치·걷기
    float bx = 34;                             // 몸 가운데 x(작은 그림 좌표)
    int face = 1;                              // 1 오른쪽, -1 왼쪽
    float walkGoal = 34;
    long walkPause = 0;
    long tapAt = -1;
    long t0 = -1;
    public float hourOverride = -1;            // 시험용 시각

    // 색
    static final int OUT = 0xFF2B1D2A, BODY = 0xFFD97757, BODY_HI = 0xFFF0A07E, BODY_LO = 0xFFAE5238,
            FACE = 0xFF231C33, EYE = 0xFFFFF1DC, BELLY = 0xFFF6C8A8, LEG = 0xFF5B3A44;

    public Scene(Brain b) {
        brain = b;
        up.setFilterBitmap(false);
        up.setAntiAlias(false);
        p.setAntiAlias(false);
        tp.setColor(0xFF2B1D2A);
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        sp.setColor(0xFF8A7A80);
    }

    public void size(int width, int height) {
        if (width <= 0 || height <= 0) return;
        w = width; h = height;
        s = Math.max(1, Math.round(width / (float) LW));
        lh = (int) Math.ceil(height / (float) s);
        floorY = Math.round(lh * 0.80f);
        low = Bitmap.createBitmap(LW, lh, Bitmap.Config.ARGB_8888);
        lc = new Canvas(low);
        tp.setTextSize(s * 3.3f);
        sp.setTextSize(s * 2.3f);
    }

    public void tap() { tapAt = now; }

    long now;

    public void draw(Canvas c, long nowMs, boolean connected) {
        if (low == null) return;
        now = nowMs;
        if (t0 < 0) t0 = nowMs;
        double t = (nowMs - t0) / 1000.0;
        Brain.Pose pose = brain.pose(nowMs);
        float hour = hourOverride >= 0 ? hourOverride : hourNow();
        boolean night = hour < 6.5f || hour >= 19f;

        room(t, night, pose);

        // 자세마다 서 있을 곳
        float goal;
        switch (pose) {
            case TYPE: goal = 17; break;
            case SLEEP: goal = 56; break;
            case WALK: goal = wander(nowMs); break;
            default: goal = 38;
        }
        float dt = 0.1f;
        boolean moving = Math.abs(goal - bx) > 0.6f;
        if (moving) {
            float step = Math.min(Math.abs(goal - bx), 9f * dt);
            face = goal > bx ? 1 : -1;
            bx += step * face;
        }
        int frame = (int) (t * 3) % 2;
        boolean tapped = tapAt >= 0 && nowMs - tapAt < 1500;
        if (moving) robot(Math.round(bx), floorY, moving ? Brain.Pose.WALK : pose, (int) (t * 6) % 2, night, t, true);
        else robot(Math.round(bx), floorY, tapped ? Brain.Pose.DONE : pose, frame, night, t, false);
        if (pose == Brain.Pose.TYPE) deskFront(night, t, !moving);

        c.drawBitmap(low, new Rect(0, 0, LW, lh), new Rect(0, 0, LW * s, lh * s), up);

        String text = tapped ? "안녕하세요!" : brain.bubble(nowMs, connected);
        if (text != null) bubble(c, text, brain.sub(nowMs, connected), Math.round(bx));
    }

    static float hourNow() {
        Calendar k = Calendar.getInstance();
        return k.get(Calendar.HOUR_OF_DAY) + k.get(Calendar.MINUTE) / 60f;
    }

    /** 산책할 때 다음 갈 곳(가끔 멈춰 선다). */
    float wander(long nowMs) {
        if (Math.abs(walkGoal - bx) < 0.7f) {
            if (walkPause == 0) walkPause = nowMs + 2500 + (long) (Math.random() * 4000);
            if (nowMs > walkPause) {
                walkPause = 0;
                walkGoal = 12 + (float) Math.random() * 50;
            }
        }
        return walkGoal;
    }

    // ---------------- 작은 그림 도구 ----------------
    void r(int x, int y, int ww, int hh, int col) {
        p.setColor(col);
        lc.drawRect(x, y, x + ww, y + hh, p);
    }

    void dot(int x, int y, int col) { r(x, y, 1, 1, col); }

    static int mix(int a, int b, float k) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * k) << 16) | ((int) (ag + (bg - ag) * k) << 8) | (int) (ab + (bb - ab) * k);
    }

    // ---------------- 방 ----------------
    void room(double t, boolean night, Brain.Pose pose) {
        int top = night ? 0xFF1B1E33 : 0xFF6E7FA6, bottom = night ? 0xFF2E2C4A : 0xFFB9B6CF;
        // 벽: 띠 모양 그라데이션(도트 느낌으로 4칸씩)
        for (int y = 0; y < floorY; y += 4) r(0, y, LW, 4, mix(top, bottom, y / (float) floorY));
        // 벽 아래 걸레받이
        r(0, floorY - 2, LW, 2, night ? 0xFF3A3458 : 0xFF9C93B5);
        // 바닥 나무 판
        int f1 = night ? 0xFF4A3646 : 0xFF9C7462, f2 = night ? 0xFF412F3F : 0xFF8E6656;
        for (int y = floorY; y < lh; y++) r(0, y, LW, 1, ((y - floorY) / 3) % 2 == 0 ? f1 : f2);
        for (int y = floorY; y < lh; y += 3) for (int x = ((y / 3) * 13) % 17; x < LW; x += 17) dot(x, y, night ? 0xFF33263A : 0xFF7A5446);

        // 창문(위쪽 시계를 피해 화면 1/3쯤)
        int wy = Math.round(lh * 0.30f), wx = 8, ww = 26, wh = 22;
        r(wx - 1, wy - 1, ww + 2, wh + 2, 0xFF2A2236);
        int sky1 = night ? 0xFF0E1630 : 0xFF8FC6EA, sky2 = night ? 0xFF243565 : 0xFFDCEFF6;
        for (int y = 0; y < wh; y += 2) r(wx, wy + y, ww, 2, mix(sky1, sky2, y / (float) wh));
        if (night) {
            // 달
            r(wx + 18, wy + 3, 4, 4, 0xFFFFF0C8); r(wx + 17, wy + 4, 1, 2, 0xFFFFF0C8); r(wx + 22, wy + 4, 1, 2, 0xFFFFF0C8);
            r(wx + 20, wy + 3, 2, 2, mix(sky1, sky2, 3f / wh)); // 초승달 그림자
            int[][] st = {{3, 4}, {9, 2}, {13, 8}, {5, 13}, {11, 16}, {21, 14}, {16, 18}, {2, 19}};
            for (int i = 0; i < st.length; i++) {
                boolean on = Math.sin(t * 1.3 + i * 2.1) > -0.3;
                if (on) dot(wx + st[i][0], wy + st[i][1], 0xFFEDE6FF);
            }
        } else {
            r(wx + 4, wy + 5, 7, 2, 0xFFFFFFFF); r(wx + 6, wy + 4, 4, 1, 0xFFFFFFFF);
            int cx = (int) ((t * 0.6) % (ww + 10)) - 5;
            for (int i = 0; i < 6; i++) if (cx + i >= 0 && cx + i < ww) dot(wx + cx + i, wy + 12, 0xFFFFFFFF);
            r(wx + 19, wy + 2, 4, 4, 0xFFFFE89A);
        }
        r(wx + ww / 2, wy, 1, wh, 0xFF2A2236);       // 창살
        r(wx, wy + wh / 2, ww, 1, 0xFF2A2236);
        r(wx - 2, wy + wh + 1, ww + 4, 2, 0xFF6B4E5E); // 창턱
        // 창턱 화분
        r(wx + 2, wy + wh - 2, 4, 3, 0xFFB5674A);
        r(wx + 3, wy + wh - 5, 1, 3, 0xFF5E9C5A); r(wx + 1, wy + wh - 6, 2, 2, 0xFF6FB26A); r(wx + 4, wy + wh - 7, 2, 3, 0xFF6FB26A);

        // 오른쪽 벽 선반과 액자
        int sx = 46, sy = wy + 4;
        r(sx, sy + 8, 20, 1, 0xFF6B4E5E);
        r(sx + 2, sy + 3, 2, 5, 0xFFE0B354); r(sx + 4, sy + 2, 2, 6, 0xFF7FA8C9); r(sx + 6, sy + 4, 2, 4, 0xFFC9706B);
        r(sx + 12, sy + 5, 5, 3, 0xFF8BB38A); dot(sx + 14, sy + 4, 0xFF8BB38A);
        r(sx + 3, sy - 10, 12, 8, 0xFF2A2236); r(sx + 4, sy - 9, 10, 6, night ? 0xFF3D4A6E : 0xFF9FC2D6);
        r(sx + 5, sy - 6, 3, 3, 0xFFD97757); r(sx + 9, sy - 7, 4, 4, 0xFF6F8F6A);

        // 책상(뒤판·다리) - 노트북은 친구 앞에 따로 그린다
        int dx = 7, dy = floorY - 9;
        r(dx, dy, 22, 2, 0xFF7A5446);
        r(dx + 1, dy + 2, 2, 7, 0xFF5E3F3A); r(dx + 19, dy + 2, 2, 7, 0xFF5E3F3A);
        // 밤엔 스탠드 불빛
        r(dx + 1, dy - 7, 1, 7, 0xFF4B3A48); r(dx - 1, dy - 9, 5, 2, night ? 0xFFFFD37A : 0xFF8C7A86);
        if (night) { r(dx - 1, dy, 7, 1, 0xFFB0805E); }

        // 방석(잠자리)
        int px = 48, py = floorY - 1;
        r(px, py, 16, 3, 0xFF8A6FB0); r(px + 1, py - 1, 14, 1, 0xFFA58BCB); r(px + 2, py + 3, 12, 1, 0xFF6C5390);
    }

    /** 책상 앞판과 노트북 뒷면(친구 몸 앞을 가린다). */
    void deskFront(boolean night, double t, boolean typing) {
        int dx = 7, dy = floorY - 9;
        // 노트북: 화면 뒷면이 보이게
        r(dx + 6, dy - 5, 11, 5, 0xFF8C93A8); r(dx + 7, dy - 4, 9, 3, 0xFFA7AEC2);
        dot(dx + 11, dy - 3, typing && ((int) (t * 2) % 2 == 0) ? 0xFFFFE6A0 : 0xFFD8DCE8);
        r(dx + 4, dy - 1, 15, 1, 0xFF5D6276);
        r(dx, dy, 22, 2, 0xFF7A5446); r(dx, dy + 2, 22, 1, 0xFF5E3F3A);
        // 컵
        r(dx + 18, dy - 3, 3, 3, 0xFFEDE3D6); dot(dx + 21, dy - 2, 0xFFEDE3D6);
        if ((int) (t * 2) % 3 == 0) dot(dx + 19, dy - 5, 0xFFCFC6D6);
    }

    // ---------------- 친구(로봇) ----------------
    /**
     * cx = 몸 가운데, footY = 발바닥 줄. 몸 크기 가로 14 · 세로 약 20칸.
     */
    void robot(int cx, int footY, Brain.Pose pose, int f, boolean night, double t, boolean walking) {
        int x = cx - 7;
        int lift = 0;                              // 뛰어오름
        boolean sit = pose == Brain.Pose.SLEEP;
        boolean chair = pose == Brain.Pose.TYPE && !walking;
        if (chair) {   // 높은 의자에 앉아 노트북 너머로 얼굴이 보이게
            r(cx - 4, footY - 7, 8, 2, 0xFF6B4E5E); r(cx - 3, footY - 5, 1, 5, 0xFF4B3A48); r(cx + 2, footY - 5, 1, 5, 0xFF4B3A48);
            lift = 6; sit = true;
        }
        if (pose == Brain.Pose.DONE && f == 1) lift = 3;
        if (walking && f == 1) lift = 1;
        int y = footY - 20 - lift + (sit && !chair ? 3 : 0);

        int glow;
        switch (pose) {
            case ASK: glow = ((int) (t * 4) % 2 == 0) ? 0xFFFF5A5A : 0xFF7A2A2A; break;
            case DONE: glow = 0xFF7CF29A; break;
            case SLEEP: glow = 0xFF5A4A66; break;
            case WALK: glow = 0xFFB0A8C8; break;
            default: glow = ((int) (t * 3) % 2 == 0) ? 0xFFFFD25A : 0xFFB08A2A;
        }

        // 그림자
        if (!chair) r(cx - 6, footY, 12, 1, night ? 0xFF2A1F2C : 0xFF6E4C40);

        // 다리
        if (!sit) {
            int l1 = walking && f == 0 ? -1 : 0, l2 = walking && f == 1 ? -1 : 0;
            r(x + 4, y + 17 + l1, 2, 3 - l1, LEG);
            r(x + 8, y + 17 + l2, 2, 3 - l2, LEG);
            r(x + 3, y + 19, 3, 1, OUT); r(x + 8, y + 19, 3, 1, OUT);
        }

        // 안테나
        r(x + 6, y + 1, 1, 2, OUT);
        r(x + 5, y, 3, 1, glow); dot(x + 6, y - 1, glow);

        // 머리(테두리 → 몸색 → 얼굴 화면)
        r(x, y + 4, 14, 9, OUT); r(x + 1, y + 3, 12, 11, OUT);
        r(x + 1, y + 4, 12, 9, BODY); r(x + 1, y + 4, 12, 1, BODY_HI); r(x + 1, y + 12, 12, 1, BODY_LO);
        r(x + 2, y + 5, 10, 6, FACE);

        // 눈
        eyes(x, y, pose, f, t);

        // 몸통
        r(x + 2, y + 13, 10, 5, OUT);
        r(x + 3, y + 13, 8, 4, BODY); r(x + 5, y + 14, 4, 2, BELLY);
        if (pose == Brain.Pose.TYPE || pose == Brain.Pose.READ || pose == Brain.Pose.THINK)
            dot(x + 7, y + 15, ((int) (t * 5) % 2 == 0) ? 0xFFFFD25A : BELLY);   // 일하는 표시등

        arms(x, y, pose, f, t);

        // 자세별 소품
        switch (pose) {
            case THINK: {
                int k = (int) (t * 2) % 4;
                for (int i = 0; i < 3; i++) if (i <= k - 1 || k == 0 && i == 0) {
                    int ox = x + 13 + i * 2, oy = y + 2 - i * 3;
                    r(ox, oy, 1 + i / 2 + 1, 1 + i / 2 + 1, 0xFFEDE6FF);
                }
                break;
            }
            case ASK: {
                int ex = x + 15, ey = y - 6;
                r(ex, ey, 2, 4, 0xFFFFD25A); r(ex, ey + 5, 2, 2, 0xFFFFD25A);
                break;
            }
            case DONE: {
                int[] cs = {0xFFFF8A8A, 0xFF8AD0FF, 0xFFFFE07A, 0xFF9AF2A8, 0xFFD7A0FF};
                for (int i = 0; i < 10; i++) {
                    double ph = (t * 0.8 + i * 0.137) % 1.0;
                    int ox = cx - 12 + (i * 7) % 25, oy = y - 10 + (int) (ph * 22);
                    dot(ox + (int) (Math.sin(t * 3 + i) * 1.5), oy, cs[i % cs.length]);
                }
                break;
            }
            case SLEEP: {
                for (int i = 0; i < 3; i++) {
                    double ph = (t * 0.35 + i / 3.0) % 1.0;
                    int zx = x + 10 + (int) (ph * 4), zy = y - (int) (ph * 12);
                    int col = mix(0xFFEDE6FF, night ? 0xFF2E2C4A : 0xFFB9B6CF, (float) ph);
                    if (i == 0) bigZ(zx, zy, col); else smallZ(zx, zy, col);
                }
                break;
            }
            default:
        }
    }

    void eyes(int x, int y, Brain.Pose pose, int f, double t) {
        boolean blink = ((int) (t * 10) % 37) == 0;
        int ey = y + 7;
        switch (pose) {
            case SLEEP:
                r(x + 4, ey + 1, 2, 1, EYE); r(x + 8, ey + 1, 2, 1, EYE); return;
            case DONE:   // ^ ^
                dot(x + 4, ey + 1, EYE); dot(x + 5, ey, EYE); dot(x + 6, ey + 1, EYE);
                dot(x + 8, ey + 1, EYE); dot(x + 9, ey, EYE); dot(x + 10, ey + 1, EYE);
                return;
            case TYPE:
                ey += 1; break;               // 키보드를 내려다봄
            case THINK:
                ey -= 1; break;               // 위를 올려다봄
            default:
        }
        int shift = 0;
        if (pose == Brain.Pose.READ) shift = (int) (t * 2) % 3 - 1;   // 글을 따라 좌우로
        if (blink) { r(x + 4 + shift, ey + 1, 2, 1, EYE); r(x + 8 + shift, ey + 1, 2, 1, EYE); return; }
        r(x + 4 + shift, ey, 2, 2, EYE); r(x + 8 + shift, ey, 2, 2, EYE);
        if (pose == Brain.Pose.ASK) { dot(x + 3, ey + 3, 0xFFFF8FA0); dot(x + 11, ey + 3, 0xFFFF8FA0); }  // 볼
    }

    void arms(int x, int y, Brain.Pose pose, int f, double t) {
        switch (pose) {
            case TYPE: {   // 두 팔을 앞으로 번갈아 톡톡
                int a = (int) (t * 8) % 2;
                r(x, y + 13 + a, 2, 3, OUT); r(x + 1, y + 13 + a, 1, 2, BODY);
                r(x + 12, y + 14 - a, 2, 3, OUT); r(x + 12, y + 14 - a, 1, 2, BODY);
                return;
            }
            case READ: {   // 종이를 가슴 앞에 들고 읽기
                r(x + 1, y + 13, 2, 3, OUT); r(x + 11, y + 13, 2, 3, OUT);
                r(x + 3, y + 12, 8, 6, 0xFFF7F1E6); r(x + 3, y + 12, 8, 1, 0xFFFFFFFF);
                for (int i = 0; i < 3; i++) r(x + 4, y + 14 + i * 1, (i == 2 ? 4 : 6), 1, i == 1 ? 0xFFB8AFC0 : 0xFFCCC4D2);
                return;
            }
            case THINK: {  // 한 팔은 턱에
                r(x, y + 13, 2, 4, OUT); r(x + 1, y + 13, 1, 3, BODY);
                r(x + 11, y + 11, 2, 3, OUT); r(x + 11, y + 11, 1, 2, BODY);
                return;
            }
            case ASK: {    // 손 번쩍 흔들기
                r(x, y + 13, 2, 4, OUT); r(x + 1, y + 13, 1, 3, BODY);
                int wave = f == 0 ? 0 : 1;
                r(x + 13 + wave, y + 6, 2, 7, OUT); r(x + 13 + wave, y + 7, 1, 5, BODY);
                r(x + 13 + wave, y + 5, 3, 2, BODY_HI);
                return;
            }
            case DONE: {   // 만세
                r(x - 1, y + 7, 2, 7, OUT); r(x - 1, y + 8, 1, 5, BODY);
                r(x + 13, y + 7, 2, 7, OUT); r(x + 14, y + 8, 1, 5, BODY);
                return;
            }
            case SLEEP: {
                r(x + 1, y + 14, 2, 3, OUT); r(x + 11, y + 14, 2, 3, OUT);
                return;
            }
            default: {     // 걷기: 팔 흔들기
                int a = f;
                r(x, y + 13 + a, 2, 4, OUT); r(x + 1, y + 13 + a, 1, 3, BODY);
                r(x + 12, y + 14 - a, 2, 4, OUT); r(x + 12, y + 14 - a, 1, 3, BODY);
            }
        }
    }

    void bigZ(int x, int y, int col) {
        r(x, y, 4, 1, col); dot(x + 2, y + 1, col); dot(x + 1, y + 2, col); r(x, y + 3, 4, 1, col);
    }

    void smallZ(int x, int y, int col) {
        bigZ(x, y, col);
    }

    // ---------------- 말풍선(큰 화면에 바로) ----------------
    void bubble(Canvas c, String text, String sub, int cxLow) {
        float pad = s * 1.6f;
        float maxW = w * 0.86f - pad * 2;
        String line = TextUtils.ellipsize(text, tp, maxW, TextUtils.TruncateAt.END).toString();
        String sl = sub == null ? "" : TextUtils.ellipsize(sub, sp, maxW, TextUtils.TruncateAt.END).toString();
        float tw = Math.max(tp.measureText(line), sp.measureText(sl));
        float bw = tw + pad * 2;
        float th = tp.getTextSize() * 1.15f, sh = sl.isEmpty() ? 0 : sp.getTextSize() * 1.35f;
        float bh = pad * 1.5f + th + sh;
        float headTop = (floorY - 24) * s;
        float bottom = headTop - s * 6;
        float cx = cxLow * s;
        float left = Math.max(s * 2, Math.min(w - s * 2 - bw, cx - bw / 2));
        // 칸에 맞춰(도트 느낌)
        left = Math.round(left / s) * s;
        float top = Math.round((bottom - bh) / s) * s;
        bw = Math.round(bw / s) * s;
        bottom = top + Math.round(bh / s) * s;

        int fill = 0xFFFFF6EA, out = 0xFF2B1D2A;
        // 계단 모서리 사각형(테두리 한 칸)
        stepRect(c, left - s, top - s, left + bw + s, bottom + s, out);
        stepRect(c, left, top, left + bw, bottom, fill);
        // 꼬리
        float tx = Math.max(left + s * 2, Math.min(left + bw - s * 3, Math.round(cx / s) * s - s));
        bp.setColor(out);
        c.drawRect(tx - s, bottom, tx + s * 3, bottom + s * 2, bp);
        c.drawRect(tx, bottom + s * 2, tx + s * 2, bottom + s * 3, bp);
        c.drawRect(tx + s, bottom + s * 3, tx + s * 2, bottom + s * 4, bp);
        bp.setColor(fill);
        c.drawRect(tx, bottom - s, tx + s * 2, bottom + s, bp);
        c.drawRect(tx + s, bottom + s, tx + s * 2, bottom + s * 2, bp);

        float ty = top + pad * 0.6f + tp.getTextSize();
        c.drawText(line, left + pad, ty, tp);
        if (!sl.isEmpty()) c.drawText(sl, left + pad, ty + sh, sp);
    }

    void stepRect(Canvas c, float l, float t, float rr, float b, int col) {
        bp.setColor(col);
        c.drawRect(l + s, t, rr - s, b, bp);
        c.drawRect(l, t + s, rr, b - s, bp);
    }
}
