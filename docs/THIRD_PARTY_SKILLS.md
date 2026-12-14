# Third-party skills

Record of every Agent Skill taken from, or considered from, an outside repository. Inspected 2026-12-14.
Byte-level integrity of imported files is in `.agents/skills/third-party.lock.json`, and
`scripts/validate_skills.py` fails if an imported file changes without this record being updated.

## Repositories inspected

| Repository | Commit inspected | Licence (as published) | Outcome |
|---|---|---|---|
| [mazWaz/android-skill](https://github.com/mazWaz/android-skill) | `829d0385f92b570ad2c267a146deab4592c831a4` (2026-10-22) | **None.** No LICENSE file; GitHub reports no licence; the README names upstream sources but grants no licence for the repository itself | Not imported. Its topics are covered by original project-owned skills |
| [dweinstein/mobile-security-skills](https://github.com/dweinstein/mobile-security-skills) | `5ed153ab38efd0d0a635670faa56c41fe862dd55` (2026-11-29) | **None.** No LICENSE file; GitHub reports no licence | Not imported. Its topics are covered by original project-owned skills |
| [OWASP/secure-agent-playbook](https://github.com/OWASP/secure-agent-playbook) | `65d4efd2cd0b081d52101e9708792b944e4ddebb` (2026-10-15) | CC BY 4.0 (`LICENSE.md`); MASVS and MASTG data CC BY-SA 4.0 (`THIRD_PARTY_NOTICES.md`) | 3 skills imported |
| [almasumdev/awesome-mobile-security-agent-skills](https://github.com/almasumdev/awesome-mobile-security-agent-skills) | `d29a1f8efad4728fa512711f5cc6bd1e472be5bf` (2026-04-19) | MIT for code (`LICENSE-CODE`), CC BY 4.0 for documentation (`LICENSE-DOCS`), explained in `LICENSE` | 7 skills imported |

Without a licence, copyright law reserves all rights to the author, so copying, modifying or redistributing
those files isn't permitted. If either author adds a licence, their skills can be reconsidered. Asking them
is a manual step for the owner.

## Imported skills

All imported files are unmodified copies. Each skill folder also holds the upstream licence files.

| Skill | Source repository | Original path | Licence | Local destination | Local changes | Reason |
|---|---|---|---|---|---|---|
| `mobile-code-review` | OWASP/secure-agent-playbook @ `65d4efd` | `plugins/code-security-skills/skills/mobile-code-review/SKILL.md`, plus `plays/mobile-code-review.md`, `templates/finding.md`, `data/masvs/*.md` (33 files), `data/mastg/*.md` | CC BY 4.0; data CC BY-SA 4.0 | `.agents/skills/mobile-code-review/` | Layout only: the plugin-level `plays/`, `templates/` and `data/` folders sit inside the skill folder so the SKILL.md's relative paths resolve. MASTG data limited to the 95 files with `platform: android` or `platform: network` (the 72 iOS files are left out). No text changed | MASVS v2.1 review procedure with control and test data. The base for `android-security-review` |
| `sca-audit` | OWASP/secure-agent-playbook @ `65d4efd` | `plugins/code-security-skills/skills/sca-audit/SKILL.md`, `plays/sca-audit.md`, `templates/finding.md` | CC BY 4.0 | `.agents/skills/sca-audit/` | Layout only, as above | Dependency vulnerability method. Supports `dependency-security` |
| `secrets-scan` | OWASP/secure-agent-playbook @ `65d4efd` | `plugins/code-security-skills/skills/secrets-scan/SKILL.md`, `plays/secrets-scan.md`, `templates/finding.md` | CC BY 4.0 | `.agents/skills/secrets-scan/` | Layout only, as above | Secret-detection method. Supports `secrets-management` |
| `mobile-owasp-masvs` | almasumdev/awesome-mobile-security-agent-skills @ `d29a1f8` | `.github/skills/vuln/mobile-owasp-masvs/SKILL.md` | CC BY 4.0 (docs) / MIT (code) | `.agents/skills/mobile-owasp-masvs/` | None (folder flattened) | MASVS rubric |
| `secure-storage` | same | `.github/skills/storage/secure-storage/SKILL.md` | same | `.agents/skills/secure-storage/` | None | Reference for `secure-storage-audit` if secrets are ever stored |
| `keystore-keychain` | same | `.github/skills/storage/keystore-keychain/SKILL.md` | same | `.agents/skills/keystore-keychain/` | None | Android Keystore reference for `crypto-review` |
| `encrypted-databases` | same | `.github/skills/storage/encrypted-databases/SKILL.md` | same | `.agents/skills/encrypted-databases/` | None | Reference for the encryption decision (LULL-SEC-008) |
| `privacy-by-design` | same | `.github/skills/privacy/privacy-by-design/SKILL.md` | same | `.agents/skills/privacy-by-design/` | None | Data minimisation reference for `privacy-audit` |
| `dependency-scanning` | same | `.github/skills/vuln/dependency-scanning/SKILL.md` | same | `.agents/skills/dependency-scanning/` | None | Tooling reference for `dependency-security` |
| `build-time-secrets` | same | `.github/skills/secrets/build-time-secrets/SKILL.md` | same | `.agents/skills/build-time-secrets/` | None | Signing and CI secrets reference for `secrets-management` |

**Attribution:** OWASP Secure Agent Playbook contributors (CC BY 4.0), with OWASP MASVS and MASTG content
(CC BY-SA 4.0, see each folder's `THIRD_PARTY_NOTICES.md`); Awesome Mobile Security Agent Skills
contributors (MIT and CC BY 4.0). The CC BY-SA files stay under CC BY-SA 4.0; that licence doesn't extend to
the rest of this repository.

### Known upstream gaps (left as they are)

- `mobile-code-review/plays/mobile-code-review.md` refers to `data/opencre/CWE-XXX.md`. That folder doesn't
  exist upstream at the inspected commit, so CWE lookups fall back to the URLs in the play.
- The awesome-mobile-security-agent-skills files link to each other with paths from their nested layout
  (for example `../../storage/secure-storage/SKILL.md`), and some link to skills that weren't imported
  (`gdpr-mobile`, `oauth-mobile`). In this repository, read those links as the sibling skill folder of the
  same name, or follow the upstream repository.

## Considered and not imported

| Skill | Repository | Reason |
|---|---|---|
| All 23 skills (`android-security-review`, `review-android`, `write-tests`, `snapshot-tests`, `setup-ci`, `release-check`, `add-permission`, `compose-screen`, `new-feature`, `fix-build`, `profile-performance` and others) | mazWaz/android-skill | No licence. Original project-owned skills cover the requested topics; no text was copied |
| All 13 skills (`secure-storage-audit`, `crypto-review`, `auth-assessment`, `network-security-check`, `platform-interaction-review`, `code-quality-scan`, `privacy-audit`, `mobile-threat-model`, `masvs-checklist` and others) | dweinstein/mobile-security-skills | No licence. Same approach |
| `code-review-security`, `web-security-review`, `api-security-review`, `iac-security-review`, `securability-engineering*`, `prd-securability-enhancement`, `security-guidance`, all `ai-security-skills` | OWASP/secure-agent-playbook | Web, API, infrastructure or AI-agent topics, not an offline Android app |
| `tls-pinning`, `mitm-prevention`, `api-abuse-protection` | awesome-mobile-security-agent-skills | Lull has no network access |
| `oauth-mobile`, `token-storage`, `mfa-on-mobile` | same | No accounts or authentication |
| `biometric-auth` | same | No app lock exists. Reconsider if one is approved (`crypto-review` already sets the rules) |
| `secrets-management` | same | About client API keys and config servers; Lull has none. Name reused by the project-owned skill for signing and CI secrets |
| `anti-tampering`, `code-obfuscation`, `root-jailbreak-detection` | same | Resilience isn't a goal for an open-source app with no secrets |
| `gdpr-mobile`, `consent-management` | same | No data is collected or processed off the device; `privacy-audit` covers on-device data handling |

## Requested skill names and where they live

Some requested names overlap. One skill covers each pair, so there are no conflicting copies.

| Requested | Skill in this repository |
|---|---|
| `write-tests`, `regression-testing`, `android-testing` | `android-testing` |
| `snapshot-tests`, `visual-regression-testing` | `visual-regression-testing` |
| `accessibility-review`, `accessibility-testing` | `accessibility-review` |
| `dependency-security`, `dependency-audit` | `dependency-security` |
| `release-check`, `release-security-check` | `release-check` |
| `review-android`, `android-code-review` | `android-code-review` |
| `add-permission`, `permission-management` | `permission-management` |
| `compose-screen`, `compose-ui-engineer` | `compose-ui-engineer` |
| `new-feature`, `android-feature-engineering` | `android-feature-engineering` |
| `profile-performance`, `android-performance-review` | `android-performance-review` |

## Skills outside this repository

- **Impeccable** (design skill, Apache-2.0) is in this machine's git-ignored `.claude/skills/`. It isn't
  part of the repository and isn't covered here.
- **brag** and **HyperFrames** were installed one level up, in the parent workspace (`../.agents/skills/`),
  for the launch video. They aren't part of this repository either.
