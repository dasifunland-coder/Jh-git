# paperkit — Paper World 공용 종이 아트 라이브러리

모든 장소(게임)가 같은 "종이 세계"로 보이게 하는 코드 그림 도구. 기준 그림은 **종이 바다 v10**(`sea/src/com/jh/sea/PaperArt.java`).
그림 파일 없이 코드로만 만들고, 무료·오프라인이다. 클래스 하나: `paperkit/src/com/jh/paperkit/PaperKit.java`(패키지 `com.jh.paperkit`, `R` 안 씀).

## 쓰는 법 (단독 앱·모음 앱 둘 다)

자기 게임 `build.gradle`의 소스 목록에 한 줄. 복사하지 말고 **이 폴더를 그대로 가리킨다**(고치면 모든 게임이 같이 좋아진다).

```
java.srcDirs = ['src', '../paperkit/src']
```

모음 앱(`reef/build.gradle`)은 이미 넣어 두었다. `paperkit/`은 총괄 본부가 관리한다(게임 프로젝트는 읽기만, 고칠 게 있으면 사용자에게 말해 총괄로).

## 꼭 넣을 것 (필수 종이 아트 기준, WALLPAPER_SPEC 3-2절)

| 기법 | 함수 | 어디서 |
|---|---|---|
| 종이 섬유(종이결 요철) | `Brush.sheet` 안에 자동, 화면 전체는 `Brush.fiberOver` | 배경 캐시 |
| 물감 번짐(손으로 물들인 색종이) | `Brush.sheet` 안에 자동, 직접 칠한 모양은 `Brush.texture(c, path)` | 배경 캐시 |
| 흰 종이 단면(두께) + 번지는 그림자 5겹 | `Brush.sheet` | 배경 캐시 |
| 먼 층 초점 흐림 | `Focus.begin(w, h, 0.16f)` → 그리기 → (`finish()`) → `Focus.draw` (섬유는 `brush.fiber(false)`). 한 번에 크게 키우지 않고 두 배씩 나눠 키워 윤곽이 계단지지 않는다 | 배경 캐시 |
| 맨 앞 흐린 잎·소품 하나 | `Focus.begin(w, h, 0.08f)` 한 번 → 매 프레임 `Focus.draw`(패럴랙스 가장 크게) | 매 프레임(붙이기만) |
| 몽환 파스텔 | 바탕·층 색에 `PaperKit.dream(col, 1)` | 어디서나 |
| 은은한 빛 | 해(빛) 쪽 크림색 `RadialGradient` + 반대쪽 분홍/라벤더 노을 | 배경 캐시 |
| 빛 알갱이(보케) | `new Bokeh(10~14, seed, 0,0,0)` → `draw(...)` | 매 프레임 |
| 일렁이는 빛(물속 커스틱·나뭇잎 햇살) | `new Caustics()` → `draw(...)`, 세기 0.05~0.19 | 매 프레임(선택: 물·숲·햇빛이 있는 장소) |
| 글꼴 | 주아체 하나(라이브러리 밖, 각 게임 `Font`) | 어디서나 |

## 예 (템플릿 `reef/template/game/.../TmplScene.java`, 종이 정원 `garden/.../GardenScene.java`)

