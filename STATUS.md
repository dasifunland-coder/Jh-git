# Paper World 현황판

모음 앱 **"Paper World"**(종이 세계, 예전 이름 수족관 벽지, 폴더 `reef/`)와 그 안의 장소(종이 벽지 게임)들의 현황. 게임 하나 = 세계 지도 위 장소 하나. 세계관·공통 재화 "종이 조각"은 `reef/WORLD.md`, 규칙은 `reef/WALLPAPER_SPEC.md`, 새 벽지 만드는 순서는 `reef/NEW_WALLPAPER_TEMPLATE.md`.

**고치는 법**: 각 프로젝트는 작업을 끝낼 때마다 **자기 줄만** 고친다(다른 줄·다른 폴더는 안 건드림). 칸 안에 `|`는 쓰지 않는다.
push 전 `git fetch` + `rebase` 필수(여러 작업이 같은 브랜치 `ccr-077fec4d-ffuwm2`를 쓴다).

| 게임 | 폴더 · 패키지 | 맡은 곳 | 상태 | 마지막 커밋 | 다음 할 일 | 막힌 것 | 고친 날 |
|---|---|---|---|---|---|---|---|
| 모음 앱 공통부(고르기 화면·엔진·결제/광고 자리) | reef/ (src·res) · com.jh.reef | 총괄 본부(Wallpaper 수족관 게임) | v18 빌드(versionCode 18): 풀단지 가게(종이 조각 상점, PieceShop·PieceShopActivity, reef/WORLD.md 15절) = 지도 꾸미기 9종(테이프 4·스티커 4·옛 벽지 테두리) + 장소 선물(바다 마을 알·물빛, 꽃 언덕 씨앗·꽃잎, 장소별 하루 1번). 접힌 땅 펼치기 우선 안내. 실제 결제와 안 섞음. v17 빌드(versionCode 17): 공용 종이 아트 라이브러리 paperkit/(종이 바다 v10 기법: 섬유·물감 번짐·흰 단면·번지는 그림자·먼 층 흐림·보케·물빛, paperkit/README.md)를 모음 앱이 함께 컴파일, 공통 UI 종이결·지도에 섬유+물감 번짐+은은한 빛, 알림도 주아체(Font.toast). 규칙 WALLPAPER_SPEC 3-2 "필수 종이 아트 기준". v16 빌드(versionCode 16): 세계관 "찢어진 종이 지도를 다시 펼친다"와 공통 재화 "종이 조각"(reef/WORLD.md, Pieces.java, 장소마다 하루 30개). 각 게임 다리에 pieces(c) 정산(진행 숫자 비교, 게임 내부 안 고침). 지도 칸 6개로 접힌 땅 2곳(조각 20·45) 보이고, 톡하면 펼치는 연출 → 새 장소 터. v15: 꽃 언덕·새 벽지 템플릿. 실기 확인 전 | (이 줄을 쓴 커밋) | 폰에서 조각 모이는 양·펼치기 확인 후 숫자 조정, 2단계 장소끼리 선물·지도 꾸미기·스크랩북(WORLD.md 5절), 결제·보상형 광고(3주 차) | 없음 | 2026-12-13 |
| 종이 바다(수족관) | reef/sea/ · com.jh.sea | 총괄 본부(Wallpaper 수족관 게임) | v14(versionCode 14, 전사의 언덕 연결 v13 포함): 톡 = 사료 주기(찢은 종이 사료가 팔랑이며 가라앉고 물고기들이 몰려와 먹음, 먹는 소리 뽁) + 사료 14알마다 새끼(같은 종 최대 5마리·새끼 동시 4·전체 24 상한), 새끼는 3시간에 걸쳐 자람(꺼 둔 시간 포함, 켤 때 정산). 톡 콤보·왁뿌 소리·종이 바다 그림 그대로. reef-proto-v14.apk | (이 줄을 쓴 커밋) | 1주 차: 폰 확인(사료·새끼)·배터리 측정·알 깨는 연출 | 실기 확인 대기 | 2026-12-13 |
| 벽지 벗기기 | bricks/ · com.jh.bricks | 벽지 벗기기 프로젝트 | 단독 v6(versionCode 7): paperkit 공통 종이 아트(Brush 칸 질감·흰 테두리, 뒷층 Focus 흐림·dream 색·Bokeh, 캐시 그리기) + 주아 쪽지 토스트. v5 주아체 유지. 모음 앱 두 번째 벽지로 연결됨 | (이 줄을 쓴 커밋) | 강화 +7·공 종류·환생, 밸런스 시뮬 | 모음 앱에서 주아로 보이려면 reef assets.srcDirs에 ../bricks/assets 추가와 BricksBridge에서 Font.get(app) 호출 필요(총괄 몫) | 2026-12-13 |
| 떠돌이 전사 | idlewarrior/ · com.jh.idlewarrior | 떠돌이 전사 프로젝트(Wallpaper 리니지 라이크) | 단독 v48(versionCode 48): 색감을 종이 바다 같은 밝은 파스텔로(하늘·산·땅 팔레트, 밤은 라벤더빛 살짝, 상태 막대 크림 쪽지, 어두운 중세 색감 끔). v47: Paper World 공통 종이 아트(paperkit 연결, 배경 층 Brush.sheet·먼 층 Focus·dream·빛, 맨 앞 흐린 풀잎·Bokeh, 절전 땐 끔)와 글꼴 주아체 하나(갈무리 삭제, 부분 글꼴 343KB+OFL). 모음 앱 세 번째 벽지로 연결됨(reef v13, 상태 막대 톡 → 배경화면 위 메뉴, 진동은 권한 있을 때만·알림 예약은 ic_stat 있을 때만). 연결 규칙 2번 맞춤: R 안 씀(그림은 파일 없이 전부 코드 종이, 소리·주아체는 assets/idlewarrior/ 를 Res가 이름으로 읽음), 장면 WarriorScene(size·offset·show·hide·step(dt,active)·draw·lively·tap 0/1/2·locked·probe·showRecap), Store.catchUp(c)→요약 문자열·Store.save(c)·Store.idlewarrior(c), 저장 prefs "idlewarrior", 미리보기는 Store.copy, 지정하기 단추, 썸네일 idlewarrior_thumb.png(세로). 그림 전부 코드 종이로 바꿈(v43 전사, v44 몬스터, v45 장비·아이콘·기술, v46 효과·소품, 그림 파일 삭제 → APK 0.9MB) | (이 줄을 쓴 커밋) | 폰에서 모음 앱 속 전사 확인(톡·메뉴·페이지), 게임 쪽 장면 API 바꾸면 reef/src/com/jh/idlewarrior/IdlewarriorBridge 맞추기 | 없음 | 2026-12-13 |
| 종이 정원 | garden/ · com.jh.garden | 총괄 본부가 템플릿으로 시작(이어 갈 새 프로젝트 예정) | 공용 paperkit 적용(v10 종이 언덕·먼 언덕 흐림·몽환 빛·보케·흙 위 햇살·맨 앞 흐린 풀잎, 게임 안 PaperKit 사본 삭제, build.gradle srcDirs에 ../paperkit/src). 뼈대 v1(단독 versionCode 1): 꽃 유전자 자동 생성(품종 수백)·톡=물 주기·콤보 12 꽃비·핀 꽃이 꽃잎 모음·교배 씨앗·도감·계절 4색·밤 반딧불이·왁뿌+물방울 소리. 모음 앱 네 번째 장소 '꽃 언덕'으로 연결됨(reef v15) | (이 줄을 쓴 커밋) | 실기 확인, 꽃잎 쓰는 곳(칸 늘리기·꾸미기·씨앗 고르기), 나무·손님, 도감 화면 | 없음 | 2026-12-13 |
| 종이배 나루 | ferry/ · com.jh.ferry | 종이배 나루 프로젝트(Wallpaper 종이배 나루) | 뼈대 v1(단독 versionCode 1, APK는 아직): 템플릿으로 시작. 접기 판(2~6칸·4분/척)→강 90초→항해 15·40·90분→귀항(짐 물결표·쪽지 8%), 톡=입김 물결(반경 안 배 2배)·콤보 12 순풍, 배 유전자(뱃머리·돛·깃발·무늬·색·크기, 다 열면 5760종)·선단 일지, 나루 키우기 규칙(화면은 v2), 시간대 4색 강·나루 그림(paperkit)·밤 등불·입김 소리. 종이 조각용 public 누적 숫자 homecomings·kinds()·notes(). 기획과 다른 점은 ferry/HANDOFF.md | (이 줄을 쓴 커밋) | ferry-proto-v1.apk 빌드(dl.google.com 되는 환경에서), v2 나루 키우기 화면·쪽지 24장 | 모음 앱 연결(FerryBridge·WorldMap.ferry·접힌 땅 이어받기)은 총괄 몫, v3 때 | 2026-12-13 |

## 공용 부품

- **공용 종이 아트 라이브러리** `paperkit/`(com.jh.paperkit.PaperKit): 모든 장소가 복사하지 않고 build.gradle srcDirs에 `'../paperkit/src'`로 가리킨다. 총괄 본부만 고친다. 사용법·필수 기준 `paperkit/README.md`, `reef/WALLPAPER_SPEC.md` 3-2절

## 역할

- **총괄 본부(이 프로젝트 "Wallpaper 수족관 게임")**: 모음 앱 공통부, 수족관(종이 바다) 개발, **모음 앱 빌드와 versionCode는 여기서만**(APK `reef-proto-vN.apk`), 공용 종이 그림·소리 기준, 연결 규칙(`reef/WALLPAPER_SPEC.md`), 이 현황판 정리·보고
- **게임 프로젝트**: 자기 폴더의 게임만 만든다. 단독 시험 APK만 만든다(자기 패키지·자기 versionCode). `reef/` 폴더는 건드리지 않는다. 끝날 때마다 이 표의 자기 줄을 고친다
- 모음 앱에 새 게임을 붙이는 일(다리·등록·빌드)은 총괄 본부가 한다. 원본 게임 폴더는 안 건드린다
