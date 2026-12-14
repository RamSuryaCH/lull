# Security policy

## Reporting a vulnerability

Please report security or privacy problems privately through GitHub's **Report a vulnerability**
button on the repository's Security tab (private vulnerability reporting). Do not open a public
issue for anything that could put users at risk.

Include the Lull version, your Android version and device, and steps to reproduce. Expect a reply
within a week. Fixes ship as a new GitHub release, and the advisory is published once users can update.

Only test on devices and installs you own.

## Supported versions

Only the latest release on GitHub gets security fixes.

## How Lull is built to be safe

- **No network.** The app has no INTERNET permission, so it cannot send data anywhere.
- **Local only.** Everything stays in private app storage. Backup and device transfer are off.
- **Minimal permissions**, each explained when it's needed. See [PERMISSION_INVENTORY.md](docs/security/PERMISSION_INVENTORY.md).
- **Few entry points.** Only the launcher screen and the Quick Settings tile (bound by the system) are exported.
- **Checked on every change.** Security tests, Android Lint, release-APK checks, a dependency
  vulnerability scan (OSV.dev), a secret scan (Gitleaks) and static analysis (Semgrep) run in CI
  ([workflow](.github/workflows/security.yml)).

No app is completely secure. These documents record what was checked, how, and what is still open:

| Document | Contents |
|---|---|
| [THREAT_MODEL.md](docs/security/THREAT_MODEL.md) | Assets, trust boundaries, STRIDE threats and mitigations |
| [SECURITY_AUDIT.md](docs/security/SECURITY_AUDIT.md) | Findings with severity, fixes and retests, plus dynamic test results |
| [PERMISSION_INVENTORY.md](docs/security/PERMISSION_INVENTORY.md) | Every permission and exported component, and why |
| [DATA_PRIVACY.md](docs/security/DATA_PRIVACY.md) | What is stored, for how long, and how to export or delete it |
| [DEPENDENCY_AUDIT.md](docs/security/DEPENDENCY_AUDIT.md) | Libraries, licences and vulnerability scan results |
| [RELEASE_SECURITY_CHECKLIST.md](docs/security/RELEASE_SECURITY_CHECKLIST.md) | Steps for every release |