```java
private PaperKit.Brush brush;                     // 장면마다 하나(Paint를 들고 있음)
private final PaperKit.Focus far = new PaperKit.Focus();
private final PaperKit.Bokeh bokeh = new PaperKit.Bokeh(10, 7, 0, 0, 0);

Bitmap makeBack() {                               // 크기·계절이 바뀔 때만
    if (brush == null) { brush = new PaperKit.Brush(d); brush.fiberAlpha(100); }   // 밝은 파스텔은 90~110
    brush.reset();
    PaperKit.sky(c, p, bw, h, PaperKit.dream(top, 1), PaperKit.dream(bot, 1));
    PaperKit.hill(path, 0, bw, base, amp, waves, phase, h);
    brush.fiber(false);
    brush.sheet(far.begin(bw, h, 0.16f), path, farCol, 3, base, h * 0.2f);  // 먼 층 흐림
    brush.fiber(true);
    far.draw(c, 0, 0, 1);
    brush.sheet(c, path2, col, 5, base2, h * 0.2f);                          // 가까운 층
    brush.grainOver(c, 0, 0, bw, h, false);                                  // 티끌결
}

void draw(Canvas c) {                             // 매 프레임: 캐시 붙이기 + 가벼운 것만
    c.drawBitmap(back, shift, 0, null);
    ...
    bokeh.draw(c, w, h, t, d, shift * 0.5f, 0.55f, 0.85f);
}
```

## 함수 한눈에

- 색: `mix(a,b,t)`, `shade(c,k)`(k<1 어둡게, k>1 흰색 쪽으로), `alpha(c, int|float)`, `dream(c,k)`, `lum(c)`
- 타일(한 번 만들어 앱 전체 공유): `fiber(n)` OVERLAY용 회색, `fiberAlpha(n, 세기)` 보통 그리기용, `dye(n)`, `caustic(n)`, `speck(n)`, `mote(col)`
- 물감: `tilePaint(bm)`, `fiberPaint(n, alpha)`, `causticPaint(n)`, `atop(paint)`
- 모양: `hill(...)` 물결 언덕, `tape(...)` 마스킹테이프, `sky(...)` 두 색 바탕, `layer(...)` 가벼운 종이 한 장(소품·매 프레임용)
- `Brush`: `sheet`, `texture`, `grainOver`, `fiberOver`, `fiber(on)`, `fiberAlpha(a)`, `reset()`
- `Focus`: `begin(w,h,k)` → 그리기 → `draw(c,x,y,alpha)`
- `Bokeh(n, seed, c0, c1, c2)`: `draw(c, w, h, t, d, xShift, 세기, yMax)`
- `Caustics`: `draw(c, w, h, top, bottom, t, d, xShift, 세기, 눌림, vx0, vy0, vx1, vy1)`

## 배터리 규칙 (하루 5% 이하 목표)

- `Brush.sheet`·`texture`·`fiberOver`·`Focus.begin`·타일 만들기는 **배경 캐시를 다시 그릴 때만**(크기·계절·시각이 바뀔 때). 매 프레임 금지
- 매 프레임엔 캐시 비트맵 붙이기 + `Bokeh` + `Caustics` + `Focus.draw` 정도. 모두 할당 없음
- 쉬는 화면(`lively()==false`)은 엔진이 5fps로 내린다. 보케·물빛은 그 속도로도 느긋하게 보이게 아주 천천히 움직인다
- 배경 캐시는 화면보다 작게(0.6배) 그려 늘려도 종이 느낌이 더 부드러워진다(종이 바다 방식)

## 판 기록

- 1 (2026-12-13): 종이 바다 v10 기법을 꺼내 공용으로. 종이 바다는 이걸 써도 렌더가 픽셀 단위로 같다
- 2 (2026-12-13): `Focus` 계단 윤곽 고침(종이배 나루 `ferry/SoftFocus` 방식을 옮김): 2배로 그려 k배로 줄인 뒤 두 배씩 나눠 키워 절반 크기까지 만들어 두고, 매 프레임엔 그걸 두 배로 붙이기만. API 그대로(`finish()`는 선택, 첫 `draw`가 대신 함). 종이 바다 먼 바위층·앞 다시마도 Focus로 바꿈. 매 프레임 비용: 하드웨어 캔버스(모든 벽지 엔진이 lockHardwareCanvas)에선 화면에 칠하는 넓이가 같아 거의 그대로, 소프트웨어 캔버스에선 원본이 커져 한 번 붙이는 데 약 4배(호스트 측정 3ms→14ms)라 매 프레임 Focus는 한두 장까지만
