---
name: ios-local-auth-audit
description: Audit iOS local and biometric authentication (OWASP MASVS-AUTH) — Touch ID/Face ID via LocalAuthentication that only returns a boolean and can be bypassed (event-bound auth with no secret released), auth not backed by the Keychain/SecAccessControl or a remote endpoint, missing biometryCurrentSet (new fingerprints/faces silently accepted), LAContext reuse without re-evaluation, and local-only gates on sensitive actions. Works on Swift/Obj-C source and a jailbroken device (Frida/objection bypass). Use when reviewing biometric/PIN unlock, step-up auth, or session resumption. Invoke with a path, class, or "all".
---

# iOS local authentication audit (MASVS-AUTH)

Local auth "unlocks" the app or a feature against on-device credentials. The core rule: **local auth must gate the release of a secret (Keychain) or a remote check — never just a boolean**, because an attacker with the device controls the boolean. Each check: **what / why / detect / fix**.

## 1. Event-bound biometric auth (the boolean bypass)

**What:** `LAContext.evaluatePolicy(.deviceOwnerAuthenticationWithBiometrics) { success, _ in if success { unlock() } }` — the app proceeds on a returned `success` flag and nothing cryptographic is released.

**Why it's an issue:** `LocalAuthentication` returns only a boolean; no data flows from the auth. On a jailbroken device (or with Frida), the callback can be forced to `success = true`, or the branch patched, bypassing the gate entirely. The auth decorates the UI but protects nothing. (MASTG: "attackers can easily bypass local authentication if no data returns from the authentication process.")

**Detect:**
```bash
grep -rnE 'evaluatePolicy|deviceOwnerAuthentication|LAContext|LocalAuthentication' <src>
```
Flag any path where a `success` boolean alone unlocks data or a sensitive action.
**Fix:** bind auth to a **Keychain item** protected by `SecAccessControl` with `.biometryCurrentSet`/`.userPresence`, so the secret (token, key) is released by the Secure Enclave *only* on successful biometric — the app never sees a bypassable boolean. Use `Security.framework`/keychain access control, not `LocalAuthentication` alone (Apple: higher-level LA is convenience, keychain is the control).

## 2. Not backed by Keychain or remote endpoint

**What:** the "unlocked" state is a flag in memory/UserDefaults, and the protected feature works offline with no secret retrieval.

**Why it's an issue:** if nothing is encrypted-at-rest behind the auth and no server re-validates, the gate is purely client-side and removable. Session resumption especially must re-prove to the server.

**Detect:** check what actually changes on success — is a Keychain secret read, or a token sent to the server, or just a `isUnlocked = true`?
**Fix:** store the session/refresh token in the Keychain behind access control; require it to call the server; the server enforces the session.

## 3. Missing `.biometryCurrentSet`

**What:** `SecAccessControlCreateWithFlags(..., .biometryAny, ...)` or `.touchIDAny`.

**Why it's an issue:** `.biometryAny`/`...Any` keeps the item valid when a new fingerprint or face is **enrolled** after the fact. An attacker who can add their biometric (coerced unlock, lock-screen enrollment) then passes auth. `.biometryCurrentSet` invalidates the item when the enrolled set changes.

**Detect:** `grep -rnE 'SecAccessControlCreateWithFlags|biometryAny|biometryCurrentSet|touchIDAny|touchIDCurrentSet' <src>`
**Fix:** use `.biometryCurrentSet` for secrets that must not survive biometric enrollment changes.

## 4. LAContext reuse / stale evaluation

**What:** one `LAContext` reused across operations, or `evaluatedPolicyDomainState` not checked, so a single successful evaluation is treated as valid indefinitely.

**Why it's an issue:** reusing a context can let a later sensitive action ride a prior unlock without re-authenticating; not checking `domainState` misses biometric changes between uses.
**Detect:** `grep -rnE 'LAContext\(\)|evaluatedPolicyDomainState|invalidate\(\)|reuseDuration'` and look for a long-lived context.
**Fix:** fresh `LAContext` per sensitive operation (or a short `touchIDAuthenticationAllowableReuseDuration`); re-evaluate; compare `domainState` to detect enrollment changes.

## 5. Dynamic confirmation (jailbroken test device)

- objection `ios ui biometrics_bypass`, or a Frida hook on `evaluatePolicy`, should **fail** to unlock a correctly built app because the secret lives in the Keychain behind the Secure Enclave, not behind a boolean.
- If the bypass unlocks the feature, the gate is boolean-only → finding confirmed.

## Report

Per finding: `ID · severity · evidence · what · why · fix`. Severity framing: a boolean-only gate on genuinely sensitive data/actions is the main **High** here (though all local auth is defense-in-depth on a jailbroken device — state that). Missing `.biometryCurrentSet` is Medium. Always note that local auth cannot be the sole control; the server must enforce the session.
