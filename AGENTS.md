# AGENTS.md: engineering rules for Lull

This is the canonical instruction file for every AI coding agent working in this repository (Kiro,
Claude Code, Codex, Copilot and others). Agent-specific files such as `CLAUDE.md` only point here.

Lull is a free, offline Android app that blocks distracting apps (Kotlin, Jetpack Compose, Hilt, Room,
DataStore, WorkManager). Product truth: `PRODUCT.md`. Architecture: `docs/ARCHITECTURE.md`.

## Rules

1. Read this file before making changes.
2. Before working on a feature, read the skills that apply (see "Which skills to use"). Skills live in
   `.agents/skills/<name>/SKILL.md`; `.kiro/skills/` links to the same folders.
3. Inspect the existing code and the nearest similar feature before changing architecture.
   `docs/ARCHITECTURE.md` lists the layers and the decisions already made.
4. Don't overwrite or remove working functionality without a stated reason.
5. Follow the design system in `docs/DESIGN_SYSTEM.md` and its tokens in `app/src/main/kotlin/app/stillwater/ui/theme/`.
   Its "Open decisions" section lists what is not yet decided; don't decide it silently.
6. Keep personal data private: usage history, app names and focus behaviour stay on the phone. No logging of
   user data, no analytics, no network access (`docs/security/DATA_PRIVACY.md`).
7. Review a permission with `permission-management` before adding it.
8. Add tests for new behaviour and a regression test for every bug fix (`docs/TESTING_STRATEGY.md`).
9. Run the relevant builds and checks (commands below) and read their output.
10. Report failures honestly, including checks you could not run and why.
11. Don't add dependencies the platform or an existing library already covers (`dependency-security`).
12. Record decisions that are costly to reverse in the Decisions table of `docs/ARCHITECTURE.md`.
13. Never claim tests passed without running them in this session.
14. Never claim a security review passed without evidence (commands, outputs, file references).
    Never claim OWASP MASVS compliance.

## Product constraints (non-negotiable)

Free, with no subscriptions, billing, payment pages, ads, paywalls, trials or artificial limits. No account. No
`INTERNET` permission. Don't patch, modify or bypass any other app's licensing or payment code; Lull is an
independent implementation. Don't copy another app's assets, copy or names.

## Which skills to use

Pick by the files, feature and risk involved. Don't load every skill for every task.

| Activity | Skills |
|---|---|
| New feature planning | `android-architect`, `mobile-threat-model` |
| Building a planned feature | `android-feature-engineering` |
| UI implementation | `compose-ui-engineer`, `design-system-engineer` (tokens only) |
| Permission changes | `permission-management`, `android-security-review` |
| Storage changes (Room, DataStore, export) | `secure-storage-audit`, `crypto-review` (if any crypto), `privacy-audit` |
| Anything that could open a network path | `network-security-check` |
| Manifest, intents, PendingIntents, receivers, services | `platform-interaction-review` |
| Feature completion | `android-code-review`, `android-testing` |
| UI modifications | `accessibility-review`, `visual-regression-testing` |
| Dependency or plugin updates | `dependency-security` |
| Signing, CI credentials, suspected secret | `secrets-management` |
| CI changes | `setup-ci` |
| Build failures | `fix-build` |
| Slowness, jank, battery | `android-performance-review` |
| Release preparation | `android-security-review` (full scope), `release-check` |

Third-party skills (unmodified upstream copies, listed in `docs/THIRD_PARTY_SKILLS.md`) give general method:
`mobile-code-review`, `sca-audit` and `secrets-scan` (OWASP), and `mobile-owasp-masvs`, `secure-storage`,
`keystore-keychain`, `encrypted-databases`, `privacy-by-design`, `dependency-scanning` and
`build-time-secrets` (awesome-mobile-security-agent-skills). Where they conflict with this file or a
project-owned skill, the Lull rule wins. Never edit a third-party skill; `scripts/validate_skills.py` fails if
its files change. Put Lull-specific guidance in the project-owned skill instead.

## Commands

```bash
./gradlew :app:assembleDebug                 # build
./gradlew :app:testDebugUnitTest             # unit + security tests (JVM)
./gradlew :app:lintDebug                     # or :app:lintRelease
./gradlew :app:connectedDebugAndroidTest     # instrumented tests, emulator required
./gradlew :app:assembleRelease && scripts/verify-release-apk.sh app/build/outputs/apk/release/app-release.apk
./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath > /tmp/deps.txt && python3 scripts/osv-check.py /tmp/deps.txt
python3 scripts/validate_skills.py           # skills, attribution and doc references
```

On a machine without the signing key, the release build is `app-release-unsigned.apk`; pass `--allow-unsigned`.

## Never

- Commit `*.jks`, `keystore.properties`, `local.properties` or any secret.
- Weaken a security test, the backup rules, the Gradle wrapper checksum or a dependency fix to make a build pass.
- Add `INTERNET`, `QUERY_ALL_PACKAGES`, an accessibility service, analytics, ads or billing.
- Upload, sign, tag or publish a release unless the owner asks in this session.

## Where things are

| Topic | Document |
|---|---|
| Architecture and decisions | `docs/ARCHITECTURE.md` |
| Design system | `docs/DESIGN_SYSTEM.md` |
| Testing | `docs/TESTING_STRATEGY.md` |
| Security policy | `SECURITY.md` |
| Threat model, audit, permissions, privacy, dependencies, release checklist | `docs/security/` |
| Third-party skills and licences | `docs/THIRD_PARTY_SKILLS.md` |
