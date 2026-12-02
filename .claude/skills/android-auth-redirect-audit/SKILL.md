---
name: android-auth-redirect-audit
description: Audit OAuth/SSO and "sign in with this app" flows in Android apps — redirect-URI validation that fails open on network errors, client-side-only redirect checks (prefix/https-only), missing PKCE/state, exported SSO hub activities that hand tokens to callers without verifying the caller's signing certificate, getCallingActivity null when not started for result, and return_url/next open redirects. Works on source and JADX-decompiled code. Use when reviewing login/SSO/OAuth code or exported auth activities.
---

# Android auth / SSO redirect audit

**Why auth flows need their own pass:** these flows hand out codes and tokens, so a logic slip here is account access, not a data leak. Two mistakes dominate. A check that **fails open** (redirects/proceeds when validation errors) is bypassable by anyone who can force the error, so it's not really a control. And a redirect target that is only checked client-side, or a caller that is identified by name instead of signing key, lets an attacker receive what should have gone to the legitimate app. Each check below notes the concrete payoff (open redirect, token leak, bypass).

## Step 1 — Find the flows

```bash
# Exported auth entry points
grep -n -B2 -A12 'exported="true"' app/src/commonMain/AndroidManifest.xml | grep -i -B4 -A8 'sso\|oauth\|auth\|login\|signin'
# Parameter names the hub reads (needed for PoCs)
grep -rhn 'getQueryParameter("\|getStringExtra("' <auth-src> | sed 's/^ *//' | sort -u
# Redirect / validation code
grep -rn -i 'redirect\(uri\|url\)\|return_url\|validness\|validate.*redirect' <auth-src>
```

## Step 2 — Patterns to check

### 2a. Fail-open validation (most commonly missed)

Find every async validation (Rx `subscribe(onSuccess, onError)`, coroutine `try/catch`, `Result.onFailure`, Retrofit `onFailure`) whose **error branch still performs the guarded action**:

```bash
grep -rn -A12 'subscribe(' <auth-src> | grep -B6 -i 'Redirect\|loadUrl\|startActivity\|setResult'
grep -rn -A8 'catch\s*(.*Throwable\|catch\s*(.*Exception\|onFailure' <auth-src> | grep -i 'redirect\|navigate\|loadUrl'
```
Vulnerable shape:
```java
validate(uri).subscribe(
    ok  -> decide(ok),
    err -> emit(new Redirect(uri))     // ← fails OPEN
);
```
The attacker forces the error with an on-path block, a timeout, or a flaky network. Severity: Medium if the redirect carries only error/state; **High** if it carries a code or token.

### 2b. Client-side-only checks

- `startsWith("https://")`, `contains("example.com")`, `endsWith(".example.com")` → bypassable (`https://example.com.attacker.tld`, `https://attacker.tld/?example.com`).
- Confirm the server compares `redirect_uri` **exactly** to the client's registered list, on both the code-issue and error paths.

### 2c. Caller identity for "sign in with" hubs

- `getCallingActivity()` / `getCallingPackage()` are non-null **only** with `startActivityForResult`. A plain `startActivity` gives null. Does the flow stop on null?
- Is the caller's **signing certificate** checked (locally or sent to the server and compared against the registered `client_id`)? Package name alone isn't enough.
- Is a token or code returned via `setResult` to a caller that wasn't verified?

### 2d. Protocol hygiene

- `state` generated and checked; PKCE `code_challenge` required (S256) for every client.
- Tokens never placed in a URL fragment or query that gets logged; no tokens in `Log.*`.
- AppAuth `RedirectUriReceiverActivity` scheme is unique, and the redirect isn't a generic custom scheme another app could claim (prefer App Links).

## Step 3 — PoC templates (authorized test device only)

```bash
# Launch the hub with an attacker-controlled redirect
adb shell am start -W -a android.intent.action.VIEW \
  -d '<sso-scheme>://<host>?clientId=TEST&redirectUri=https%3A%2F%2Fexample.org%2Fcb&state=poc'

# Launch without a caller identity (not for-result)
adb shell am start -a <custom.AUTH_ACTION> -n <pkg>/<HubActivity>
```
```python
# mitmdump -s fail_validation.py — force the validation call to error
from mitmproxy import http
def request(flow: http.HTTPFlow):
    p = flow.request.path.lower()
    if "redirect" in p and "valid" in p:
        flow.kill()
```
Vulnerable: the browser or app navigates to `example.org`. Fixed: the flow closes with an error.

## Fixes

```kotlin
validate(uri).subscribe({ handle(it) }, { emit(Close) })   // fail CLOSED
```
- Exact-match registered redirect URIs on the server; PKCE mandatory.
- Verify the caller's signing cert (`hasSigningCertificate`) before returning anything via `setResult`; reject a null caller.
- Prefer verified App Links over custom schemes for redirects.

## Report format

ID, severity, evidence (file:line), root cause (quote the success/error branches), attack scenario, PoC, fix. If the server side wasn't tested, mark it explicitly ("server behaviour not verified").
