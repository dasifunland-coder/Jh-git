# 잠든 거북 바다: 인수인계 (2026-12-13)

물고기 키우기 라이브 배경화면 게임. '떠돌이 전사' 프로젝트에서 시작해 새 프로젝트로 옮긴다.
이 문서 하나만 읽으면 이어서 작업할 수 있게 썼다.

## 한 줄

홈 화면이 곧 바다다. 잠든 거대 바다거북 등에 산호가 자라고, 모은 물고기가 아이콘 사이를 헤엄친다.
톡 → 물빛 → 물고기 들이기 → 거북 깨우기 → 새 바다로 이사.

## 지금 상태

- 시제품 v1 완성, 실제 폰 확인은 아직 안 함
- 2026-12-13 1주 차 코드: 톡 콤보·소리 합성·실기 확인 모드·프레임 25/15 전환 (versionCode 2). jh-git 환경에서 gradle 빌드 성공, 테스트 11개 통과, **reef-proto-v2.apk 전달(실기 확인 대기)**. 그 뒤 소리 ASMR 강조(cddb834)가 들어갔고 build.gradle은 versionCode 3으로 올려 둠 → 다음 빌드가 reef-proto-v3
- 저장소 `dasifunland-coder/jh-git`, 브랜치 `ccr-077fec4d-ffuwm2`, 폴더 `reef/` (커밋 f6a0074)
- 패키지 `com.jh.reef`, versionCode 1, APK 135KB
- 기획 문서(경쟁작 조사·재미 구조·아트·4주 계획): https://claude.ai/artifact/N2NNaTBRBXNYoa8Eng2CFP
- 원작 참고: 어비스리움(탭탭피쉬)의 장르·재미 구조·아트 방향만 참고. 이름·캐릭터·그림·모습은 베끼지 않는다(얼굴 달린 산호석, 새싹 고래 쓰지 않음)

## 사용자 규칙

- 한국어로, 결론 먼저 짧게, 선택지가 있으면 추천안 하나 먼저
- 돈 드는 일(픽셀랩·유료 API·유료 에셋·크레딧)은 하기 전에 반드시 묻기
- 회사 업무 자료·회사 프로젝트 에셋·코드는 가져오지 않기
- PR은 요청할 때만. 위 브랜치에만 푸시(다른 폴더는 떠돌이 전사 등 다른 작업이 같이 쓰니 push 전 fetch·rebase)
- 사용자는 새 빌드를 기존 앱 위에 덮어 설치한다 → 빌드할 때마다 versionCode 올리기

## 빌드

```
cd reef && ANDROID_HOME=/opt/android-sdk gradle --no-daemon -q testDebugUnitTest assembleDebug
```

- APK: `reef/build/outputs/apk/debug/reef-debug.apk` → 사용자에게는 `reef-proto-vN.apk` 이름으로 전달
- 렌더 확인: `build/render/reef.png`(장면 6개: 산호초 낮·노을, 다시마 숲, 심해 밤, 빙하 오로라, 잠금화면), `build/render/fish.png`(40종)
- 밸런스 시뮬: `build/sim.txt` (ReefTest.balanceSim)
- 클라우드 환경은 "jh-git"(dl.google.com 허용). 세션마다 SDK가 없으면 설치:
  - `commandlinetools-linux-11076708_latest.zip`을 dl.google.com/android/repository/ 에서 받아 `/opt/android-sdk/cmdline-tools/latest`에 풀기
  - `sdkmanager --sdk_root=/opt/android-sdk "platforms;android-34" "build-tools;34.0.0" "platform-tools"` (약 1분)
- gradle 플러그인 받다 429가 나면 `~/.gradle/init.gradle`에 구글 메이븐 미러를 맨 앞에:
  ```
  def mirror = 'https://maven-central.storage-download.googleapis.com/maven2/'
  settingsEvaluated { s ->
    [s.pluginManagement.repositories, s.dependencyResolutionManagement.repositories].each { repos ->
      def r = repos.maven { name = 'gmirror'; url = mirror }
      repos.remove(r); repos.addFirst(r)
    }
  }
  ```
