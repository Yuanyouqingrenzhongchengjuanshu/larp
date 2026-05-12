[CmdletBinding()]
param(
    [string]$SessionId,
    [switch]$KillStuckResume,
    [switch]$Verify,
    [string]$CodexHome = $(if ($env:CODEX_HOME) { $env:CODEX_HOME } else { Join-Path $env:USERPROFILE ".codex" }),
    [string]$Model = "gpt-5.4-mini"
)

$ErrorActionPreference = "Stop"

function Write-Step {
    param([string]$Message)
    Write-Host "[codex-rescue] $Message"
}

function Get-ResumeSessionFromProcess {
    $processes = Get-CimInstance Win32_Process |
        Where-Object { $_.CommandLine -match "codex" -and $_.CommandLine -match "\bresume\s+[0-9a-fA-F-]{36}\b" }

    foreach ($proc in $processes) {
        if ($proc.CommandLine -match "\bresume\s+([0-9a-fA-F-]{36})\b") {
            return $Matches[1].ToLowerInvariant()
        }
    }
    return $null
}

function Stop-ExactResumeProcesses {
    param([string]$TargetSessionId)

    $all = @(Get-CimInstance Win32_Process)
    $roots = @($all | Where-Object {
        $_.CommandLine -and
        $_.CommandLine -match "codex" -and
        $_.CommandLine -match "\bresume\s+$([regex]::Escape($TargetSessionId))\b" -and
        $_.CommandLine -notmatch "\bapp-server\b"
    })

    if ($roots.Count -eq 0) {
        Write-Step "No exact 'codex resume $TargetSessionId' process found."
        return
    }

    $targetIds = [System.Collections.Generic.HashSet[int]]::new()
    $queue = [System.Collections.Generic.Queue[int]]::new()
    foreach ($root in $roots) {
        [void]$targetIds.Add([int]$root.ProcessId)
        $queue.Enqueue([int]$root.ProcessId)
    }

    while ($queue.Count -gt 0) {
        $parent = $queue.Dequeue()
        foreach ($child in @($all | Where-Object { $_.ParentProcessId -eq $parent })) {
            if ($child.CommandLine -match "\bapp-server\b") { continue }
            if ($targetIds.Add([int]$child.ProcessId)) {
                $queue.Enqueue([int]$child.ProcessId)
            }
        }
    }

    $processIdsToStop = @()
    foreach ($targetId in $targetIds) {
        $processIdsToStop += [int]$targetId
    }

    foreach ($processIdToStop in @($processIdsToStop | Sort-Object -Descending)) {
        try {
            Write-Step "Stopping process $processIdToStop"
            Stop-Process -Id $processIdToStop -Force
        } catch {
            Write-Step "Process $processIdToStop was already gone or could not be stopped: $($_.Exception.Message)"
        }
    }
}

if (-not $SessionId) {
    $SessionId = Get-ResumeSessionFromProcess
    if ($SessionId) {
        Write-Step "Auto-detected session from running resume process: $SessionId"
    }
}

if ($KillStuckResume -and $SessionId) {
    Stop-ExactResumeProcesses -TargetSessionId $SessionId
}

$python = Get-Command python -ErrorAction SilentlyContinue
if (-not $python) {
    throw "python is required because Codex state is stored in SQLite/JSONL."
}

$payload = @{
    codex_home = $CodexHome
    session_id = $SessionId
} | ConvertTo-Json -Compress

$py = @'
import datetime
import json
import os
import pathlib
import re
import shutil
import sqlite3
import sys
import time

data = json.loads(sys.stdin.read())
home = os.path.abspath(data["codex_home"])
session_id = (data.get("session_id") or "").strip()
state_db = os.path.join(home, "state_5.sqlite")
logs_db = os.path.join(home, "logs_2.sqlite")

def now_iso():
    return datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="milliseconds").replace("+00:00", "Z")

def load_thread_rows(limit=80):
    con = sqlite3.connect(state_db)
    con.row_factory = sqlite3.Row
    try:
        return [dict(r) for r in con.execute(
            "select id, rollout_path, cwd, updated_at, updated_at_ms, tokens_used, title from threads order by updated_at_ms desc limit ?",
            (limit,),
        )]
    finally:
        con.close()

