# 몬스터 벽돌(가제): 인수인계 (2026-12-13)

방치형 벽돌깨기 라이브 배경화면 게임. '떠돌이 전사' 프로젝트에서 파생해 새 프로젝트에서 만든다.
이 문서 하나만 읽으면 시작할 수 있게 썼다. 시제품 v1 코드가 있다(아래 '현재 상태').

## 한 줄

홈 화면 가운데 띠에서 도트 몬스터 대열이 벽돌처럼 한 줄씩 내려오고, 아래의 전사가 쏜 빛구슬이 저절로 튕기며 깬다.
톡하면 그쪽으로 구슬을 하나 더 쏜다. 앱 메뉴에서 구슬 수·공격력·강화(+7 안전선)·구슬 종류를 올린다.

- 검토 문서(재사용 표·경쟁작·기간·비용): https://claude.ai/artifact/CLYRVD8vDLMfYnp2yyGN6T
- 장르만 참고. BALL x PIT의 공 합치기·기지 짓기, Idle Brick Breaker류의 숫자만 있는 벽돌 화면은 가져오지 않는다

## 현재 상태 (2026-12-13 오후, 시제품 v1 코드)

방향이 바뀜: 사용자가 아트를 **종이 느낌**으로, 이름의 이중 의미 **Wallpaper(벽) + Paper(종이)**를 컨셉으로 정함. 도트 몬스터 대신 "벽지 벗기기":
- 홈 화면 전체가 벽지 바른 벽. 가운데 점선 띠(0.30~0.62h) 안 벽지가 7칸씩 잘려 위에서 두루마리처럼 내려옴
- 구겨진 종이공이 저절로 튀며 칸을 침 → 모서리가 들려 말림 → 찢겨 팔랑팔랑 떨어짐(조각 = 재화). 바닥 종이배가 공을 받아 다시 올림
- 칸을 정해진 수만큼 찢으면 그 겹이 통째로 벗겨지고 밑의 옛 벽지가 판이 됨. 무늬 5종 순환: 꽃무늬 → 민트 줄무늬 → 옛날 신문지 → 버터 체크 → 빨간 벽돌
- 특수 칸: 테이프(질김 ×3), 물 얼룩(옆 칸까지 번짐), 압정(주변 3×3 뜯김). 빈 곳 톡 → 공 추가(6초), 칸 톡 → 작은 피해, 콤보로 음 오름
- 위쪽 종이 꼬리표 톡 → 앱(공 수·힘·속도 강화, 소리 설정). 저절로 찢기는 소리는 기본 끔(톡한 뒤 1.5초는 들림)
- 그림·소리 모두 코드(Patterns 타일 + BrickScene, PaperSound). 돈 든 것 없음
- 다음 할 일(추천 순): APK 빌드 v1 → 폰에서 톡·배터리 확인 → 크레용 낙서 몬스터 보스(10겹마다) → 강화 +7·공 종류(종이학 관통·딱지 묵직·종이별 갈라짐)·환생 → 밸런스 시뮬

