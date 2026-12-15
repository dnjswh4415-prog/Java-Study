# V3 Engineering Harness

## Run locally
From the repository on a feature branch, stage intended changes and use the actual PR target branch:
```sh
python -m unittest discover -s scripts/engineering/tests -v
git add <intended-paths>
python scripts/engineering/engineering_gate.py --base origin/feat/ai-engineering-skills --staged
```
Replace the example base with the current PR target. Staged mode blocks if unstaged or nonignored untracked files remain. Committed mode compares committed changes only (not dirty work); use `--head HEAD` for that mode. For a JSON artifact, add `--report target/engineering-gate.json` after ensuring target is ignored. Exit codes: 0 pass, 1 policy block, 2 inspection failure.

## Actual checks
The read-only gate resolves the merge base and checks the complete diff, including rename-as-delete, tracked deletion or type changes, sensitive filenames, selected schema/migration paths, runtime/compose/deployment settings, new or changed symlinks/submodules and a limited set of recognizable credential signatures in added text. Reports include paths/rules, not matched secret contents. Main/master or unknown local branch blocks; CI supplies the actual source branch. No automatic exception switches: a blocked intentional change requires explicit owner review and a separately reviewed policy decision. Never weaken the gate or existing tests to get a green result.

The standalone AI Engineering Gate workflow runs Python tests and scans PR commits on GitHub Actions with read-only permissions, no retained checkout credentials and an uploaded JSON report. Existing Java CI and Commerce Evolution CI are unchanged; passing this gate is not a substitute for build, regression, integration, security or learning validation.

## Limits and controls
This is a conservative path/diff heuristic, not a complete secret scanner, semantic regression detector, sandbox, pre-commit hook or permission boundary. It cannot prevent edits before commit, detect every DB/config/secret change, verify learning outcomes, stop live API calls, or prove user authorization. False positives are possible. A PR can alter its own workflow and gate, so independent review of changes to AGENTS.md, .agents/skills, scripts/engineering and .github/workflows is required; the repository owner must separately configure required checks/rulesets and trusted policy execution to make merging mechanically conditional. No branch protection settings were changed. Run existing test suites and use disposable databases. External models remain opt-in and unapproved paid calls prohibited. Keep local app private.

No agent orchestration, production changes or application features are introduced in this stage.
