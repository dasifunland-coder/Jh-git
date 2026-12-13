# 새 종이 벽지 하나 만드는 순서 (템플릿, 2026-12-13)

Paper World에 장소(게임)를 하나 더 붙일 때 이 순서대로 한다. 규칙 자체는 `reef/WALLPAPER_SPEC.md`, 현황은 맨 위 `STATUS.md`.
첫 사용 예: **종이 정원**(`garden/`, 지도 장소 "꽃 언덕") — 아래 1단계 명령 한 줄로 뼈대를 만들고 2~3단계만 채웠다.

## 0. 정하기 (5분)

- **세계관 먼저**(`reef/WORLD.md` 0·7절을 읽고 **11절 체크리스트 7칸**을 채운다). 짧게:
  1. 원래 지도의 어디였나 2. 무엇이 잠들어 있고 벽지기는 무엇을 깨우나(톡 = ?) 3. 주민은 무엇을 오리고 접어 만든 것인가(양산 장치의 세계 속 이유) 4. 종이 조각은 어떤 누적 진행에서 떨어지나 5. 다른 장소와 주고받을 선물 하나씩 6. 9절 떡밥 A~G 중 어디에 단서 하나(정답은 말하지 않기) 7. 금지선(죽음·잔혹 없음, 코드 종이로 그림, 원작 안 닮음, 10절 말투)
  - 채운 7칸은 `<id>/HANDOFF.md` 맨 위에 붙이고, 총괄이 WORLD.md 2절·8절·9절 표에 옮긴다. 후보 장소는 WORLD.md 12절

| 정할 것 | 예(종이 정원) | 메모 |
|---|---|---|
| 게임 id(폴더·패키지·저장 이름) | `garden` | 영어 소문자, 한 번 정하면 안 바꿈. `reef`·`sea` 금지 |
| 클래스 앞글자 | `Garden` | `GardenScene`, `GardenWall`, `Store.garden(c)` 이 된다 |
| 벽지 이름 / 지도 장소 | 종이 정원 / 꽃 언덕 | 장소 = Paper World 지도 위 이름 |
| 한 줄 소개 | 오린 종이 꽃과 나무가… | 고르기 화면·배경화면 설명 |
| 놀이 한 줄 | 톡 = 물 주기, 콤보로 꽃이 핌 | **빈 곳 톡 = 콤보**는 모든 벽지 공통 |
| 양산 장치 | 꽃 유전자(숫자 하나 → 모양) | 그림 작업 없이 종류가 늘어나는 규칙 하나 |

## 1. 뼈대 만들기 (명령 한 줄)

```
python3 reef/tools/new_wallpaper.py <id> <Class> "<벽지 이름>" "<장소 이름>" "<한 줄 소개>" --font <Jua-Regular.ttf>
```
- 주아체 원본(OFL, 무료): `https://fonts.googleapis.com/css2?family=Jua` 안의 ttf 주소. `pip install fonttools` 필요
- 게임 프로젝트(총괄 아님)는 끝에 `--standalone-only` → `<id>/` 폴더만 만들고 `reef/`는 안 건드림
- 만들어지는 것

| 파일 | 하는 일 | 바꿀 곳 |
|---|---|---|
| `<id>/src/.../<Class>.java` | 규칙·진행·저장(순수 자바) | **여기부터 게임 규칙으로** |
| `<Class>Scene.java` | 배경화면 한 장면(약속: size·xOff·step·draw·lively·tap 0/1/2·locked·probe·showRecap) | 그림·톡 반응 |
| (복사 안 함) `../paperkit/` | 공용 종이 아트 라이브러리 `com.jh.paperkit.PaperKit`(build.gradle srcDirs에 이미 들어감, `paperkit/README.md`) | 고치지 않음(총괄만) |
| `<Class>Sound.java` / `<Class>Audio.java` | 왁뿌 7성질 합성 + SoundPool(톡·5음계 층·해방음) | 재질만(물방울·나뭇잎…) |
| `<Class>Wall.java` | 단독 시험용 라이브 배경화면 엔진 | 저절로 나는 소리 한 줄 정도 |
| `MainActivity.java` | 게임 화면("배경화면으로 지정하기" 단추) | 카드 내용 |
| `Store.java`·`Font.java` | 저장(prefs 이름 = id)·주아체 | 그대로 |
| `test/...Test.java`·`RenderTest.java` | 규칙 시험 / 진짜 렌더 + 썸네일 `<id>_thumb.png` | 시험 늘리기 |
| (총괄만) `reef/src/com/jh/<id>/<Class>Bridge.java`, `reef/src/com/jh/reef/<Class>Paper.java`·`<Class>Activity.java` + build.gradle·매니페스트·Papers.ALL 자동 수정 | 모음 앱 연결 | 상태 한 줄(status) |

## 2. 규칙 채우기 (`<Class>.java`)

- 틀: 보일 때 저절로 쌓임 → 빈 곳 톡 = 콤보(1.6초 안) → 콤보 12마다 해방 → 꺼진 시간은 절반 속도·최대 8시간 정산(`catchUp` 요약 한 줄)
- **양산 패턴(유전자)**: 숫자 하나(int)에 성질을 비트로 담고(예: 꽃잎 수 3비트·모양 2비트·색 4비트…), 그림 코드가 그 숫자만 보고 그린다. 교배 = 성질마다 부모 중 하나 + 12% 돌연변이. 도감 = 본 적 있는 `kind()` 집합. (예: `garden/src/com/jh/garden/Garden.java` `Gene`)
- 저장은 `key=value;` 문자열(필드 추가해도 옛 저장이 깨지지 않게 모르는 키는 무시)
- 단위 시험부터: 저장 왕복·콤보·정산 상한·양산 다양성