파일: Bricks(진행·저장·오프라인), Board(물리·칸·톡), BrickScene(그림), Patterns(벽지 무늬), BrickWall(엔진, reef 복사), MainActivity(메뉴), PaperSound/BrickAudio(소리), Store, Poly
- APK v1 빌드 완료(2026-12-13, versionCode 2, 수정 없이 컴파일·테스트 9개 통과): /mnt/project-files/bricks-proto-v1.apk. 
- v2(versionCode 3, 0.2): 퀄업 + 크레용 낙서 보스. /mnt/project-files/bricks-proto-v2.apk. 
  - 그림: 화면 전체 종이 결(Patterns.grain), 벽지 이음매, 칸 2겹 그림자·구김 자국·맞으면 번쩍, 둥글게 말린 모서리(원통 그라데이션), 찢긴 변 흰 섬유층, 띠 안쪽 그늘·풀 자국, 공 잔상, 연필 타격선·찢김 번쩍·섬유 실, 글자 튀어나옴
  - 겹 벗김: 옛 벽지 한 장이 위에서 말리며 벗겨지는 1.6초 연출(BrickScene.peelSheet)
  - 소리(VER p2): 톡·찢김에 종이 몸통 소리, 겹 벗김 오르골, 맞음 소리 hit 새로(찢김 소리와 같은 조건)
  - 보스: 10겹째마다(Bricks.isBoss: layer%10==9). 스케치북 종이에 크레용 몬스터(선 떨림, 눈이 공을 봄), 맞을수록 선이 지워짐, 체력 bossHp 저장. 바닥 선 닿으면 밀려 올라가고 10% 회복. 쓰러뜨리면 조각 = 보통 겹 1.5배, 종이째 찢겨 흩어지고 다음 겹. 체력 = 보통 겹 절반 분량(밸런스 미검증)
- v3(versionCode 4, 0.3): 블럭 뒤 사진. 앱 '블럭 뒤 사진' 카드 → 시스템 사진 선택기(13+ ACTION_PICK_IMAGES, 그 아래 GET_CONTENT, 권한 없음). Photo.java가 긴 변 1600으로 줄여 filesDir/under_photo.jpg에 복사, prefs "photo"=바뀐 시각. 배경화면은 보일 때 버전 보고 다시 읽음. 사진이 있으면 띠 안 밑바닥(옛 벽지 자리)에 가운데 잘라 꽉 차게. 
- 그 세션의 미리보기는 자바 그래픽 대용으로 뽑음(/mnt/project-files/bricks/art-*.png). 진짜 렌더는 BrickRenderTest(Robolectric)로 build/render/에 나옴. 썸네일 res/drawable-nodpi/brick_thumb.png도 그 테스트가 다시 만듦
- BoardTest 7개는 통과 확인(공이 판 밖으로 안 나감·큰 프레임에도 안 뚫림·겹 벗김·톡·밀려남·저장/오프라인·강화)

## 사용자 규칙

- 한국어로, 결론 먼저 짧게, 선택지가 있으면 추천안 하나 먼저
- 돈 드는 일(픽셀랩·유료 API·유료 에셋·크레딧)은 하기 전에 반드시 묻기
- 회사 업무 자료·회사 프로젝트 에셋·코드는 가져오지 않기
- PR은 요청할 때만. 브랜치 `ccr-077fec4d-ffuwm2`에만 푸시(다른 폴더는 다른 작업이 같이 쓰니 push 전 fetch·rebase)
- 사용자는 새 빌드를 기존 앱 위에 덮어 설치한다 → 빌드할 때마다 versionCode 올리기

## 시작 방법 (추천)

- 같은 저장소 `dasifunland-coder/jh-git`, 새 폴더 `bricks/`, 패키지 `com.jh.bricks` (떠돌이 전사·reef와 따로 깔리고 저장이 섞이지 않음)
- 뼈대는 `reef/`(잠든 거북 바다)를 복사해서 시작: build.gradle, debug.keystore, ReefWall(엔진), Store(저장), ReefSound/ReefAudio(소리 합성), 테스트 구조. reef는 작고 깨끗하다(파일 10개, 약 2,900줄)
- `idlewarrior/`(떠돌이 전사)에서는 아래 조각만 가져온다. GameState(2,600줄)를 통째로 복사하지 말 것

