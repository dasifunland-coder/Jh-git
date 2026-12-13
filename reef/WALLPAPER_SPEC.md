# 종이 벽지 연결 규칙 (2026-12-13)

모음 앱 **"Paper World"**(종이 세계, 예전 이름 수족관 벽지, 폴더 `reef/`, 패키지 `com.jh.reef`)에 다른 게임을 "종이 벽지"로 붙이기 위한 약속.
세계관: 게임 하나 = Paper World 지도 위 **장소** 하나(예: 종이 바다 = 바다 마을, 벽지 벗기기 = 벽지 골목). 스토어 제목은 검색용으로 "Paper World: 종이 바다 수족관 배경화면"처럼 수족관을 함께 둔다.
각 게임은 자기 폴더에서 **혼자 깔리는 앱으로 계속 개발**하고, 모음 앱은 원본을 건드리지 않고 그 소스를 함께 컴파일해 붙인다.
실제 예: `bricks/`(벽지 벗기기) → `reef/src/com/jh/bricks/BricksBridge.java`.
**새 벽지는 템플릿으로 시작한다**: 순서·체크리스트 `reef/NEW_WALLPAPER_TEMPLATE.md`, 뼈대 생성 `python3 reef/tools/new_wallpaper.py ...`(첫 예: `garden/` 종이 정원).

## 0. 역할과 현황판

- 현황판: 저장소 맨 위 `STATUS.md`. 각 프로젝트는 작업이 끝날 때마다 **자기 줄만** 고친다
- 총괄 본부(프로젝트 "Wallpaper 수족관 게임", 화면 이름 "수족관 벽지 (총괄)"): 모음 앱 공통부·다리·paperkit·**모음 앱 빌드와 versionCode(여기서만)**·공용 그림/소리 기준·이 규칙
- 수족관(종이 바다)은 2026-12-13부터 다른 게임처럼 **종이 바다 프로젝트**가 맨 위 `sea/`에서 만든다(인수인계 `sea/HANDOFF.md`)
- 게임 프로젝트: 자기 폴더 게임만, 단독 시험 APK만. `reef/`는 건드리지 않는다(맨 위 `STATUS.md` 자기 줄과 `reports/<자기 id>/`만 예외)
- **작업이 끝날 때마다 총괄에 보고**(2026-12-13~): 보고서 한 장 `reports/<게임id>/YYYY-MM-DD-<짧은-제목>.md`(틀 `reports/TEMPLATE.md`: 한 일·커밋·단독 APK와 versionCode·시험 결과·모음 앱에 영향·총괄에 요청·막힌 것·다음 할 일) + `STATUS.md` 자기 줄 + 같은 브랜치 push(직전 fetch·rebase). 커밋 첫 줄 `[보고] <id>: <제목>`. 시작할 때는 `reports/hq/`의 새 답장을 먼저 읽는다. 자세한 건 `reports/README.md`

## 모음 앱 폴더 지도

| 위치 | 내용 | 누가 고치나 |
|---|---|---|
| `reef/src/com/jh/reef/`, `reef/res/`, `reef/build.gradle`, `reef/AndroidManifest.xml` | 공통부: 고르기 화면(MainActivity), 엔진(ReefWall), Paper·PaperScene·Papers·Shop·App, 종이 UI 부품(PaperUi, public이라 게임 화면도 씀), 벽지 등록(XxxPaper)·화면 덧대기(XxxActivity) | 총괄 본부 |
| `sea/` (com.jh.sea) | 수족관 종이 바다 원본: 규칙·그림·소리·저장·화면(SeaActivity)·단독 배경화면(SeaWall)·테스트·썸네일 | 종이 바다 프로젝트 |
| `reef/src/com/jh/sea/SeaBridge.java`, `reef/src/com/jh/reef/SeaGameActivity.java` | 종이 바다 다리·화면 덧대기(지도 단추·ReefWall) | 총괄 본부 |
| `reef/src/com/jh/bricks/BricksBridge.java` | 벽지 벗기기 다리 | 총괄 본부 |
| `bricks/` | 벽지 벗기기 원본 | 벽지 벗기기 프로젝트 |

## 1. 폴더와 패키지

