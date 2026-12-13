package com.jh.reef;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * 종이 벽지(게임) 하나의 등록 정보. 앱 "Paper World"(종이 세계)에 벽지를 여러 장 담고, 벽지 하나 = 세계 지도의 장소 하나.
 *
 * 새 게임을 붙이는 법:
 *  1) Paper를 상속한 클래스 하나(id·이름·소개·상품·썸네일)를 만든다
 *  2) scene()에서 배경화면 장면(PaperScene)을, screen()에서 게임 화면 Activity를 돌려준다
 *  3) Papers.ALL에 한 줄 넣고, 게임 화면 Activity를 매니페스트에 등록한다
 * 저장은 벽지마다 따로 둔다(서로 섞이지 않게). 배경화면 서비스는 앱에 하나라서 벽지를 바꿔도 다시 설정할 필요가 없다.
 */
abstract class Paper {
    /** 저장·선택에 쓰는 고정 이름. 한 번 정하면 바꾸지 않는다 */
    final String id;
    final String title, blurb;
    /** 영구 해금 상품 id(일회성 결제). null이면 무료 */
    final String sku;
    /** 고르기 화면 썸네일 drawable. 0이면 코드로 그린 빈 종이 */
    final int thumb;

    Paper(String id, String title, String blurb, String sku, int thumb) {
        this.id = id;
        this.title = title;
        this.blurb = blurb;
        this.sku = sku;
        this.thumb = thumb;
    }

    /** Paper World 지도에 붙는 장소 이름(예: "바다 마을"). 기본은 벽지 이름 */
    String place() { return title; }

    /** Paper World 지도 위 이 장소의 오린 종이 그림(r 안에). 기본: 테이프로 붙인 색종이 한 장 */
    void drawPlace(Canvas c, Paint p, RectF r, float d) {
        WorldMap.paperPiece(c, p, r, d, 0xFFF3D9A4, 0xFFE6C88E);
    }

    /** 아직 만드는 중이라 고르기 화면에 '곧 나와요'로만 보인다 */
    boolean comingSoon() { return false; }

    /** 배경화면 장면을 만든다(배경화면 엔진 하나에 하나). preview = 배경화면 고르기 미리보기 엔진 */
    abstract PaperScene scene(Context c, float density, boolean preview);

    /** 이 벽지의 게임 화면 */
    abstract Class<? extends Activity> screen();

    /** 고르기 화면 카드에 보일 한 줄 진행 상황. 없으면 null */
    String status(Context c) { return null; }

    /**
     * 이 장소가 놓인 접힌 땅 id(Pieces.unfold). null이면 처음부터 펼쳐져 있다.
     * 새 벽지는 맨 앞 접힌 땅(Papers의 첫 Soon) id를 이어받아 그 자리를 차지한다(WORLD.md "새 장소 넣기")
     */
    String land() { return null; }

    /** 접힌 땅을 펼치는 데 드는 종이 조각. land()가 null이면 0 */
    int unfoldCost() { return 0; }

    /** 이 장소에서 종이 조각을 버는 방법(지도 화면 안내 한 줄). 없으면 null */
    String earnHow() { return null; }

    /**
     * 풀단지 가게에서 이 장소로 보내는 선물(종이 조각으로 산다, 장소마다 하루 한 번씩). 효과는 게임 다리가 실제로 넣는다.
     * 다른 프로젝트 게임은 WORLD.md 15절 규칙에 맞춰 총괄이 붙인다. 기본은 없음
     */
    java.util.List<Gift> gifts() { return java.util.Collections.emptyList(); }

    /** 장소 선물 하나 */
    static final class Gift {
        interface Give { boolean give(Context c); }
        final String id, name, desc;
        final int price;
        private final Give fn;
        Gift(String id, String name, String desc, int price, Give fn) { this.id = id; this.name = name; this.desc = desc; this.price = price; this.fn = fn; }
        /** 효과를 넣는다. 꽉 차서 못 넣으면 false(조각은 안 빠짐) */
        boolean give(Context c) { return fn.give(c); }
    }

    /** 게임 진행을 보고 종이 조각을 정산한다(지도를 열 때·배경화면이 숨을 때). 다리의 pieces(c)를 부른다 */
    void earnPieces(Context c) { }

    // ── 개발자 모드(Dev, 디버그 빌드만). 규칙 WALLPAPER_SPEC.md 6절 ──

    /** 이 장소가 쓰는 저장 파일(SharedPreferences 이름) 전부. 기본은 게임 id 하나(연결 규칙: 저장 파일 이름 = 게임 id) */
    String[] savePrefs() { return comingSoon() ? new String[0] : new String[]{id}; }

    /** 앱 공용 파일("reef") 안에 이 장소가 쓰는 키(예전부터 공용 파일에 저장하던 종이 바다만) */
    String[] saveKeys() { return new String[0]; }

    /** 앱 files 폴더 안에 이 장소가 만드는 파일(사진 등) */
    String[] saveFiles() { return new String[0]; }

    /**
     * 게임별 개발자 명령. 다리의 public static String dev(Context, String, long)를 부른다.
     * Dev.CMD_SKIP(값 = 빨리 감을 ms) · Dev.CMD_RICH(재화 듬뿍). 결과 한 줄, 지원하지 않으면 null
     */
    String dev(Context c, String cmd, long arg) { return null; }

    /** 다음 업데이트로 올 벽지 자리. 고를 수 없다 */
    static final class Soon extends Paper {
        private final int cost;
        Soon(String id, String title, String blurb, int cost) { super(id, title, blurb, null, 0); this.cost = cost; }
        @Override boolean comingSoon() { return true; }
        @Override String land() { return id; }
        @Override int unfoldCost() { return cost; }
        @Override String place() { return "접힌 땅"; }
        /** 펼친 뒤: 새 장소가 올 빈 터(접힌 상태 그림은 WorldMap이 덮는다) */
        @Override void drawPlace(Canvas c, Paint p, RectF r, float d) { WorldMap.openLand(c, p, r, d); }
        @Override PaperScene scene(Context c, float density, boolean preview) { throw new UnsupportedOperationException(id + "는 아직 준비 중"); }
        @Override Class<? extends Activity> screen() { return MainActivity.class; }
    }
}