| 가져올 것 | 위치(idlewarrior/) | 메모 |
|---|---|---|
| 도트 몬스터 | res/drawable-nodpi/px_m_* (767장, 132종, 3.5MB) | 그림은 왼쪽 보기 기준. 처음엔 20~30종만 넣어 APK 작게 |
| 보스 키우기 | BattleView.bossSprite (Scale2x) | 72칸 미만 그림을 2배로 |
| 효과·아이템 | fx_* 26장, px_it_* 60장 | 깨질 때 번쩍임·보상 |
| 배경 | WallBack.java + bg_* 5장 + px_g_* 80장 | 지역 5종, 시간대 하늘 |
| 강화 규칙 | GameState.enhance / enhChance / enhMult, SAFE_ENH=7 | 구슬 강화에 그대로 |
| 오프라인 정산 | GameState.catchUp, reef Reef.java | 50%, 최대 8시간 |
| 초기화 방식 | GameState.resetProgress, KEEP_ON_RESET | 객체를 새로 만들지 말고 제자리 비우기 |
| 화면 틀 | Ui.java(무쇠 테두리), res/font Galmuri11(OFL, licenses/ 같이) | 글꼴은 tools/subset_font.py로 쓰는 글자만 |
| 소리 | Sfx.java, tools/make_sfx.py, res/raw/s_*.ogg(CC0, CREDITS.md 같이) | 튕김 소리는 ReefSound식 음계 합성 |
| 띠 위치 | WallScene band(위·가운데·아래), 위쪽 막대 톡 → 메뉴 | 아이콘 줄에 안 가리게 |
| 밸런스 시뮬 방식 | test/BalanceSimTest (SIM=1, 환경변수로 수치) | 봇은 새로 |

가져오지 않을 것: BattleView 전투 그리기, 리니지 요소(변신·혈맹·공성), m_* 큰 그림(14MB, 안 씀).

## 게임 규칙 초안

1. 판: 화면 가운데 띠(기본 0.30~0.62h). 위에 몬스터 벽돌, 바닥에 전사
2. 구슬이 바닥에 닿으면 전사가 받아서 다시 쏜다(공을 잃지 않음, 홈 화면에선 조작 못 하니까)
3. 톡: 빈 곳 → 그쪽으로 구슬 추가 발사(잠깐 살다 사라짐), 연속 톡 콤보로 음이 오름. 벽돌 직접 톡 → 작은 피해
4. 몬스터 대열이 몇 초마다 한 줄씩 내려옴. 바닥 선에 닿으면 스테이지 하나 후퇴(벌칙 약하게). 10스테이지마다 보스
5. 앱 메뉴: 골드로 구슬 수·공격력·속도, 구슬 강화 +7 안전선, 구슬 종류(관통·폭발·갈라짐·얼음), 환생(영구 배율)
6. 오프라인 50% 최대 8시간, 켤 때 요약
7. 배터리: 보일 때만 약 25fps, 구슬 30개 넘으면 덩어리로 묶어 그림, 프레임을 잘게 나눠 충돌(벽 뚫림 방지)
8. 잠금화면은 톡 무시·요약만

## 빌드 (reef와 같음)

```
cd bricks && ANDROID_HOME=/opt/android-sdk gradle --no-daemon -q testDebugUnitTest assembleDebug
```

- 클라우드 환경 "jh-git"(dl.google.com 허용). 세션마다 SDK가 없으면:
  - dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip → /opt/android-sdk/cmdline-tools/latest
  - `sdkmanager --sdk_root=/opt/android-sdk "platforms;android-34" "build-tools;34.0.0" "platform-tools"` (약 1분)
- gradle 플러그인 받다 429가 나면 ~/.gradle/init.gradle에 구글 메이븐 미러를 맨 앞에(이름 'gmirror'로 만들어 remove 후 addFirst):
  ```
  def mirror = 'https://maven-central.storage-download.googleapis.com/maven2/'
  settingsEvaluated { s ->
    [s.pluginManagement.repositories, s.dependencyResolutionManagement.repositories].each { repos ->
      def r = repos.maven { name = 'gmirror'; url = mirror }
      repos.remove(r); repos.addFirst(r)
    }
  }
  ```
- 렌더 확인 그림은 Robolectric 테스트로 build/render/에 뽑아 사용자에게 보여 주기(reef의 ReefRenderTest 참고)
- APK는 /mnt/project-files/에 `bricks-proto-vN.apk` 이름으로

