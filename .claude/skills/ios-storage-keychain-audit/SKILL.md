---
name: ios-storage-keychain-audit
description: Audit iOS local data storage for sensitive-data exposure (OWASP MASVS-STORAGE) — secrets/tokens/PII in UserDefaults, plist, CoreData/SQLite/Realm/Firebase, or files; Keychain items with weak accessibility (kSecAttrAccessibleAlways / AfterFirstUnlock vs WhenUnlockedThisDeviceOnly) or missing access control; wrong/absent Data Protection class (NSFileProtection); data leaks via screenshots (app switcher snapshot), keyboard cache, pasteboard, logs, crash reports, backups, and process memory. Works on Swift/Obj-C source and on a jailbroken device/IPA. Use when reviewing storage, auth-token handling, or PII. Invoke with a path, class, or "all".
---

# iOS storage / Keychain audit (MASVS-STORAGE)

Goal: as little sensitive data on-device as possible, and what's stored uses the Keychain + the right Data Protection class. Each check: **what / why it's an issue / detect / fix**. Confirm in code before reporting.

## 1. Sensitive data in UserDefaults / plist

**What:** tokens, session IDs, passwords, PII saved with `UserDefaults`/`NSUserDefaults` or written to a `.plist`.

**Why it's an issue:** `UserDefaults` is an unencrypted plist in the app sandbox. It is included in backups and readable on a jailbroken device or from an unencrypted iTunes/Finder backup. Secrets there are effectively plaintext at rest.

**Detect:**
```bash
grep -rnE 'UserDefaults|NSUserDefaults' <src> | grep -iE 'token|password|secret|session|card|pin|auth'
# On device/IPA:
plutil -p <App>/Library/Preferences/<bundleid>.plist
```
**Fix:** store secrets in the Keychain; keep only non-sensitive prefs in `UserDefaults`.

## 2. Keychain accessibility too broad

**What:** Keychain items created with `kSecAttrAccessibleAlways`, `...AlwaysThisDeviceOnly`, or `...AfterFirstUnlock(ThisDeviceOnly)` when stricter is possible, or without `SecAccessControl`.

**Why it's an issue:** accessibility controls *when* the item is decryptable. `Always` (deprecated) means readable even when locked; `AfterFirstUnlock` stays readable after the first unlock until reboot — enough for an attacker with the device to extract it. Items without `ThisDeviceOnly` migrate to a new device via backup, widening exposure. Missing `SecAccessControl` means no biometric/passcode gate on the item itself.

**Detect:**
```bash
grep -rnE 'kSecAttrAccessible|SecAccessControl|kSecAccessControl' <src>
```
Flag `Always`, `AlwaysThisDeviceOnly`, and `AfterFirstUnlock*` on secrets. Dynamic: dump the keychain with objection (`ios keychain dump`) on a jailbroken test device and review `accessibility`.

**Fix:** use `kSecAttrAccessibleWhenUnlockedThisDeviceOnly` for secrets that needn't survive a device transfer; add `SecAccessControlCreateWithFlags(..., .biometryCurrentSet / .userPresence, ...)` for items that must be behind biometrics. Note the Keychain survives app uninstall — clear items on first run after reinstall if that's not intended.

## 3. Wrong or missing Data Protection class

**What:** files written without `.completeFileProtection`/`NSFileProtectionComplete`, or the app lacks the Data Protection entitlement.

**Why it's an issue:** Data Protection ties file encryption keys to the passcode/unlock state. Without it (or with `none`), files are decryptable whenever the device is on, so a lock-screen attacker or a jailbroken extraction reads them. The default class depends on context and is easy to get wrong for sensitive files.

**Detect:**
```bash
grep -rnE 'NSFileProtection|\.completeFileProtection|\.completeUnlessOpen|FileProtectionType' <src>
codesign -d --entitlements :- <App.app> 2>/dev/null | grep -i data-protection
```
**Fix:** write sensitive files with `.completeFileProtection` (or `.completeUnlessOpen` if accessed in background); enable the Data Protection entitlement.

