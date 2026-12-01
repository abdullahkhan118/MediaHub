---
name: android-security-audit
description: Top-level Android app security audit that organizes findings around six root-cause practices — (1) authenticating callers by package name instead of signing certificate, (2) enforcing access in code instead of at the manifest layer, (3) weakening defensive defaults globally, (4) exposing WebView↔native bridges with no origin boundary, (5) security decisions that fail open, (6) trusting custom-scheme deep links for sensitive flows — plus insecure storage/secrets. Delegates detection to the android-exported-surface-audit, android-webview-network-audit, android-auth-redirect-audit, and android-storage-secrets-audit skills, then maps every finding back to the practice that caused it. Works on source and JADX-decompiled APKs. Use for a full security pass, a pre-release review, or to produce a practices-level writeup for a team. Invoke with a path or "all".
---

# Android security audit (practice-oriented)

Security findings cluster around a handful of broken engineering practices. Fixing the practice retires a whole class of findings, which is more persuasive to a team than a flat bug list. This skill drives the four detection skills and maps what they find back to the six practices below, each with **why it is an issue** so a reviewer can justify the fix.

## How to run it

1. Run each detection skill over the target and collect raw findings:
   - `android-exported-surface-audit` → practices 1, 2, 6
   - `android-webview-network-audit` → practices 3, 4
   - `android-auth-redirect-audit` → practice 5 (and 6 for redirects)
   - `android-storage-secrets-audit` → the storage/secrets/crypto/logging class
2. For each finding, read the actual class before calling it a vulnerability. Decompiled code is strong evidence, not ground truth: JADX can mangle control flow, and you cannot see server-side mitigations. Label anything unread "surface only — handler not audited."
3. Group findings under the practice that caused them. Report the practice once, then list its instances.
4. To make a finding stay fixed, turn it into an automated check with `android-security-regression-poc` — a gate that asserts the safe state and fails on regression (CI static gates + nightly device gates).

## The six practices — what, why it's an issue, how to detect

### 1. Authenticating a caller by package name, not signing certificate

**What:** an exported provider/service compares `getCallingPackage()` to an allowlist of names.

**Why it's an issue:** `getCallingPackage()` is reliable about *which package name* the caller declares, but a package name is not exclusive to the real developer. An attacker ships their own app with `applicationId` set to an allowlisted name (package-name squatting). It installs on any device where that sibling app is absent (sideload, third-party store, OEM preload — none of which enforce Play's name-uniqueness, and the package name is invisible to the user so there is nothing to notice). The name check then passes for an app the attacker built. Only the signing certificate is unforgeable. **Impact:** leak of whatever the component serves (device identifiers, tokens) to untrusted apps, defeating cross-app trust and fraud signals.

**Detect:** `android-exported-surface-audit` §2a. Fix: `signature`/`knownSigner` permission, or `hasSigningCertificate`.

### 2. Enforcing access in code instead of at the manifest layer

**What:** `exported="true"` with no `android:permission`; the only gate is an `if` inside `query()`/`onStartCommand`.

**Why it's an issue:** the OS applies a permission *before* your process is even invoked; a code gate runs after the attacker already reached your code, so it is open-by-default and one refactor, early-return, or exception away from a bypass. It also can't be reasoned about from the manifest, so reviewers and tools miss it. **Impact:** the component is reachable by every app on the device, and the safety of sensitive data rests on a single code path.

**Detect:** `android-exported-surface-audit` §1–2. Fix: explicit `exported`, permission when export is genuinely needed, CI lint that fails on `exported="true"` without a permission on first-party components.

### 3. Weakening a defensive default globally to solve a local problem

**What:** `cleartextTrafficPermitted="true"` / `usesCleartextTraffic="true"` app-wide; `MIXED_CONTENT_ALWAYS_ALLOW` on many WebViews; `setAllowFileAccess(true)` (sometimes set `false` then `true`).

**Why it's an issue:** one legacy HTTP host or one screen's need removes a protection from *every* request and *every* WebView, including login and payment. Cleartext lets an on-path attacker read and rewrite traffic; mixed content lets an HTTP sub-resource inject script into an HTTPS page; file access widens what any other bug can reach. The blast radius is the whole app, not the one case that needed it. A setting applied twice (last wins) silently re-opens the hole with no visible intent. **Impact:** network attackers can tamper with traffic and inject into trusted pages.

