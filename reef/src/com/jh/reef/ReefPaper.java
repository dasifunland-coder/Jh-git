package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import com.jh.sea.SeaBridge;

/** 첫 벽지 "종이 바다"(수족관). 원본은 맨 위 sea/ (패키지 com.jh.sea, 종이 바다 프로젝트), 다리는 src/com/jh/sea/SeaBridge, 여기서는 등록만 한다 */
final class ReefPaper extends Paper {
    /** 저장·선택 이름. 바꾸지 않는다 */
    static final String ID = "reef";

    ReefPaper() {
        super(ID, "종이 바다", "잠든 거북 등에 산호가 자라고, 모은 물고기가 아이콘 사이를 헤엄쳐요. 빈 곳을 톡 하면 물빛이 모여요.",
                null, R.drawable.reef_thumb);
    }

    @Override PaperScene scene(Context c, float density, boolean preview) { return SeaBridge.scene(c, density, preview); }

    @Override Class<? extends Activity> screen() { return SeaGameActivity.class; }

    @Override String status(Context c) { return SeaBridge.status(c); }

    @Override String place() { return "바다 마을"; }

    @Override void drawPlace(Canvas c, Paint p, RectF r, float d) { WorldMap.seaIsland(c, p, r, d); }

    @Override java.util.List<Gift> gifts() {
        return java.util.Arrays.asList(
                new Gift("egg", "물감 번짐 알", "아직 못 본 물고기가 접혀 나올지도 몰라요. 새끼로 태어나 3시간에 걸쳐 자라요", 18, SeaBridge::giftEgg),
                new Gift("glow", "물빛 한 병", "바다 마을에 물빛 30분 몫을 부어 줘요", 10, SeaBridge::giftGlow));
    }

    @Override String earnHow() { return "사료 주기·물고기 성장"; }

    @Override void earnPieces(Context c) { SeaBridge.pieces(c); }

    /** 종이 바다는 예전 판과 이어지게 앱 공용 파일("reef")에 저장한다: 진행 "reef", 소리 "sfx"·"sea" */
    @Override String[] savePrefs() { return new String[0]; }
    @Override String[] saveKeys() { return new String[]{"reef", "sfx", "sea"}; }

    @Override String dev(Context c, String cmd, long arg) { return SeaBridge.dev(c, cmd, arg); }
}