- 서명 키는 `reef/debug.keystore`(항상 같은 키 → 덮어 설치 가능)

## 코드 지도 (`reef/src/com/jh/reef/`)

| 파일 | 하는 일 |
|---|---|
| Reef.java | 규칙 전부(순수 자바): 물빛·물고기 36종 표(이름·모양·색·크기)·손님 4종·꾸미기 8종·거북 단계·이사·오프라인 정산·저장 문자열 |
| ReefScene.java | 배경화면 한 장면: 물 그라데이션·빛줄기·패럴랙스 바위·모래·거북과 산호·물고기 움직임·손님·톡·알약·요약 |
| FishArt.java | 물고기 로우폴리 그림(모양 7: 날렵·동글·높은 지느러미·장어·해파리·가오리·복어) |
| Poly.java | 삼각형 그리기·밝기·색 섞기 도구 |
| ReefWall.java | 라이브 배경화면 엔진(보일 때만 약 25fps, 안 보이면 저장·정지, 런처 페이지 넘김 → xOff) |
| MainActivity.java | 앱 화면(코드 UI): 배경화면 설정·거북 깨우기·물고기·꾸미기·도감·이사, 열려 있는 동안 1초마다 수입 |
| Store.java | 앱 전체가 함께 쓰는 Reef 하나와 SharedPreferences 저장, 프레임 설정(fps) |
| ReefSound.java | 소리 합성(순수 자바, ASMR 방향): 톡(물방울+종이 바스락 알갱이+뒤따르는 작은 거품, 변형 3개)·콤보 소나기 아르페지오·12초 물소리 고리(바닥 물소리+가까운 사각 알갱이+보글 거품 줄기), WAV 쓰기 |
| ReefAudio.java | SoundPool 재생. 캐시에 WAV 한 번 쓰고 불러옴(VER 바꾸면 다시 씀). 무음·진동이면 안 냄. 톡한 가로 위치로 좌우 소리, 물소리는 배경화면 보일 때만 |

테스트: `reef/test/com/jh/reef/ReefTest.java`(규칙·저장·오프라인·시뮬), `ReefRenderTest.java`(렌더·톡·손님·알 깨기, 썸네일 `res/drawable-nodpi/reef_thumb.png`도 여기서 만듦).

## 정해진 수치

- 물고기: 바다 s의 j번째 비용 15 × 2.9^j × 1.7^복사본 × 22^s, 수입 초당 0.15 × 1.85^j × 10^s, 종마다 3마리까지
- 거북 단계 비용 120 / 1,500 / 2만 / 25만 / 250만 (× 22^s). 단계별로 물고기 3·5·7·8·9종, 꾸미기 1+2×단계 칸이 열림
- 톡 한 번 = (1 + 단계×1.5) × 10^s × 보너스 + 초당 수입의 15%
- 이사: 물고기·물빛·단계 비움, 도감·친구·꾸미기 남김, 물빛 +30% 영구, 첫 물고기 3마리 값 선물(없으면 새 바다에서 막힘)
- 해류 손님: 2~5시간마다, 45초 동안 지나감, 톡하면 친구(+5% 영구, 10분치 물빛)
- 오프라인: 50%, 최대 8시간
- 톡 콤보: 1.2초 안에 다음 톡이면 이어짐, 한 칸 +5%·20콤보에서 2배로 멈춤, 10콤보마다 '물빛 소나기'(톡 5번 값 덤). 콤보는 저장 안 함. 밸런스 시뮬은 콤보 없는 tap() 그대로
- 소리는 ASMR을 강조(2026-12-13 사용자 요청): 귀 옆처럼 또렷한 질감, 좌우 위치감, 반복 피하기
- 소리 설정(prefs): sfx 톡 소리 기본 켬, sea 물소리 기본 끔, probe 확인 모드, fps 25/15. 콤보가 오를수록 톡 소리가 5음계로 높아짐
- 시뮬(2시간마다 1분 보는 보통 사람): 첫 단계 1분, 둘째 5분, 첫 바다 1일 2시간, 4바다 끝 약 10일

