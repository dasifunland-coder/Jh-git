# 작업 친구 — PC 쪽 설치 (Claude Code 훅)

Claude Code가 도구를 쓸 때마다 폰 배경화면 앱 **작업 친구**(com.jh.claudebuddy)로 상태를 보낸다.
중계는 ntfy(기본 `https://ntfy.sh`, 무료·가입 없음). 폰 앱의 **주제 이름**과 여기 주제 이름이 같아야 이어진다.

## 보내는 것 / 안 보내는 것

| 때 | 보내는 내용 |
|---|---|
| 요청을 보냄 (UserPromptSubmit) | `{"e":"prompt"}` |
| 도구 쓰기 직전 (PreToolUse) | 도구 이름 + 파일 이름만(경로 빼고) 또는 명령의 첫 단어만. 예 `{"e":"tool","t":"Edit","d":"player.gd"}` |
| 허락·답 기다림 (Notification) | `{"e":"ask","d":"permission"}` |
| 답을 끝냄 (Stop) | `{"e":"stop"}` |
| 세션 끝 (SessionEnd) | `{"e":"end"}` |

명령 전체, 파일 내용, 검색어, 폴더 경로는 보내지 않는다. 주제 이름을 아는 사람은 위 내용을 볼 수 있으니 주제 이름은 길게(앱이 만들어 준 것 그대로) 쓴다.

## Windows

1. `buddy-hook.ps1`을 `%USERPROFILE%\.claude\buddy\buddy-hook.ps1`에 둔다.
2. `%USERPROFILE%\.claude\settings.json`의 `"hooks"`에 아래를 **합친다**(이미 있는 훅은 지우지 말 것). `<주제>`는 폰 앱의 주제 이름, 경로의 `<사용자>`는 실제 사용자 폴더.

```json
{
  "hooks": {
    "UserPromptSubmit": [{ "hooks": [{ "type": "command", "async": true, "timeout": 10,
      "command": "powershell -NoProfile -ExecutionPolicy Bypass -File \"C:/Users/<사용자>/.claude/buddy/buddy-hook.ps1\" -Topic <주제>" }] }],
    "PreToolUse": [{ "matcher": "*", "hooks": [{ "type": "command", "async": true, "timeout": 10,
      "command": "powershell -NoProfile -ExecutionPolicy Bypass -File \"C:/Users/<사용자>/.claude/buddy/buddy-hook.ps1\" -Topic <주제>" }] }],
    "Notification": [{ "hooks": [{ "type": "command", "async": true, "timeout": 10,
      "command": "powershell -NoProfile -ExecutionPolicy Bypass -File \"C:/Users/<사용자>/.claude/buddy/buddy-hook.ps1\" -Topic <주제>" }] }],
    "Stop": [{ "hooks": [{ "type": "command", "async": true, "timeout": 10,
      "command": "powershell -NoProfile -ExecutionPolicy Bypass -File \"C:/Users/<사용자>/.claude/buddy/buddy-hook.ps1\" -Topic <주제>" }] }],
    "SessionEnd": [{ "hooks": [{ "type": "command", "async": true, "timeout": 10,
      "command": "powershell -NoProfile -ExecutionPolicy Bypass -File \"C:/Users/<사용자>/.claude/buddy/buddy-hook.ps1\" -Topic <주제>" }] }]
  }
}
```

3. 시험: PowerShell에서
```
powershell -NoProfile -ExecutionPolicy Bypass -File "$env:USERPROFILE\.claude\buddy\buddy-hook.ps1" -Topic <주제> -Test 시험.txt
```
폰 친구가 "파일 고치는 중: 시험.txt"로 바뀌면 성공.

중계 서버를 바꿨으면 명령 끝에 `-Server https://내-서버` 를 붙인다.

## Mac · Linux

1. `buddy-hook.sh`를 `~/.claude/buddy/buddy-hook.sh`에 두고 `chmod +x`.
2. 위 JSON과 같은 모양으로, `command`만 `"~/.claude/buddy/buddy-hook.sh <주제>"`로 바꿔 합친다(서버를 바꿨으면 두 번째 인자로).
3. 시험:
```
echo '{"hook_event_name":"PreToolUse","tool_name":"Edit","tool_input":{"file_path":"시험.txt"}}' | ~/.claude/buddy/buddy-hook.sh <주제>
```

## Claude Code에게 맡길 때 붙여 넣을 문장

```
Claude Code가 도구를 쓸 때마다 내 폰 배경화면 앱 "작업 친구"로 상태를 보내도록 훅을 설치해 줘.
저장소 dasifunland-coder/jh-git 브랜치 ccr-077fec4d-ffuwm2 의 claudebuddy/pc/ 에 스크립트와 README.md가 있어(README 그대로 따라 해 줘).
주제 이름: <폰 앱에 나온 주제 이름>
기존 settings.json 훅은 지우지 말고 합쳐 줘. 끝나면 -Test 로 시험 소식을 하나 보내 줘.
```

## 참고

- 훅은 `async: true`라 Claude Code를 느리게 하지 않는다. 인터넷이 끊겨도 조용히 넘어간다.
- 데스크톱 앱 안의 Claude Code도 같은 `~/.claude/settings.json` 훅을 읽는다(실제 동작은 첫 설치 때 확인 필요).
- 훅을 끄려면 settings.json에서 위 다섯 항목을 지운다.