- 저장소 `dasifunland-coder/jh-git`, 브랜치 `ccr-077fec4d-ffuwm2`, 게임마다 폴더 하나: `<게임>/`, 패키지 `com.jh.<게임>`
- 혼자 깔리는 앱 구성은 지금처럼: `<게임>Wall`(라이브 배경화면 서비스), `MainActivity`(게임 화면), 장면·규칙·저장·소리 클래스
- `reef/` 틀(build.gradle, debug.keystore, 엔진, 테스트 구조)을 복사해 시작해도 된다. 단 `com.jh.reef` 클래스를 import하지 않는다(혼자 빌드가 깨짐)

## 2. 반드시 지킬 것 (붙일 수 있게)

1. **자바 코드에서 `R`을 쓰지 않는다.** 그림·소리는 코드로 만든다. 모음 앱에선 `R`이 `com.jh.reef.R`이라 컴파일이 깨진다. 썸네일·아이콘 같은 리소스 파일은 있어도 되지만 코드에서 부르지 않는다
2. **장면 클래스**(예: `BrickScene`)가 배경화면 한 장면을 혼자 다 한다. 엔진(`<게임>Wall`)은 얇게: 프레임·보임/안 보임·터치만. 장면에 있어야 할 것:
   - `size(w, h)`, `xOff`(0~1 페이지 넘김), `step(dt)`, `draw(Canvas)`, `lively()`(쉬어도 되면 false → 5fps)
   - `tap(x, y)` → `TAP_NONE=0 / TAP_ACT=1 / TAP_MENU=2`(메뉴 = 게임 화면 열기)
   - `locked`(잠금화면 위면 톡·소리 안 함), `probe`(확인 모드 문구), `showRecap(String)`(밀린 시간 요약)
3. **엔진이 하는 일은 정적 메서드로** 부를 수 있게 둔다: `Store.catchUp(c)`, `Store.save(c)`, `Store.<게임>(c)`, 소리 `XxxAudio.get(c).tap(...)` 등. 모음 앱의 다리(Bridge)가 이것들을 그대로 부른다
4. **저장은 게임 이름으로**: SharedPreferences 파일 이름 = 게임 id(예: `"bricks"`, 절대 `"reef"` 금지), 캐시·filesDir 파일 이름 앞에도 게임 id
5. **미리보기 엔진**(배경화면 고르기 화면)은 진행을 복사해서 돌린다(`isPreview()` → `Load(save())`). 재화가 두 번 쌓이지 않게
6. **게임 화면**은 `public class MainActivity extends Activity`(final 금지), `onCreate`에서 `setContentView` 한 번. 배경화면 설정 단추 글자는 **"배경화면으로 지정하기"**로 통일(모음 앱이 이 단추를 자기 배경화면으로 돌려 준다)
7. **썸네일**: `res/drawable-nodpi/<게임>_thumb.png`(세로, 렌더 테스트가 만듦). 모음 앱이 복사해 고르기 화면에 쓴다
8. **종이 조각용 진행 숫자**: 줄지 않는 누적 숫자(누적 처치·누적 개화·도감 수 등)를 public 필드나 정적 메서드로 읽을 수 있게 둔다. 재화 코드는 넣지 않는다(정산은 모음 앱 다리가 함, `reef/WORLD.md`)
9. **권한 없음**(접근성·저장소 권한 쓰지 않기, 사진은 시스템 선택기), **광고·결제 코드 넣지 않기**(아래 4번)

## 3. 공용 종이 그림·소리

- 스타일: 코드로 그리는 **종이(키리가미) 미니어처 디오라마** — 아래 3-2절 필수 기준. 'Wallpaper = paper' 말장난을 살린다. 도구는 공용 라이브러리 **`paperkit/`**(`com.jh.paperkit.PaperKit`, 사용법 `paperkit/README.md`), 기준 그림은 종이 바다 `sea/src/com/jh/sea/PaperArt.java`
- 그림 파일·유료 생성(픽셀랩·AI 이미지)은 쓰지 않는다(돈 드는 일은 사용자에게 먼저 묻기)
- 글꼴: **주아체(OFL) 하나로 통일**(제목·단추·본문·배경화면 글자). 게임마다 쓰는 글자만 남긴 부분 글꼴을 `assets/<게임>/font/jua.ttf`에 두고 R 없이 이름으로 읽는다(예: `bricks/tools/subset_jua.py`, `com.jh.bricks.Font`). OFL 라이선스 파일 같이
- 소리: 순수 자바 합성 + SoundPool, **'왁뿌 느낌' 7성질**(겉 바삭·속 둔탁·귀 앞 건조·힘 비례·매번 다름·잘할수록 맑아짐·입력 즉시, 숫자는 `reef/HANDOFF.md`). 무음·진동이면 안 냄. 저절로 나는 소리는 기본 끔
- 공용 종이 그림은 **복사하지 않고 `paperkit/`을 가리킨다**: 단독 앱 `build.gradle`에 `java.srcDirs = ['src', '../paperkit/src']`(모음 앱은 이미 넣음). `paperkit/`은 총괄 본부만 고친다. 소리·Font·Store는 아직 게임마다 복사(패키지가 다르므로)
- 배터리: 보일 때만 그림, 최대 25fps, 안 보이면 저장하고 멈춤

