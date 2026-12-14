---
name: secrets-management
description: Handle secrets in the Lull project - the release signing keystore and passwords, keystore.properties, CI secrets, and secret scanning with Gitleaks - and respond to a suspected leak. Lull ships no API keys or tokens; use this when touching signing, CI credentials, .gitignore, or when a scan or review finds something that looks like a secret.
metadata:
  owner: lull
---

# Secrets management (Lull)

## What counts as a secret here

| Secret | Where it lives | Never |
|---|---|---|
| Release keystore `stillwater-local.jks` (cert SHA-256 `0f6fa270...c2c7f`) | Developer machine; backed up offline by the owner | In git, CI logs, release assets, chat or screenshots |
| `keystore.properties` (store and key passwords, alias) | Developer machine, git-ignored | Echoed, printed, committed or copied into docs |
| Future CI signing secrets | GitHub encrypted secrets, in an environment with required reviewers | Available to pull-request workflows from forks |

The app itself holds no API keys, tokens or credentials and must not start to: client apps can't keep secrets (see the vendored `build-time-secrets` skill). A feature that needs a server key needs a server, which needs `network-security-check` and an owner decision.

## Rules

- `.gitignore` keeps `*.jks`, `keystore.properties` and `local.properties` out. Don't weaken those lines.
- Before committing: `git status --short` and `git diff --staged --stat`; no keystore, `.env`, `.p12`, `.pem` or properties with passwords.
- CI runs Gitleaks on the full history (`.github/workflows/security.yml`, job `secrets`). Run it locally if you have it: `gitleaks git --redact -v`.
- `app/build.gradle.kts` reads signing values from `keystore.properties` only when the file exists. Builds without it produce `app-release-unsigned.apk`. Keep that behaviour so CI never needs the key.
- Never print secret values while debugging a signing problem; print whether they're set.

## If a secret leaks

1. Stop and tell the owner. Don't try to hide it with a new commit; the history still has it.
2. Treat it as compromised. For the signing key, that means planning key rotation (APK Signature Scheme v3 rotation, or Play App Signing), because users can only update to apps signed by the same key lineage.
3. Remove it from history (`git filter-repo`), force-push only with the owner's approval, and ask GitHub Support to purge cached views if the repository is public.
4. Record it in `docs/security/SECURITY_AUDIT.md`.
