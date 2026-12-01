---
name: ios-crypto-audit
description: Audit iOS cryptography for misuse (OWASP MASVS-CRYPTO) — CommonCrypto/CryptoKit/SecKey usage with weak modes (AES-ECB, CBC with static/zero IV), hardcoded keys/IVs/salts, broken primitives (DES, RC4, MD5/SHA1 for integrity), insecure RNG (arc4random for key material where unsuitable, rand/random, non-SecRandom), weak password hashing (no PBKDF2/Argon2, low iteration counts), keys stored outside the Keychain, and homegrown crypto. Works on Swift/Obj-C source and on a decrypted binary. Use when reviewing encryption, key management, token signing, or hashing. Invoke with a path, class, or "all".
---

# iOS cryptography audit (MASVS-CRYPTO)

Compare every cryptographic parameter against current best practice. Each check: **what / why / detect / fix**. Apple's Cryptographic Services Guide is the reference; prefer CryptoKit (modern, hard to misuse) over raw CommonCrypto.

## 1. Weak cipher mode

**What:** `kCCOptionECBMode`, or CBC with a static/zero IV; `CCCrypt` without specifying a secure mode.

**Why it's an issue:** ECB encrypts equal plaintext blocks to equal ciphertext, leaking structure (the classic "ECB penguin"). A fixed IV in CBC makes the first block deterministic and enables chosen-plaintext attacks, destroying semantic security. The result looks encrypted but isn't confidential.

**Detect:**
```bash
grep -rnE 'kCCOptionECBMode|kCCAlgorithmDES|kCCAlgorithmRC4|CCCrypt|CCCryptorCreate' <src>
grep -rnE 'ivParameterSpec|IV *= *\[0|Data\(count:.*\).*iv' <src>   # zero/static IV
```
**Fix:** AES-GCM via CryptoKit (`AES.GCM.seal`) — authenticated, nonce-per-message handled for you. If CommonCrypto is required, AES-CBC with a fresh random IV from `SecRandomCopyBytes` plus a separate HMAC (encrypt-then-MAC).

## 2. Hardcoded keys / IVs / salts

**What:** key, IV, or salt as a literal in source, resources, or the binary.

**Why it's an issue:** anything in the app is extractable (`strings`, class-dump, a decrypted binary). A hardcoded key is a shared global secret — one extraction breaks every user. A static salt defeats the point of salting (precomputation/rainbow tables across users).

**Detect:**
```bash
grep -rnE 'SymmetricKey\(data:|SecKeyCreate|kCCKeySizeAES|let key *= *"|salt *= *"' <src>
strings <binary> | grep -iE 'key|secret|iv=' | head
```
**Fix:** derive keys at runtime (PBKDF2/HKDF from a user secret) or generate and store them in the Keychain / Secure Enclave (`SecKeyCreateRandomKey` with `kSecAttrTokenIDSecureEnclave`). Fresh random salt per credential.

## 3. Broken primitives for security purposes

**What:** MD5/SHA-1 for integrity or signatures; DES/3DES/RC4; MD5-based "obfuscation."

**Why it's an issue:** MD5 and SHA-1 are collision-broken, so an attacker can forge inputs with the same digest; DES/RC4 are breakable. Using them for integrity or authentication gives a false guarantee.

**Detect:** `grep -rnE 'CC_MD5|CC_SHA1|Insecure\.(MD5|SHA1)|kCCAlgorithmDES|RC4' <src>`
**Fix:** SHA-256+ (`SHA256`), HMAC-SHA256 for integrity, AES for encryption. (MD5/SHA-1 only acceptable for non-security checksums — flag and confirm the use.)

## 4. Insecure randomness

**What:** `rand()`, `random()`, `arc4random`* for key/IV/token/nonce material, or `Int.random` for security tokens.

**Why it's an issue:** these are not cryptographically secure (predictable/seedable), so "random" keys, IVs, session tokens, or OTPs become guessable.

**Detect:** `grep -rnE '\brand\(|\brandom\(|arc4random|Int\.random|drand48' <src>` and check whether the output feeds crypto.
**Fix:** `SecRandomCopyBytes(kSecRandomDefault, n, &bytes)` or CryptoKit's built-in nonce generation.

## 5. Weak password / key derivation

**What:** passwords hashed with a plain digest, or PBKDF2 with a low iteration count; keys used directly as passwords.

**Why it's an issue:** fast hashes are brute-forceable offline; low KDF iterations don't slow an attacker enough. On-device password verification is also bypassable, so it must be defense-in-depth around a server check.

**Detect:** `grep -rnE 'CCKeyDerivationPBKDF|PBKDF2|rounds:|iterations' <src>` — flag counts below current guidance; flag any password run through `CC_SHA256` directly.
**Fix:** PBKDF2 with a high, calibrated iteration count (or Argon2/scrypt via a vetted lib); prefer server-side password handling. Use `CCCalibratePBKDF` to target ~100ms.

## 6. Keys living outside secure storage

**What:** symmetric/private keys held in `UserDefaults`, files, or constants instead of Keychain/Secure Enclave.

**Why it's an issue:** see `ios-storage-keychain-audit` — such keys are recoverable at rest, nullifying the encryption they protect.
**Detect:** cross-reference key creation with where it's persisted.
**Fix:** generate in the Secure Enclave where possible; otherwise store in the Keychain with `WhenUnlockedThisDeviceOnly` and `SecAccessControl`.

## Report

Per finding: `ID · severity · evidence · what · why · fix`. High = confidentiality/integrity actually defeated and the data is sensitive (ECB on PII, hardcoded key, forged-integrity via SHA-1). Medium = weak-but-contained or needs extraction. Note that a FairPlay-encrypted store binary must be decrypted before `strings`/class-dump are meaningful.