## 3-2. 필수 종이 아트 기준 (모든 장소, 2026-12-13~)

종이 바다 v10에서 다듬은 느낌을 모든 장소가 같이 쓴다. 지도에서 장소를 옮겨 다녀도 같은 종이 세계로 보여야 한다.

1. **종이 한 장 = `PaperKit.Brush.sheet`**: 번지는 그림자 5겹 + 위 가장자리 **흰 종이 단면**(두께) + 위 밝고 아래 어두운 면 + **물감 번짐** + **종이 섬유**. 배경 층·큰 소품은 전부 이것으로(직접 칠한 모양은 `Brush.texture`)
2. **미니어처 디오라마 깊이**: 가장 먼 층은 `PaperKit.Focus`(k≈0.16)로 초점 흐림, 맨 앞에 흐린 잎·소품 하나(k≈0.08, 패럴랙스 가장 큼)
3. **몽환 파스텔·은은한 빛**: 바탕·층 색은 `PaperKit.dream(col, 1)`, 빛 쪽 크림색 번짐 + 반대쪽 분홍/라벤더 노을, 화면 위 빛 알갱이 `PaperKit.Bokeh`
4. **일렁이는 빛**(물·숲·햇빛이 있는 장소): `PaperKit.Caustics` 세기 0.05~0.19
5. **종이결**: 마지막에 `Brush.grainOver`(티끌), 밝은 파스텔 화면은 `brush.fiberAlpha(90~110)`
6. **글꼴은 주아체 하나**: 제목·단추·본문·배경화면 글자·알림까지. 시스템 기본 글꼴(`Typeface.DEFAULT`·`DEFAULT_BOLD`·`MONOSPACE`)과 다른 글꼴(도트 글꼴 등) 금지. 시스템 토스트도 기기 글꼴이라 쓰지 않는다(`Font.toast` 또는 장면 안 알림). 새 문구 넣으면 부분 글꼴 다시 만들기
7. **배터리**(하루 5% 이하): 1·2·3의 무거운 그리기는 배경 캐시를 다시 그릴 때만. 매 프레임은 캐시 붙이기 + Bokeh·Caustics·Focus.draw만(할당 없음)
8. 그림 파일·유료 생성 금지(그대로)

확인: 렌더 시험 그림(`build/render/*.png`)을 종이 바다 썸네일과 나란히 놓고 볼 때 같은 세계로 보이는지. 체크리스트는 `reef/NEW_WALLPAPER_TEMPLATE.md` 3절.

## 3-1. 세계관·공통 재화 (모음 앱만 한다)

- 모든 장소는 `reef/WORLD.md`의 이야기("찢어진 종이 지도를 다시 펼친다")를 따른다. 장소 이름·역할·조각 버는 법은 그 표에 한 줄
- **재화 규칙**: 게임 안 재화는 게임마다 따로(이름은 그 게임 행동에서 나온 물건: 사료·벽지 껍질·꽃잎·물결표…, "조각"이라는 말은 쓰지 않음), 공통 재화는 **종이 조각 하나**. 게임 재화를 종이 조각으로 바꿔 주거나 합치지 않는다(`reef/WORLD.md` 3절)
- 공통 재화 **"종이 조각"**: 게임마다 버는 법만 다르고 쓰는 곳은 지도 한 곳. 모음 앱 다리에 `public static void pieces(Context c)`를 두고 `com.jh.reef.Pieces.meter(c, 게임id, 이름, 진행 숫자, 한 칸당 조각)`만 부른다. `<게임>Paper`는 `earnHow()`(안내 한 줄)와 `earnPieces(c)`(다리 `pieces` 호출)를 덮어쓴다
- 장소마다 하루 30개 상한, 처음 정산은 0부터(하루 상한 안). 게임 화면 안에서는 조각을 쓰지 않는다
- 조각 쓰는 곳 = 지도의 접힌 땅 펼치기 + **풀단지 가게**(지도 꾸미기·장소 선물). 장소 선물을 받으려면 게임은 효과를 넣는 정적 메서드만 내주고, 총괄이 다리 `giftXxx(c)`와 `Paper.gifts()`로 붙인다(`reef/WORLD.md` 15절)