def find_rollout_by_session_id(target_session_id):
    sessions_dir = os.path.join(home, "sessions")
    if not target_session_id or not os.path.isdir(sessions_dir):
        return None
    suffix = target_session_id.lower() + ".jsonl"
    for root, _, files in os.walk(sessions_dir):
        for name in files:
            lower = name.lower()
            if lower.endswith(suffix) and lower.startswith("rollout-"):
                return os.path.join(root, name)
    return None

def recent_rollout_candidates(limit=10):
    sessions_dir = os.path.join(home, "sessions")
    candidates = []
    if not os.path.isdir(sessions_dir):
        return candidates
    for root, _, files in os.walk(sessions_dir):
        for name in files:
            if not name.lower().endswith(".jsonl") or not name.lower().startswith("rollout-"):
                continue
            path = os.path.join(root, name)
            try:
                mtime = os.path.getmtime(path)
            except OSError:
                continue
            session_guess = name[-42:-6] if len(name) >= 42 else name
            candidates.append((mtime, session_guess, path))
    candidates.sort(reverse=True)
    return candidates[:limit]

def event_kind(obj):
    payload = obj.get("payload") or {}
    ev = payload.get("event_msg") or {}
    return ev.get("type") or payload.get("type")

def event_turn_id(obj):
    payload = obj.get("payload") or {}
    ev = payload.get("event_msg") or {}
    return ev.get("turn_id") or payload.get("turn_id")

def message_text(obj):
    payload = obj.get("payload") or {}
    item = payload.get("item") or {}
    if item.get("type") != "message":
        return ""
    content = item.get("content")
    parts = []
    if isinstance(content, str):
        parts.append(content)
    elif isinstance(content, list):
        for part in content:
            if isinstance(part, dict):
                parts.append(part.get("text") or part.get("output_text") or "")
            else:
                parts.append(str(part))
    return re.sub(r"\s+", " ", " ".join(parts)).strip()

def analyze_rollout(path):
    started = []
    ended = set()
    lifecycle = []
    last_compacted_line = 0
    last_context_line = 0
    last_compact_text = ""
    recent_messages = []

    if not os.path.exists(path):
        return None

    with open(path, "r", encoding="utf-8") as f:
        for line_no, line in enumerate(f, 1):
            if not line.strip():
                continue
            obj = json.loads(line)
            kind = event_kind(obj)
            turn_id = event_turn_id(obj)
            ts = obj.get("timestamp") or (obj.get("payload") or {}).get("timestamp")

            if kind == "task_started":
                started.append((line_no, ts, turn_id))
                lifecycle.append((line_no, ts, kind, turn_id))
            elif kind in ("turn_aborted", "task_complete") and turn_id:
                ended.add(turn_id)
                lifecycle.append((line_no, ts, kind, turn_id))
            elif kind == "context_compacted":
                last_context_line = line_no
                lifecycle.append((line_no, ts, kind, turn_id))

            if obj.get("type") == "compacted":
                last_compacted_line = line_no
                repl = ((obj.get("payload") or {}).get("replacement_history") or [])
                try:
                    last_compact_text = repl[0]["content"][0]["text"]
                except Exception:
                    last_compact_text = ""

            txt = message_text(obj)
            if txt:
                recent_messages.append((line_no, ts, txt))

    last_task = started[-1] if started else None
    latest_compact_boundary = max(last_compacted_line, last_context_line)
    unresolved_after_boundary = [x for x in started if x[0] > latest_compact_boundary and x[2] not in ended]
    needs_compact = bool(last_task and last_task[0] > latest_compact_boundary)
    messages_after_boundary = [x for x in recent_messages if x[0] > latest_compact_boundary][-30:]

    return {
        "started": started,
        "ended": sorted(ended),
        "lifecycle": lifecycle,
        "last_task": last_task,
        "latest_compact_boundary": latest_compact_boundary,
        "last_compacted_line": last_compacted_line,
        "last_context_line": last_context_line,
        "unresolved_after_boundary": unresolved_after_boundary,
        "needs_compact": needs_compact,
        "last_compact_text": last_compact_text,
        "messages_after_boundary": messages_after_boundary,
    }

threads = load_thread_rows()
selected = None
analysis = None

