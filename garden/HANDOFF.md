# 종이 정원 (garden/) 인수인계

Paper World 네 번째 장소 **"꽃 언덕"**의 종이 벽지. 홈 화면 벽지에서 오린 종이 꽃과 나무를 키우는 방치형.
`reef/NEW_WALLPAPER_TEMPLATE.md` 템플릿(`reef/tools/new_wallpaper.py`)으로 만든 첫 벽지. 규칙은 `reef/WALLPAPER_SPEC.md`.

## 지금 상태 (2026-12-13, v4)

- v4(단독 versionCode 4, garden-proto-v4.apk): 사용자 요청 5가지 개선 전부
  - 화면: 양 끝 여백을 꽃 크기에 맞춰(`GardenScene.margin()`) 맨 왼쪽 꽃 안 잘림. 6칸부터 두 줄(홀수 칸 뒷줄, 조금 위·0.86배·살짝 어둡게), 꽃 크기 (5/칸)^0.55(8칸 ≈0.77). 겨울 하늘을 조금 진하게, 뒤 언덕은 푸른 회색 + 꼭대기 눈 띠, 흙 띠 #D5DFEC
  - 손맛: 필 때 늘었다 줄기(스쿼시)+반짝이, 씨앗 남길 때 꽃잎이 꼬리표로 날아감+"+30", 새 칸·고른 씨앗은 땅에서 솟는 새싹(`Garden.sproutMask` 비트를 장면이 소비), 톡하면 꽃이 살짝 끄덕. 효과 조각은 고정 배열(할당 없음), 살아 있는 동안만 lively
  - 계절감: 봄 꽃잎·여름 홀씨·가을 낙엽·겨울 눈(시간으로 자리 계산, 느려서 5fps에도 괜찮음). 날씨 `Garden.weather(년, 날)` 약 24% 비(겨울엔 함박눈): 흐린 하늘·회색 구름·빗줄기, 꽃 1.5배(`RAIN_BOOST`, `g.boost`는 장면이 넣고 꺼진 시간 정산엔 안 씀). 꼬리표에 '· 비'/'· 함박눈'
  - 교배와 도감: 게임 화면에서 핀 꽃 두 송이 톡 → '씨앗 고르기'(꽃잎 200, `crossPick(a,b)`가 a 칸에 심음). '도감 보기' = 같은 Activity 안 표본첩 화면(`BookView`, 모은 색·모양·무늬·꽃잎 수). 새 Activity를 안 만든 이유: 모음 앱 매니페스트를 안 건드리려고. 도감 값 `Gene.kind()`는 꽃잎 수가 같으면 같은 값으로 맞춤(예전 저장도 불러올 때 고침)
  - 꾸미기: 울타리 3종(300·800·2000)·화분 3종(400·1200·3000), 한 번 사면 바꿔 끼기. 저장 `deco=울타리:화분:산것비트`
  - 렌더: garden.png 9장면(+비·울타리·화분·함박눈 8칸·막 핀 꽃), book.png, app.png
- 패키지 `com.jh.garden`, 단독 versionCode 4(garden-proto-v4.apk). 모음 앱에 연결됨(reef v15, `GardenBridge`·`GardenPaper`·`GardenActivity`)
- 꽃밭 칸 늘리기(v3): 처음 `SLOTS`=5칸, 게임 화면 단추로 꽃잎 1,500·5,000·15,000장에 6·7·8칸(`MAX_SLOTS`·`SLOT_COST`·`buySlot()`, 열린 칸 수 `open`은 저장된 slots 개수로 복원). 새 칸엔 끝 꽃×첫 꽃 교배 씨앗. 칸이 늘면 같은 폭에 촘촘히, 꽃 크기 (5/칸)^0.8배(8칸 ≈0.69). 렌더 garden.png 여섯째 장면이 8칸
- 규칙 `Garden.java`: 꽃밭 5칸, 씨앗→싹→봉오리→핌(보일 때 12분), 빈 곳 톡 = 물 주기(콤보마다 조금 더), 콤보 12마다 꽃비, 핀 꽃이 꽃잎(재화) 모음, 3분 뒤 이웃 꽃과 교배한 씨앗을 남김, 처음 본 품종은 도감. 꺼진 시간 절반 속도·최대 8시간 정산
- 꽃 유전자 `Garden.Gene`: int 하나(꽃잎 4~9·모양 동글/별/하트/프릴·색 12·가운데 8·무늬 4·크기·키·잎 수). 이름 자동("점박이 분홍 프릴꽃"). 품종 수백 가지
- 그림 `FlowerArt`(꽃: 접힘선 꽃잎, 종이 접기처럼 한 장씩 펴짐)·`GardenScene`(계절 4색 하늘·언덕, 밤 19~6시 남색 하늘·달·별·반딧불이, 종이 물방울, 위쪽 꼬리표 → 게임 화면)
- 소리 `GardenSound`: 왁뿌 7성질 + 물방울 '똑', 콤보 2마다 5음계 층, 꽃비 = 해방음
- 렌더 확인: `build/render/garden.png`(봄·여름·가을·겨울·밤), `flowers.png`(유전자 24송이), `grow.png`(단계)