## 4. 광고·결제 (모음 앱만 한다)

- 광고는 **앱 화면 안에서만, 사용자가 눌러서 보는 보상형만**. 배경화면·잠금화면·홈 화면 위에는 절대 안 띄운다(Play 정책)
- 결제는 벽지 **영구 해금 일회성**. 둘 다 모음 앱의 `reef/src/com/jh/reef/Shop.java`가 맡는다. 게임 쪽엔 SDK를 넣지 않는다

## 5. 모음 앱으로 가져오는 절차 (모음 앱 작업이 한다, 원본 폴더는 안 건드림)

1. `reef/build.gradle`의 `java.srcDirs`에 `'../<게임>/src'` 추가, 썸네일은 `paperThumbs` 복사 작업에 한 줄(원본에서 빌드 때 가져옴)
2. `reef/src/com/jh/<게임>/<게임>Bridge.java`: 게임 패키지 안에서 `com.jh.reef.PaperScene`을 구현해 `<게임>Wall` 엔진이 하던 일(정산·저장·소리·사진)을 옮긴다. `status(Context)` 한 줄, 종이 조각 `pieces(Context)`도(3-1)
3. `reef/src/com/jh/reef/<게임>Paper.java`(`Paper` 상속: id·이름·소개·sku·썸네일, 지도용 `place()` 장소 이름과 `drawPlace()` 오린 종이 장소 그림 — 그림 도구는 `WorldMap`) + `<게임>Activity extends com.jh.<게임>.MainActivity`(`MainActivity.SHELF_LABEL` 'Paper World 지도' 단추, 지정하기 단추 돌리기)
4. `reef/AndroidManifest.xml`에 `<게임>Activity` 등록, `Papers.ALL`에 한 줄
5. `PapersTest`에 장면·화면 시험 추가 → 빌드(versionCode 올림) → `reef-proto-vN.apk` → `STATUS.md` 그 게임 줄에 '연결됨'
- 게임 쪽 장면·Store·소리 API가 바뀌면 Bridge만 맞추면 된다. 원본이 혼자 빌드되는 한 모음 앱도 따라온다

## 6. 개발자 모드 연결 (선택, 2026-12-13~)

모음 앱에는 시험용 **개발자 도구**가 있다(`reef/src/com/jh/reef/Dev.java`·`DevActivity.java`). **디버그 빌드에서만** 열리고(앱의 debuggable 표시로 판단), 출시 빌드에서는 단추도 화면도 없다.

- 여는 법: Paper World 지도 왼쪽 아래 **나침반을 3초 안에 7번 톡** → 지도 아래 "개발자 도구" 단추. 끄기는 도구 맨 아래
- 공통 도구(게임이 할 일 없음): 모든 게임 리셋·공통부만 리셋·장소별 리셋(두 번 눌러야 지움, 지운 뒤 앱 다시 켬), 첫 화면 다시 보기, 종이 조각 +10/+100·잔고 0·오늘 번 양 비우기·하루 상한 무시, 접힌 땅 모두 펼치기/다시 접기, 풀단지 가게 꾸미기 다 갖기·오늘 선물 다시 사기·가게 초기화, 새 날처럼, 배경화면 확인 표시(fps·프레임 시간·배터리)·프레임 15/25/60, 크래시 기록(자동 저장)·최근 로그 보기·공유, 버전·커밋 표시
- 장소별 리셋은 `Paper.savePrefs()`(기본 = 게임 id 저장 파일 하나)·`saveFiles()`(앱 files 안 사진 등)를 지운다. **저장 파일 이름 = 게임 id** 규칙(2절)을 지키면 따로 할 일 없음. 다른 파일을 더 쓰면 `<게임>Paper`에 적어 달라고 총괄에 알린다
- 게임별 도구(선택): 다리에 아래 메서드 하나를 두면 "시간 빨리 감기(+1시간·+3시간·+8시간·+1일)"와 "게임 재화 듬뿍"이 그 장소에도 듣는다. 다리는 모음 앱 폴더(`reef/src/com/jh/<게임>/`)에 있으니 **총괄이 붙인다**. 게임 쪽은 아래 두 가지만 지키면 된다

