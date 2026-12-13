package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import com.jh.garden.GardenBridge;

/** 네 번째 벽지 "종이 정원"(지도 장소 "꽃 언덕", 예전 '접힌 땅' 자리). 템플릿 reef/template 으로 만든 첫 벽지. 코드는 garden/ 폴더(GardenBridge로 연결), 여기서는 등록만 */
final class GardenPaper extends Paper {
    /** 저장·선택 이름. 한 번 정하면 바꾸지 않는다 */
    static final String ID = "garden";

    GardenPaper() {
        super(ID, "종이 정원", "오린 종이 꽃과 나무가 홈 화면에서 자라요. 빈 곳을 톡 하면 물을 주고, 콤보가 오르면 꽃이 종이 접기처럼 피어나요.", null, R.drawable.garden_thumb);
    }

    @Override PaperScene scene(Context c, float density, boolean preview) { return GardenBridge.scene(c, density, preview); }

    @Override Class<? extends Activity> screen() { return GardenActivity.class; }

    @Override String status(Context c) { return GardenBridge.status(c); }

    @Override String place() { return "꽃 언덕"; }

    /** 지도 위 장소 그림: 오린 종이 언덕에 꽃 세 송이(접힌 땅이 펼쳐진 자리) */
    @Override void drawPlace(Canvas c, Paint p, RectF r, float d) { WorldMap.flowerHill(c, p, r, d); }

    @Override String earnHow() { return "꽃 피우기·꽃잎 모으기"; }

    @Override void earnPieces(Context c) { GardenBridge.pieces(c); }
}