if session_id:
    selected = next((r for r in threads if r["id"].lower() == session_id.lower()), None)
    if not selected:
        con = sqlite3.connect(state_db)
        con.row_factory = sqlite3.Row
        try:
            row = con.execute(
                "select id, rollout_path, cwd, updated_at, updated_at_ms, tokens_used, title from threads where id=?",
                (session_id,),
            ).fetchone()
            selected = dict(row) if row else None
        finally:
            con.close()
    if not selected:
        fallback_rollout = find_rollout_by_session_id(session_id)
        if fallback_rollout:
            selected = {
                "id": session_id,
                "rollout_path": fallback_rollout,
                "cwd": None,
                "updated_at": None,
                "updated_at_ms": None,
                "tokens_used": None,
                "title": "(found by rollout filename; not present in state_5.sqlite)",
                "_from_sqlite": False,
            }
        else:
            candidates = recent_rollout_candidates()
            lines = [f"session id not found in state_5.sqlite or rollout filenames: {session_id}"]
            if candidates:
                lines.append("Recent local rollout candidates:")
                for _, sid_guess, path in candidates:
                    lines.append(f"- {sid_guess}: {path}")
            raise SystemExit("\n".join(lines))
    else:
        selected["_from_sqlite"] = True
else:
    for row in threads:
        candidate = analyze_rollout(row["rollout_path"])
        if candidate and candidate["needs_compact"]:
            selected = row
            analysis = candidate
            session_id = row["id"]
            break
    if not selected:
        raise SystemExit("could not auto-detect a session needing rescue; pass -SessionId explicitly")

if analysis is None:
    analysis = analyze_rollout(selected["rollout_path"])
if analysis is None:
    raise SystemExit(f"rollout file not found: {selected['rollout_path']}")

rollout = selected["rollout_path"]
backup = os.path.join(home, "tmp", "session-rescue-" + datetime.datetime.now().strftime("%Y%m%d-%H%M%S"))
os.makedirs(backup, exist_ok=False)
shutil.copy2(rollout, os.path.join(backup, "rollout-before.jsonl"))

for src, name in ((state_db, "state_5-before.sqlite"), (logs_db, "logs_2-before.sqlite")):
    if os.path.exists(src):
        src_con = sqlite3.connect(src)
        dst_con = sqlite3.connect(os.path.join(backup, name))
        with dst_con:
            src_con.backup(dst_con)
        dst_con.close()
        src_con.close()

append_items = []
boundary = analysis["latest_compact_boundary"]
latest_started_after_boundary = [x for x in analysis["started"] if x[0] > boundary]
latest_unresolved_after_boundary = [x for x in latest_started_after_boundary if x[2] not in set(analysis["ended"])]

if latest_unresolved_after_boundary:
    turn_id = latest_unresolved_after_boundary[-1][2]
    append_items.append({
        "timestamp": now_iso(),
        "type": "response_item",
        "payload": {
            "item": {
                "type": "message",
                "role": "user",
                "content": [{
                    "type": "input_text",
                    "text": "<turn_aborted>\nThe previous compact/resume task was manually aborted by codex-session-rescue.\n</turn_aborted>",
                }],
            }
        },
    })
    append_items.append({
        "timestamp": now_iso(),
        "type": "event_msg",
        "payload": {"type": "turn_aborted", "turn_id": turn_id},
    })

previous = (analysis["last_compact_text"] or "").strip()
if len(previous) > 9000:
    previous = previous[:9000] + "\n\n[previous rescue summary truncated by codex-session-rescue]"

recent_lines = []
for _, ts, txt in analysis["messages_after_boundary"]:
    if len(txt) > 500:
        txt = txt[:500] + "..."
    recent_lines.append(f"- {ts}: {txt}")

if not recent_lines:
    recent_lines.append("- No assistant progress messages were recorded after the previous compact boundary.")

latest_task = analysis["last_task"]
latest_task_text = f"{latest_task[2]} at {latest_task[1]}" if latest_task else "none"
summary = f"""# Codex session rescue summary

Session `{session_id}` was manually rescued by `codex-session-rescue.ps1`.

## Why this rescue was needed
- Latest task after the previous compact boundary: `{latest_task_text}`.
- Automatic compact/resume can hang when the Codex client is waiting on model/tool-directory network calls. Local logs often show `op.dispatch.compact` plus `chatgpt.com/backend-api//connectors/directory/list` timeout or `403 Forbidden`.
- This rescue appends a short compacted context so the next resume does not need to ingest the entire oversized rollout again.

## Previous compact summary
{previous or "(No previous compact summary was available.)"}

## Recent recorded progress after previous compact
{chr(10).join(recent_lines)}

## Next suggested step
Resume the session and continue from the latest verified project state. If the session gets stuck again, rerun this rescue tool with the same `-SessionId`.
"""