```java
/** 개발자 명령. 결과 한 줄(화면에 보임), 모르는 명령이면 null */
public static synchronized String dev(Context c, String cmd, long arg) {
    // "skip": 마지막으로 본 시각(lastSeen)과 시간으로 자라는 것들의 시작 시각을 arg(ms)만큼 앞당기고 저장
    //         → 다음에 장면이 켜질 때 catchUp이 그만큼 지난 것처럼 정산
    // "rich": 게임 재화를 듬뿍 넣고 저장
    return null;
}
```
  `<게임>Paper`는 `@Override String dev(Context c, String cmd, long arg) { return <게임>Bridge.dev(c, cmd, arg); }`
- 게임 쪽 조건: ① 밀린 시간 정산이 `System.currentTimeMillis()`와 **public `lastSeen`**(또는 그에 해당하는 public 시각) 차이로 계산될 것 ② 시간으로 자라는 것(새끼·씨앗·항해 등)의 시작 시각도 public이거나, 앞당기는 public 메서드가 있을 것 ③ 대표 재화가 public 필드일 것. 지금 4곳(바다 마을·벽지 골목·전사의 언덕·꽃 언덕) 모두 붙어 있다
- 게임 화면 안의 자체 디버그 기능은 게임 프로젝트 마음대로 두되, 출시 빌드에서는 꺼지게(debuggable 확인) 한다

### 게임 프로젝트에 붙여 넣을 문구

> Paper World 모음 앱에 개발자 모드(디버그 빌드 전용)가 생겼어. 이 게임도 "시간 빨리 감기·재화 듬뿍"이 듣게 하려면 `reef/WALLPAPER_SPEC.md` 6절 조건만 지켜 줘: 밀린 시간 정산은 `System.currentTimeMillis()`와 public `lastSeen` 차이로, 시간으로 자라는 것의 시작 시각도 public(또는 앞당기는 public 메서드), 대표 재화는 public 필드. 저장 파일 이름은 게임 id 하나(사진 같은 파일을 더 쓰면 이름을 STATUS.md 자기 줄 '막힌 것' 칸에 적어 줘). 다리의 `dev()` 연결은 총괄이 하니 `reef/`는 건드리지 마.

## 다른 프로젝트 Claude에게 붙여 넣을 안내

> 이 게임은 모음 앱 "Paper World"(종이 세계)에 한 장소로 '종이 벽지'로 들어가. 총괄은 "Wallpaper 수족관 게임" 프로젝트가 하고, 여기는 이 게임만 만들어. 저장소 jh-git 브랜치 ccr-077fec4d-ffuwm2에서 시작할 때 맨 위 `STATUS.md`와 `reef/WALLPAPER_SPEC.md`를 먼저 읽고 그 규칙대로 해 줘. 핵심: 자기 폴더·패키지 `com.jh.<게임>`로 혼자 깔리는 앱을 계속 만들되 자바 코드에서 R 쓰지 않기, 장면 클래스가 size·xOff·step·draw·tap(0/1/2)·lively·locked·showRecap을 갖기, 저장 파일 이름은 게임 id, 종이 조각 정산용으로 줄지 않는 누적 진행 숫자를 public으로 두기(재화 코드는 안 넣음, reef/WORLD.md), 게임 화면은 public MainActivity에 "배경화면으로 지정하기" 단추, 썸네일 `<게임>_thumb.png`, 권한·광고·결제 코드 넣지 않기. 그림은 공용 종이 아트 라이브러리 `paperkit/`(build.gradle srcDirs에 `'../paperkit/src'`, 사용법 `paperkit/README.md`)로 3-2절 필수 기준(Brush.sheet 종이·먼 층 흐림·맨 앞 흐린 잎·dream 파스텔·Bokeh 빛 알갱이)을 지키고, 글꼴은 주아체 하나(시스템 기본·도트 글꼴·시스템 토스트 금지). APK는 단독 시험용만(모음 앱 빌드·versionCode는 총괄이 함). `reef/` 폴더는 건드리지 말고, 작업이 끝날 때마다 `STATUS.md`의 자기 줄(상태·마지막 커밋·다음 할 일·막힌 것·고친 날)만 고쳐. push 전엔 fetch·rebase.