## 4주 계획

1. 시제품(1~2일): 엔진·물리·몬스터 벽돌·톡·저장·렌더 → APK
2. 1주: 사용자 폰(삼성 One UI)에서 톡·배터리 1시간 측정, 튕김 소리, 보스 벽돌
3. 2주: 구슬 강화·종류·환생, 밸런스 시뮬(첫 보스 5분, 첫 환생 하루 안쪽)
4. 3주: 첫 3분 안내, 출시 직전 AdMob(보상형·광고 제거), 스토어 그림
5. 4주: 비공개 테스트 12명 × 14일. 통과 D1 40%, D7 15%, 배경화면 지정 70%, 하루 배터리 5% 이하

## 돈 드는 것

- 그림 재사용이면 0원. 새 그림(구슬·발사 자세 전사·벽돌 틀)을 픽셀랩으로 하면 약 $0.1~0.3(잔액 약 $1.45) → 먼저 물어볼 것. 코드로 그려도 됨
- 플레이 개발자 등록 $25(이미 했으면 0) — 확인 필요
- 픽셀랩 그림 상업 이용은 출시 전 약관 확인

## 떠돌이 전사 쪽에서 알아 둔 것

- 삼성 런처는 배경화면 xOffset을 안 바꿔 주는 경우가 있다 → 가로 넘김 손짓으로 직접 셈(엔진에 있음)
- 삼성 One UI에서 TAP 명령이 안 오는 경우 → setTouchEventsEnabled(true) + onTouchEvent로 직접 판정, 0.35초 중복 제거(엔진에 있음)
- 접근성 서비스가 든 APK는 Play 프로텍트가 설치를 막는다 → 특별한 권한 넣지 않기. 홈 화면 아이콘 위치는 알 수 없으니 아이콘을 벽돌로 쓰는 생각은 버린다

## 종이 벽지 연결 규칙 점검 (2026-12-13, v4 versionCode 5)

