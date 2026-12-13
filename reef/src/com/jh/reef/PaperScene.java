package com.jh.reef;

import android.graphics.Canvas;

/**
 * 라이브 배경화면 엔진(ReefWall)이 벽지 하나를 움직이는 약속.
 * 다른 패키지의 게임(예: com.jh.bricks)도 구현할 수 있게 public.
 * 엔진은 프레임·보임/안 보임·터치·페이지 넘김만 맡고, 그림·규칙·저장·소리는 벽지가 맡는다.
 */
public interface PaperScene {
    int TAP_NONE = 0, TAP_ACT = 1, TAP_MENU = 2;

    void size(int w, int h);

    /** 런처 페이지 넘김(0~1) */
    void offset(float xOff);

    /** 화면에 보이기 시작: 밀린 시간 정산·요약·소리 시작 */
    void show();

    /** 안 보이게 됨: 저장·소리 멈춤 */
    void hide();

    /**
     * 한 프레임 진행. active = 실제 홈 화면 엔진(미리보기 엔진이면 false라 진행만 보여 주고 경제는 안 돌림).
     * locked = 잠금화면 위인지(active일 때만 의미 있음)
     */
    void step(double dt, boolean active, boolean locked);

    void draw(Canvas c);

    /** 움직임이 많아 프레임을 다 써야 하면 true, 아니면 엔진이 5fps로 쉰다 */
    boolean lively();

    /** 톡 한 번. TAP_MENU면 엔진이 이 벽지의 게임 화면을 연다 */
    int tap(float x, float y);

    /** 실기 확인 모드 문구(null이면 숨김) */
    void probe(String s);

    /** 주기 저장(약 10초마다) */
    void save();
}