## 4. Local databases in cleartext

**What:** CoreData (SQLite), raw SQLite, Realm, or a Firebase local cache holding sensitive data unencrypted.

**Why it's an issue:** these back onto sandbox files subject to the same backup/jailbreak exposure. CoreData/SQLite are **not** encrypted by default; Realm is only encrypted if you pass an encryption key.

**Detect:**
```bash
grep -rnE 'NSPersistentContainer|SQLite|sqlite3_open|Realm\(|RLMRealm|FirebaseDatabase' <src>
grep -rn 'Realm.Configuration' <src> | grep -vi encryptionKey   # Realm without a key
```
**Fix:** SQLCipher for SQLite/CoreData; Realm `encryptionKey` from the Keystore-equivalent (key stored in Keychain); apply Data Protection to the store file; don't cache sensitive records you can re-fetch.

## 5. Screenshot (app-switcher) leakage

**What:** sensitive data visible when the app is backgrounded; iOS snapshots the screen for the app switcher and writes it to disk.

**Why it's an issue:** the snapshot persists in `Library/Caches/Snapshots` and can expose tokens, balances, PII to anyone with file access.

**Detect:** check `sceneWillResignActive`/`applicationDidEnterBackground` for a cover view; look at the on-device Snapshots cache.
**Fix:** overlay a blank/branded view (or blur) on `willResignActive`, remove it on `didBecomeActive`; mark secret fields so they don't render in the snapshot.

## 6. Keyboard cache / autocorrect

**What:** secret text fields without `isSecureTextEntry`/`autocorrectionType = .no`.

**Why it's an issue:** iOS caches typed words for autocorrect; secrets typed into a non-secure field can be learned and surfaced, and may persist in the keyboard cache.
**Detect:** `grep -rnE 'isSecureTextEntry|autocorrectionType' <src>` and check password/PIN fields set it.
**Fix:** `isSecureTextEntry = true` and `.autocorrectionType = .no` for credentials.

## 7. Pasteboard leakage

**What:** copying secrets to the general `UIPasteboard`, or the app reading it indiscriminately.

**Why it's an issue:** the general pasteboard is shared system-wide (and historically across devices via Handoff); any app can read it, so a copied OTP/card number leaks.
**Detect:** `grep -rnE 'UIPasteboard.general|setString|\.string ='`
**Fix:** avoid putting secrets on the pasteboard; if unavoidable, use `expirationDate`/`.localOnly`; clear it after use.

## 8. Logs and crash reports

**What:** `NSLog`/`print`/`os_log` of tokens, PII, or full requests; third-party loggers at verbose level in release.

**Why it's an issue:** device logs are accessible via Xcode/Console and on jailbroken devices, and flow into crash/analytics pipelines.
**Detect:** `grep -rnE 'NSLog\(|print\(|os_log' <src> | grep -iE 'token|password|card|email|auth'`
**Fix:** redact before logging; gate verbose logging behind a debug flag; don't send PII to crash reporters.

## 9. Backups

**What:** sensitive files not excluded from iCloud/iTunes backup.

**Why it's an issue:** backups can be restored elsewhere; unencrypted local backups expose sandbox files. (Keychain items marked `ThisDeviceOnly` don't migrate — see §2.)
**Detect:** check for `URLResourceKey.isExcludedFromBackupKey` on sensitive caches.
**Fix:** set `isExcludedFromBackup = true` on sensitive non-reproducible files; rely on `ThisDeviceOnly` Keychain accessibility for secrets.

## Report

Per finding: `ID · severity · evidence · what · why · fix`. High = token/PII recoverable without a jailbreak (plaintext plist, broad Keychain accessibility, backup-included secret); Medium = needs jailbreak/physical access; Low = hardening (snapshot, keyboard cache). Note whether analysis was source or on-device, since some checks (keychain accessibility, snapshots) are only confirmable at runtime.
