# Code-change scorecard

Grade the current change (the working-tree diff against the last commit, or the diff you are given).
Run this in a fresh session, or with a different model from the one that wrote the change.
The scorecard is advice. It never overrides a failed check from `python3 tools/verify/verify.py --mode full`.

## Scores

| Score | Soundness | Generality (anti-overfitting) | Completeness (anti-underfitting) |
|---|---|---|---|
| **0** | Breaks a stated requirement | Hardcodes test answers | Core behavior is missing |
| **1** | Known wrong result on common input | Works only for the example inputs | Only the simplest case works |
| **2** | Known wrong result on an edge case | Special-cases some known inputs | A stated requirement is missing |
| **3** | No known defect, but a risky path is untested | General, with an unexplained limit | Requirements met, but error paths are missing |
| **4** | Risky paths tested | General, with limits documented | Error and edge paths handled |
| **5** | Also backed by property tests or a checked spec | Also tested on unseen or generated inputs | Also shown to terminate or recover where relevant |

## Rules

1. Read the requirement first: `LAKBAY_FINAL.md` for behaviour, and the user's step description.
2. Every score cites `file:line` evidence. Without evidence, write `N/A`. Do not guess.
3. Do not average. Report the lowest of the three scores first.
4. A score below 3 asks for human review.
5. Also list: things that were not run or not tested, and any suppression, skip or loosened setting in the diff.
6. Run nothing that changes files. You may run `git diff`, read files and run the verify commands.

## Output

```
LOWEST: <dimension> = <score>  (<one line why>)
Soundness:    <score>  <file:line evidence>
Generality:   <score>  <file:line evidence>
Completeness: <score>  <file:line evidence>
Not run / not tested: <list>
Suppressions, skips, loosened settings: <list or none>
Needs human review: yes/no
```
