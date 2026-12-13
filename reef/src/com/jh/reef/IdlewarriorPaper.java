package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.jh.idlewarrior.IdlewarriorBridge;
import com.jh.idlewarrior.Kiri;

/** 세 번째 벽지 "떠돌이 전사": 홈 화면에서 종이 전사가 혼자 몬스터와 싸우는 방치형. 코드는 idlewarrior/ 폴더(IdlewarriorBridge로 연결) */
final class IdlewarriorPaper extends Paper {
    static final String ID = "idlewarrior";

    IdlewarriorPaper() {
        super(ID, "떠돌이 전사", "오린 종이 전사가 내 홈 화면에서 알아서 몬스터와 싸워요. 빈 곳을 톡 하면 베고, 위쪽 막대를 누르면 성장·장비 메뉴가 열려요.",
                null, R.drawable.idlewarrior_thumb);
    }

    @Override PaperScene scene(Context c, float density, boolean preview) { return IdlewarriorBridge.scene(c, density, preview); }

    @Override Class<? extends Activity> screen() { return IdlewarriorActivity.class; }

    @Override String status(Context c) { return IdlewarriorBridge.status(c); }

    @Override String place() { return "전사의 언덕"; }

    /** 풀빛 언덕 두 겹 + 깃발 + 게임 속 종이 전사와 슬라임(게임의 코드 종이 그림 그대로) */
    @Override void drawPlace(Canvas c, Paint p, RectF r, float d) {
        float w = r.width(), h = r.height(), l = r.left, t = r.top;
        Path back = new Path();
        back.moveTo(l + w * 0.08f, t + h * 0.80f);
        back.quadTo(l + w * 0.30f, t + h * 0.22f, l + w * 0.62f, t + h * 0.46f);
        back.quadTo(l + w * 0.80f, t + h * 0.32f, l + w * 0.94f, t + h * 0.80f);
        back.close();
        WorldMap.layer(c, p, back, 0xFF8FB46A, d);
        Path front = new Path();
        front.moveTo(l + w * 0.04f, t + h * 0.84f);
        front.quadTo(l + w * 0.50f, t + h * 0.50f, l + w * 0.96f, t + h * 0.84f);
        front.close();
        WorldMap.layer(c, p, front, 0xFFB7D489, d);
        // 언덕 꼭대기 깃발
        float fx = l + w * 0.30f, fy = t + h * 0.36f;
        p.setColor(0xFF6E4A30);
        c.drawRect(fx - 0.9f * d, fy, fx + 0.9f * d, fy + h * 0.16f, p);
        Path flag = new Path();
        flag.moveTo(fx + 0.9f * d, fy);
        flag.lineTo(fx + 12 * d, fy + 3.5f * d);
        flag.lineTo(fx + 0.9f * d, fy + 7 * d);
        flag.close();
        WorldMap.layer(c, p, flag, 0xFFD9483B, d);
        Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        float sz = h * 0.42f, gy = t + h * 0.80f;
        Bitmap hero = Kiri.bitmap("px_c01_idle"), mon = Kiri.bitmap("px_m_mushroom");
        if (hero != null) c.drawBitmap(hero, null, new RectF(l + w * 0.36f - sz * 0.45f, gy - sz * 0.9f, l + w * 0.36f + sz * 0.55f, gy + sz * 0.1f), bp);
        if (mon != null) c.drawBitmap(mon, null, new RectF(l + w * 0.68f - sz * 0.32f, gy - sz * 0.62f, l + w * 0.68f + sz * 0.32f, gy + sz * 0.02f), bp);
    }

    @Override String earnHow() { return "사냥·보스·스테이지"; }

    @Override void earnPieces(Context c) { IdlewarriorBridge.pieces(c); }

    /** 예전 이름 "game"도 함께(처음 켤 때 새 이름으로 옮겨 오는 파일) */
    @Override String[] savePrefs() { return new String[]{ID, "game"}; }
    @Override String[] saveFiles() { return new String[]{"wall_photo.jpg"}; }

    @Override String dev(Context c, String cmd, long arg) { return IdlewarriorBridge.dev(c, cmd, arg); }

    /** 첫 출시 규칙(v21~): 바다 마을만 열고 종이 조각 80개에 펼친다. 예전부터 쓰던 사람은 Pieces.migrateLands가 열어 둔다 */
    @Override String land() { return "land_idlewarrior"; }
    @Override int unfoldCost() { return 80; }
}
