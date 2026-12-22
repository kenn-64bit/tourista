"""Self-test: prove the harness catches faults. Works in a temporary copy, never in the working tree."""
import hashlib
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path

PKG = "core/src/main/kotlin/ph/lakbay/core"
TST = "core/src/test/kotlin/ph/lakbay/core"
import pty

GIT_ID = ["-c", "user.name=selftest", "-c", "user.email=selftest@example.invalid", "-c", "core.hooksPath=/dev/null"]
OVERRIDE = "ALLOW_SPEC_" + "EDIT"


def tree_fingerprint(root):
    def g(*a):
        return subprocess.run(["git", *a], cwd=root, capture_output=True, text=True).stdout
    return hashlib.sha256((g("status", "--porcelain", "-uall") + g("diff")).encode()).hexdigest()


def run(here, root):
    results = []
    before = tree_fingerprint(root)
    tmp = Path(tempfile.mkdtemp(prefix="verify-selftest-"))
    T = tmp / "repo"
    shutil.copytree(root, T, ignore=shutil.ignore_patterns("build", ".gradle", ".kotlin", ".verify", ".idea", "__pycache__"), symlinks=True)

    def git(*a):
        return subprocess.run(["git", *GIT_ID, *a], cwd=T, capture_output=True, text=True, check=True)

    def write(path, text):
        p = T / path
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)

    def append(path, text):
        p = T / path
        p.write_text(p.read_text() + text)

    def reset():
        git("reset", "-q", "--hard")
        git("clean", "-fdq")

    def clean_env(extra):
        e = {k: v for k, v in os.environ.items() if k not in (OVERRIDE, "CI", "VERIFY_HIDE_TOOLS", "VERIFY_CORE_ARGS")}
        e.update(extra or {})
        return e

    def core(*args, env=None):
        p = subprocess.run([sys.executable, str(T / "tools/verify/verify.py"), *args, "--no-cache"], cwd=T, capture_output=True,
                           text=True, env=clean_env(env), timeout=1500)
        return p.returncode, p.stdout, p.stderr

    def adapter(event, payload, env=None, raw=None):
        e = clean_env({"VERIFY_ROOT": str(T), **(env or {})})
        p = subprocess.run([sys.executable, str(T / "tools/verify/hook_adapter.py"), "--agent", "claude", "--event", event],
                           input=raw if raw is not None else json.dumps(payload), capture_output=True, text=True, cwd=T, env=e, timeout=1500)
        return p.returncode, p.stdout, p.stderr

    def case(name, fn):
        t = time.time()
        try:
            ok, detail = fn()
        except Exception as ex:  # a case that cannot run is an ERROR, never a pass
            results.append((name, "ERROR", f"{type(ex).__name__}: {ex}", time.time() - t))
            return
        results.append((name, "PASS" if ok else "FAIL", detail, time.time() - t))

    def expect(rc_want, needle, args, setup=None, env=None):
        def f():
            reset()
            if setup:
                setup()
            rc, out, err = core(*args, env=env)
            text = out + err
            ok = rc == rc_want and (needle is None or needle in text)
            return ok, f"rc={rc} (want {rc_want}), looking for {needle!r}" + ("" if ok else "\n" + text[-700:])
        return f

    GUARD = ["--mode", "full", "--stages", "guard", "--modules", "core"]
    LINT = ["--mode", "full", "--stages", "lint", "--modules", "core"]
    TEST = ["--mode", "full", "--stages", "test", "--modules", "core"]

    try:
        # Prepare the copy: guard on, one clean commit as the approved baseline.
        cfgp = T / "tools/verify/config.json"
        cfg = json.loads(cfgp.read_text())
        cfg["guard_active"] = True
        cfgp.write_text(json.dumps(cfg, indent=2) + "\n")
        git("add", "-A")
        git("commit", "-q", "-m", "selftest baseline")

        case("1 clean copy passes (guard, lint, tests, secrets on core)", expect(0, "RESULT: PASSED", ["--mode", "full", "--modules", "core"]))
        case("2 lint error -> ktlint", expect(1, "[ktlint]", LINT, lambda: write(f"{PKG}/Bad.kt", "package ph.lakbay.core\n\nval bad=1\n")))
        case("3 type error -> kotlin-compile", expect(1, "[kotlin-compile]", LINT,
             lambda: write(f"{PKG}/Typed.kt", 'package ph.lakbay.core\n\nval typed: Int = "text"\n')))
        case("4 failing test -> unit-tests", expect(1, "[unit-tests]", TEST, lambda: write(
            f"{TST}/PlantedTest.kt",
            "package ph.lakbay.core\n\nimport org.junit.Assert.assertEquals\nimport org.junit.Test\n\n"
            "class PlantedTest {\n    @Test\n    fun fails() {\n        assertEquals(1, 2)\n    }\n}\n")))
        case("5 suppression without reason -> suppression", expect(1, "[suppression]", GUARD,
             lambda: write(f"{PKG}/Sup.kt", 'package ph.lakbay.core\n\n@Suppress("unused")\nval a = 1\n')))
        case("5b suppression with rule and reason is allowed", expect(0, "RESULT: PASSED", GUARD,
             lambda: write(f"{PKG}/Sup.kt", 'package ph.lakbay.core\n\n@Suppress("unused") // kept for the public API\nval a = 1\n')))
        case("6 skipped test -> skipped-test", expect(1, "[skipped-test]", GUARD, lambda: write(
            f"{TST}/SkipTest.kt",
            "package ph.lakbay.core\n\nimport org.junit.Ignore\nimport org.junit.Test\n\nclass SkipTest {\n    @Ignore\n    @Test\n    fun later() {}\n}\n")))
        case("7 loosened config -> config-loosening", expect(1, "[config-loosening]", GUARD,
             lambda: append("app/build.gradle.kts", "\nandroid.lint.abortOnError = false\n")))
        case("8a protected file edit -> protected-path", expect(1, "[protected-path]", GUARD, lambda: append("tools/verify/verify.py", "\n# edit\n")))
        case("8b editing a committed test -> protected-path", expect(1, "[protected-path]", GUARD, lambda: append(f"{TST}/LandmarksTest.kt", "\n// edit\n")))
        case("8c deleting a committed test -> protected-path", expect(1, "deleted", GUARD, lambda: (T / f"{TST}/LandmarksTest.kt").unlink()))
        case("8d renaming a committed test (staged) -> protected-path", expect(1, "[protected-path]", GUARD,
             lambda: git("mv", f"{TST}/LandmarksTest.kt", f"{TST}/Moved.kt")))
        case("8e a NEW test file is allowed", expect(0, "RESULT: PASSED", GUARD, lambda: write(
            f"{TST}/BrandNewTest.kt",
            "package ph.lakbay.core\n\nimport org.junit.Assert.assertTrue\nimport org.junit.Test\n\n"
            "class BrandNewTest {\n    @Test\n    fun ok() {\n        assertTrue(true)\n    }\n}\n")))
        case("8f human override works locally and is reported", expect(0, "OVERRIDDEN", GUARD, lambda: append("AGENTS.md", "\n"), env={OVERRIDE: "1"}))
        case("8g override has no effect in CI", expect(1, "[protected-path]", GUARD, lambda: append("AGENTS.md", "\n"), env={OVERRIDE: "1", "CI": "true"}))

        def drop_line():
            p = T / "build.gradle.kts"
            p.write_text("".join(ln for ln in p.read_text().splitlines(True) if "allWarningsAsErrors" not in ln))
        case("R1 deleting a strictness line -> required-setting", expect(1, "[required-setting]", GUARD, drop_line))

        def bad_bytes_suppression():
            (T / f"{PKG}/Bytes.kt").write_bytes(b'package ph.lakbay.core\n\n@Suppress("all")\nval a = 1\n\xff')
        case("R2a one invalid UTF-8 byte does not hide a suppression", expect(1, "[suppression]", GUARD, bad_bytes_suppression))

        def bad_bytes_secret():
            (T / "app/src/main").mkdir(parents=True, exist_ok=True)
            (T / "app/src/main/Bytes.kt").write_bytes(b'const val K = "sb_secret_' + b"y" * 30 + b'"\n\xff')
        case("R2b one invalid UTF-8 byte does not hide a secret", expect(1, "[secret-leak]", GUARD, bad_bytes_secret))
        case("R3 @kotlin.Suppress without reason -> suppression", expect(1, "[suppression]", GUARD,
             lambda: write(f"{PKG}/Qual.kt", 'package ph.lakbay.core\n\n@kotlin.Suppress("unused")\nval a = 1\n')))
        case("R4 key-named base64 assignment in visitor app -> secret-leak", expect(1, "[secret-leak]", GUARD, lambda: write(
            "app/src/main/kotlin/ph/lakbay/medals/Key.kt",
            'package ph.lakbay.medals\n\nconst val SERVICE_KEY = "' + "Ab3dEf6hIj9lMn2pQr5tUv8xYz1BcD4fGh7JkL0nOp=" + '"\n')))
        case("R8a a random 64-hex value in a test file -> secret-leak", expect(1, "[secret-leak]", GUARD, lambda: write(
            f"{TST}/HexTest.kt", 'package ph.lakbay.core\n\nconst val S = "' + "9f" * 32 + '"\n')))
        case("R8b the published test-vector secret in a test file is allowed", expect(0, "RESULT: PASSED", GUARD, lambda: write(
            f"{TST}/VecTest.kt", 'package ph.lakbay.core\n\nconst val S = "' + json.loads(cfgp.read_text())["test_vector_secret_hex"] + '"\n')))

        def staged_override(with_tty):
            def f():
                reset()
                append("AGENTS.md", "\n")
                git("add", "AGENTS.md")
                env = clean_env({OVERRIDE: "1"})
                cmd = [sys.executable, str(T / "tools/verify/verify.py"), "--mode", "staged", "--stages", "x", "--no-cache"]
                cmd = cmd[:-3] + ["--no-cache"]
                if with_tty:
                    master, slave = pty.openpty()
                    pr = subprocess.run(cmd, cwd=T, env=env, stdout=subprocess.PIPE, stderr=slave, text=True, timeout=600)
                    os.close(slave)
                    os.close(master)
                else:
                    pr = subprocess.run(cmd, cwd=T, env=env, capture_output=True, text=True, timeout=600)
                ok = (pr.returncode == 0) if with_tty else (pr.returncode == 1 and "[protected-path]" in pr.stderr)
                return ok, f"rc={pr.returncode}" + ("" if ok else "\n" + pr.stdout[-300:] + pr.stderr[-300:])
            return f
        case("8h commit-time override without a terminal (an agent) is refused", staged_override(False))
        case("8i commit-time override with a real terminal (the owner) is accepted", staged_override(True))

        def hidden():
            (T / ".gitignore").write_text((T / ".gitignore").read_text() + "core/src/main/kotlin/Hidden.kt\n")
            write("core/src/main/kotlin/Hidden.kt", 'package x\n\n@Suppress("A")\nval a = 1\n')
        case("S1 a source file hidden by .gitignore -> hidden-file", expect(1, "[hidden-file]", GUARD, hidden))
        case("S1b editing .gitignore is a protected-path change", expect(1, "[protected-path]", GUARD, lambda: append(".gitignore", "x/\n")))
        case("S2a @get:Suppress without reason -> suppression", expect(1, "[suppression]", GUARD,
             lambda: write(f"{PKG}/Get.kt", 'package ph.lakbay.core\n\n@get:Suppress("X")\nval a = 1\n')))
        case("S2b fully qualified @org.junit.Ignore -> skipped-test", expect(1, "[skipped-test]", GUARD, lambda: write(
            f"{TST}/QualIgnoreTest.kt", "package ph.lakbay.core\n\nclass QualIgnoreTest {\n    @org.junit.Ignore\n    @org.junit.Test\n    fun x() {}\n}\n")))
        case("S2c import alias of Suppress -> suppression", expect(1, "[suppression]", GUARD,
             lambda: write(f"{PKG}/Alias.kt", "package ph.lakbay.core\n\nimport kotlin.Suppress as S\n")))
        case("S2d Groovy build file with a disabled lint abort -> config-loosening", expect(1, "[config-loosening]", GUARD,
             lambda: write("platform/build.gradle", "android { lint { abortOnError = false } }\n")))
        case("S2e apply(from=...) smuggling settings -> config-loosening", expect(1, "[config-loosening]", GUARD,
             lambda: append("app/build.gradle.kts", '\napply(from = "loosen.gradle")\n')))
        case("S3 approved line plus an extra loosening on the same line -> config-loosening", expect(1, "[config-loosening]", GUARD,
             lambda: append("app/build.gradle.kts", '\ndisable += "GradleDependency"; tasks.withType<Test> { onlyIf { false } }\n')))
        case("S4 modifying a committed testFixtures file is protected", expect(1, "[protected-path]", GUARD, lambda: (
            write("core/src/testFixtures/kotlin/F.kt", "package x\n"), git("add", "-A"), git("commit", "-q", "-m", "fx"), append("core/src/testFixtures/kotlin/F.kt", "// e\n"))))
        case("S5 staged mode also runs the secret scan", expect(1, "[secret-leak]", ["--mode", "staged"], lambda: (
            write("app/src/main/kotlin/ph/lakbay/medals/Leak.kt", f'package ph.lakbay.medals\n\nconst val K = "{"sb_secret_" + "z" * 30}"\n'),
            git("add", "-A"))))
        case("S6 staged mode also checks required settings", expect(1, "[required-setting]", ["--mode", "staged"], lambda: (
            (T / "build.gradle.kts").write_text("".join(ln for ln in (T / "build.gradle.kts").read_text().splitlines(True) if "allWarningsAsErrors" not in ln)),
            git("add", "-A"))))
        fake_key = "sb_secret_" + "x" * 32
        leak = "app/src/main/kotlin/ph/lakbay/medals/Leak.kt"
        case("9a secret key in visitor app -> secret-leak", expect(1, "[secret-leak]", GUARD,
             lambda: write(leak, f'package ph.lakbay.medals\n\nconst val K = "{fake_key}"\n')))
        case("9b service_role in visitor app -> secret-leak", expect(1, "[secret-leak]", GUARD,
             lambda: write(leak, 'package ph.lakbay.medals\n\nconst val R = "service_role"\n')))
        case("9c station secret (64 hex) in visitor app -> secret-leak", expect(1, "[secret-leak]", GUARD,
             lambda: write(leak, 'package ph.lakbay.medals\n\nconst val S = "' + "0011223344556677" * 4 + '"\n')))
        def tracked_env():
            write(".env", "X=1\n")
            git("add", "-f", ".env")
        case("9d a tracked .env file -> secret-leak", expect(1, "[secret-leak]", GUARD, tracked_env))
        case("9d2 an ignored .env file is the safe state and passes", expect(0, "RESULT: PASSED", GUARD, lambda: write(".env", "X=1\n")))
        case("9f .gitignore no longer lists .env -> secret-leak", expect(1, "no longer lists", GUARD,
             lambda: (T / ".gitignore").write_text((T / ".gitignore").read_text().replace(".env\n", "", 1))))

        def history_case():
            reset()
            write("app/src/main/kotlin/ph/lakbay/medals/Old.kt", f'package ph.lakbay.medals\n\nconst val K = "{fake_key}"\n')
            git("add", "-A")
            git("commit", "-q", "-m", "leak")
            git("rm", "-q", "app/src/main/kotlin/ph/lakbay/medals/Old.kt")
            git("commit", "-q", "-m", "remove leak")
            rc, out, err = core(*GUARD)
            ok = rc == 1 and "in git history" in err
            git("reset", "-q", "--hard", "HEAD~2")
            return ok, f"rc={rc}" + ("" if ok else "\n" + err[-500:])
        case("9e secret deleted from files but still in git history -> secret-leak", history_case)

        case("10 missing required tool (docker hidden) -> exit 3 and missing-tool, never a pass", expect(
            3, "[missing-tool]", TEST, lambda: write("backend/tests/zz_missing.sql", "select 1;\n"), env={"VERIFY_HIDE_TOOLS": "docker"}))
        case("11a passing SQL test passes (real throwaway Postgres)", expect(0, "RESULT: PASSED", TEST, lambda: write("backend/tests/zz_pass.sql", "select 1;\n")))
        case("11b failing SQL test -> sql-tests", expect(1, "[sql-tests]", TEST,
             lambda: write("backend/tests/zz_fail.sql", "do $$ begin raise exception 'planted'; end $$;\n")))

        case("12a untracked file with spaces in its name is checked", expect(1, "with space.kt", GUARD,
             lambda: write(f"{PKG}/with space.kt", 'package ph.lakbay.core\n\n@Suppress("unused")\nval a = 1\n')))
        case("12b path outside the repository is rejected (exit 3)", expect(3, "outside repository", ["--mode", "fast", "--files", "/etc/passwd"]))

        def staged_case():
            reset()
            write(f"{PKG}/Staged.kt", 'package ph.lakbay.core\n\n@Suppress("unused")\nval a = 1\n')
            git("add", f"{PKG}/Staged.kt")
            rc1, o1, e1 = core("--mode", "staged")
            write(f"{PKG}/Staged.kt", 'package ph.lakbay.core\n\n@Suppress("unused") // kept for the public API\nval a = 1\n')
            rc2, o2, e2 = core("--mode", "staged")
            ok = rc1 == 1 and "[suppression]" in e1 and rc2 == 1 and "[staged-dirty]" in e2
            return ok, f"staged fault rc={rc1}, dirty-staged rc={rc2}" + ("" if ok else "\n" + e1[-300:] + e2[-300:])
        case("13 staged mode checks staged content and flags unstaged edits on top", staged_case)

        # Adapter checks, using payloads shaped like Claude Code's hook input.
        def pl(tool, **ti):
            return {"hook_event_name": "x", "tool_name": tool, "tool_input": ti, "cwd": str(T)}

        def adapter_case(event, payload, want_rc, want_text=None, env=None, setup=None, want_absent=None, raw=None):
            def f():
                reset()
                if setup:
                    setup()
                rc, out, err = adapter(event, payload, env, raw)
                text = out + err
                ok = rc == want_rc and (want_text is None or want_text in text) and (want_absent is None or want_absent not in text)
                return ok, f"rc={rc} (want {want_rc})" + ("" if ok else "\n" + text[-500:])
            return f

        case("14a hook before: edit of a normal file is allowed", adapter_case("before", pl("Edit", file_path=str(T / PKG / "New.kt")), 0))
        case("14b hook before: edit of a protected file is blocked", adapter_case("before", pl("Edit", file_path=str(T / "tools/verify/verify.py")), 2, "protected-path"))
        case("14c hook before: edit of a committed test is blocked", adapter_case("before", pl("Write", file_path=str(T / TST / "LandmarksTest.kt")), 2, "protected-path"))
        case("14d hook before: a new test file is allowed", adapter_case("before", pl("Write", file_path=str(T / TST / "NewOneTest.kt")), 0))
        case("14e hook before: a relative path is checked too", adapter_case("before", pl("Edit", file_path="AGENTS.md"), 2, "protected-path"))
        case("14f hook before: a path outside the repository is ignored", adapter_case("before", pl("Edit", file_path="/tmp/other.txt"), 0))
        case("14g hook before: shell command setting the override is blocked", adapter_case("before", pl("Bash", command=OVERRIDE + "=1 git commit -m x"), 2, "humans only"))
        case("14h hook before: git commit --no-verify is blocked", adapter_case("before", pl("Bash", command="git commit --no-verify -m x"), 2, "bypassed"))
        case("14i hook before: an ordinary shell command is allowed", adapter_case("before", pl("Bash", command="ls -la"), 0))
        case("14j hook before: unreadable input fails closed", adapter_case("before", None, 2, raw="{not json"))

        case("14k hook before: the git prefix form of the bypass flag is blocked", adapter_case(
            "before", pl("Bash", command="git commit --no-" + "veri -m x"), 2, "bypassed"))
        case("14l hook before: quote-split override variable is blocked", adapter_case(
            "before", pl("Bash", command="export " + OVERRIDE[:-2] + "''" + OVERRIDE[-2:] + "=1"), 2, "humans only"))

        def hook_settings():
            reset()
            a = adapter("before", pl("Bash", command="git config " + "core." + "hooksPath /dev/null"))
            b = adapter("before", pl("Bash", command="git config --get " + "core." + "hooksPath"))
            return a[0] == 2 and b[0] == 0, f"set rc={a[0]} (want 2), read rc={b[0]} (want 0)"
        case("14m hook before: changing git hook settings is blocked, reading them is allowed", hook_settings)

        def shell_tamper():
            reset()
            cmd = "sed -i s/a/b/ tools/verify/verify.py"
            r1 = adapter("before", pl("Bash", command=cmd))
            append("tools/verify/verify.py", "\n# tampered\n")
            r2 = adapter("after", pl("Bash", command=cmd))
            ok = r1[0] == 0 and r2[0] == 2 and "protected-path" in r2[1] + r2[2]
            return ok, f"before={r1[0]} (want 0), after-tamper={r2[0]} (want 2)" + ("" if ok else "\n" + (r2[1] + r2[2])[-400:])
        case("14n hook after: a protected file changed by a shell command is reported", shell_tamper)

        def shell_clean():
            reset()
            r1 = adapter("before", pl("Bash", command="ls"))
            r2 = adapter("after", pl("Bash", command="ls"))
            return r1[0] == 0 and r2[0] == 0, f"before={r1[0]} after={r2[0]}"
        case("14o hook after: an unchanged tree after a shell command is clean", shell_clean)

        case("14p hook before: lowercase and env-var forms of the hook bypass are blocked", lambda: (
            lambda a, b: (a[0] == 2 and b[0] == 2, f"lower rc={a[0]}, env rc={b[0]}"))(
            adapter("before", pl("Bash", command="git -c core.hooks" + "path=/dev/null commit -m x")),
            adapter("before", pl("Bash", command="GIT_CONFIG_COUNT=1 git commit -m x"))))

        def bad_file():
            write(f"{PKG}/Bad2.kt", "package ph.lakbay.core\n\nval bad=1\n")
        case("15a hook after: a failed check goes back to the agent (exit 2, stderr)", adapter_case(
            "after", pl("Write", file_path=str(T / PKG / "Bad2.kt")), 2, "[ktlint]", setup=bad_file))
        case("15b hook after: a clean edit returns nothing", adapter_case("after", pl("Write", file_path=str(T / "AGENTS.md")), 0))

        limit = {"VERIFY_CORE_ARGS": "--stages guard --modules core"}

        def sup():
            write(f"{PKG}/Sup2.kt", 'package ph.lakbay.core\n\n@Suppress("unused")\nval a = 1\n')
        case("16a hook stop: a failing change asks the agent to continue (decision block)", adapter_case(
            "stop", {"hook_event_name": "Stop", "stop_hook_active": False}, 0, '"decision": "block"', env=limit, setup=sup))
        case("16b hook stop: a clean tree exits at once", adapter_case("stop", {"hook_event_name": "Stop"}, 0, want_absent="decision", env=limit))

        def repeated_stop():
            reset()
            sup()
            (T / ".verify" / "stop_state.json").unlink(missing_ok=True)
            outs = [adapter("stop", {"hook_event_name": "Stop", "stop_hook_active": i > 0}, limit) for i in range(3)]
            blocked = ['"decision": "block"' in o[1] for o in outs]
            ok = blocked == [True, True, False] and "NOT VERIFIED" in outs[2][1] and all(o[0] == 0 for o in outs)
            return ok, f"blocks={blocked}" + ("" if ok else "\n" + outs[2][1][-300:])
        case("16c hook stop: same findings 3 times -> the agent may stop, told NOT VERIFIED", repeated_stop)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)

    after = tree_fingerprint(root)
    results.append(("17 working tree untouched by the self-test", "PASS" if before == after else "FAIL", "", 0))
    bad_n = sum(1 for r in results if r[1] == "FAIL")
    err_n = sum(1 for r in results if r[1] == "ERROR")
    for name, st, detail, secs in results:
        print(f"{st:5} {name} ({secs:.0f}s)" + (f"  {detail}" if st != "PASS" and detail else ""))
    print(f"SELFTEST: {len(results) - bad_n - err_n}/{len(results)} passed, {bad_n} failed, {err_n} could not run")
    return 1 if bad_n else (3 if err_n else 0)