reef/WALLPAPER_SPEC.md 기준. 모음 앱 '수족관 벽지'가 bricks/src를 함께 컴파일하고 reef/src/com/jh/bricks/BricksBridge.java로 붙인다(reef 쪽은 이 폴더 작업이 건드리지 않음).
- 지킴: 자바에서 R 안 씀, BrickScene에 size·xOff·step·draw·lively·tap(0/1/2)·locked·probe·showRecap, Store.catchUp/save/bricks·BrickAudio.get 정적, prefs 이름 "bricks", 미리보기는 진행 복사, public MainActivity·"배경화면으로 지정하기" 단추, 권한·광고·결제 없음
- v4에서 맞춤: 썸네일 bricks_thumb.png로 이름 변경, 캐시 소리 파일 bricks_snd_*, 사진 파일 bricks_under_photo.jpg(옛 under_photo.jpg는 자동으로 옮김)
- 그대로 둠: 엔진 이름 BrickWall(규칙상 BricksWall이지만, 바꾸면 이미 지정한 배경화면이 풀려 다시 지정해야 해서 유지)
- BricksBridge가 쓰는 API(BrickScene 필드 tornNow·hitNow·layerNow·lastCombo·lastPan·b.boatX, Photo.version/load, BrickAudio tap/tear/hit/layer/warm)를 바꾸면 모음 앱 빌드가 깨지니 주의
- v5(versionCode 6, 0.5): 글꼴 주아체로 통일(사용자 결정 2026-12-13 '주아로 모든'). assets/bricks/font/jua.ttf(쓰는 글자만, 약 95KB, tools/subset_jua.py로 다시 만듦), licenses/Jua-OFL.md. Font.get(c)로 읽고 BrickScene은 Font.loaded()(엔진이 장면 만들기 전에 Font.get). 모음 앱에서도 주아로 보이려면 reef가 assets.srcDirs에 ../bricks/assets 추가 + BricksBridge에서 Font.get(app) 호출 필요(총괄 몫)
- v6(versionCode 7, 0.6): Paper World v17 공통 종이 아트 적용. build.gradle java.srcDirs에 ../paperkit/src(복사·수정 금지, com.jh.paperkit.PaperKit 사용). 벽지 칸: Brush.texture/sheet로 염료 번짐·섬유·흰 종이 테두리, 찢긴 가장자리 흰 띠. 뒷층(옛 벽지)은 PaperKit.Focus로 흐림 + dream 색, Bokeh 12개. 무거운 그림은 캐시(wallBm·underBm·칸 시트 3장)를 다시 만들 때만, 매 프레임은 캐시 붙이기 + Bokeh만(매 프레임 grain 덮기 제거). 벗기기 애니는 옛 벽지 캐시(peelBm)를 비스듬히 잘라 씀. 시스템 토스트 3개 → Font.toast(주아 쪽지)
- v7(versionCode 8, 0.7): 퀄업 5가지(사용자 '다 진행').
  1) 공 종류 Bricks.KIND: 종이학(찢을 수 있는 칸은 튕기지 않고 관통, 배에 받을 때마다 3칸), 딱지(×2.4, 속도 0.82), 종이별(찢으면 1.6초짜리 작은 별 둘, 최대 8). 앱에서 깊이(4·9·14겹째)+조각으로 펴고, 두 번째 공부터 차례로 섞임(ballKind).
  2) 물 얼룩은 0.22초쯤 뒤 4방향으로 번짐(Seep, 젖은 칸 파란 테두리), 수채 번짐·물방울 연출. 압정은 튕겨 나가고 충격 테, 주변 칸이 바깥으로 날아감(Ev.ox/oy).
  3) 낙서 대장 체력 = cellHp·quota·7(40겹 넘으면 0.955^깊이로 줄임). BalanceSim(30초마다 가장 싼 강화 사는 상한선)에서 싸움 46~72초, build/sim.txt. 등장은 크레용이 선을 그려 나감(Boss.age 1.6초), 퇴장은 종이가 둘로 찢겨 떨어짐(fx 14).
  4) 무늬 9종(땡땡이·모눈종이·넝쿨 잎·구름 하늘 추가, 벽돌이 맨 밑). 순서가 바뀌어 기존 저장의 5겹째 이후 무늬가 달라짐(시제품이라 그대로).
  5) +7 강화(늘 성공): 종이공 힘 ×(1+0.15e), 종이배 넓이 ×(1+0.07e)·조각 ×(1+0.06e). 값 150/220×6^e. 도감: 끝까지 벗긴 무늬 비트(dex), 찢은 대장 수(bd). 저장 키 be/we/kinds/dex/bd 추가(seen=마지막 본 시각 그대로).
  주아 부분 글꼴 새 글자 넣어 다시 만듦(약 120KB)
