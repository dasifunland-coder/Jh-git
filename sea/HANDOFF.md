# 종이 바다 (sea/) 인수인계

Paper World 첫 장소 **"바다 마을"**의 종이 벽지. 홈 화면 라이브 배경화면에서 잠든 거북 등 위 종이 바다에 물고기를 키우는 방치형.
이 폴더가 원본이고, 모음 앱(Paper World, `reef/`)은 원본을 건드리지 않고 함께 컴파일해 가져간다. 규칙은 `reef/WALLPAPER_SPEC.md`.
(2026-12-13 `reef/sea/`에서 맨 위 `sea/`로 옮겨 단독 앱이 됨. 저장 이름 "reef", 패키지 `com.jh.sea`, 클래스 이름은 예전 그대로)

## 지금 상태 (2026-12-13, 단독 v8 / 모음 앱 v18까지는 v1 코드)

- **톡 = 사료 주기**: 빈 곳을 톡 하면 찢은 종이 사료가 3~10알 떨어진다(콤보·소나기면 더). 팔랑이며 가라앉고, 가까운 물고기가 서둘러 와서 입으로 먹는다(냠 움찔·부스러기·작은 '뽁'). 해파리는 안 먹음. 모래에 닿은 사료는 9초 뒤 사라짐. 화면에 30알까지
- **종이 알(v3, 화면 연출만·저장 안 함)** `ReefScene.Egg`: 새끼가 생기면 부모 곁에 네 귀를 접은 색종이 알(새끼 종 색)이 생겨 가라앉고, 모래에서 흔들리다(깰 때가 가까울수록 세게·반짝) 20초째 네 귀를 차례로 펴며(0.8초) 새끼가 나온다. 깨기 5초 전 엄마가 알 곁으로 내려와 기다림. 깰 때 `bornEvents`(맑은 두 음·저장) + 종이 펴는 '촥'(`ReefSound.unfold`, 다리 코드를 안 바꾸려고 `ReefScene.takeUnfold()`를 `ReefAudio.baby()`가 읽음). 화면을 다시 켰을 때 10분 안에 생긴 새끼(가게 선물 알 포함)도 알로 보였다 깸
- **엄마 따라다니기(v3)** `Fish.mom`: 새끼는 자란 정도 50%까지 엄마 꼬리 뒤에 붙어 다니고, 30%부터 조금씩 거리를 벌리다 50%에 혼자 다님. 시안 `build/render/egg/`(f*: 전체, close*: 알 확대)
- **색 유전자(v4)** `Reef.mx`·`mxs`, `FishArt.mixCol`: 새끼는 종(모양·이름·크기)은 엄마, 무늬·지느러미 색은 먹을 때 근처(화면 너비 40% 안) 같은 바다 다른 종 어른(없으면 순종). 다른 종이 대신 낳으면 먹은 물고기가 짝. 3%는 물감 번짐(몸에 다른 물감이 번지고 반짝). youngSp 한 칸 = {종} 또는 {종, 짝, 번짐}(다리가 만든 {종}은 순종). 다 자란 섞인 어른은 `mx`(종:짝:번짐, fish[] 개수에 포함, 종마다 그 종 어른 수까지), 장면이 mx대로 어른 색을 입힘(이미 맞는 물고기는 그대로). 도감 `mxs` 324칸(종×9, 자기 자리 = 번짐), 새 칸마다 물빛(수입 30초 + 톡 10번). 저장 키 yg(종:시각[:짝:번짐])·mx·mxs. 이사하면 mx 비움(도감 남음). 시안 `build/render/genes.png`
- **v5 보기 다듬기**: 배경에 수면 물결 두 장(빛 테두리)·더 먼 산 층·모래 물결과 작은 조개·가장자리 초점(앞 그림에 구움)·빛줄기 조금 진하게·앞 흐린 잎 연하게·바닥 물빛 옅게. 배경화면 알림은 크림 종이 쪽지 + 마스킹테이프(`ReefScene.card`), 콤보 글자는 위쪽 테이프 아래 고정(아이콘과 안 겹침), 소나기 하트 5개까지, 한 번도 톡 안 했으면 가운데 '빈 곳을 톡!' 쪽지(`drawFirstHint`). 처음 켜면 첫 물고기 한 마리 선물(`Reef.welcome`, 저장이 없을 때만 Store가 부름). 게임 화면은 탭 5개(거북·물고기·꾸미기·도감·설정), 거북 탭 맨 위에 살아 있는 바다 창 `SeaPreview`(배경화면과 같은 장면, 톡 하면 사료), 값 단추에 '물빛'
- **물고기 48종·희귀 개체(v6)**: 바다마다 3종 추가(PER_SEA 12, 바다 안 3·6·10번이 새 종), 값은 `Reef.TIER`(예전 9종은 0~8 그대로, 새 종은 사이 단계), 해금 {3,6,8,10,12,12}. 저장 v=2, v1 저장은 `fromOld`로 번호를 옮김(물고기·도감·새끼·mx·mxs). 같은 종 안 희귀 등급 반짝(6%, 수입 2배, 진주빛 광택·흰 테두리)·금박(1.2%, 수입 5배, 금빛 지느러미·금종이 테두리): 들일 때(`buy`)와 새끼(`eat`)에서 뽑고, 개체는 `mx`의 4번째 칸 등급, 도감 `grs`(종×2). 시안 `build/render/grades.png`
- **살아 있는 바다(v7)**: 물고기를 톡 하면 그 위에 종이 이름표(이름·반짝/금박·물감 번짐, 둘째 줄 '무늬는 ○○'·새끼 자란 %·수입 배수, `ReefScene.drawInfo`), 잠든 거북 숨이 더 크게(등딱지·머리), 10~16초마다 코에서 꿈 거품(안에 우리 바다 물고기 하나, fx 8), 밤 수면·모래는 달빛 라벤더(`PaperArt.sandCol`), 물고기 서로 밀어내기 반경·힘 키우고 떼 간격 넓힘(엄마·새끼 사이는 제외), 물고기 아래 가장자리에 흰 종이 단면, 새끼 시작 크기 0.38 → 0.5배, 알 조금 크게. 시안 `build/render/life.png`
- **특별한 순간(v8)**: 종이 꽃가루(`ReefScene.Bit`, 최대 70장, 물속에서 느려지며 팔랑) + 빛 터짐(fx 9)·빛기둥(fx 10, 물고기를 따라감)·해류 예고 리본(fx 11). 거북 단계가 오르면 등딱지에서 빛 터짐+꽃가루, 깨어날 때는 더 크게+꽃가루 비(`seenStage`로 감지, 앱 바다 창은 `startStage`로 깨우기 직후에도 축하). 반짝·금박이 오면(사거나 알에서 깸) 빛기둥+반짝 꽃가루(`setGene`에서 등급이 올라갈 때, 처음 화면 맞출 때는 `live=false`로 안 함). 해류 손님은 3초 전에 리본+'해류 손님이 다가와요', 친구 되면 빛 터짐+꽃가루. 축하 소리는 `ReefScene.addCelebrate/takeCelebrate` → `ReefAudio.baby()`가 해방음 화음+반짝이(다리 안 바꿈, grownEvents로 부름·저장). 시안 `build/render/moments/`
- **톡 콤보**: 1.2초 안에 이어지면 콤보, 한 칸 +5%·20에서 2배, 10콤보마다 물빛 소나기(톡 5번 값 덤)
- **새끼·성장**: 사료 14알마다 새끼 한 마리(먹은 종이 낳고, 못 낳으면 다른 종). 같은 종 최대 5마리(사서 3 + 낳아서), 새끼 동시 4마리, 전체 24마리 상한(화면·배터리). 새끼는 3시간에 걸쳐 0.38배에서 1배로 자라고 다 자라면 어른(물빛을 벎). 꺼 둔 시간도 자람(켤 때 정산). 저장 키 `fd`(먹은 수)·`yg`(종:태어난 시각)
- **경제**: 물빛(톡·물고기 수입), 물고기 48종(바다 4×12), 거북 깨우기 5단계, 꾸미기 8종, 이사(바다 4곳, +30% 영구), 해류 손님 4종(2~5시간마다), 오프라인 50%·최대 8시간. 수치는 `reef/HANDOFF.md` "정해진 수치"
- **소리(왁뿌 느낌, 전부 합성)** `ReefSound`·`ReefAudio`: 종이 바삭 알갱이 + 둔탁 몸통 + 작은 물방울, 콤보 2마다 5음계(392Hz) 맑은 층 최대 5층, 소나기 = 해방음 화음, 사료 먹기 '뽁', 새끼 태어남·다 자람 = 맑은 두 음. 물소리 고리는 기본 끔. 무음·진동이면 안 냄
- **그림(종이 바다 v10, 모든 장소의 기준 그림)** `PaperArt`·`FishArt`: 미니어처 디오라마(물감 번짐·종이 단면·코드 종이 섬유·먼 층 초점 흐림·맨 앞 흐린 잎), 일렁이는 물빛, 같은 종 떼 짓기, 시간대 색(낮·노을·밤), 위쪽 마스킹테이프 상태줄. 그림 파일 없음(공용 `paperkit/` 사용)
- **종이 조각 연동(모음 앱 공통 재화)**: 게임 안에는 재화 코드 없음. 모음 앱 다리 `reef/src/com/jh/sea/SeaBridge.pieces()`가 `taps`(사료 30번 1조각)·`fishCount()`·`seen`(도감)·`moved`/`stage`(거북)를 읽어 정산. 풀단지 가게 선물(물감 번짐 알 = 새끼 하나, 물빛 한 병)도 다리가 `youngSp`·`youngBorn`·`earn()`을 씀
- **화면** `SeaActivity`: 배경화면 지정·물빛·거북 깨우기·물고기 들이기·꾸미기·도감·이사·설정(소리·fps·확인 모드). 종이 UI는 `SeaUi`(공통부 PaperUi 사본)
- 실기 확인 전(폰에서 사료·새끼·배터리 아직)