## 3. 그림·소리 채우기

- 그림은 코드로만(그림 파일·유료 생성 금지). **필수 종이 아트 기준(WALLPAPER_SPEC 3-2)** 체크리스트 — 템플릿 `TmplScene`에 기본으로 들어 있다:
  - [ ] 배경 층·큰 소품은 `brush.sheet`(흰 단면·번지는 그림자·물감 번짐·섬유)
  - [ ] 가장 먼 층은 `Focus` 초점 흐림(섬유 끄고), 맨 앞 흐린 잎·소품 하나
  - [ ] 색은 `PaperKit.dream`, 빛 쪽 크림 번짐 + 노을, 매 프레임 `Bokeh`
  - [ ] 물·숲·햇빛이 있으면 `Caustics` 일렁이는 빛
  - [ ] 마지막 `brush.grainOver`, 밝은 화면은 `fiberAlpha(90~110)`
  - [ ] 렌더 그림을 종이 바다 썸네일과 나란히 놓고 같은 세계로 보이는지 눈으로
- 배경은 크기·계절이 바뀔 때만 비트맵으로 미리 그리고, 매 프레임은 움직이는 것만. 홈 화면 아이콘 줄(위 18%·아래 12%)은 비우고 가운데 띠에 놀이
- `lively()`는 움직임이 있을 때만 true(아니면 엔진이 5fps로 쉼). 최대 25fps
- 글자는 주아체만(시스템 기본·도트 글꼴·시스템 토스트 금지, 알림은 `Font.toast`). 새 문구를 넣었으면 `python3 <id>/tools/subset_jua.py <Jua-Regular.ttf>` 다시
- 소리는 `<Class>Sound.tap()`의 재질만 바꾼다. 무음·진동이면 안 냄, 저절로 나는 소리 기본 끔

## 4. 단독 시험 앱

```
cd <id> && ANDROID_HOME=/opt/android-sdk gradle --no-daemon -q testDebugUnitTest assembleDebug
```
- 렌더 결과 `build/render/*.png`를 꼭 눈으로 확인(아이콘 자리 흰 네모 포함), 썸네일이 갱신됨
- 단독 APK 이름은 `<id>-proto-vN.apk`(단독 versionCode는 게임 폴더 것). SDK가 없으면 `reef/HANDOFF.md` 빌드 절 참고(jh-git 환경)

## 5. 모음 앱 합치기 (총괄 본부만)

- [ ] 1단계 스크립트가 고친 `reef/build.gradle`(srcDirs·assets·paperThumbs)·`AndroidManifest.xml`·`Papers.ALL` 확인(충돌 나면 손으로)
- [ ] 지도 장소 그림: `WorldMap`에 전용 함수(예: `flowerHill`) → `<Class>Paper.drawPlace`
- [ ] 종이 조각(`reef/WORLD.md`): 다리 `pieces(Context)`에 진행 숫자 `Pieces.meter(...)`, `<Class>Paper.earnHow()` 한 줄, WORLD.md 2·3절 표에 한 줄
- [ ] 세계관(WORLD.md 11절 7칸) → 2절 표·8절 장소 설정·9절 떡밥/연결고리 표에 한 줄씩
- [ ] 접힌 땅 이어받기(WORLD.md 4절): 새 장소는 맨 앞 `Paper.Soon`의 `land()` id·`unfoldCost()`를 이어받고, 그 Soon 줄을 빼고 끝에 새 접힌 땅(새 id) 하나 더하기
- [ ] `reef/test/.../PapersTest`에 장면·화면 시험(예: `gardenPaper`)
- [ ] `reef/build.gradle` versionCode 올림 → `reef-proto-vN.apk` → `/mnt/project-files/reef-builds/`
- [ ] push 전 `git fetch` + `rebase`(다른 작업이 같은 브랜치·같은 Papers 줄을 고칠 수 있음)

## 6. STATUS 줄

맨 위 `STATUS.md` 표에 한 줄: `| <벽지 이름> | <id>/ · com.jh.<id> | <맡은 곳> | 상태 | (이 줄을 쓴 커밋) | 다음 할 일 | 막힌 것 | 날짜 |` (칸 안에 `|` 금지). 그 뒤로는 각 프로젝트가 자기 줄만 고친다.

## 6-1. 총괄에 보고 (작업 끝날 때마다)

- `reports/TEMPLATE.md`를 복사해 `reports/<id>/YYYY-MM-DD-<짧은-제목>.md`로 채우고, STATUS 자기 줄과 함께 push(직전 `git fetch` + `rebase`). 커밋 첫 줄 `[보고] <id>: <제목>`
- 작업을 시작할 때는 `reports/hq/`에 총괄 답장이 새로 왔는지 먼저 본다. 규칙 전체는 `reports/README.md`

## 7. 새 프로젝트로 이어 갈 때

게임 하나를 따로 오래 만들 거면 프로젝트를 새로 만들고 `<id>/HANDOFF.md`의 "새 프로젝트 시작 안내"를 첫 메시지로 붙여 넣는다(예: `garden/HANDOFF.md`).

## 템플릿 고치기

- 템플릿 원본: `reef/template/game/`(단독 앱, 글자 `Tmpl`/`tmpl`/`@TITLE@`/`@PLACE@`/`@BLURB@`가 바뀜), `reef/template/collection/`(모음 앱 쪽 세 파일)
- 종이 그림은 공용 `paperkit/` 하나라 고치면 모든 벽지가 따라온다(복사본 없음). 복사해 쓰는 부품(Sound·Audio·Wall·Font)을 고치면 템플릿에도 반영한다