## 다음 할 일 (추천 순서)

1. 실기 확인(배터리·톡·잠금화면), 성장 속도·꽃잎 밸런스
2. 꽃잎 쓰는 곳: ~~꽃밭 칸 늘리기~~(v3) ~~씨앗 고르기·화분/울타리~~(v4 완료). 다음은 소리(씨앗 고르기·꾸미기 사기 때 효과음), 꾸미기 더(나무·손님 때 같이)
3. 나무(오래 자라는 큰 종이 나무, 계절마다 잎 색), 나비·새 손님
4. ~~도감 화면~~(v4). 희귀 성질(무늬 조합) 연출, 도감 모으기 보상
5. 지도 장소 그림 `reef/.../WorldMap.flowerHill` 다듬기(총괄 몫)

## 빌드

```
cd garden && ANDROID_HOME=/opt/android-sdk gradle --no-daemon -q testDebugUnitTest assembleDebug
```
SDK가 없으면 `reef/HANDOFF.md` 빌드 절(commandlinetools를 dl.google.com에서, 클라우드 환경 "jh-git"). 단독 APK는 `garden-proto-vN.apk`.
새 문구를 넣으면 `python3 tools/subset_jua.py <Jua-Regular.ttf>`(주아체 원본은 구글 폰트 OFL).

## 새 프로젝트 시작 안내 (새 프로젝트 첫 메시지로 붙여 넣기)

> 이 프로젝트는 **종이 정원**(Paper World의 장소 "꽃 언덕")만 만든다. 홈 화면 라이브 배경화면에서 오린 종이 꽃과 나무를 키우는 방치형 게임이야. 총괄(모음 앱 Paper World·빌드·versionCode)은 "수족관 벽지 (총괄)" 프로젝트가 한다.
>
> 저장소 `dasifunland-coder/jh-git`, 브랜치 `ccr-077fec4d-ffuwm2`. 시작할 때 이 순서로 읽어 줘: 맨 위 `STATUS.md` → `garden/HANDOFF.md` → `reef/WALLPAPER_SPEC.md` → `reef/NEW_WALLPAPER_TEMPLATE.md`.
>
> 규칙
> - 한국어, 결론 먼저, 선택지가 있으면 추천안 하나 먼저
> - 돈 드는 일(유료 에셋·유료 API·크레딧)은 하기 전에 먼저 묻기. 그림은 코드로만(그림 파일·AI 이미지 안 씀), 글꼴은 주아체만
> - 회사 자료·코드 가져오지 않기
> - `garden/` 폴더만 고친다. `reef/`는 건드리지 않는다(맨 위 `STATUS.md`의 "종이 정원" 줄만 예외). 모음 앱 연결(GardenBridge 등)이 바뀌어야 하면 STATUS 줄 '막힌 것'에 적는다
> - 자바 코드에서 R 쓰지 않기, 저장 이름은 "garden", 장면 약속(size·xOff·step·draw·lively·tap 0/1/2·locked·probe·showRecap)과 정적 API(`Store.garden(c)`·`Store.catchUp(c)`·`Store.save(c)`·`GardenAudio.get(c).tap(combo, x)`)는 이름을 유지(바꾸면 STATUS에 적기)
> - 빌드마다 garden 단독 versionCode를 올리고 APK는 `garden-proto-vN.apk`로 `/mnt/project-files/`에 넣어 줘(모음 앱 APK는 총괄이 만든다). push 전엔 `git fetch` + `rebase`. PR은 내가 요청할 때만
>
> 첫 할 일: 단독 빌드해서 렌더(`build/render/garden.png`)를 확인하고 `garden-proto-v2.apk`를 만들어 줘. 그다음 HANDOFF의 "다음 할 일" 2번(꽃잎 쓰는 곳: 꽃밭 칸 늘리기·꾸미기·씨앗 고르기)을 추천안과 함께 제안해 줘.