## 규칙 (이 프로젝트)

- **`sea/` 폴더만 고친다.** `reef/`(공통부·다리 `reef/src/com/jh/sea/SeaBridge.java`·`reef/src/com/jh/reef/SeaGameActivity.java`)와 `paperkit/`은 총괄("수족관 벽지 (총괄)") 담당. 맨 위 `STATUS.md`의 "종이 바다" 줄만 예외
- 모음 앱이 부르는 이름은 바꾸지 않는다(바꿔야 하면 STATUS 줄 '막힌 것'에 적기):
  - 패키지 `com.jh.sea`, 저장 이름 "reef", `Store.reef(c)`·`Store.save(c)`·`Store.catchUp(c)`·`Store.prefs(c)`
  - `ReefScene`(생성자 `(Reef, density)`, `size`·`xOff`·`step`·`draw`·`lively`·`tap`→`TAP_NONE/ACT/MENU`·`locked`·`economy`·`probe`·`showRecap`·`lastCombo`·`lastShower`·`lastPan`·`eatenEvents`·`bornEvents`·`grownEvents`·`eatPan`)
  - `ReefAudio.get(c)`의 `tap`·`eat`·`baby`·`seaStart`·`seaStop`, `Font.get(c)`
  - `Reef`의 `taps`·`fishCount()`·`seen`·`moved`·`stage`·`STAGES`·`youngSp`·`youngBorn`·`youngCount()`·`youngOf()`·`MAX_YOUNG`·`FISH_CAP`·`MAX_BRED`·`PER_SEA`·`unlockedSpecies()`·`fish`·`sea`·`rnd`·`earn()`·`rate()`·`tapValue()`·`SEA_NAME`·`STAGE_NAME`·`COL`·`SHAPE`
  - `SeaActivity`의 덮어쓰기 자리 `topButton()`·`wallpaperSet()`·`pickWallpaper()`·`smallButton()`(protected)
