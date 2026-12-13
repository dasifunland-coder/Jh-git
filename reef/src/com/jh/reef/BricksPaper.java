package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import com.jh.bricks.BricksBridge;

/** 두 번째 벽지 "벽지 벗기기": 벽지를 겹겹이 찢어 벗기는 방치형 벽돌깨기. 코드는 bricks/ 폴더(BricksBridge로 연결) */
final class BricksPaper extends Paper {
    static final String ID = "bricks";

    BricksPaper() {
        super(ID, "벽지 벗기기", "구겨진 종이공이 저절로 튀며 벽지를 찢어요. 한 겹 벗기면 밑에서 옛 벽지가 나와요. 빈 곳을 톡 하면 공이 하나 더.",
                null, R.drawable.bricks_thumb);
    }

    @Override PaperScene scene(Context c, float density, boolean preview) { return BricksBridge.scene(c, density, preview); }

    @Override Class<? extends Activity> screen() { return BricksActivity.class; }

    @Override String status(Context c) { return BricksBridge.status(c); }

    @Override String place() { return "벽지 골목"; }

    @Override void drawPlace(Canvas c, Paint p, RectF r, float d) { WorldMap.wallAlley(c, p, r, d); }

    @Override String earnHow() { return "벽지 찢기·더 깊은 겹"; }

    @Override void earnPieces(Context c) { BricksBridge.pieces(c); }

    @Override String[] saveFiles() { return new String[]{"bricks_under_photo.jpg", "bricks_under_photo.tmp", "under_photo.jpg"}; }

    @Override String dev(Context c, String cmd, long arg) { return BricksBridge.dev(c, cmd, arg); }

    /** 첫 출시 규칙(v21~): 바다 마을만 열고 종이 조각 45개에 펼친다. 예전부터 쓰던 사람은 Pieces.migrateLands가 열어 둔다 */
    @Override String land() { return "land_bricks"; }
    @Override int unfoldCost() { return 45; }
}
