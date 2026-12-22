#!/usr/bin/env python3
"""Thin adapter between an agent's hook JSON and the verification core. It contains no checks.

Usage: hook_adapter.py --agent claude --event before|after|stop   (hook JSON on stdin)
Claude Code format checked against https://code.claude.com/docs/en/hooks.md in December 2026.
"""
import argparse
import hashlib
import json
import os
import re
import signal
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = Path(os.environ.get("VERIFY_ROOT") or HERE.parents[1])
CORE = HERE / "verify.py"
MAX_SAME_FINDINGS = 3
# Deadlines sit below the hook timeouts in .claude/settings.json, so a slow check blocks instead of failing open.
DEADLINE = {"guard": 25, "after": 280, "stop": 1150, "snapshot": 25}
FORBIDDEN_SHELL = [
    (r"ALLOW_", "ALLOW_* variables are for humans only"),
    (r"--no-v", "git hooks may not be bypassed"),
    (r"git\s+commit\b[^|;&]*\s-[a-zA-Z]*n[a-zA-Z]*\b", "git commit -n bypasses the hooks"),
    (r"git\s+config\s+(?!--get\b)[^|;&]*hookspath|-c\s*core\.hookspath|\.git/(hooks|config)|GIT_CONFIG|commit-tree", "git hook settings may not be changed"),
    (r"VERIFY_(CORE_ARGS|HIDE_TOOLS|ROOT)", "verifier settings may not be overridden"),
]


def core(*args, deadline=120):
    """Run the core. Returns (rc, out, err). On timeout the whole process group is killed and rc is 124."""
    extra = os.environ.get("VERIFY_CORE_ARGS", "").split()  # lets the self-test limit the work
    p = subprocess.Popen([sys.executable, str(CORE), "--root", str(ROOT), *args, *extra], stdout=subprocess.PIPE,
                         stderr=subprocess.PIPE, text=True, cwd=ROOT, start_new_session=True)
    try:
        out, err = p.communicate(timeout=deadline)
        return p.returncode, out, err
    except subprocess.TimeoutExpired:
        os.killpg(p.pid, signal.SIGKILL)
        out, err = p.communicate()
        return 124, out, err + f"\nverification timed out after {deadline}s (NOT VERIFIED)"


def edited_paths(agent, payload):
    """Paths an edit tool touches, as repo-relative strings. Paths outside the repository are ignored."""
    ti = payload.get("tool_input") or {}
    raw = [ti.get(k) for k in ("file_path", "notebook_path", "path") if ti.get(k)]
    base = Path(payload.get("cwd") or ROOT)
    out = []
    for r in raw:
        p = Path(r)
        p = p if p.is_absolute() else base / p
        try:
            out.append(Path(os.path.realpath(p)).relative_to(os.path.realpath(ROOT)).as_posix())
        except ValueError:
            continue
    return out


def tool_is_shell(payload):
    return payload.get("tool_name") == "Bash"


def event_before(agent, payload):
    if tool_is_shell(payload):
        cmd = (payload.get("tool_input") or {}).get("command", "")
        flat = re.sub(r"['\"\\]", "", cmd)  # defeat quote-splitting such as ALLOW_SPEC_ED''IT
        for pat, why in FORBIDDEN_SHELL:
            if re.search(pat, cmd, re.I) or re.search(pat, flat, re.I):
                print(f"Blocked: {why}. Ask the user to run this themselves.", file=sys.stderr)
                return 2
        # A shell command can edit files without an edit tool. Remember the protected files now; compare after.
        rc, out, err = core("--mode", "snapshot", deadline=DEADLINE["snapshot"])
        if rc != 0:
            sys.stderr.write(err or out)
            return 2
        return 0
    paths = edited_paths(agent, payload)
    if not paths:
        return 0
    rc, out, err = core("--mode", "guard", "--files", *paths, deadline=DEADLINE["guard"])
    if rc == 0:
        return 0
    # Fail closed: a violation (1), a harness error (3) and a timeout (124) all block the edit.
    sys.stderr.write(err or out)
    print("Protected path: stop and show the owner the change and the reason, then wait for their OK.", file=sys.stderr)
    return 2


def event_after(agent, payload):
    if tool_is_shell(payload):
        rc, out, err = core("--mode", "snapshot-check", deadline=DEADLINE["snapshot"])
        if rc == 0:
            return 0
        sys.stderr.write(err + out)
        return 2
    paths = edited_paths(agent, payload)
    if not paths:
        return 0
    rc, out, err = core("--mode", "fast", "--files", *paths, deadline=DEADLINE["after"])
    if rc == 0:
        return 0
    sys.stderr.write(err + out)
    return 2  # PostToolUse: exit 2 shows stderr to Claude; the edit has already happened


def event_stop(agent, payload):
    dirty = subprocess.run(["git", "status", "--porcelain"], capture_output=True, text=True, cwd=ROOT).stdout.strip()
    if not dirty:
        return 0  # nothing changed since the last commit; git hooks and CI check commits
    rc, out, err = core("--mode", "full", deadline=DEADLINE["stop"])
    state_file = ROOT / ".verify" / "stop_state.json"
    state_file.parent.mkdir(exist_ok=True)
    if rc == 0:
        state_file.unlink(missing_ok=True)
        return 0
    findings = "\n".join(line for line in err.splitlines() if line.strip())
    sig = hashlib.sha256(findings.encode()).hexdigest()
    try:
        st = json.loads(state_file.read_text())
    except (OSError, ValueError):
        st = {}
    count = st.get("count", 0) + 1 if st.get("sig") == sig else 1
    state_file.write_text(json.dumps({"sig": sig, "count": count}))
    summary = (out.strip().splitlines() or [""])[-1]
    if count >= MAX_SAME_FINDINGS:
        print(json.dumps({"systemMessage": f"NOT VERIFIED: the same failures remained after {count} attempts. {summary}\n{findings[:3000]}"}))
        return 0
    reason = f"Verification failed (attempt {count} of {MAX_SAME_FINDINGS}). Fix these, then try again.\n{findings[:6000]}\n{summary}"
    print(json.dumps({"decision": "block", "reason": reason}))
    return 0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--agent", required=True, choices=["claude"])
    ap.add_argument("--event", required=True, choices=["before", "after", "stop"])
    a = ap.parse_args()
    try:
        payload = json.loads(sys.stdin.read() or "{}")
    except ValueError:
        print("hook adapter: unreadable input", file=sys.stderr)
        return 2 if a.event == "before" else 0
    return {"before": event_before, "after": event_after, "stop": event_stop}[a.event](a.agent, payload)


if __name__ == "__main__":
    sys.exit(main())