## 아트 규칙

- 코드로 그리는 파스텔 플랫 로우폴리(삼각형 면, 외곽선 없음, 빛은 왼쪽 위). 그림 파일·픽셀랩 안 씀
- 2026-12-13 결정: 기본 스타일을 **종이 바다(키리가미)**로 바꾼다. 오린 종이 층 + 층마다 그림자, 매끈한 곡선 몸, 가로 접힘선(위 밝음/아래 어두움), 펀치 구멍 눈, 종이결. 발광 선화는 나중에 밤·심해 테마로
  - FishArt는 종이 바다로 옮김: 종마다 색·모양에서 뽑은 유전자로 꼬리 4종·무늬 6종·등 혹·코·등지느러미가 정해짐(`FishArt.gene`). 배경·거북·산호·꾸미기는 `PaperArt.java`(종이 층·그림자·종이결)
  - 'Wallpaper = paper' 말장난: 바다 종이를 벽지에 붙인 액자(여백 7dp, 바다마다 벽지 무늬: 물결·줄무늬·별 점·마름모), 귀퉁이 마스킹테이프, 말린 모서리. 물빛 알약은 분홍 마스킹테이프. 이사하면 새 벽지 두루마리가 1.8초 동안 위에서 굴러 내려옴(`PaperArt.roll`)
  - 시안·비교 그림: 프로젝트 파일 `art-research/`
- 팔레트: 물 #0E3B4F → #2B2A5C, 산호 분홍 #F6A6B8, 라벤더 #B9A7E8, 민트 #9FE3CF, 크림 #FFF4DE, 발광 #7FF3FF
- 거북 등딱지 #7FC4AE, 피부 #A6D9C4, 가장자리 #F0E2C0
- 거북·모래는 아래 아이콘 줄(독)에 가리지 않게 turtleY 0.81h. 위쪽 알약은 0.055h
- 블렌더는 게임 화면에 필요 없음. 3주 차 스토어 그림용으로만(로우폴리 거북 800삼각형 이하, 1024×500·512×512 렌더, `reef/blender/`에 .blend와 PNG). 아직 사용자에게 요청만 해 둠

## 다음 할 일 (4주 계획)

1. 1주: 사용자 폰(삼성 One UI)에서 톡·페이지 넘김·잠금화면 확인, 배터리 1시간 측정(25fps vs 15fps), 물방울 톡 소리·잔잔한 물소리 코드 합성, 톡 콤보, 알 깨는 연출
2. 2주: 꾸미기 자리 고르기, 거북 깨어남 연출, 마지막 바다 뒤 '끝없는 바다'(계절 손님·색 변종), 위젯, 잠금화면 요약
3. 3주: 첫 3분 안내, 보상형 광고(물빛 2배 4시간)·광고 제거 결제, 스토어 그림·아이콘
4. 4주: 비공개 테스트 12명 × 14일. 통과 기준 D1 40%, D7 15%, 배경화면 지정 70%, 하루 배터리 5% 이하

## 떠돌이 전사 쪽에서 알아 둔 것 (같은 엔진 경험)

- 삼성 런처는 배경화면 xOffset을 안 바꿔 주는 경우가 있다 → 페이지별 연출은 직접 가로 넘김 손짓으로 세야 할 수 있음
- 삼성 One UI에서 런처 TAP 명령이 안 오는 경우가 있어 `setTouchEventsEnabled(true)` + `onTouchEvent`로 직접 톡 판정(이미 ReefWall에 들어 있음, 0.35초 중복 제거)
- 접근성 서비스가 든 APK는 Play 프로텍트가 막는다 → 이 앱엔 특별한 권한 없음, 그대로 유지
- 마당 힐링판(`healing/`, com.jh.yard)도 같은 틀의 시제품. 물고기판이 힐링판 자리를 대신하는 걸로 추천됨(사용자 최종 결정 전)
