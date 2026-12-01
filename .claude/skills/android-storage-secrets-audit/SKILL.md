---
name: android-storage-secrets-audit
description: Audit Android local storage, secrets, cryptography, logging, and backup for data-exposure issues — hardcoded API keys/tokens/passwords in code or composeResources, plaintext PII or auth tokens in SharedPreferences/files/SQLite, world-readable or exported storage, weak or misused crypto (ECB mode, hardcoded keys/IVs, MD5/SHA1 for integrity, static salts), PII written to logcat, and backup rules that export sensitive data (allowBackup, missing dataExtractionRules). Works on source and JADX-decompiled APKs. Use when reviewing storage/auth/crypto code, handling tokens or PII, or for a full data-exposure sweep. Invoke with a path or "all".
---

# Android storage / secrets / crypto / logging audit

Each check: **what**, **why it's an issue**, **detect**, **fix**. Confirm a hit in the real file before reporting; a decompiled string constant is strong evidence but read its use.

## 1. Hardcoded secrets

**What:** API keys, tokens, passwords, signing material, or endpoints embedded in code or `res/values`.

**Why it's an issue:** anything shipped in the APK is extractable by anyone who has the file — `unzip` + `strings` + `grep`, no device needed. A secret in the binary is public. A key that authorizes server actions (not just identifies a client) lets an attacker impersonate the app. Even "client" keys (Maps, Facebook, Kakao) must be scoped server-side (package + signing cert) or they can be reused on the attacker's own traffic and run up your quota/bill.

**Detect:**
```bash
grep -rniE '(api[_-]?key|secret|password|passwd|token|bearer|private[_-]?key|aws_|client_secret)\s*[=:"]' <src> res/values | grep -v -i 'test\|example\|placeholder'
grep -rniE 'AIza[0-9A-Za-z_-]{35}|AKIA[0-9A-Z]{16}|sk_live_|-----BEGIN' <src> res/values
```
**Fix:** move true secrets server-side (the app calls an endpoint; the server holds the key). For unavoidable client keys, restrict them in the provider console by package + signing SHA-1 and by API. Never rely on obfuscation alone.

## 2. Plaintext PII / tokens in local storage

**What:** auth tokens, session IDs, card/user data written to `SharedPreferences`, plain files, or SQLite in cleartext.

**Why it's an issue:** app-private storage is only "private" against a non-root, non-backup adversary. On rooted devices, via `adb backup` (if `allowBackup`), through device-to-device transfer, or via a storage bug, cleartext tokens and PII are directly readable and replayable (session hijack, identity theft). Tokens especially — a stolen long-lived token is account access.

**Detect:**
```bash
grep -rn 'getSharedPreferences\|SharedPreferences\|edit().put' <src> | grep -i 'token\|session\|password\|card\|ssn\|pii\|secret'
grep -rn 'openFileOutput\|FileOutputStream\|SQLiteDatabase' <src> | grep -i 'token\|user\|card'
```
**Fix:** `EncryptedSharedPreferences` / Jetpack Security, or the Android Keystore for keys; SQLCipher for databases. Keep auth tokens short-lived and server-revocable. Don't store what you can re-fetch.

## 3. World-readable / exported storage

**What:** `MODE_WORLD_READABLE/WRITEABLE`, files on shared external storage, or a `FileProvider` with over-broad `<paths>`.

**Why it's an issue:** world-readable modes (deprecated but still compile) expose files to every app. External storage is readable by any app with storage permission and survives uninstall. An over-broad FileProvider path (e.g. `root-path` `/`) lets a grant-holder reach far more than intended, and combined with a path-traversal bug in the authority, arbitrary app files. **Impact:** other apps read your cached PII, tokens, or logs.

**Detect:**
```bash
grep -rn 'MODE_WORLD_READABLE\|MODE_WORLD_WRITEABLE\|getExternalStorage\|getExternalFilesDir' <src>
cat res/xml/*path*.xml   # look for root-path or broad external-path
```
**Fix:** internal storage with `MODE_PRIVATE`; narrow FileProvider paths; no sensitive data on external storage.

## 4. Weak or misused cryptography

**What:** `AES/ECB`, hardcoded keys or IVs, static/empty salts, `MD5`/`SHA-1` for integrity or password hashing, `Cipher.getInstance("AES")` (defaults to ECB), `Random` for key/IV material.

**Why it's an issue:** ECB leaks plaintext structure (identical blocks → identical ciphertext). A hardcoded key or IV means every install shares it, so one extraction breaks all users. MD5/SHA-1 are collision-broken. `java.util.Random` is predictable, so "random" keys/IVs/tokens are guessable. **Impact:** encryption that can be reversed or forged, giving a false sense of protection.

**Detect:**
```bash
grep -rnE 'AES/ECB|DES|"AES"|getInstance\("AES"\)|MD5|SHA-?1|SecretKeySpec\(' <src>
grep -rn 'IvParameterSpec(' <src> | grep -i 'byte\[\]\|"'   # literal/hardcoded IV
grep -rn 'new Random(\|Math.random' <src>
```
**Fix:** `AES/GCM/NoPadding` with keys from Android Keystore, a fresh random IV per message from `SecureRandom`, SHA-256+ for integrity, Argon2/bcrypt/scrypt (or server-side) for passwords.

## 5. PII in logs

**What:** tokens, user data, full requests/responses logged via `Log.*`, `printStackTrace`, or a networking logger at `BODY` level in release.

**Why it's an issue:** on Android < 4.1 any app could read logcat; today logs still reach crash reporters and analytics, persist in bug reports, and are visible over `adb` and on rooted devices. A token or PII in a log line is a token or PII leaked to every one of those sinks. **Impact:** credential/PII leakage through an unexpected channel.

**Detect:**
```bash
grep -rnE 'Log\.(d|v|i|w|e)\(' <src> | grep -i 'token\|password\|card\|email\|phone\|session\|authorization'
grep -rn 'HttpLoggingInterceptor' <src> | grep -i 'BODY'
grep -rn 'printStackTrace' <src>
```
**Fix:** strip or redact PII before logging; gate verbose/body logging behind `BuildConfig.DEBUG`; route caught exceptions to a crash reporter as non-fatals without the sensitive payload.

## 6. Backup exposes sensitive data

**What:** `allowBackup` not set (defaults true), or no `dataExtractionRules`/`fullBackupContent` excluding token/PII files.

**Why it's an issue:** with backup enabled, `adb backup` (no root) and cloud/device-transfer can pull app-private data off the device, including any plaintext tokens or PII from checks 1–2. **Impact:** offline extraction of sensitive storage without rooting the device.

**Detect:**
```bash
grep -n 'allowBackup\|dataExtractionRules\|fullBackupContent' AndroidManifest.xml
```
**Fix:** `allowBackup="false"` for apps holding sensitive data, or `dataExtractionRules` (API 31+) / `fullBackupContent` that exclude credential and PII stores.

## Report format

Per finding: `ID · severity · evidence (file:line) · what · why it's an issue · fix`. Severity: token/credential/PII exposure reachable without root = High; needs root/backup = Medium; hardening = Low. Note the decompiled-code caveat and that server-side scoping of client keys can't be seen from the APK.