append_items.append({
    "timestamp": now_iso(),
    "type": "compacted",
    "payload": {
        "message": "manual rescue compaction by codex-session-rescue.ps1",
        "replacement_history": [{
            "type": "message",
            "role": "user",
            "content": [{"type": "input_text", "text": summary}],
        }],
    },
})
append_items.append({
    "timestamp": now_iso(),
    "type": "event_msg",
    "payload": {"type": "context_compacted"},
})

with open(rollout, "a", encoding="utf-8", newline="\n") as f:
    for item in append_items:
        f.write(json.dumps(item, ensure_ascii=False, separators=(",", ":")) + "\n")

with open(rollout, "r", encoding="utf-8") as f:
    for line_no, line in enumerate(f, 1):
        if line.strip():
            json.loads(line)

now_s = int(time.time())
now_ms = int(time.time() * 1000)
con = sqlite3.connect(state_db)
try:
    if selected.get("_from_sqlite", True):
        con.execute("update threads set updated_at=?, updated_at_ms=? where id=?", (now_s, now_ms, session_id))
        con.commit()
finally:
    con.close()

print(json.dumps({
    "session_id": session_id,
    "rollout": rollout,
    "cwd": selected.get("cwd"),
    "state_source": "sqlite" if selected.get("_from_sqlite", True) else "rollout-filename",
    "backup": backup,
    "latest_task": latest_task,
    "needs_compact_before": analysis["needs_compact"],
    "appended_count": len(append_items),
}, ensure_ascii=False))
'@

$tempPy = Join-Path ([System.IO.Path]::GetTempPath()) ("codex-session-rescue-{0}-{1}.py" -f $PID, [System.Guid]::NewGuid().ToString("N"))
Set-Content -LiteralPath $tempPy -Value $py -Encoding UTF8
try {
    $resultRaw = $payload | & $python.Source $tempPy 2>&1
    if ($LASTEXITCODE -ne 0) {
        $detail = ($resultRaw | ForEach-Object { $_.ToString() }) -join [Environment]::NewLine
        if ($detail) {
            [Console]::Error.WriteLine($detail)
            exit $LASTEXITCODE
        }
        [Console]::Error.WriteLine("rescue python failed with exit code $LASTEXITCODE")
        exit $LASTEXITCODE
    }
} finally {
    Remove-Item -LiteralPath $tempPy -Force -ErrorAction SilentlyContinue
}

if (-not $resultRaw) {
    throw "rescue python returned no JSON output"
}

$result = ($resultRaw | Select-Object -Last 1) | ConvertFrom-Json
if (-not $result.backup -or -not $result.session_id -or -not $result.rollout) {
    throw "rescue python returned incomplete output: $resultRaw"
}

Write-Step "Session: $($result.session_id)"
Write-Step "Backup: $($result.backup)"
Write-Step "Rollout: $($result.rollout)"
Write-Step "State source: $($result.state_source)"
Write-Step "CWD: $($result.cwd)"
Write-Step "Appended records: $($result.appended_count)"

if ($Verify) {
    $codex = Get-Command codex -ErrorAction SilentlyContinue
    if (-not $codex) {
        throw "codex command not found in PATH; rescue was written, but verification could not run."
    }

    $verifyOut = Join-Path $result.backup "resume_verify_output.txt"
    Write-Step "Running resume verification with model $Model..."
    $verifyCwd = $result.cwd
    if ($verifyCwd -and (Test-Path -LiteralPath $verifyCwd)) {
        Push-Location -LiteralPath $verifyCwd
        try {
            & $codex.Source exec resume $result.session_id --ephemeral --json -m $Model -o $verifyOut "恢复验证：请只回复 RECOVERY_OK，不要调用任何工具，不要修改文件。"
            if ($LASTEXITCODE -ne 0) {
                throw "codex verification failed with exit code $LASTEXITCODE. Output file: $verifyOut"
            }
        } finally {
            Pop-Location
        }
    } else {
        Write-Step "Session CWD was missing or unavailable; using --skip-git-repo-check for verification."
        & $codex.Source --skip-git-repo-check exec resume $result.session_id --ephemeral --json -m $Model -o $verifyOut "恢复验证：请只回复 RECOVERY_OK，不要调用任何工具，不要修改文件。"
        if ($LASTEXITCODE -ne 0) {
            throw "codex verification failed with exit code $LASTEXITCODE. Output file: $verifyOut"
        }
    }
    Write-Step "Verification output: $verifyOut"
}

Write-Step "Done. Try: codex resume $($result.session_id)"
