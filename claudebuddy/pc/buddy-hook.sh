#!/bin/sh
# 작업 친구 훅 (Mac·Linux·Git Bash)
# 쓰는 법: buddy-hook.sh <주제 이름> [중계 서버 주소]
# Claude Code 훅 정보(JSON)에서 도구 이름과 파일 이름만 골라 ntfy로 보낸다. 명령 전체·파일 내용은 보내지 않는다.
TOPIC="$1"; SERVER="${2:-https://ntfy.sh}"
[ -z "$TOPIC" ] && exit 0
RAW=$(cat)
field() { printf '%s' "$RAW" | sed -n "s/.*\"$1\"[[:space:]]*:[[:space:]]*\"\([^\"]*\)\".*/\1/p" | head -n 1; }
EV=$(field hook_event_name)
E=""; T=""; D=""
case "$EV" in
  UserPromptSubmit) E=prompt ;;
  PreToolUse)
    E=tool; T=$(field tool_name)
    F=$(field file_path); [ -z "$F" ] && F=$(field notebook_path)
    if [ -n "$F" ]; then D=$(basename "$(printf '%s' "$F" | tr '\\' '/')")
    else C=$(field command); [ -n "$C" ] && D=$(basename "$(printf '%s' "$C" | awk '{print $1}')"); fi ;;
  Notification) E=ask; printf '%s' "$RAW" | grep -qi permission && D=permission ;;
  Stop) E=stop ;;
  SessionEnd) E=end ;;
  *) exit 0 ;;
esac
D=$(printf '%s' "$D" | tr -d '"\\')
curl -s -m 4 -o /dev/null -X POST -H "Content-Type: application/json" \
  --data-binary "{\"e\":\"$E\",\"t\":\"$T\",\"d\":\"$D\"}" "${SERVER%/}/$TOPIC" >/dev/null 2>&1
exit 0
