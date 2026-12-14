---
name: crypto-review
description: Review any cryptography in Lull - Android Keystore keys, AES-GCM, hashing, random numbers, BiometricPrompt with a CryptoObject - and decide whether encryption is justified at all. Lull uses no cryptography today, so use this whenever a change introduces javax.crypto, java.security, Tink, SQLCipher, KeyStore or BiometricPrompt, or proposes encrypting stored data.
metadata:
  owner: lull
---

# Crypto review (Lull)

Lull has no cryptographic code today. `BiometricPrompt` is used only as a UI gate for App lock (`system/AppLock.kt`, LULL-SEC-018), with no keys. Any new crypto is a design change: plan it with `android-architect` and `mobile-threat-model` first.

## 1. Is it justified?

Write down the threat it defends against and why the app sandbox, file-based encryption and the disabled backup (LULL-SEC-008) are not enough. If the key would sit on the same phone with no user authentication, the gain is usually small; say so and stop.

## 2. If yes, the rules

| Topic | Rule |
|---|---|
| Keys | Generated in the Android Keystore (`KeyGenParameterSpec`), non-exportable, purpose-limited; StrongBox when available, with fallback. Never hard-code, derive from constants, or store raw keys in DataStore or Room |
| Symmetric encryption | AES-256-GCM with a fresh 12-byte IV from the cipher per message, stored alongside the ciphertext; authenticate, don't just encrypt |
| Libraries | Platform `javax.crypto` with Keystore, or Google Tink. Not deprecated `androidx.security:security-crypto`, not custom schemes. A new library goes through `dependency-security` |
| Hashing | SHA-256 or better for integrity. Never MD5 or SHA-1 for security. Passwords (if ever) need a slow KDF, but Lull has no passwords |
| Randomness | `SecureRandom` or the cipher's own IV; never `java.util.Random` or `Math.random()` for security |
| Biometrics | If authentication protects a key or encrypted data, use `BiometricPrompt` with a `CryptoObject` whose Keystore key requires user authentication; the callback alone proves nothing about key use. For a UI gate with no key (Lull's App lock, `system/AppLock.kt`), the system prompt result is the check; say clearly that it doesn't encrypt anything. Handle cancel, lockout and "no screen lock" |
| Key loss | Plan for key invalidation (new biometrics enrolled, Keystore reset): the data must stay readable or be safely reset, with clear copy |

## 3. Verify

- Unit tests for encrypt and decrypt round trips and tamper detection (a flipped byte must fail).
- An instrumented test on the emulator for the Keystore path.
- Reference the vendored `keystore-keychain` and `encrypted-databases` skills for platform detail; Lull's rules above win where they differ.
- Record the design and its threat in `SECURITY_AUDIT.md` and `DATA_PRIVACY.md`.
