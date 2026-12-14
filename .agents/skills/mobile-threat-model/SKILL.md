---
name: mobile-threat-model
description: Create or update Lull's STRIDE threat model (docs/security/THREAT_MODEL.md) for a new feature, component, permission, dependency or data type - assets, trust boundaries, threats with impact, likelihood, risk, mitigation and verification. Use at feature planning time together with android-architect, and whenever a change adds an entry point or a new kind of stored data.
metadata:
  owner: lull
---

# Mobile threat model (Lull)

The model lives in `docs/security/THREAT_MODEL.md`. Update it; don't start a parallel document.

## Steps

1. **What changes?** List new or changed assets (data, keys, files), entry points (components, intents, PendingIntents, exported anything, files the user picks) and trust boundaries crossed (other apps, the system, a person holding the phone, the build pipeline, the download channel).
2. **STRIDE per entry point.** For each, ask:
   - Spoofing: can another app or the shell pretend to be the system or Lull?
   - Tampering: can someone change data, intents, the clock or the build?
   - Repudiation: does any decision rely on records the user could dispute? (Usually not in Lull.)
   - Information disclosure: can usage data, app names or free text leave the sandbox (logs, backup, export, lock screen, notifications, network)?
   - Denial of service: can blocking be stopped (battery killers, permission revocation, crashes)?
   - Elevation of privilege: can another app use Lull's overlay or usage access through it (confused deputy)?
3. **Rate** impact and likelihood as Low, Medium or High. Risk is High if either is High, Medium if either is Medium, otherwise Low.
4. **Mitigation and verification.** Each row names how it's mitigated and how that's verified: a test (prefer `ManifestSecurityTest`, `SourceSecurityTest` or a unit test), a script check, or a dynamic test. "Code review" alone is acceptable only for Low risk.
5. Add rows with the next `T<n>` ID, update the "Lost or stolen phone" section if the lock screen or notifications are affected, and change the review date.
6. High risks without a mitigation block the feature until the owner accepts them in writing (record it in `SECURITY_AUDIT.md` as an accepted finding).

Keep rows factual and about this app. Don't list generic mobile threats that have no entry point in Lull.