- 자바 코드에서 R 안 쓰기(글꼴은 `assets/sea/font/jua.ttf`를 이름으로). 그림은 코드로만, 글꼴은 주아체만. 새 문구를 넣으면 `python3 tools/subset_jua.py <Jua-Regular.ttf>`
- 빌드마다 **단독 versionCode**(`sea/build.gradle`)를 올리고 APK는 `sea-proto-vN.apk`로 `/mnt/project-files/sea-builds/`에. 모음 앱 APK(`reef-proto-vN.apk`)와 그 versionCode는 총괄만
- push 전 `git fetch` + `rebase`(여러 프로젝트가 같은 브랜치). PR은 사용자가 요청할 때만
- 배터리 목표 하루 5% 이하: 화면이 보일 때만 그림(25fps, 설정에서 15), 물고기·사료 상한 유지

## 빌드

```
cd sea && ANDROID_HOME=/opt/android-sdk gradle --no-daemon -q testDebugUnitTest assembleDebug
```
SDK가 없으면 `reef/HANDOFF.md` 빌드 절(commandlinetools를 dl.google.com에서, 클라우드 환경 "jh-git"). 약 3분.
렌더 확인: `build/render/reef.png`(바다·시각별 장면), `fish.png`(도감), `feed/f*.png`(사료·새끼 움직임 프레임, GIF로 묶으면 시안), `screen.png`(게임 화면). 썸네일 `res/drawable-nodpi/reef_thumb.png`는 렌더 테스트가 다시 만든다.

## 코드 지도 (`sea/src/com/jh/sea/`)

