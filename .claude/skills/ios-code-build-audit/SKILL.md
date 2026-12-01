---
name: ios-code-build-audit
description: Audit iOS build settings and code quality for security (OWASP MASVS-CODE) — debuggable/release configuration (get-task-allow entitlement, DEBUG code shipped), binary protections (PIE/ASLR, stack canaries, ARC, encryption), debug symbols and verbose logging left in, non-production composeResources and endpoints (staging URLs, test credentials, feature flags), outdated/vulnerable third-party libraries (CocoaPods/SPM/Carthage), and exception handling that leaks data or crashes insecurely. Works on Swift/Obj-C source, Xcode build settings, and an IPA/binary (otool/codesign). Use pre-release or when reviewing build config and dependencies. Invoke with a path, target, or "all".
---

# iOS code quality & build settings audit (MASVS-CODE)

Ship-time hygiene that security depends on. Each check: **what / why / detect / fix**.

## 1. Debuggable release build

**What:** `get-task-allow = true` in the release entitlement, or `DEBUG`-only code paths compiled into the shipped binary.

**Why it's an issue:** `get-task-allow` lets a debugger attach to the running app, so an attacker on their own device can inspect and modify memory, dump secrets, and bypass checks. Shipped debug code (test backdoors, verbose logging, assertion bypasses) widens the attack surface.

**Detect:**
```bash
codesign -d --entitlements :- <App.app> 2>/dev/null | grep -i get-task-allow
grep -rnE '#if DEBUG|DEBUG ==|isDebug|debugMode' <src>
```
**Fix:** release builds set `get-task-allow = false` (default for App Store distribution profiles — verify for ad-hoc/enterprise); guard all debug code with `#if DEBUG` and confirm it's stripped from Release.

## 2. Binary protections

**What:** PIE (ASLR), stack canaries, ARC, and encryption status of the shipped binary.

**Why it's an issue:** these raise the cost of memory-corruption exploitation and static analysis. Missing PIE defeats ASLR (predictable addresses); no stack canaries ease stack-smashing; non-ARC Obj-C invites memory bugs; `cryptid 0` means the binary isn't FairPlay-encrypted (unusual for App Store, expected for your own builds).

**Detect:**
```bash
otool -hv <binary>                       # look for PIE flag
otool -Iv <binary> | grep -i stack_chk   # stack canaries
otool -Iv <binary> | grep -i objc_release # ARC
otool -l <binary> | grep -A4 LC_ENCRYPTION_INFO  # cryptid
```
**Fix:** enable PIE (default), stack protector, ARC. (Encryption is applied by the App Store; don't rely on it as a control.)

## 3. Debug symbols & verbose logging in release

**What:** symbols not stripped, `NSLog`/`os_log` verbose, or a networking logger at body level in release.

**Why it's an issue:** symbols ease reverse engineering; logs leak data and internal state (see `ios-storage-keychain-audit` §8).
**Detect:** `otool`/`nm <binary> | head` (symbol richness); `grep -rnE 'NSLog|os_log|print\(' <src>`; check `Strip Debug Symbols`/`DEPLOYMENT_POSTPROCESSING` build settings.
**Fix:** strip symbols in Release; gate logging behind `#if DEBUG`; set `OS_ACTIVITY_MODE`/log privacy (`%{private}`) for any unavoidable sensitive log.

## 4. Non-production resources & endpoints

**What:** staging/QA URLs, test accounts, debug menus, hardcoded feature flags, or `.xctest`/mock data shipped in the bundle.

**Why it's an issue:** staging endpoints often have weaker auth; test credentials and debug menus are direct backdoors; mock data can reveal internal structure.
**Detect:**
```bash
strings <binary> | grep -iE 'staging|qa\.|test|debug|internal|\.dev'
grep -rniE 'staging|testuser|password *=|backdoor|debugMenu' <src>
```
**Fix:** remove non-prod endpoints/credentials from release config; compile out debug menus; keep env config out of the shipped bundle.

## 5. Outdated / vulnerable third-party libraries

**What:** pinned dependencies with known CVEs (networking, crypto, analytics, WebView wrappers).

**Why it's an issue:** a vulnerable dependency is your vulnerability; crypto/networking libs especially.
**Detect:**
```bash
cat Podfile.lock Package.resolved Cartfile.resolved 2>/dev/null
# cross-check versions against advisories (OSV, GitHub advisories)
```
**Fix:** update to patched versions; add dependency scanning (OWASP dependency-check / OSV) to CI; prefer first-party APIs over abandoned wrappers.

## 6. Insecure exception handling

**What:** `fatalError`/force-unwrap on untrusted input, catch blocks that swallow errors, or error messages surfacing internals/PII.

**Why it's an issue:** force-unwrapping attacker-influenced data is a crash/DoS; swallowed errors hide security failures (e.g. a failed validation treated as success — fail-open); verbose error text leaks internals.
**Detect:** `grep -rnE 'try!|as!|\!\s*$|fatalError|catch \{\s*\}' <src>`
**Fix:** validate and optional-bind untrusted input; handle errors explicitly and **fail closed** on security-relevant ones; show generic user-facing messages, log details privately.

## Report

Per finding: `ID · severity · evidence (build setting / entitlement / file) · what · why · fix`. High = debuggable release, shipped backdoor/test creds, vulnerable crypto/network dependency. Medium/Low = missing binary hardening, symbols, verbose logs (defense-in-depth). State whether you analyzed source, build settings, or a (decrypted) binary.
