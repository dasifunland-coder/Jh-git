# 작업 친구 훅 (Windows PowerShell)
# Claude Code가 보내 주는 훅 정보(JSON)를 읽어, 도구 이름과 파일 이름만 골라 ntfy 중계 서버로 보낸다.
# 명령 전체·파일 내용·검색어는 보내지 않는다. 실패해도 Claude Code를 막지 않는다(항상 exit 0).
param(
    [string]$Server = "https://ntfy.sh",
    [Parameter(Mandatory = $true)][string]$Topic,
    [string]$Test = ""
)
try {
    [Console]::InputEncoding = [Text.Encoding]::UTF8
    if ($Test) { $raw = '{"hook_event_name":"PreToolUse","tool_name":"Edit","tool_input":{"file_path":"' + $Test + '"}}' }
    else { $raw = [Console]::In.ReadToEnd() }
    $j = $raw | ConvertFrom-Json
    $ev = "$($j.hook_event_name)"
    $e = ""; $t = ""; $d = ""
    switch ($ev) {
        "UserPromptSubmit" { $e = "prompt" }
        "PreToolUse" {
            $e = "tool"; $t = "$($j.tool_name)"
            $in = $j.tool_input
            if ($in) {
                $f = $in.file_path; if (-not $f) { $f = $in.notebook_path }
                if ($f) { $d = ("$f" -split '[\\/]')[-1] }
                elseif ($in.command) {
                    $first = ("$($in.command)".Trim() -split '\s+')[0]
                    $d = ($first -split '[\\/]')[-1]
                }
            }
        }
        "Notification" { $e = "ask"; if ("$($j.message)" -match "permission") { $d = "permission" } }
        "Stop" { $e = "stop" }
        "SessionEnd" { $e = "end" }
        default { exit 0 }
    }
    $body = @{ e = $e; t = $t; d = $d } | ConvertTo-Json -Compress
    $bytes = [Text.Encoding]::UTF8.GetBytes($body)
    $url = $Server.TrimEnd('/') + "/" + $Topic
    Invoke-RestMethod -Uri $url -Method Post -Body $bytes -ContentType "application/json; charset=utf-8" -TimeoutSec 4 | Out-Null
} catch { }
exit 0