**Detect:** `android-webview-network-audit` §1–2. Fix: scope the exception with a per-`<domain-config>` override; one hardened WebView factory; ban raw `WebView` construction.

### 4. WebView↔native bridges with no origin boundary

**What:** `addJavascriptInterface(bridge, name)` with no check of which page/origin is calling.

**Why it's an issue:** the bridge is exposed to *every* frame and origin in that WebView, including iframes and scripts loaded over HTTP (see practice 3). Any injected or third-party script can call native capability — read/write app storage, set auth cookies, launch intents, drive native UI for phishing. The native side has no idea whether the caller is the real Coupang page or attacker script. **Impact:** a single injected script escalates from "page content" to native data and actions. Severity tracks the strongest bridge method (reading tokens or launching intents = high).

**Detect:** `android-webview-network-audit` §3. Fix: `WebViewCompat.addWebMessageListener` with an origin allowlist; per-method host checks; a classified inventory of every bridge method.

### 5. Security decisions that fail open

**What:** the error/timeout branch of a check performs the guarded action anyway (e.g. redirect-URI validation fails → redirect regardless).

**Why it's an issue:** an attacker who can *induce* the failure (block the endpoint, force a timeout) gets the "allow" outcome for free, so the control is only as strong as the network's reliability — i.e. not a control at all. It reads like ordinary error handling, so it survives review and recurs. **Impact:** bypass of the exact check that was meant to stop the attack (open redirect, auth bypass, permission bypass).

**Detect:** `android-auth-redirect-audit` §2a. Fix: error and timeout branches deny; add "fail closed" to the review checklist with the anti-pattern snippet.

### 6. Trusting custom-scheme deep links for sensitive flows

**What:** payment/auth activities exported on a custom scheme (`coupang://`), parsing parameters straight from the link.

**Why it's an issue:** a custom scheme has no ownership — any app can register it and any app or web page can send one, with attacker-chosen parameters. Verified `https` App Links (`autoVerify`) are bound to a domain the app proves it owns; custom schemes are not. Handlers that load a link's `url` into a WebView, forward an `Intent` from extras, or trust an order/amount from the link are driven by the attacker. **Impact:** WebView URL injection, intent redirection into non-exported components, payment-parameter tampering, open redirect.

**Detect:** `android-exported-surface-audit` §2b + `android-auth-redirect-audit`. Fix: verified App Links for sensitive entry points; one validating deep-link router (host/path allowlist, https-only into WebViews, never forward extras' Intents, re-fetch order/amount from server).

### (+) Insecure storage, secrets, crypto, logging

Not one of the six practices but part of "all security issues."
**Why it's an issue:** secrets in the APK are extractable by anyone with the file; plaintext tokens/PII in `SharedPreferences` are readable on rooted/backup-exposed devices; weak crypto (ECB, hardcoded keys/IVs) is breakable; PII in logs leaks to any app reading logcat on old devices and to crash/analytics pipelines. **Detect:** `android-storage-secrets-audit`.

## Severity calibration (so findings land)

- **High:** verified in code AND reachable by an untrusted party AND the payoff is sensitive (tokens, payment, auth bypass, data read/write). Example: a fail-open auth redirect carrying a code.
- **Medium:** verified, but needs a precondition (sideload, absent sibling, on-path network) or the payoff is a tracking identifier. Example: package-name-trust provider.
- **Low / hardening:** verified fact with limited standalone impact, or defense-in-depth. Example: `allowFileAccess` double-set.
- **Surface only:** exported/reachable but the handler was not read. Say so explicitly; do not call it a vulnerability.

Never inflate. For a mature app with a security team, a tight, defensible list (each with a file:line and an honest severity) is more credible and more actionable than a long one.

## Report format

Per practice: one heading, the "why it's an issue" sentence, then each instance as:
`<ID> — title · Severity · Evidence (file:line) · Root cause · Why it matters · How to fix`.
End with the two process fixes that prevent recurrence: a CI lint gate (practices 1, 2) and two hardened factories (WebView + TrustedCaller) plus review-checklist items (practices 4, 5). State the decompiled-code caveat once at the top.
