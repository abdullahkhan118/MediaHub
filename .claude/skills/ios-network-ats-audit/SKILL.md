---
name: ios-network-ats-audit
description: Audit iOS network security (OWASP MASVS-NETWORK) — App Transport Security exceptions in Info.plist (NSAllowsArbitraryLoads, NSExceptionAllowsInsecureHTTPLoads, lowered TLS/forward-secrecy), missing or broken TLS certificate/public-key pinning, server-trust evaluation that accepts any cert (URLSession delegate calling completionHandler with the server trust unconditionally), cleartext HTTP endpoints, and insecure third-party networking config. Works on Swift/Obj-C source, Info.plist, and runtime (mitmproxy). Use on changes touching networking, ATS, or pinning, or for a full sweep. Invoke with a path or "all".
---

# iOS network audit (MASVS-NETWORK)

Mobile traffic rides untrusted networks, so transport integrity is the control. Each check: **what / why / detect / fix**.

## 1. App Transport Security exceptions

**What:** ATS weakened in `Info.plist` — `NSAllowsArbitraryLoads = true`, per-domain `NSExceptionAllowsInsecureHTTPLoads`, `NSExceptionMinimumTLSVersion` below 1.2, or `NSExceptionRequiresForwardSecrecy = false`.

**Why it's an issue:** ATS enforces HTTPS + modern TLS by default. A blanket `NSAllowsArbitraryLoads` disables that for *every* connection, allowing cleartext and weak TLS app-wide — an on-path attacker can read and rewrite traffic. Even scoped exceptions silently drop protection for the named domain, often a forgotten dev/legacy host that ships to production.

**Detect:**
```bash
plutil -p <App>/Info.plist | grep -iA12 'NSAppTransportSecurity'
grep -rnA12 'NSAppTransportSecurity' <src> Info.plist
```
Flag `NSAllowsArbitraryLoads`, `...InWebContent`, `...ForMedia` set true, and any insecure per-domain exception.
**Fix:** remove blanket exceptions. If one legacy host needs HTTP, scope a single `NSExceptionDomains` entry and track it for removal; keep TLS 1.2+ and forward secrecy everywhere else.

## 2. No certificate / public-key pinning

**What:** auth, payment, or token traffic relies only on the system CA store, with no pinning.

**Why it's an issue:** without pinning, any CA the device trusts (including a user- or MDM-installed CA, or a mis-issued cert) can terminate TLS, letting an attacker with such a cert intercept traffic. Pinning binds the app to your server's key/cert so a rogue-but-valid cert is rejected. (On iOS, user-installed CAs are *not* trusted by ATS by default for app connections — but enterprise MDM profiles and some configs still are, so pinning remains the backstop for high-value traffic.)

**Detect:**
```bash
grep -rnE 'URLSession.*delegate|urlSession\(_:didReceive|SecTrustEvaluate|serverTrust|pinn|TrustKit|evaluateServerTrust' <src>
```
Absence of any pinning around sensitive endpoints is the finding.
**Fix:** pin the server's public key (SPKI) with backup pins and a rotation plan — via `URLSession`'s `didReceive challenge` doing `SecTrustEvaluateWithError` + SPKI comparison, or a vetted lib (TrustKit). Pin leaf or intermediate key, not a single cert that expires.

## 3. Server-trust evaluation accepts anything

**What:** a `URLSessionDelegate` that calls `completionHandler(.useCredential, URLCredential(trust: serverTrust))` without evaluating, or returns `.performDefaultHandling` after short-circuiting, or (older) `continueWithoutCredentialForAuthenticationChallenge` patterns that ignore the result.

**Why it's an issue:** this disables certificate validation entirely — the app accepts *any* certificate, including an attacker's self-signed one. It's the iOS equivalent of Android's "trust-all TrustManager," and often added to make a proxy work in dev, then shipped. Complete MITM exposure.

**Detect:**
```bash
grep -rnA8 'didReceive challenge' <src> | grep -nE 'URLCredential\(trust:|\.useCredential'
grep -rn 'allowsAnyHTTPSCertificate\|setAllowsAnyHTTPSCertificate\|kCFStreamSSLValidatesCertificateChain' <src>
```
Check whether `SecTrustEvaluateWithError` is actually called and its result gates the credential.
**Fix:** evaluate with `SecTrustEvaluateWithError`; only provide the credential on success; never accept trust unconditionally. Guard any proxy/dev bypass behind `#if DEBUG`.

## 4. Cleartext endpoints

**What:** `http://` URLs in code or config for API/resource calls.

**Why it's an issue:** cleartext is readable and modifiable on the wire; combined with an ATS exception it actually transmits.
**Detect:** `grep -rnE 'http://[^"]+' <src> | grep -v 'http://localhost\|schemas\|w3.org\|example'`
**Fix:** HTTPS everywhere; remove the ATS exception that permits the holdout.

## 5. Dynamic confirmation

Run the app through mitmproxy on a test device:
- **Pass:** without the proxy CA trusted, sensitive calls fail (pinning/ATS holding). With a user-installed CA, pinned calls still fail.
- **Fail:** traffic is visible after trusting the proxy CA on endpoints that should be pinned, or any cleartext is observed.

## Report

Per finding: `ID · severity · evidence (Info.plist key / file:line) · what · why · fix`. High = MITM feasible on sensitive traffic (arbitrary-loads, trust-all delegate, no pinning on auth/payment). Medium = scoped exception on a non-sensitive host. Note whether pinning absence is acceptable for the data involved — it's defense-in-depth, strongest for auth/payment.
