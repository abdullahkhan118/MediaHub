---
name: ios-security-audit
description: Top-level iOS app security audit organized by OWASP MASVS domains — STORAGE (Keychain/UserDefaults/Data Protection), CRYPTO (CommonCrypto/CryptoKit misuse, RNG, key management), NETWORK (App Transport Security, server-trust/pinning), PLATFORM (custom URL schemes, universal links, WKWebView, IPC, pasteboard, app extensions), AUTH (local/biometric auth bypass), CODE (build settings, debuggable, binary protections, non-prod composeResources), RESILIENCE (jailbreak/anti-debug — defense-in-depth, not vulnerabilities). Delegates to the ios-storage-keychain-audit, ios-crypto-audit, ios-network-ats-audit, ios-platform-ipc-audit, ios-local-auth-audit, ios-code-build-audit, and ios-resilience-audit skills, then reports per domain. Works on Swift/Objective-C source and on an IPA/decrypted binary. Use for a full iOS security pass or pre-release review. Invoke with a path, scheme, or "all".
---

# iOS security audit (MASVS-oriented)

Mirrors the Android audit for iOS. Group findings by MASVS domain; each sub-skill gives **what / why it's an issue / detect / fix**. Grounded in OWASP MASTG.

## Platform context (shapes every finding)

iOS reduces some risk classes that dominate Android, and that must inform severity:

- **Few IPC channels.** No Android-style exported components or content providers. The external attack surface is mainly **custom URL schemes**, **universal links**, **document/share extensions**, **pasteboard**, and **app groups** — cover these with `ios-platform-ipc-audit`.
- **Runtime permissions, not manifest permissions.** Apps request at first use; the risk is over-broad `NS*UsageDescription` entries and TCC data access, not a permission allowlist.
- **Hardware-backed storage exists** (Keychain + Data Protection). The common failure is *not using it* or using a weak protection class, not the absence of a secure store.
- **App Store distribution + code signing** means package-name-squatting (the Android F2 class) does not translate. Caller identity for IPC uses team ID / entitlements, not signatures-by-name.
- **A jailbroken device gives the attacker full access.** Treat on-device secrets and client-side checks as defense-in-depth. Local auth and anti-reversing are bypassable by definition (MASTG RESILIENCE disclaimer).

## How to run it

1. Obtain the target: Swift/Obj-C source ideally; else an IPA (`unzip`), and for a store build a **decrypted** binary from a jailbroken device (FairPlay-encrypted binaries can't be analyzed statically). Note which you have — a store IPA's main binary is encrypted.
2. Run each sub-skill:
   - `ios-storage-keychain-audit` → MASVS-STORAGE
   - `ios-crypto-audit` → MASVS-CRYPTO
   - `ios-network-ats-audit` → MASVS-NETWORK
   - `ios-platform-ipc-audit` → MASVS-PLATFORM
   - `ios-local-auth-audit` → MASVS-AUTH
   - `ios-code-build-audit` → MASVS-CODE
   - `ios-resilience-audit` → MASVS-RESILIENCE (report as hardening, never as vulnerabilities)
3. Read the actual code/`Info.plist`/entitlements before calling something a vulnerability. A decrypted binary disassembly is evidence, not ground truth; you can't see server-side checks.
4. Report per domain, most-severe first.

## Severity calibration

- **High:** verified, reachable by an untrusted party (network attacker, another app via URL scheme, anyone with the IPA), payoff is sensitive (tokens, PII, auth/transaction bypass). Example: ATS disabled app-wide + no pinning on auth traffic; a token in a plaintext plist.
- **Medium:** needs a precondition (jailbroken device, physical access, a crafted universal link) or payoff is a tracking identifier.
- **Low / hardening:** defense-in-depth, or weak-but-contained. Most RESILIENCE items live here.
- **Not a vuln:** absence of jailbreak detection / obfuscation is not a vulnerability (MASTG is explicit). Say so.

## Report format

Per domain: one heading, then each finding as `ID · severity · evidence (file / class / Info.plist key) · what · why it matters · fix`. State once at the top whether the binary was decrypted and whether source was available. Don't inflate; for a signed App Store app a tight, defensible list beats a long one.

## Toolbox (reference for the sub-skills)

`unzip`/`plutil -p Info.plist` (ATS, URL schemes, usage strings) · `codesign -d --entitlements :-` (entitlements) · `otool -l`/`-hv`/`-Iv` (binary protections, encryption, symbols) · `class-dump`/`nm`/`strings` (classes, selectors, secrets) · Frida/objection + a jailbroken device (dynamic: keychain dump, SSL bypass, URL-scheme fuzzing, local-auth bypass) · mitmproxy (network).
