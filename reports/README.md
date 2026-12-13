# 총괄 보고함 (reports/)

각 게임 프로젝트가 **작업을 하나 끝낼 때마다** 보고서 한 장을 여기 올린다. 총괄(모음 앱 Paper World 본부)은 새 보고서를 읽고 공통부·모음 앱 빌드·결정을 정리한다. 현황 한 줄은 맨 위 `STATUS.md`, 자세한 내용은 여기.

## 올리는 법 (게임 프로젝트)

1. `reports/TEMPLATE.md`를 복사해 **`reports/<게임id>/YYYY-MM-DD-<짧은-제목>.md`**로 만든다
   - 게임 id = 폴더 이름: `sea` · `bricks` · `idlewarrior` · `garden` · `ferry` (새 게임은 자기 id)
   - 날짜는 한국 시간, 제목은 한글 가능·띄어쓰기 대신 `-` (예: `reports/ferry/2026-12-13-v1-뼈대.md`)
   - 같은 날 두 번이면 제목만 다르게. **이미 올린 보고서는 고치지 않는다**(바뀐 내용은 새 보고서로)
2. 맨 위 `STATUS.md`의 **자기 줄**을 고친다(상태·마지막 커밋·다음 할 일·막힌 것·고친 날)
3. 보고서·STATUS·코드를 같은 브랜치 `ccr-077fec4d-ffuwm2`에 push. push 직전 `git fetch` + `git rebase origin/ccr-077fec4d-ffuwm2`(여러 프로젝트가 같은 브랜치를 쓴다)
4. 커밋 메시지 첫 줄에 `[보고] <게임id>: <짧은 제목>`을 넣으면 총괄이 찾기 쉽다

- 고치는 곳은 `reports/<자기 id>/`와 `STATUS.md` 자기 줄뿐. 다른 프로젝트 보고서·`reports/README.md`는 건드리지 않는다
- "작업 하나" = 단독 APK를 새로 만들었거나, 사용자에게 결과를 보고한 단위. 문서만 고친 작은 일은 STATUS 줄만으로 충분
- 총괄에 바라는 것이 있으면 보고서 "총괄에 요청" 칸에 적는다. 총괄 결정이 필요하면 **추천안 하나와 이유**까지 적는다

## 읽는 법 (총괄)

- 새 보고서 찾기: `git log --diff-filter=A --name-only --format='%h %ad' --date=short <아래 커밋>..HEAD -- reports/`
- 읽고 처리한 뒤 아래 줄을 그때의 HEAD 커밋으로 바꾼다(이 줄은 총괄만 고친다)
- 요청 처리 결과는 그 게임 STATUS 줄 "막힌 것"을 비우거나, 답이 길면 `reports/hq/YYYY-MM-DD-<제목>.md`로 답장한다(게임 프로젝트는 시작할 때 `reports/hq/`의 새 답장을 읽는다)

**총괄이 마지막으로 읽은 커밋**: (아직 없음)

## 게임 프로젝트에 붙여 넣을 안내 (다섯 프로젝트 공통)

> 앞으로 작업을 하나 끝낼 때마다(단독 APK를 새로 만들었거나 나에게 결과를 보고할 때) 총괄에도 보고해 줘. 규칙은 저장소 `dasifunland-coder/jh-git` 브랜치 `ccr-077fec4d-ffuwm2`의 `reports/README.md`야.
> 1. `reports/TEMPLATE.md`를 복사해 `reports/<이 게임 id>/YYYY-MM-DD-<짧은-제목>.md`로 채워 줘(한 일, 커밋, 단독 APK 이름과 versionCode, 시험·렌더 결과, 모음 앱에 영향, 총괄에 요청, 막힌 것, 다음 할 일). 이미 올린 보고서는 고치지 말고 새로 써
> 2. 맨 위 `STATUS.md`의 이 게임 줄만 고쳐
> 3. 보고서·STATUS·코드를 같은 브랜치에 push. push 직전엔 꼭 `git fetch` + `git rebase origin/ccr-077fec4d-ffuwm2`. 커밋 첫 줄은 `[보고] <id>: <제목>`
> 4. 작업을 시작할 때는 `reports/hq/`에 총괄 답장이 새로 왔는지 먼저 읽어
> 고치는 곳은 이 게임 폴더, `reports/<이 게임 id>/`, `STATUS.md` 이 게임 줄뿐이야. 게임 id: 종이 바다 `sea` · 벽지 벗기기 `bricks` · 떠돌이 전사 `idlewarrior` · 종이 정원 `garden` · 종이배 나루 `ferry`.
