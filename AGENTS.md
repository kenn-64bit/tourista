# Lakbay: instructions for coding agents

Two native Android apps and a Supabase backend. Read `LAKBAY_FINAL.md` before app work: it is the source of truth
for behaviour. `Evaluation-Template.md` explains how work is verified.

## Layout

| Path | What it is |
|---|---|
| `core/` | Plain Kotlin (JVM): QR format, signing, distance rules, landmark list. No Android imports. |
| `platform/` | Android library: encrypted storage, Supabase client |
| `app/` | Visitor app `ph.lakbay.medals` |
| `station/` | Landmark tablet app `ph.lakbay.station` |
| `backend/` | Supabase SQL: `migrations/`, `tests/` |
| `tools/verify/` | The verification harness (protected) |
| `evals/` | Scorecard for grading a change (protected) |

## Verify commands

- After an edit (the hook does this): `python3 tools/verify/verify.py --mode fast --files <paths>`
- Before a commit (git hook): `--mode staged`
- Everything: `python3 tools/verify/verify.py --mode full`
- Tools present: `--mode doctor`. Harness proves itself: `--mode selftest`
- Exit codes: 0 passed, 1 a check failed, 3 a check could not run (never a pass)
- Findings print as `path:line: [check-id] problem. Fix: hint`. Full results are in `.verify/report.json`.

Before you say a task is done, run `python3 tools/verify/verify.py --mode full` and report the result, including anything skipped.

## Rules that never bend

1. The server decides every claim. Never trust the phone.
2. Never put a station secret, a `service_role` key or an `sb_secret_` key in the visitor app, in git, or in a log.
   Only the project URL and publishable key go in the apps, from an untracked file.
3. Do not change landmark names, ids, field colours or the QR format (`LKB1.` and `LKP1.`). The spec is exact.
4. Medals are flat images that flip. No 3D. No Flutter, React Native or WebView.
5. The scanner at rest shows only a clear square with greyed borders. No text, no buttons.
6. Report what ran. If a tool is missing, the check is "not run", never a pass. Do not say something works unless you built or tested it.

## Do not weaken checks

- Never delete, skip, rename or edit an existing test. Add new tests instead.
- No suppression (`@Suppress`, `@SuppressLint`, `tools:ignore`, `//noinspection`, `ktlint-disable`) without the exact
  rule and a reason of at least 10 characters in a comment on the same or the previous line.
- No `@Ignore`, `@Disabled` or skipped SQL tests. No looser lint, compiler, ktlint or test settings.
- Do not hardcode test answers (such as the section 6 test vector) in app code.
- Never set the human-only spec-edit override variable. Never use `--no-verify`. Do not change `core.hooksPath`.

## Protected files

Edits to these are blocked by hook and flagged by git hooks and CI: `tools/verify/**`, `evals/**`, `.claude/settings.json`,
`.claude/commands/**`, `.githooks/**`, `.github/workflows/verify.yml`, `AGENTS.md`, `CLAUDE.md`, `CODEOWNERS`,
`.editorconfig`. Existing test files (`**/src/test/**`, `backend/tests/**`) cannot be changed or deleted; new ones can be added.

If a protected file really must change: stop, show the change and the reason, and wait for the owner's OK.
The owner then applies it themselves with the override variable named in `tools/verify/verify.py`.

## Working style

- Kotlin official style, enforced by ktlint through Gradle (`./gradlew ktlintCheck`). Kotlin warnings are errors.
- Lint is strict (`warningsAsErrors`). Fix the cause; do not disable the rule.
- Keep fast checks fast: do not build an APK after every edit. APK builds are part of `--mode full`.
- Work one numbered step at a time (see the build order in the request). Stop after each step for review.
- The machine is memory-tight: do not run the emulator and Gradle builds at the same time.

## Scoring

After each step, grade the change with `evals/scorecard.md` in a fresh session or with another model. Lowest score first.
