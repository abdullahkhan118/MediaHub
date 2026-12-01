---
name: ios-platform-ipc-audit
description: Audit the iOS platform-interaction attack surface (OWASP MASVS-PLATFORM) — custom URL scheme handlers that trust parameters or lack source validation, universal links handling, WKWebView trust issues (allowsArbitraryLoads, JavaScript bridges via WKScriptMessageHandler / evaluateJavaScript, allowFileAccessFromFileURLs, loading untrusted/http content, open-redirect), deep-link routing into sensitive flows, pasteboard exposure, app extensions and app groups data sharing, and over-broad NS*UsageDescription permissions. Works on Swift/Obj-C source, Info.plist, and entitlements. Use when reviewing URL handling, WebViews, extensions, or IPC. Invoke with a path or "all".
---

# iOS platform / IPC audit (MASVS-PLATFORM)

iOS has far less IPC than Android, so the surface is narrow and specific: URL schemes, universal links, WebViews, extensions, pasteboard, app groups. Each check: **what / why / detect / fix**.

## 1. Custom URL scheme handlers

**What:** a registered scheme (`myapp://`) handled in `application(_:open:options:)` / `scene(_:openURLContexts:)` that reads parameters and acts on them.

**Why it's an issue:** any app can register the same scheme and any app or web page can invoke yours with attacker-chosen parameters. The source is not authenticated (`sourceApplication` is unreliable/absent on modern iOS). So every value is untrusted input at an entry point. If it drives navigation, auth, payment, or a WebView URL, the attacker drives it. Scheme hijacking (another app claiming your scheme) can also intercept inbound links.

**Detect:**
```bash
plutil -p <App>/Info.plist | grep -A6 CFBundleURLSchemes
grep -rnE 'application\(_:open:|openURLContexts|open url|URLComponents|queryItems' <src>
```
Follow each `queryItems`/host/path into sinks (WebView load, `startFlow`, token handling).
**Fix:** treat all params as untrusted; allowlist hosts/paths/actions; never perform a security-sensitive action from a scheme alone; prefer **universal links** (domain-verified) for sensitive entry points.

## 2. Universal links handling

**What:** `NSUserActivity` / `continue userActivity` handling of `https` universal links.

**Why it's an issue:** universal links are bound to a domain you own (via `apple-app-site-association`), so they're stronger than custom schemes — but the handler still receives attacker-crafted URLs (a malicious page can link to any path on your domain). Parameters remain untrusted.

**Detect:** `grep -rnE 'continue userActivity|NSUserActivityTypeBrowsingWeb|webpageURL' <src>`; check `apple-app-site-association` scope.
**Fix:** validate path/params as in §1; prefer universal links over schemes but don't treat the URL contents as trusted.

## 3. WKWebView trust

**What:** a `WKWebView` loading remote content with weak settings or exposed bridges.

**Why it's an issue:** a WebView runs remote content in your app. Risks: loading `http`/mixed content (tampering), `allowFileAccessFromFileURLs`/`allowUniversalAccessFromFileURLs` (local-file read from web origin), a `WKScriptMessageHandler` bridge callable by any loaded page (native capability exposed to injected/third-party script), and `evaluateJavaScript` with page-derived input (script injection). `UIWebView` (deprecated) is worse and should be gone.

**Detect:**
```bash
grep -rnE 'WKWebView|UIWebView|WKUserContentController|add\(.*name:|scriptMessageHandler|evaluateJavaScript|loadHTMLString|allowFileAccess|allowsArbitraryLoads|WKWebpagePreferences' <src>
```
Inventory every `userContentController.add(_, name:)` handler and classify what it does (reads data / launches / navigates).
**Fix:** HTTPS only (no mixed content); don't enable file/universal access; gate message handlers by the frame's origin (`message.frameInfo.securityOrigin` / `WKContentWorld`), load trusted origins only; never build JS from untrusted input; remove `UIWebView`.

## 4. Deep-link routing into sensitive flows

**What:** a central router that maps inbound URLs (scheme or universal) to screens including payment/auth, and forwards parameters or embedded URLs.

**Why it's an issue:** same classes as Android's deep-link routing — URL injection into a WebView, open redirect via a `url`/`returnUrl` param, or triggering a privileged action directly.
**Detect:** trace the router from §1/§2 entry points; grep `return`/`redirect`/`url` query params loaded into WebViews.
**Fix:** one validating router: host/path allowlist, only https into WebViews, re-fetch transaction data from the server, never auto-execute an action from a link.

## 5. Pasteboard

**What:** writing secrets (OTP, card, token) to the general `UIPasteboard`, or reading it broadly.
**Why it's an issue:** the general pasteboard is system-wide and historically cross-device; any app reads it.
**Detect:** `grep -rnE 'UIPasteboard.general' <src>`
**Fix:** avoid secrets on the pasteboard; use `.localOnly`/`expirationDate`; clear after use.

## 6. App extensions & app groups

**What:** data shared with share/action/today extensions via an **app group** container or shared Keychain access group.

**Why it's an issue:** the shared container and shared Keychain group are readable by every target in the group; a weaker extension (or a leaked group) widens exposure of anything placed there. Extensions also have their own entitlements and URL handling.
**Detect:**
```bash
codesign -d --entitlements :- <App.app> 2>/dev/null | grep -iE 'application-groups|keychain-access-groups'
grep -rnE 'containerURL\(forSecurityApplicationGroupIdentifier|group\.' <src>
```
**Fix:** put only what must be shared in the group; apply Data Protection to shared files; scope the Keychain access group tightly.

## 7. Over-broad permission usage strings

**What:** `NS*UsageDescription` keys for capabilities the app doesn't need (contacts, location-always, microphone, photos).
**Why it's an issue:** each is an access path to sensitive user data; unused ones enlarge the TCC attack surface and are a privacy/review risk.
**Detect:** `plutil -p <App>/Info.plist | grep UsageDescription`
**Fix:** request only what's used; prefer least-privilege variants (when-in-use vs always, limited photo access).

## Report

Per finding: `ID · severity · evidence · what · why · fix`. High = WebView bridge reachable by remote/injected script, or a URL scheme that drives auth/payment/WebView without validation. Medium = universal-link param trust, app-group over-sharing. Note that `sourceApplication` can't authenticate the caller on modern iOS — don't recommend relying on it.
