# 작업 친구 (claudebuddy) — Claude Code 상태 라이브 배경화면

안드로이드 폰 잠금화면·홈화면 라이브 배경화면에서 도트 로봇이 PC의 Claude Code가 지금 하는 일을 보여 준다.
Paper World(종이 벽지 모음 앱)와 **따로** 만드는 단독 앱. 패키지 `com.jh.claudebuddy`, 다른 폴더 코드를 쓰지 않는다.

- 기획 원문: 인수인계서 https://claude.ai/artifact/S5RWQuuZK5j18mWhdE36uc
- 빌드: `cd claudebuddy && ANDROID_HOME=/opt/android-sdk gradle --no-daemon -q testDebugUnitTest assembleDebug`
  → `build/outputs/apk/debug/claudebuddy-debug.apk`, 렌더 시안 `build/render/poses.png`. 전달 이름 `claudebuddy-vN.apk`, 빌드마다 versionCode 올림
- PC 쪽 설치: `pc/README.md` (Claude Code 훅 → ntfy → 폰)

## 구조

| 파일 | 하는 일 |
|---|---|
| `Brain.java` | 소식(JSON) → 자세·말풍선. 시간 지나면 산책(쉬기) → 잠. 가짜 상태(시험 보기) |
| `Scene.java` | 72칸 도트 방(책상·창문·선반·방석)과 로봇 그리기, 말풍선. 자세마다 자리로 걸어감. 낮·밤 |
| `Feed.java` | ntfy JSON 스트림 듣기, 끊기면 2→60초 다시 잇기, 시험 소식 보내기 |
| `BuddyWallpaper.java` | 라이브 배경화면. 보일 때만 초당 10장·연결, 안 보이면 20초 뒤 연결 끊음. 톡하면 인사 |
| `MainActivity.java` | 설정: 미리보기, 배경화면 지정, 주제 이름, PC로 보낼 설정 문장 공유, 시험 신호, 가짜 상태 |

자세: 생각(요청 받음·계획·도우미) / 타자(고치기·만들기·명령) / 읽기(읽기·찾기·웹) / 부르기(허락 필요) / 만세(끝) / 산책 / 잠.

## 아직 안 정한 것(사용자 확인 전, 지금은 추천안대로)

- 캐릭터: 로봇 하나로 시작(AI 오피스 넷은 나중에)
- 연결: 무료 중계 서버 ntfy.sh(같은 와이파이 전용은 아직 없음, 서버 주소는 바꿀 수 있음)
