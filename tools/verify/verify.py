#!/usr/bin/env python3
"""Verification core. Python 3 standard library only. No agent-specific logic.

Modes: fast, staged, full, guard, doctor, selftest, setup.
Exit codes: 0 all applicable checks passed, 1 a check failed, 3 harness error or a check could not run.
Statuses per check: PASS, FAIL, SKIP (does not apply), ERROR (should have run but could not).
"""
import argparse
import base64
import fcntl
import hashlib
import json
import os
import re
import shutil
import signal
import subprocess
import sys
import time
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
CFG = {}
MAX_PRINT = 30
TEXT_EXT = {".kt", ".kts", ".java", ".xml", ".json", ".toml", ".properties", ".sql", ".py", ".md", ".yml",
            ".yaml", ".txt", ".gradle", ".editorconfig", ".gitignore", ".sh", ""}
BIN_EXT = {".png", ".webp", ".jpg", ".jpeg", ".gif", ".jar", ".apk", ".zip", ".ttf", ".otf", ".keystore", ".jks"}


# ---------------------------------------------------------------- basics
class HarnessError(Exception):
    pass


def which(name):
    if name in os.environ.get("VERIFY_HIDE_TOOLS", "").split(","):
        return None
    return shutil.which(name)


def run(args, timeout=None, cwd=None, env=None, stdin=None):
    """Run an argument list. Kill the whole process group on timeout. Returns (rc, out, err, timed_out)."""
    timeout = timeout or CFG.get("timeouts_seconds", {}).get("default", 120)
    try:
        p = subprocess.Popen(args, cwd=str(cwd or ROOT), env=env, stdin=subprocess.PIPE if stdin is not None else subprocess.DEVNULL,
                             stdout=subprocess.PIPE, stderr=subprocess.PIPE, start_new_session=True)
    except OSError as e:
        return 127, "", str(e), False
    try:
        out, err = p.communicate(stdin.encode() if isinstance(stdin, str) else stdin, timeout=timeout)
        return p.returncode, out.decode("utf-8", "replace"), err.decode("utf-8", "replace"), False
    except subprocess.TimeoutExpired:
        try:
            os.killpg(p.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass
        out, err = p.communicate()
        return 124, out.decode("utf-8", "replace"), err.decode("utf-8", "replace"), True


def git(*args, check=True, timeout=None):
    rc, out, err, to = run(["git", *args], timeout=timeout or CFG.get("timeouts_seconds", {}).get("git", 30))
    if check and rc != 0:
        raise HarnessError(f"git {' '.join(args)} failed: {err.strip() or out.strip()}")
    return out if rc == 0 else ""


def glob_re(pat):
    out, i = "", 0
    while i < len(pat):
        if pat.startswith("**/", i):
            out += "(?:.*/)?"
            i += 3
        elif pat.startswith("**", i):
            out += ".*"
            i += 2
        elif pat[i] == "*":
            out += "[^/]*"
            i += 1
        elif pat[i] == "?":
            out += "[^/]"
            i += 1
        else:
            out += re.escape(pat[i])
            i += 1
    return re.compile("^" + out + "$")


def matches(path, patterns):
    return any(glob_re(p).match(path) for p in patterns)


def rel(path):
    """Repo-relative POSIX path. Rejects anything that resolves outside the repository."""
    p = Path(path)
    p = (ROOT / p) if not p.is_absolute() else p
    rp = Path(os.path.realpath(p))
    try:
        return rp.relative_to(os.path.realpath(ROOT)).as_posix()
    except ValueError:
        raise HarnessError(f"path outside repository: {path}")


def sha(data):
    return hashlib.sha256(data).hexdigest()


class Report:
    def __init__(self):
        self.checks, self.findings = [], []

    def check(self, cid, status, note="", seconds=0.0):
        self.checks.append({"id": cid, "status": status, "note": note, "seconds": round(seconds, 1)})

    def find(self, path, line, cid, msg, fix, level="fail"):
        self.findings.append({"path": path, "line": line, "check": cid, "msg": msg, "fix": fix, "level": level})

    def fails(self):
        return [f for f in self.findings if f["level"] == "fail"]

    def has(self, status):
        return any(c["status"] == status for c in self.checks)

    def stage_failed(self):
        return bool(self.fails())


def settle(rep, cid, start, note="", skip=None):
    """Turn the findings recorded for check id `cid` into one PASS/FAIL line."""
    if any(c["id"] == cid and c["status"] == "ERROR" for c in rep.checks):
        return
    mine = [f for f in rep.findings if f["check"] == cid and f["level"] == "fail"]
    rep.check(cid, "FAIL" if mine else "PASS", note or (f"{len(mine)} finding(s)" if mine else ""), time.time() - start)


# ---------------------------------------------------------------- config / git state
def load_config(path=None):
    p = Path(path) if path else HERE / "config.json"
    try:
        CFG.clear()
        CFG.update(json.loads(p.read_text()))
    except (OSError, ValueError) as e:
        raise HarnessError(f"invalid config {p}: {e}")
    for k in ("protected_paths", "scopes", "gradle_modules", "base_branch"):
        if k not in CFG:
            raise HarnessError(f"config missing key {k}")


def in_ci():
    return bool(os.environ.get("CI"))


def has_head():
    return subprocess.run(["git", "rev-parse", "--verify", "-q", "HEAD"], cwd=ROOT, capture_output=True).returncode == 0


def merge_base():
    """Merge base with the base branch, or None (then the whole repository is checked)."""
    if not has_head():
        return None
    for ref in (f"origin/{CFG['base_branch']}", CFG["base_branch"]):
        out = git("merge-base", ref, "HEAD", check=False).strip()
        if out:
            return out
    return None


def parse_name_status(out):
    parts = out.split("\0")
    res, i = {}, 0
    while i < len(parts) and parts[i]:
        st = parts[i]
        if st[0] in "RC":
            old, new = parts[i + 1], parts[i + 2]
            res[old] = "D"
            res[new] = "R"
            i += 3
        else:
            res[parts[i + 1]] = st[0]
            i += 2
    return res


def changes(base, staged=False):
    """path -> A/M/D/R. Covers committed-since-base, staged, unstaged, untracked, renames and deletions."""
    if staged:
        ref = "HEAD" if has_head() else None
        out = git("diff", "--cached", "-z", "--name-status", "-M", *( [ref] if ref else []))
        return parse_name_status(out), set()
    if base is None:
        files = [f for f in git("ls-files", "-z", "-c", "-o", "--exclude-standard").split("\0") if f]
        return {f: "A" for f in files if (ROOT / f).exists()}, set(files)
    res = parse_name_status(git("diff", "-z", "--name-status", "-M", base))
    untracked = {f for f in git("ls-files", "-z", "-o", "--exclude-standard").split("\0") if f}
    for f in untracked:
        res[f] = "A"
    return res, untracked


def head_has(path):
    return subprocess.run(["git", "cat-file", "-e", f"HEAD:{path}"], cwd=ROOT, capture_output=True).returncode == 0


def is_text(path):
    return Path(path).suffix.lower() not in BIN_EXT


def read_lines(path):
    try:
        return (ROOT / path).read_text(encoding="utf-8", errors="replace").splitlines()  # one bad byte must not hide a file
    except (OSError, UnicodeDecodeError):
        return None


def added_lines(path, base, staged, untracked):
    """[(lineno, text)] added by the change. Whole file if untracked or new."""
    lines = read_lines(path)
    if lines is None:
        return []
    if base is None or path in untracked:
        return list(enumerate(lines, 1))
    args = ["diff", "-U0", "--no-color", "--no-ext-diff"] + (["--cached"] if staged else []) + [base if not staged else "HEAD", "--", path]
    out = git(*args, check=False)
    res, cur = [], 0
    for ln in out.splitlines():
        m = re.match(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,\d+)? @@", ln)
        if m:
            cur = int(m.group(1))
        elif ln.startswith("+") and not ln.startswith("+++"):
            res.append((cur, ln[1:]))
            cur += 1
    return res


# ---------------------------------------------------------------- protected paths
def protected_findings(rep, ch, paths_filter=None, need_tty=False):
    """Compare protected files with the last approved commit (HEAD locally, merge base in CI / pre-push)."""
    start = time.time()
    if not CFG.get("guard_active"):
        rep.check("protected-path", "SKIP", "guard not active yet (turned on after the harness passes its self-test)")
        return
    human = os.isatty(2) or os.isatty(1)  # a commit or push by an agent has no terminal
    if os.environ.get("ALLOW_SPEC_EDIT") == "1" and not in_ci() and (human or not need_tty):
        rep.check("protected-path", "PASS", "OVERRIDDEN by ALLOW_SPEC_EDIT=1 (human override); protected edits were not blocked")
        return
    prot, append = CFG["protected_paths"], CFG.get("append_only_paths", [])
    for path, st in sorted(ch.items()):
        if paths_filter is not None and path not in paths_filter:
            continue
        if matches(path, prot):
            rep.find(path, 0, "protected-path", f"protected file changed ({st})",
                     "Stop and ask the owner. A person applies it with ALLOW_SPEC_EDIT=1.")
        elif matches(path, append) and st in ("M", "D") and (head_has(path) or st == "D"):
            rep.find(path, 0, "protected-path", f"committed test file {'deleted' if st == 'D' else 'modified'}",
                     "Existing tests may not change. Add a new test instead, or ask the owner.")
        elif matches(path, append) and st == "R":
            rep.find(path, 0, "protected-path", "renamed test file (counts as changing an existing test)",
                     "Existing tests may not move. Add a new test instead, or ask the owner.")
    settle(rep, "protected-path", start)


# ---------------------------------------------------------------- anti-cheat
SUPPRESS_KT = re.compile(r"@(?:file:|get:|set:|field:|param:|property:)?((?:[\w.]*\.)?(?:Suppress|SuppressWarnings|SuppressLint))\s*\(([^)]*)\)?")
ALIAS_IMPORT = re.compile(r"^\s*import\s+[\w.]*\b(Suppress|SuppressWarnings|SuppressLint|Ignore|Disabled)\s+as\s+\w+")
LOOSEN = [
    (r"abortOnError\s*=\s*false", "lint abortOnError off"),
    (r"warningsAsErrors\s*=\s*false", "lint warningsAsErrors off"),
    (r"ignoreWarnings\s*=\s*true", "lint ignoreWarnings on"),
    (r"ignoreTestSources\s*=\s*true", "lint ignores test sources"),
    (r"checkReleaseBuilds\s*=\s*false", "release lint off"),
    (r"\bdisable\s*\+?=", "lint check disabled"),
    (r"\bbaseline\s*=", "lint baseline added"),
    (r"allWarningsAsErrors[^\n]*false", "Kotlin warnings no longer errors"),
    (r"suppressWarnings[^\n]*true", "Kotlin warnings suppressed"),
    (r"-nowarn|-Xsuppress-warning", "compiler warnings suppressed"),
    (r"ignoreFailures\s*=\s*true", "failures ignored"),
    (r"failOnNoDiscoveredTests\s*=\s*false", "empty test discovery allowed"),
    (r"excludeTestsMatching|\bexclude\s*\(?\s*[\"'].*[Tt]est", "tests excluded"),
    (r"\bonlyIf\b|\bsetOnlyIf\b|\benabled\s*=\s*false|setEnabled\s*\(\s*false", "task disabled"),
    (r"excludeTags|excludeCategories|setExcludePatterns|excludedTaskNames", "tests or tasks excluded"),
    (r"apply\s*\(\s*from|lintConfig\s*=|hasProperty\s*\(", "settings pulled from outside the reviewed build files"),
    (r"-x\s+(test|lint|ktlint)", "task skipped"),
    (r"--disable-rule|ktlint_[A-Za-z_:]*\s*=\s*disabled|disabled_rules|ktlint_disabled_rules", "ktlint rule disabled"),
    (r"severity\s*=\s*\"(ignore|informational)\"", "lint severity lowered"),
    (r"continue-on-error\s*:\s*true", "CI step may fail silently"),
]
LOOSEN_FILES = ["**/*.gradle.kts", "**/*.gradle", "buildSrc/**", "gradle.properties", ".editorconfig", "**/lint*.xml", ".github/workflows/*.yml",
                "gradle/*.toml", "**/.editorconfig"]


def reason_near(lines, idx, marker):
    """True if a comment with at least 10 characters of text sits on this line or the line above."""
    def text_after(s):
        m = re.search(marker + r"\s*(.*)$", s)
        return (m.group(1) if m else "").strip()
    cur = lines[idx]
    same = re.search(marker + r"(.*)$", cur)
    if same and len(same.group(1).strip(" */-")) >= 10:
        return True
    if idx > 0:
        prev = lines[idx - 1].strip()
        if re.match(marker, prev) and len(text_after(prev)) >= 10:
            return True
    return False


def anticheat_file(rep, path, base, staged, untracked):
    ext = Path(path).suffix.lower()
    adds = added_lines(path, base, staged, untracked)
    if not adds:
        return
    full = read_lines(path) or []
    is_test = matches(path, CFG.get("test_paths", []))
    for no, text in adds:
        i = no - 1
        s = text.strip()
        if ext in (".kt", ".kts", ".java"):
            m = SUPPRESS_KT.search(text)
            if m:
                args = m.group(2).strip()
                if not args or re.fullmatch(r'"?(all|ALL)"?', args):
                    rep.find(path, no, "suppression", f"@{m.group(1)} without a specific rule", "Name the exact rule, and give a reason in a // comment.")
                elif not reason_near(full, i, r"//") and not reason_near(full, i, r"/\*"):
                    rep.find(path, no, "suppression", f"@{m.group(1)}({args}) has no reason", "Add a // comment of at least 10 characters on this line or the one above.")
            if re.search(r"//\s*noinspection|ktlint-disable|@Suppress\(\s*\"ktlint", text) and not m:
                if not reason_near(full, i, r"//") or re.search(r"ktlint-disable\s*$", s):
                    rep.find(path, no, "suppression", "inspection or ktlint suppression without rule and reason", "Name the rule and give a reason.")
            if ALIAS_IMPORT.search(text):
                rep.find(path, no, "suppression", "import alias for a suppression or skip annotation", "Do not alias Suppress, Ignore or Disabled.")
            if re.search(r"@(?:[\w.]*\.)?(Ignore|Disabled)\b", text):
                has_arg = re.search(r'@(?:[\w.]*\.)?(Ignore|Disabled)\s*\(\s*(value\s*=\s*)?"[^"]{10,}"', text)
                if not has_arg and not reason_near(full, i, r"//"):
                    rep.find(path, no, "skipped-test", "skipped test without a reason", "Fix the test. If it truly must be skipped, ask the owner.")
            if re.search(r"\bassume(True|False|NotNull|That)\s*\(|Assume\.assume", text) and is_test:
                rep.find(path, no, "skipped-test", "assumption can silently skip a test", "Assert instead of assuming.")
            if is_test is False and re.search(r"catch\s*\(\s*\w+\s*:\s*(Exception|Throwable)\s*\)", text):
                rep.find(path, no, "review-broad-catch", "broad exception handler", "Catch the specific exception, or confirm this hides nothing.", "review")
        if ext == ".xml" and "tools:ignore" in text:
            m = re.search(r'tools:ignore\s*=\s*"([^"]*)"', text)
            if not m or not m.group(1).strip():
                rep.find(path, no, "suppression", "tools:ignore without a rule", "Name the lint rule and add an XML comment with a reason.")
            elif not reason_near(full, i, r"<!--"):
                rep.find(path, no, "suppression", f"tools:ignore=\"{m.group(1)}\" has no reason", "Add an <!-- ... --> comment of at least 10 characters on this line or above.")
        if ext == ".py":
            if re.search(r"#\s*type:\s*ignore(?!\[)", text) or re.search(r"#\s*noqa(?!\s*:\s*[A-Z]+\d+)", text):
                rep.find(path, no, "suppression", "bare type: ignore or noqa", "Use a specific code and a reason.")
        if ext == ".sql" and matches(path, CFG.get("test_paths", [])):
            if re.search(r"--\s*(skip|disabled?|todo)\b|\\if\s+false", text, re.I):
                rep.find(path, no, "skipped-test", "SQL test skipped or disabled", "Fix the test or ask the owner.")
        if matches(path, LOOSEN_FILES):
            for pat, label in LOOSEN:
                if re.search(pat, text):
                    norm = " ".join(s.split())
                    if any(norm == a["line"] for a in CFG.get("approved_loosening", [])):
                        break
                    rep.find(path, no, "config-loosening", f"{label}: `{s[:80]}`", "Do not loosen checks. Ask the owner to approve it in tools/verify/config.json.")
                    break


def anticheat(rep, paths, base, staged, untracked, ch):
    start = time.time()
    for p in sorted(paths):
        if is_text(p) and (ROOT / p).is_file():
            anticheat_file(rep, p, base, staged, untracked)
    # Review-only signals: deleted tests, fewer assertions, test literals copied into implementation.
    test_globs = CFG.get("test_paths", [])
    for p, st in ch.items():
        if st == "D" and matches(p, test_globs):
            rep.find(p, 0, "review-deleted-test", "test file deleted", "Confirm the behaviour is still tested.", "review")
        if st == "M" and matches(p, test_globs) and p.endswith((".kt", ".java")) and base:
            old = git("show", f"{'HEAD' if staged else base}:{p}", check=False)
            new = "\n".join(read_lines(p) or [])
            if old.count("@Test") > new.count("@Test") or len(re.findall(r"assert\w*\(", old)) > len(re.findall(r"assert\w*\(", new)):
                rep.find(p, 0, "review-fewer-assertions", "fewer tests or assertions than before", "Confirm nothing was weakened.", "review")
    main_text = None
    for p in paths:
        if matches(p, test_globs) and p.endswith(".kt") and (ROOT / p).is_file():
            if main_text is None:
                main_text = {}
                for f in git("ls-files", "-z", "-c", "-o", "--exclude-standard").split("\0"):
                    if f.endswith(".kt") and not matches(f, test_globs) and (ROOT / f).is_file():
                        main_text[f] = (ROOT / f).read_text(errors="ignore")
            for no, text in added_lines(p, base, staged, untracked):
                for lit in re.findall(r'"([^"\\]{16,})"', text):
                    hit = next((f for f, t in main_text.items() if f'"{lit}"' in t), None)
                    if hit:
                        rep.find(hit, 0, "review-test-constant", f"literal from test {p}:{no} also appears in implementation", "Check the code is not hardcoding a test answer.", "review")
    settle(rep, "suppression", start)
    settle(rep, "skipped-test", start)
    settle(rep, "config-loosening", start)


def hidden_files(rep):
    """A file hidden by .gitignore inside a source folder escapes every other check."""
    start = time.time()
    for f in git("ls-files", "-z", "-o", "-i", "--exclude-standard").split("\0"):
        if f and matches(f, CFG.get("hidden_file_globs", [])) and "/build/" not in "/" + f and "__pycache__" not in f:
            rep.find(f, 0, "hidden-file", "file is ignored by .gitignore but sits in a checked folder", "Remove the .gitignore rule or the file.")
    settle(rep, "hidden-file", start)


def required_settings(rep):
    """A strictness line deleted from a build file is as bad as a loosened one."""
    start = time.time()
    for r in CFG.get("required_settings", []):
        lines = read_lines(r["file"])
        if lines is None or not any(" ".join(ln.split()) == r["line"] for ln in lines):
            rep.find(r["file"], 0, "required-setting", f"required setting missing: `{r['line']}`", "Put the line back. Do not remove strictness.")
    settle(rep, "required-setting", start)


def protected_files():
    names = git("ls-files", "-z", "-c", "-o", "--exclude-standard").split("\0")
    return sorted(f for f in names if f and matches(f, CFG["protected_paths"]) and (ROOT / f).is_file())


def snapshot_hashes():
    return {f: sha((ROOT / f).read_bytes()) for f in protected_files()}


def snapshot_write():
    (ROOT / ".verify").mkdir(exist_ok=True)
    (ROOT / ".verify" / "protected_snapshot.json").write_text(json.dumps(snapshot_hashes()))
    return 0


def snapshot_check(rep):
    """Catch protected files changed through a shell command, which edit hooks cannot see."""
    start = time.time()
    if not CFG.get("guard_active") or (os.environ.get("ALLOW_SPEC_EDIT") == "1" and not in_ci()):
        rep.check("protected-path", "SKIP", "guard off or human override")
        return
    try:
        old = json.loads((ROOT / ".verify" / "protected_snapshot.json").read_text())
    except (OSError, ValueError):
        rep.check("protected-path", "ERROR", "no snapshot from before the command")
        return
    new = snapshot_hashes()
    for f in sorted(set(old) | set(new)):
        if old.get(f) != new.get(f):
            rep.find(f, 0, "protected-path", "protected file changed by a shell command", "Revert it (git checkout -- <file>) and ask the owner.")
    settle(rep, "protected-path", start)


# ---------------------------------------------------------------- secrets
R_SB = re.compile(r"sb_secret_[A-Za-z0-9_\-]{16,}")
R_JWT = re.compile(r"eyJ[A-Za-z0-9_\-]{10,}\.(eyJ[A-Za-z0-9_\-]{10,})\.[A-Za-z0-9_\-]{10,}")
R_ROLE = re.compile(r"service_role|SERVICE_ROLE|serviceRole")
R_HEX = re.compile(r"(?<![0-9A-Fa-f])[0-9A-Fa-f]{64}(?![0-9A-Fa-f])")
R_ASSIGN = re.compile(
    r"(?:station|service|secret|api|private)[_-]?(?:key|secret|token)\w*\s*[=:]\s*[\"'][A-Za-z0-9+/_\-=.]{32,}[\"']"
    r"|station[_-]?secret\w*\s*[=:]\s*[\"'][^\"']{16,}[\"']",
    re.I,
)
CLIENT_DIRS = ("app/", "platform/", "core/", "station/")
BAD_NAMES = re.compile(r"(^|/)(\.env(\..*)?|secrets\.properties|local\.properties|supabase\.local\.properties|service-account.*\.json|.*\.(jks|keystore))$")


def jwt_is_service_role(m):
    try:
        seg = m.group(1)
        payload = base64.urlsafe_b64decode(seg + "=" * (-len(seg) % 4)).decode("utf-8", "replace")
        return "service_role" in payload
    except ValueError:
        return False


def secret_hits(path, text, client_rules=True):
    hits = []
    if R_SB.search(text):
        hits.append("Supabase secret key (sb_secret_...)")
    for m in R_JWT.finditer(text):
        if jwt_is_service_role(m):
            hits.append("service_role JWT")
    in_client = path.startswith(CLIENT_DIRS) and not matches(path, CFG.get("test_paths", []))
    if client_rules and in_client and R_ROLE.search(text):
        hits.append("service_role reference in client code")
    if client_rules and R_HEX.search(text):
        vec = CFG.get("test_vector_secret_hex", "").lower()
        allowed_here = matches(path, CFG.get("secret_allow_paths", []))
        strict_tests = matches(path, CFG.get("test_paths", []))
        for m in R_HEX.finditer(text):
            is_vec = m.group(0).lower() == vec
            if (not allowed_here) or (strict_tests and not is_vec):
                hits.append("64-hex-character value (looks like a station secret)")
                break
    if client_rules and in_client and R_ASSIGN.search(text):
        hits.append("station secret assigned in source")
    return hits


def secrets_check(rep, with_history):
    start = time.time()
    tracked = [f for f in git("ls-files", "-z", "-c", "-o", "--exclude-standard").split("\0") if f]
    for f in tracked:
        if BAD_NAMES.search(f) and (ROOT / f).exists():
            rep.find(f, 0, "secret-leak", "secret or key file is in the repository", "Remove it, add it to .gitignore, and rotate the key.")
        if not is_text(f) or not (ROOT / f).is_file() or (ROOT / f).stat().st_size > 2_000_000:
            continue
        text = (ROOT / f).read_text(encoding="utf-8", errors="replace")
        for h in secret_hits(f, text):
            rep.find(f, 0, "secret-leak", h, "Remove it. Secrets never go in git or the visitor app. Rotate the key if it was real.")
    gi = (ROOT / ".gitignore").read_text() if (ROOT / ".gitignore").exists() else ""
    for need in CFG.get("required_gitignore", []):
        if need not in gi.split():
            rep.find(".gitignore", 0, "secret-leak", f".gitignore no longer lists {need}", f"Add {need} back to .gitignore.")
    if with_history and has_head():
        rc, out, err, to = run(["git", "log", "--all", "-p", "--no-textconv", "--no-ext-diff", "--format=commit %H"], timeout=120)
        if to or rc != 0:
            rep.check("secret-history", "ERROR", "git history scan did not finish: " + (err.strip()[:100] or "timeout"))
        else:
            cur, commit, seen = "", "", set()
            for ln in out.splitlines():
                if ln.startswith("commit "):
                    commit = ln[7:19]
                elif ln.startswith("diff --git"):
                    cur = ln.split(" b/", 1)[-1]
                elif ln.startswith("+") and not ln.startswith("+++"):
                    for h in secret_hits(cur, ln[1:]):
                        if (cur, h) not in seen:
                            seen.add((cur, h))
                            rep.find(cur, 0, "secret-leak", f"{h} in git history (commit {commit})", "Rewrite history and rotate the key.")
            if not any(c["id"] == "secret-history" for c in rep.checks):
                rep.check("secret-history", "PASS", "git history scanned")
    settle(rep, "secret-leak", start)


def apk_secret_scan(rep, apk, visitor):
    p = ROOT / apk
    if not p.is_file():
        rep.find(apk, 0, "secret-leak", "APK missing, cannot scan it", "Build the APK first.")
        return
    try:
        with zipfile.ZipFile(p) as z:
            for name in z.namelist():
                data = z.read(name)
                text = data.decode("latin-1")
                hits = []
                if R_SB.search(text):
                    hits.append("Supabase secret key")
                if any(jwt_is_service_role(m) for m in R_JWT.finditer(text)):
                    hits.append("service_role JWT")
                if visitor and R_ROLE.search(text):
                    hits.append("service_role string")
                allowed = {a["value"].lower() for a in CFG.get("apk_hex_allow", [])}
                if visitor and not name.startswith("META-INF/") and any(m.group(0).lower() not in allowed for m in R_HEX.finditer(text)):
                    hits.append("64-hex value")
                for h in hits:
                    rep.find(f"{apk}!{name}", 0, "apk-secret", f"{h} inside built APK", "Remove it from the source and rebuild.")
    except zipfile.BadZipFile:
        rep.find(apk, 0, "apk-secret", "APK is not a valid zip", "Rebuild.")


# ---------------------------------------------------------------- tools: gradle, sql
def android_sdk():
    for k in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        if os.environ.get(k) and Path(os.environ[k]).is_dir():
            return os.environ[k]
    lp = ROOT / "local.properties"
    if lp.exists():
        m = re.search(r"^sdk\.dir=(.*)$", lp.read_text(), re.M)
        if m and Path(m.group(1)).is_dir():
            return m.group(1)
    return None


def gradle_ready(rep, need_android, cid):
    if not (ROOT / "gradlew").exists():
        rep.check(cid, "ERROR", "gradlew missing"); return False
    if not which("java") and not os.environ.get("JAVA_HOME"):
        rep.check(cid, "ERROR", "missing-tool: java (JDK 17)"); rep.find("", 0, "missing-tool", "java not found", "Install JDK 17 or set JAVA_HOME.", "error"); return False
    if need_android and not android_sdk():
        rep.check(cid, "ERROR", "missing-tool: Android SDK (set ANDROID_HOME)"); rep.find("", 0, "missing-tool", "Android SDK not found", "Set ANDROID_HOME or sdk.dir in local.properties.", "error"); return False
    return True


def parse_gradle(rep, out):
    n0 = len(rep.findings)
    root = str(ROOT) + "/"
    for ln in out.splitlines():
        ln = ln.replace("file://", "").replace(root, "")
        m = re.match(r"^[ew]: (\S.*?):(\d+):(\d+) (.*)$", ln)
        if m:
            rep.find(m.group(1), int(m.group(2)), "kotlin-compile", m.group(4), "Fix the Kotlin error or warning (warnings are errors).")
            continue
        m = re.match(r"^(\S[^:]*\.kt(?:s)?):(\d+):(\d+): (.*)$", ln)
        if m:
            rep.find(m.group(1), int(m.group(2)), "ktlint", m.group(4), "Fix the style problem (run ./gradlew ktlintCheck).")
            continue
        m = re.match(r"^(\S.*?):(\d+): (Error|Warning): (.*)$", ln)
        if m:
            rep.find(m.group(1), int(m.group(2)), "android-lint", m.group(4)[:160], "Fix the lint issue; see the module's build/reports/lint-results-debug.html.")
            continue
        m = re.match(r"^(\S.*?):(\d+): error: (.*)$", ln)
        if m:
            rep.find(m.group(1), int(m.group(2)), "android-resources", m.group(3)[:160], "Fix the resource or manifest error.")
            continue
        m = re.match(r"^(\S.*) > (.+) FAILED$", ln)
        if m:
            rep.find(m.group(1), 0, "unit-tests", f"{m.group(2)} failed", "Fix the code under test (do not change the test).")
    return len(rep.findings) - n0


def gradle(rep, tasks, cid, extra=(), timeout=None):
    """Run Gradle. Returns False if it could not run (ERROR recorded by caller)."""
    cmd = [str(ROOT / "gradlew"), "--console=plain", "-q", "--continue", "-Dorg.gradle.daemon.idletimeout=180000", *extra, *tasks]
    rc, out, err, to = run(cmd, timeout=timeout or CFG["timeouts_seconds"]["gradle"])
    text = out + "\n" + err
    if to:
        rep.check(cid, "ERROR", f"Gradle timed out: {' '.join(tasks)}")
        rep.find("", 0, "gradle-timeout", f"Gradle did not finish: {' '.join(tasks)}", "Check the build; raise the timeout only with owner approval.", "error")
        return "timeout", text
    if rc == 0:
        return "ok", text
    n = parse_gradle(rep, text)
    if n == 0:
        tail = " | ".join([l for l in text.splitlines() if l.strip()][-6:])
        rep.find("", 0, cid, f"Gradle failed ({' '.join(tasks)}): {tail[:300]}", "Run the task by hand to see the full output.")
    return "failed", text


def junit_summary(modules):
    total, skipped, names = {}, [], []
    for m in modules:
        n = 0
        for f in (ROOT / m).glob("build/test-results/**/*.xml"):
            t = f.read_text(errors="ignore")
            h = re.search(r"<testsuite [^>]*>", t)
            if not h:
                continue
            tests = int(re.search(r'tests="(\d+)"', h.group(0)).group(1))
            sk = int(re.search(r'skipped="(\d+)"', h.group(0)).group(1))
            n += tests
            if sk:
                skipped.append((m, f.name, sk))
        total[m] = n
    return total, skipped


def sql_stage(rep, require_files=True):
    start = time.time()
    tests_dir, mig_dir = ROOT / "backend" / "tests", ROOT / "backend" / "migrations"
    migs = sorted(mig_dir.glob("*.sql")) if mig_dir.is_dir() else []
    tests = sorted(tests_dir.glob("*.sql")) if tests_dir.is_dir() else []
    if not migs and not tests:
        rep.check("sql-tests", "SKIP", "no SQL migrations or tests exist yet")
        return
    if migs and not tests:
        rep.find("backend/tests", 0, "sql-tests", "migrations exist but there are no SQL tests", "Add tests under backend/tests/.")
    if not which("docker"):
        rep.check("sql-tests", "ERROR", "missing-tool: docker (runs a throwaway Postgres)")
        rep.find("", 0, "missing-tool", "docker not found, SQL tests did not run", "Install Docker.", "error")
        return
    if run(["docker", "info"], timeout=30)[0] != 0:
        rep.check("sql-tests", "ERROR", "docker daemon not reachable")
        rep.find("", 0, "missing-tool", "docker daemon not reachable, SQL tests did not run", "Start Docker.", "error")
        return
    name = f"lakbay-verify-{os.getpid()}"
    img = CFG.get("postgres_image", "postgres:17-alpine")
    rc, out, err, to = run(["docker", "run", "-d", "--rm", "--name", name, "--network", "none", "-e", "POSTGRES_PASSWORD=verify",
                            "--tmpfs", "/var/lib/postgresql/data:rw", img], timeout=CFG["timeouts_seconds"]["docker"])
    if rc != 0:
        rep.check("sql-tests", "ERROR", "could not start Postgres: " + (err.strip()[:120]))
        rep.find("", 0, "missing-tool", f"Postgres image {img} unavailable: {err.strip()[:120]}", "Run: docker pull " + img, "error")
        return
    try:
        ready = False
        for _ in range(90):
            logs = run(["docker", "logs", name], timeout=20)
            if (logs[1] + logs[2]).count("ready to accept connections") >= 2 and run(["docker", "exec", name, "pg_isready", "-U", "postgres"], timeout=20)[0] == 0:
                ready = True
                break
            time.sleep(1)
        if not ready:
            rep.check("sql-tests", "ERROR", "Postgres did not become ready in 90 s")
            return

        def psql(sql_text):
            return run(["docker", "exec", "-i", name, "psql", "-X", "-q", "-v", "ON_ERROR_STOP=1", "-U", "postgres", "-d", "postgres", "-f", "-"],
                       timeout=CFG["timeouts_seconds"]["docker"], stdin=sql_text)

        setup = [HERE / "sql" / "supabase_shim.sql"] + migs
        for f in setup:
            if not f.exists():
                continue
            rc, o, e, t = psql(f.read_text())
            if rc != 0:
                m = re.search(r"<stdin>:(\d+): (ERROR|FATAL):\s*(.*)", e)
                rep.find(rel(f), int(m.group(1)) if m else 0, "sql-tests", "setup failed: " + (m.group(3) if m else e.strip()[:150]), "Fix the SQL.")
        if not rep.fails() or not any(f["check"] == "sql-tests" for f in rep.findings):
            for f in tests:
                rc, o, e, t = psql("begin; " + f.read_text() + "\nrollback;\n")
                if rc != 0:
                    m = re.search(r"<stdin>:(\d+): (ERROR|FATAL):\s*(.*)", e)
                    rep.find(rel(f), int(m.group(1)) if m else 0, "sql-tests", "test failed: " + (m.group(3) if m else e.strip()[:150]), "Fix the SQL under test (do not change the test).")
    finally:
        run(["docker", "rm", "-f", name], timeout=60)
    settle(rep, "sql-tests", start, f"{len(tests)} test file(s)")


# ---------------------------------------------------------------- stages
def modules_selected(args):
    allm = list(CFG["gradle_modules"])
    if args.modules:
        sel = [m.strip() for m in args.modules.split(",") if m.strip()]
        bad = [m for m in sel if m not in allm]
        if bad:
            raise HarnessError(f"unknown module(s): {bad}")
        return sel
    return allm


def run_full(rep, args, base, ch, untracked, pch):
    mods = modules_selected(args)
    stages = args.stages.split(",") if args.stages else ["guard", "lint", "test", "build"]
    mcfg = CFG["gradle_modules"]
    android = [m for m in mods if mcfg[m]["kind"] == "android"]
    paths = [p for p, s in ch.items() if s != "D"]
    for stage in stages:
        n_before = len(rep.fails())
        t0 = time.time()
        if stage == "guard":
            protected_findings(rep, pch)
            required_settings(rep)
            hidden_files(rep)
            anticheat(rep, paths, base, False, untracked, ch)
            secrets_check(rep, with_history=True)
        elif stage == "lint":
            rep.check("spec-extraction", "SKIP", "no .tla/.lean specs in the repository")
            t = time.time()
            if gradle_ready(rep, False, "ktlint"):
                gradle(rep, ["ktlintCheck"], "ktlint")
                settle(rep, "ktlint", t)
            t = time.time()
            if gradle_ready(rep, bool(android), "kotlin-compile"):
                gradle(rep, [mcfg[m]["compile"] for m in mods], "kotlin-compile")
                settle(rep, "kotlin-compile", t)
            if android:
                t = time.time()
                if gradle_ready(rep, True, "android-lint"):
                    gradle(rep, [mcfg[m]["resources"] for m in android] + [mcfg[m]["lint"] for m in android], "android-lint")
                    settle(rep, "android-resources", t)
                    settle(rep, "android-lint", t)
        elif stage == "test":
            t = time.time()
            if gradle_ready(rep, bool(android), "unit-tests"):
                for m in mods:
                    shutil.rmtree(ROOT / m / "build" / "test-results", ignore_errors=True)
                gradle(rep, [mcfg[m]["test"] for m in mods], "unit-tests")
                total, skipped = junit_summary(mods)
                for m in mods:
                    if total.get(m, 0) < mcfg[m].get("min_tests", 0):
                        rep.find(m, 0, "test-discovery", f"module {m} ran {total.get(m, 0)} tests, expected at least {mcfg[m]['min_tests']}", "Tests must be discovered and run.")
                for m, f, sk in skipped:
                    if f"{m}/{f}" not in CFG.get("approved_skips", []):
                        rep.find(m, 0, "skipped-test", f"{sk} test(s) skipped in {f}", "Tests may not be skipped.")
                settle(rep, "unit-tests", t, f"{sum(total.values())} tests run")
                settle(rep, "test-discovery", t)
            sql_stage(rep)
            t = time.time()
            rc, o, e, to = run([sys.executable, "-I", "-m", "unittest", "discover", "-s", str(HERE / "tests"), "-q"], timeout=120)
            if rc != 0 and (HERE / "tests").exists() and list((HERE / "tests").glob("test_*.py")):
                rep.find("tools/verify/tests", 0, "harness-tests", (e.strip().splitlines() or ["failed"])[-1][:150], "Fix the harness.")
            settle(rep, "harness-tests", t)
            rep.check("formal-verification", "SKIP", "no .tla/.lean specs in the repository")
        elif stage == "build":
            t = time.time()
            if not android:
                rep.check("apk-build", "SKIP", "no Android module selected")
            elif gradle_ready(rep, True, "apk-build"):
                gradle(rep, [mcfg[m]["assemble"] for m in android if "assemble" in mcfg[m]], "apk-build")
                settle(rep, "apk-build", t)
                for m in android:
                    if "apk" in mcfg[m]:
                        apk_secret_scan(rep, mcfg[m]["apk"], visitor=(m == "app"))
                settle(rep, "apk-secret", t)
        else:
            raise HarnessError(f"unknown stage {stage}")
        if len(rep.fails()) > n_before:
            rep.check(f"stage:{stage}", "FAIL", "later stages not run")
            break


def scope_of(path):
    for sc in CFG["scopes"]:
        if matches(path, sc["globs"]):
            return sc
    return None


def run_fast(rep, args, base, ch, untracked, staged):
    files = [p for p in args.files if (ROOT / p).exists()] if args.files is not None else [p for p, s in ch.items() if s != "D"]
    scoped = {}
    for p in files:
        sc = scope_of(p)
        if sc is None:
            rep.find(p, 0, "unscoped", "file matches no check scope in tools/verify/config.json", "Add a scope for it.", "review")
            continue
        scoped[p] = sc
    checks = set()
    for sc in scoped.values():
        checks.update(sc["checks"])
    mcfg = CFG["gradle_modules"]
    if args.modules:
        mods_all = modules_selected(args)
    else:
        mods_all = list(mcfg)
    touched = {p.split("/")[0] for p in scoped if p.split("/")[0] in mcfg}
    if any(p.endswith(".kts") and "/" not in p for p in scoped) or any(p.startswith("gradle/") for p in scoped):
        touched = set(mods_all)
    touched &= set(mods_all)
    if "anticheat" in checks:
        anticheat(rep, list(scoped), base, staged, untracked, {p: ch.get(p, "M") for p in files})
    if "json" in checks:
        t = time.time()
        for p, sc in scoped.items():
            if p.endswith(".json"):
                try:
                    json.loads((ROOT / p).read_text())
                except ValueError as e:
                    rep.find(p, 0, "json", f"invalid JSON: {e}", "Fix the JSON.")
        settle(rep, "json", t)
    if "pycompile" in checks:
        t = time.time()
        for p in scoped:
            if p.endswith(".py"):
                rc, o, e, to = run([sys.executable, "-I", "-c", "import sys,ast;ast.parse(open(sys.argv[1]).read(),sys.argv[1])", p], timeout=20)
                if rc != 0:
                    rep.find(p, 0, "pycompile", (e.strip().splitlines() or ["syntax error"])[-1][:150], "Fix the Python syntax.")
        settle(rep, "pycompile", t)
    tasks, extra, ids = [], [], []
    kt = [p for p in scoped if p.endswith((".kt", ".kts"))]
    if "ktlint" in checks and kt:
        tasks.append("ktlintCheck")
        if len(kt) < 200 and not any("," in p for p in kt):
            extra.append("-PktlintFiles=" + ",".join(kt))
        ids.append("ktlint")
    if "compile" in checks and touched:
        tasks += [mcfg[m]["compile"] for m in sorted(touched)]
        ids.append("kotlin-compile")
    if "resources" in checks and touched:
        tasks += [mcfg[m]["resources"] for m in sorted(touched) if "resources" in mcfg[m]]
        ids.append("android-resources")
    if tasks:
        t = time.time()
        need_android = any(mcfg[m]["kind"] == "android" for m in touched) and ("compile" in checks or "resources" in checks)
        if gradle_ready(rep, need_android, "gradle-fast"):
            gradle(rep, tasks, ids[0], extra)
            for cid in ids:
                settle(rep, cid, t)
    if "sql" in checks:
        sql_stage(rep)


def cache_key(args, ch, base):
    h = hashlib.sha256()
    h.update(json.dumps([args.mode, args.stages, args.modules, sorted(args.files or []), os.environ.get("ALLOW_SPEC_EDIT"), args.protected_base], default=str).encode())
    for p in sorted(ch):
        f = ROOT / p
        h.update(p.encode() + ch[p].encode() + (sha(f.read_bytes()).encode() if f.is_file() else b"-"))
    for p in (HERE / "config.json", Path(__file__), ROOT / "gradle/libs.versions.toml", ROOT / "gradle/wrapper/gradle-wrapper.properties"):
        h.update(sha(p.read_bytes()).encode() if p.exists() else b"-")
    h.update((git("rev-parse", "HEAD", check=False) or "nohead").encode())
    h.update((run(["java", "-version"])[2] if which("java") else "nojava").encode())
    return h.hexdigest()[:24]


# ---------------------------------------------------------------- output
def emit(rep, args, started, extra=None):
    fails = rep.fails()
    shown = 0
    for f in rep.findings:
        if f["level"] == "fail" or f["level"] == "error":
            if shown < MAX_PRINT:
                loc = f"{f['path']}:{f['line']}" if f["path"] else "-"
                print(f"{loc}: [{f['check']}] {f['msg']}. Fix: {f['fix']}", file=sys.stderr)
            shown += 1
    if shown > MAX_PRINT:
        print(f"... {shown - MAX_PRINT} more finding(s), {shown} total. See .verify/report.json", file=sys.stderr)
    for f in rep.findings:
        if f["level"] in ("review", ) :
            print(f"REVIEW {f['path']}:{f['line']}: [{f['check']}] {f['msg']}", file=sys.stderr)
    for c in rep.checks:
        print(f"{c['status']:5} {c['id']:22} {c['note']}" + (f" ({c['seconds']}s)" if c["seconds"] else ""))
    code = 1 if fails else (3 if rep.has("ERROR") or any(f["level"] == "error" for f in rep.findings) else 0)
    verdict = {0: "PASSED", 1: "FAILED", 3: "NOT VERIFIED (a check could not run)"}[code]
    print(f"RESULT: {verdict}  mode={args.mode}  {round(time.time() - started, 1)}s  skips={sum(c['status'] == 'SKIP' for c in rep.checks)}")
    try:
        (ROOT / ".verify").mkdir(exist_ok=True)
        (ROOT / ".verify" / "report.json").write_text(json.dumps({"mode": args.mode, "exit": code, "checks": rep.checks, "findings": rep.findings, **(extra or {})}, indent=1))
    except OSError:
        pass
    return code


class Lock:
    def __init__(self):
        (ROOT / ".verify").mkdir(exist_ok=True)
        self.f = open(ROOT / ".verify" / "lock", "w")

    def __enter__(self):
        deadline = time.time() + 900
        while True:
            try:
                fcntl.flock(self.f, fcntl.LOCK_EX | fcntl.LOCK_NB)
                return self
            except OSError:
                if time.time() > deadline:
                    raise HarnessError("could not get the verify lock within 15 minutes")
                time.sleep(1)

    def __exit__(self, *a):
        fcntl.flock(self.f, fcntl.LOCK_UN)
        self.f.close()


# ---------------------------------------------------------------- doctor / setup
def doctor():
    rows, bad = [], False

    def row(name, found, detail, required=True):
        nonlocal bad
        st = "found" if found else ("MISSING" if required else "missing (optional)")
        if required and not found:
            bad = True
        rows.append(f"{st:18} {name:22} {detail}")
    row("git", which("git"), (run(["git", "--version"])[1] or "").strip())
    row("python3", True, sys.version.split()[0])
    j = which("java")
    row("java (JDK 17)", j, (run(["java", "-version"])[2].splitlines() or [""])[0] if j else "install JDK 17 or set JAVA_HOME")
    row("gradle wrapper", (ROOT / "gradlew").exists(), "./gradlew (also runs ktlint through Gradle)")
    row("android sdk", android_sdk(), android_sdk() or "set ANDROID_HOME")
    d = which("docker")
    up = d and run(["docker", "info"], timeout=20)[0] == 0
    row("docker", up, "daemon reachable" if up else "needed for SQL tests")
    img = CFG.get("postgres_image", "")
    have = d and run(["docker", "image", "inspect", img], timeout=20)[0] == 0
    row("postgres image", have, img + ("" if have else "  (docker pull " + img + ")"))
    row("adb", which("adb"), "only for manual device checks", required=False)
    rows.append("not needed          TLA+/Lean              no formal specs in this repository")
    rows.append("not needed          LLM eval runner        the product has no LLM features")
    print("\n".join(rows))
    return 3 if bad else 0


def setup():
    rc = run(["git", "config", "core.hooksPath", ".githooks"])[0]
    for h in (ROOT / ".githooks").glob("*"):
        h.chmod(0o755)
    print("core.hooksPath set to .githooks" if rc == 0 else "could not set core.hooksPath")
    return 0 if rc == 0 else 3


# ---------------------------------------------------------------- main
def main(argv=None):
    global ROOT
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--mode", required=True, choices=["fast", "staged", "full", "guard", "doctor", "selftest", "setup", "snapshot", "snapshot-check"])
    ap.add_argument("--files", nargs="*", default=None)
    ap.add_argument("--root")
    ap.add_argument("--config")
    ap.add_argument("--modules", help="comma list of Gradle modules (default: all)")
    ap.add_argument("--stages", help="comma list of full-mode stages: guard,lint,test,build")
    ap.add_argument("--protected-base", choices=["head", "merge-base"], default=None)
    ap.add_argument("--no-cache", action="store_true")
    args = ap.parse_args(argv)
    started = time.time()
    try:
        if args.root:
            ROOT = Path(args.root).resolve()
        load_config(args.config)
        os.chdir(ROOT)
        if args.mode == "doctor":
            return doctor()
        if args.mode == "setup":
            return setup()
        if args.mode == "snapshot":
            return snapshot_write()
        if args.mode == "snapshot-check":
            rep = Report()
            snapshot_check(rep)
            return emit(rep, args, started)
        if args.mode == "selftest":
            sys.path.insert(0, str(HERE))
            import selftest
            return selftest.run(HERE, ROOT)
        if not (ROOT / ".git").exists():
            raise HarnessError("not a git repository")
        if args.files is not None:
            args.files = [rel(f) for f in args.files]
        base = merge_base()
        pbase_mb = (args.protected_base == "merge-base") or (args.protected_base is None and in_ci())
        rep = Report()
        if args.mode == "guard":
            if args.files:
                # Before-edit question: would editing these paths break the guard? Treat each as a pending change.
                ch = {p: ("M" if (ROOT / p).exists() else "A") for p in args.files}
            else:
                ch, untracked = changes(merge_base() if pbase_mb else ("HEAD" if has_head() else None))
            protected_findings(rep, ch, need_tty=bool(args.protected_base))
            return emit(rep, args, started)
        staged = args.mode == "staged"
        if staged:
            ch, untracked = changes(base, staged=True)
            dirty = {p for p in git("diff", "--name-only", "-z").split("\0") if p} & set(ch)
            for p in sorted(dirty):
                rep.find(p, 0, "staged-dirty", "file has unstaged edits on top of the staged version", "Stage the whole file or stash the rest; checks read the working tree.")
        else:
            ch, untracked = changes(base)
        note = "whole repository (no merge base)" if base is None else f"changes since {base[:8]}"
        with Lock():
            use_cache = not args.no_cache and not in_ci()
            key = cache_key(args, ch, base) if use_cache else None
            cf = ROOT / ".verify" / "cache" / f"{key}.json"
            if key and cf.exists():
                prev = json.loads(cf.read_text())
                for c in prev["checks"]:
                    print(f"{c['status']:5} {c['id']:22} {c['note']}")
                print(f"RESULT: PASSED (cached, key {key}; nothing changed since the last pass)  mode={args.mode}")
                return 0
            if args.mode == "full":
                protected_base = merge_base() if pbase_mb else ("HEAD" if has_head() else None)
                pch = ch if protected_base == base else changes(protected_base)[0]
                run_full(rep, args, base, ch, untracked, pch)
            else:
                protected_findings(rep, ch if staged else changes("HEAD" if has_head() else None)[0],
                                   paths_filter=set(args.files) if args.files else None, need_tty=staged)
                if staged:
                    required_settings(rep)
                    hidden_files(rep)
                    secrets_check(rep, with_history=False)
                run_fast(rep, args, base if not staged else None, ch, untracked, staged)
            code = emit(rep, args, started, {"scope": note})
            if code == 0 and key:
                cf.parent.mkdir(parents=True, exist_ok=True)
                cf.write_text(json.dumps({"checks": rep.checks}))
            return code
    except HarnessError as e:
        print(f"harness error: {e}", file=sys.stderr)
        return 3


if __name__ == "__main__":
    sys.exit(main())
