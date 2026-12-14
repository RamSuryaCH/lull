---
name: network-security-check
description: Guard Lull's no-network design and review any proposal to add networking - INTERNET permission, HTTP clients, sockets, WebViews, SDKs that talk to servers - including HTTPS-only network security config, certificate validation and data minimisation if networking is ever approved. Use when a change or dependency could open a network path.
metadata:
  owner: lull
---

# Network security check (Lull)

**Lull has no network access by design.** The manifest has no `INTERNET` permission. `ManifestSecurityTest.noNetworkOrBroadPackagePermissions` and `SourceSecurityTest.noNetworkCode` fail the build if that changes, and `scripts/verify-release-apk.sh` checks the merged APK.

## When a change touches this

1. **Look for indirect network paths:** a new dependency that merges `INTERNET` (check the merged manifest or the APK checker's permission diff), a WebView, a `Socket`, an HTTP client, an SDK with telemetry, or opening URLs with intents (opening a browser link is fine; Lull itself fetches nothing).
2. **If the proposal is to add networking:** stop. It contradicts `PRODUCT.md` and `DATA_PRIVACY.md`. It needs an explicit product-owner decision, an ADR in `docs/ARCHITECTURE.md`, a threat-model update and a privacy review before any code.

## If networking is ever approved

- HTTPS only: `res/xml/network_security_config.xml` with `cleartextTrafficPermitted="false"`, referenced from the manifest.
- Platform certificate validation. Never a custom `TrustManager` or `HostnameVerifier` that accepts everything, never `hostnameVerifier { _, _ -> true }`.
- Pinning only with backup pins and a rotation plan.
- Explicit connect and read timeouts, response validation (size limits, schema), and errors that never expose internals.
- No secrets in the app (`secrets-management`); send the minimum data, never usage history, without a disclosed feature.
- Document every endpoint in `DATA_PRIVACY.md`, and change the security tests in the same reviewed commit, with the reason.