| 파일 | 하는 일 |
|---|---|
| Reef.java | 규칙 전부(순수 자바): 물빛·물고기 표·손님·꾸미기·거북 단계·이사·사료/새끼/성장·오프라인 정산·저장 문자열 |
| ReefScene.java | 배경화면 한 장면: 물고기 움직임(떼·먹이 찾기)·사료·새끼·손님·톡·상태줄·요약 |
| PaperArt.java / FishArt.java / Poly.java | 종이 바다 배경·거북·산호·액자 / 물고기 7모양 / 삼각형·색 도구 |
| ReefSound.java / ReefAudio.java | 소리 합성 / SoundPool 재생(캐시 WAV) |
| Store.java | 바다 하나와 저장(prefs "reef"), fps |
| SeaActivity.java / SeaUi.java | 게임 화면 / 종이 UI 부품(공통부 사본) |
| SeaWall.java | 단독 앱 라이브 배경화면(모음 앱에선 안 쓰고 SeaBridge+ReefWall이 같은 일) |
| Font.java | 주아체 |

테스트 `sea/test/com/jh/sea/`: `ReefTest`(규칙·저장·오프라인·사료/새끼/상한·밸런스 시뮬), `ReefRenderTest`(렌더·톡·손님·사료 먹기·새끼 성장), `SeaScreenTest`(게임 화면).

## 다음 할 일 후보 (추천 순서)

1. **폰 확인**: `sea-proto-v1.apk` 깔고 사료 떨어지는 느낌·물고기 모이는 속도·새끼 14알/3시간이 맞는지, 배터리(하루 5%)
2. **알·새끼 연출**: 새끼가 바로 나오는 대신 종이 알이 생겼다 펴지며 깨는 연출, 새끼가 부모 곁에 붙어 다니기
3. **유전자**: 부모 둘의 색을 섞은 새끼(무늬·색 조합, 희귀 조합 도감) — 지금은 부모와 같은 종
4. **꾸미기·거북**: 꾸미기 배치 직접 고르기, 거북이 깨어나는 순간 연출, 끝없는 바다(5번째 바다 이후)
5. **사료 종류**: 콤보 단계별 다른 종이 사료(별 모양 등), 특정 물고기가 좋아하는 사료
6. 위젯(1×1 물빛·물고기 수), 안내(처음 켜면 톡 해 보기)

## 새 프로젝트 시작 안내 (새 프로젝트 첫 메시지로 붙여 넣기)

> 이 프로젝트는 **종이 바다**(Paper World의 첫 장소 "바다 마을", 수족관 물고기 키우기)만 만든다. 홈 화면 라이브 배경화면에서 잠든 거북 등 위 종이 바다에 물고기를 키우는 방치형 게임이야. 총괄(모음 앱 Paper World·공통부·paperkit·모음 앱 빌드·versionCode)은 "수족관 벽지 (총괄)" 프로젝트가 한다.
>
> 저장소 `dasifunland-coder/jh-git`, 브랜치 `ccr-077fec4d-ffuwm2`. 시작할 때 이 순서로 읽어 줘: 맨 위 `STATUS.md` → `sea/HANDOFF.md` → `reef/WALLPAPER_SPEC.md` → `paperkit/README.md`.
>
> 규칙
> - 한국어, 결론 먼저, 선택지가 있으면 추천안 하나 먼저
> - 돈 드는 일(유료 에셋·유료 API·크레딧)은 하기 전에 먼저 묻기. 그림은 코드로만(그림 파일·AI 이미지 안 씀), 글꼴은 주아체만
> - 회사 자료·코드 가져오지 않기. 어비스리움 같은 게임은 장르·재미 구조만 참고하고 이름·그림·캐릭터는 베끼지 않기
> - 소리는 "왁뿌 느낌"(종이 바삭 알갱이 + 둔탁 몸통 + 물방울, 콤보마다 맑은 층) 기준 유지, ASMR처럼 또렷하게
> - `sea/` 폴더만 고친다. `reef/`·`paperkit/`은 건드리지 않는다(맨 위 `STATUS.md`의 "종이 바다" 줄만 예외). `sea/HANDOFF.md` "규칙"의 모음 앱이 부르는 이름은 유지하고, 바꿔야 하면 STATUS 줄 '막힌 것'에 적는다
> - 빌드마다 sea 단독 versionCode를 올리고 APK는 `sea-proto-vN.apk`로 `/mnt/project-files/sea-builds/`에 넣어 줘(모음 앱 APK는 총괄이 만든다). 움직임을 바꾸면 GIF 시안도. push 전엔 `git fetch` + `rebase`. PR은 내가 요청할 때만
> - 배터리 목표 하루 5% 이하 유지
>
> 첫 할 일: 단독 빌드해서 렌더(`build/render/reef.png`, `feed/`)를 확인하고 `sea-proto-v2.apk`를 만들어 줘. 그다음 HANDOFF의 "다음 할 일" 2번(알·새끼 연출)과 3번(부모 색을 섞는 유전자)을 추천안과 함께 제안해 줘.
