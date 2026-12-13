package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import com.jh.tmpl.TmplBridge;

/** 벽지 "@TITLE@"(지도 장소 "@PLACE@"). 코드는 tmpl/ 폴더(TmplBridge로 연결), 여기서는 등록만 */
final class TmplPaper extends Paper {
    /** 저장·선택 이름. 한 번 정하면 바꾸지 않는다 */
    static final String ID = "tmpl";

    TmplPaper() {
        super(ID, "@TITLE@", "@BLURB@", null, R.drawable.tmpl_thumb);
    }

    @Override PaperScene scene(Context c, float density, boolean preview) { return TmplBridge.scene(c, density, preview); }

    @Override Class<? extends Activity> screen() { return TmplActivity.class; }

    @Override String status(Context c) { return TmplBridge.status(c); }

    @Override String place() { return "@PLACE@"; }

    /** 지도 위 장소 그림. 처음엔 색종이 한 장, 나중에 WorldMap에 전용 그림 함수를 만들어 바꾼다 */
    @Override void drawPlace(Canvas c, Paint p, RectF r, float d) { WorldMap.paperPiece(c, p, r, d, 0xFFF3D9A4, 0xFFE6C88E); }

    /** 종이 조각 버는 법 한 줄(reef/WORLD.md 표와 같게) */
    @Override String earnHow() { return "@PLACE@에서 놀기"; }

    @Override void earnPieces(Context c) { TmplBridge.pieces(c); }

    // 접힌 땅 이어받기(WORLD.md 4절): 맨 앞 Paper.Soon의 id와 값으로 바꾼다
    // @Override String land() { return "next"; }
    // @Override int unfoldCost() { return 20; }
}