- v7.1(versionCode 9, 0.7.1): Paper World 총괄 결정으로 게임 안 재화의 보이는 이름 '조각' → '벽지 껍질'(세는 말 '장'). 공통 재화 '종이 조각'과 헷갈리지 않게, 합치지 않음. 저장 키(scraps)·계산식은 그대로. 새 문구엔 '조각' 대신 '벽지 껍질/껍질'
- v8(versionCode 10, 0.8): 퀄업 6가지(사용자 '다 진행').
  1) 소리 PaperSound.crane/ddakji/star/water/pin(변형 둘씩, VER p3). 장면 플래그 pinNow·waterNow·thudNow·splitNow·pierceNow·fxPan → BrickAudio.frame(scene) 한 줄로 모든 소리(엔진은 이것만 부름). 같은 소리 0.12초 간격, 힘 비례 음량, 높이 무작위
  2) 첫 실행 안내 쪽지 3장(MainActivity.guide, prefs "guide"), content에 덧붙임(setContentView 한 번 유지)
  3) 연달아 찢기 tearCombo(0.6초 안): 조각 속도·회전 ×(1+0.07n), 부스러기 늘림, 5연속마다 'N연속!', 찢김 소리 comboRate로 올라감
  4) 10겹마다 기념 도장(Bricks.stampDay, 저장 st), 도감 무늬 처음 벗긴 날(seenDay, 저장 da). 장면에 도장 '쾅'(fx 15), 앱 도감에 날짜·도장. 날짜는 한국 시간 에포크 일(Bricks.today, 시험용 Bricks.clock)
  5) 다녀오셨어요 쪽지 밑에 지난 쪽지 뒤로 벗긴 겹 견본(최대 5, recapLayer 저장 rl, recapFrom/To). 없으면 지금 겹 → 다음 겹
  6) 확인 모드 3줄: fps(목표)·그리기 ms / 톡 경로·반응 ms(손 뗀 순간→그려진 순간)·넘김·xOff / 배터리 %·충전·10분 지나면 시간당 감소(고정 방송, 권한 없음)
- v9(versionCode 11, 0.9): 사용자 '블럭들을 더 많이 부술 수 있게'. 시뮬로 원인 확인: 찢는 속도는 공이 아니라 대열이 내려오는 속도(9초에 한 줄)에 막혀 있었음.
  - Board.feed(): 띠에 남은 칸이 적으면 대열이 1.6~6배 빨리 내려옴. 빈칸 18%→11%
  - 남은 힘(Ball.carry): 칸을 찢고 남은 피해로 튕기지 않고 다음 칸까지 뚫음(벽·배에 닿으면 사라짐)
  - 가위 칸(Board.SCISSORS): 찢으면 그 줄 통째로 싹둑(fx 16)
  - 종이 폭풍: 0.6초 안에 20칸 이어 찢으면 6초 동안 모든 공이 관통(Board.storm, 띠 금빛 테)
  - 밸런스: 칸 체력 절반(cellHp 1×1.17^L), 겹당 칸 4배(112+12L), 칸 값 1/4, 대장 체력 배율 7→3.5(곱은 그대로). BalanceSim: 분당 찢는 칸 46→222(약 4.8배), 겹 진행 10겹 11→13분·70겹 117→95분, 대장 싸움 46~83초
- v10(versionCode 12, 0.10): 사용자 '블럭을 더 많이 스폰 / 새 스테이지 개념' → 스테이지형(총괄 추천안).
  - 겹 하나 = 판 여러 장(Bricks.boards = 4 + min(겹,45)/3, 4~19장). 판마다 6줄×7칸이 띠 위쪽 60%에 한 번에 깔림(Board.layBoard). 모양 7종 Bricks.SHAPE(꽉 찬 판·물결·하트·계단·다이아·아치·체크), 첫 판은 늘 꽉 찬 판, 계단은 판마다 좌우 뒤집음
  - 판을 다 찢으면 다음 판이 띠 위에서 스르륵(drop, Ev.BOARD, 쪽지 '판 n/N 다 찢었어요'), 마지막 판이면 peelLayer. 줄이 내려오는 방식·바닥 선·밀려남은 없앰(PUSH·pushback 코드는 남아 있지만 안 쓰임)
  - 꼬리 도우미: 판에 남은 칸이 1/4 이하면 배가 남은 칸 쪽으로 겨눠 보냄
  - quota = 그 겹 판들의 칸 합, 저장 키 sb(판 번호). 꼬리표·앱에 '판 n/N'
  - 밸런스(BalanceSim): 칸 값 0.12×1.15^겹×(초반 20겹까지 최대 2.2배 덤), 대장은 bossBase(v9 칸 수 식)×2.2×0.97^(겹-40). 분당 찢는 칸 222→343, 10겹 12.6분(같음)·30겹 37→29분·70겹 95→84분, 대장 싸움 53~99초
- 다음 빌드는 versionCode 13부터
