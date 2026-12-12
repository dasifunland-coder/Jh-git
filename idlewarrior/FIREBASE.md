# 함께하기(랭킹·혈맹 공성) 서버 붙이기

키 없이 빌드하면 **연습 모드**(그림자 전사 랭킹, 용병 혈맹)로 돈다. 진짜 멀티는 Firebase 무료 요금제(Spark)로 붙인다. 결제 정보는 필요 없다.

1. https://console.firebase.google.com 에서 프로젝트 만들기 (애널리틱스는 꺼도 됨)
2. 빌드 > Authentication > 시작하기 > 로그인 방법에서 **익명** 사용 설정
3. 빌드 > Firestore Database > 데이터베이스 만들기 (위치 asia-northeast3 서울, 프로덕션 모드)
4. Firestore > 규칙 탭에 이 폴더의 `firestore.rules` 내용을 붙여 넣고 게시
5. 프로젝트 설정(톱니) > 일반에서 **웹 API 키**와 **프로젝트 ID** 확인
6. 빌드할 곳(클라우드 환경 "jh-git"의 환경 변수)에 `IW_FB_KEY`, `IW_FB_PROJECT` 로 넣고 다시 빌드
   (코드·저장소에는 넣지 않는다. 로컬에서는 `gradle -PiwFbKey=... -PiwFbProject=... assembleWall` 도 됨)

데이터: `players/{uid}`(랭킹), `clans/{code}`, `clans/{code}/members/{uid}`(이번 주 공성 피해). 공성 보스 체력 = 혈맹원 수(최소 3) × 40,000.
무료 한도는 하루 읽기 5만·쓰기 2만: 대략 활동 사용자 150~200명까지 무료, 넘으면 Blaze(종량제)로 바꿔야 한다. 방치 중엔 30분마다 쓰기 2번(읽기 없음), 랭킹 탭을 열 때만 읽기 약 50번(10분에 한 번까지).
