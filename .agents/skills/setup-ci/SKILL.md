---
name: setup-ci
description: Create or change Lull's GitHub Actions workflows - build, unit and security tests, Lint, release build and APK checks, dependency and secret scanning, static analysis, skill validation, optional emulator tests - with least-privilege permissions, SHA-pinned actions and no publishing. Use when editing anything under .github/ or when asked to add a check to CI.
metadata:
  owner: lull
---

# Setup CI (Lull)

Workflows live in `.github/workflows/`. Dependabot (`.github/dependabot.yml`) updates Gradle dependencies and actions weekly.

## Current workflows

| File | Trigger | Jobs |
|---|---|---|
| `security.yml` | push to `main`, pull requests, weekly | `test-and-audit` (skill validation, debug build, unit and security tests, Lint, unsigned release build, APK checks, OSV), `secrets` (Gitleaks), `semgrep` (static analysis) |
| `emulator-tests.yml` | manual only (`workflow_dispatch`) | instrumented tests on an emulator |

## Rules

- `permissions: contents: read` at the top; grant more per job only when a step needs it, with a comment saying why.
- Pin every action to a full commit SHA with a version comment (`uses: actions/checkout@<sha> # v7.0.1`). Look the SHA up (`gh api repos/<owner>/<repo>/commits/<tag> --jq .sha`); never invent one.
- `persist-credentials: false` on checkout unless a step pushes (none should).
- No signing, uploading, tagging or publishing in CI. Release is manual (`release-check`).
- No secrets in pull-request workflows. The release build in CI is unsigned on purpose.
- The Gradle cache is read-only outside `main` (cache-poisoning defence, LULL-SEC-001).
- A failing mandatory check fails the job. Advisory tools (Semgrep findings) report into the job log; triage each finding into `SECURITY_AUDIT.md` instead of silencing it.

## Validate before pushing

```bash
uvx --from actionlint-py actionlint .github/workflows/*.yml
python3 scripts/validate_skills.py
```

After pushing, check the run (`gh run list --limit 3`, `gh run view <id> --log-failed`) and report its real status.
