---
name: android-webview-network-audit
description: Audit Android WebView and network-transport security — cleartext traffic (usesCleartextTraffic, network_security_config), MIXED_CONTENT_ALWAYS_ALLOW, file/content access flags (including settings set twice where the later call wins), addJavascriptInterface bridges reachable from any origin and what they expose, onReceivedSslError handlers that proceed, user-CA trust, and evaluateJavascript callback injection. Works on source and JADX-decompiled code. Use on changes touching WebView, networking config, or JS bridges, or for a full sweep.
---

# Android WebView + network audit

The dangerous combination: **network injection** (cleartext or mixed content) + **powerful native bridge** (reachable from any frame). Rate each piece on its own, then rate the chain.

**Why this matters:** a WebView runs untrusted remote content inside your app's process. Two things keep it contained — transport integrity (the page and its sub-resources really come from you, unmodified) and a boundary between web content and native code. Weakening transport (cleartext/mixed content) lets an on-path attacker rewrite what loads; a bridge with no origin check lets whatever loaded call native capability. Break both and injected script reaches native data and actions. Each check below says what it costs you.

## Step 1 — Transport policy

```bash
grep -n 'usesCleartextTraffic\|networkSecurityConfig\|debuggable' app/src/commonMain/AndroidManifest.xml
cat app/src/commonMain/res/xml/$(grep -o 'networkSecurityConfig="@xml/[^"]*' app/src/commonMain/AndroidManifest.xml | sed 's/.*@xml\///').xml
```

| Finding | Severity |
|---|---|
| `<base-config cleartextTrafficPermitted="true">` or manifest `usesCleartextTraffic="true"` with no NSC override | High when WebViews or auth traffic exist |
| `<certificates src="user"/>` inside `base-config` (not `debug-overrides`) | High: any user-installed CA can MITM |
| `user` CAs only in `debug-overrides` | OK if release isn't debuggable |
| No `<pin-set>` on auth/payment domains | Note (defence in depth) |
| Custom `TrustManager` with empty `checkServerTrusted`, or `HostnameVerifier` returning true | Critical |

```bash
grep -rn 'checkServerTrusted\|ALLOW_ALL_HOSTNAME_VERIFIER\|HostnameVerifier' <src> | grep -v '^.*/\(okhttp3\|com/google\)/'
```

## Step 2 — WebView settings

```bash
grep -rn 'setMixedContentMode(0)\|MIXED_CONTENT_ALWAYS_ALLOW' <src>
grep -rn 'setAllowFileAccess(true)\|setAllowContentAccess(true)\|setAllowFileAccessFromFileURLs(true)\|setAllowUniversalAccessFromFileURLs(true)' <src>
grep -rn 'onReceivedSslError' -A8 <src> | grep -n 'proceed()'
grep -rn 'setWebContentsDebuggingEnabled(true)' <src>
```

**Look for a setting applied twice.** For every file that sets a flag, check whether a later call overrides it:
```bash
for f in $(grep -rl 'setAllowFileAccess' <src>); do
  n=$(grep -c 'setAllowFileAccess' "$f"); [ "$n" -gt 1 ] && { echo "== $f"; grep -n 'setAllowFileAccess' "$f"; }
done
```
The last call wins. `false … true` means file access is ON.

| Setting | Severity |
|---|---|
| `MIXED_CONTENT_ALWAYS_ALLOW` in a WebView with bridges, or on login/payment pages | High |
| `onReceivedSslError` → `proceed()` | Critical |
| `allowUniversalAccessFromFileURLs(true)` | Critical |
| `allowFileAccess(true)` on payment/auth WebViews | Medium-High |
| `setWebContentsDebuggingEnabled(true)` not gated by `BuildConfig.DEBUG` | Medium |

## Step 3 — JS bridges

```bash
grep -rn 'addJavascriptInterface' <src>
```

For each bridge:
1. **Origin gate?** Is the call wrapped in a check of the loaded URL/host, or done through `WebViewCompat.addWebMessageListener(..., allowedOrigins)`? `addJavascriptInterface` alone exposes the bridge to every origin and every iframe. Checking `webView.getUrl()` only at load time isn't enough, because navigation and iframes bypass it.
2. **Capability inventory.** List every `@JavascriptInterface` method:
   ```bash
   grep -n -A2 '@JavascriptInterface' <BridgeClass>.kotlin | grep 'public'
   ```
   Classify each method: **read** (tokens, user data, prefs, device IDs), **write** (prefs, cookies, signatures), **navigate/launch** (start activities, open URLs, intents), **UI** (dialogs, toasts, bottom sheets — phishing), **system** (clipboard, settings, files).
3. **Callback injection.** If a method takes a page-supplied `callbackName` and runs `evaluateJavascript(callbackName + "(" + value + ")")`, check that the name is validated against `^[A-Za-z_$][\w$.]*$` and the value is JSON-encoded.

Severity of the chain = transport weakness (Step 1/2) × strongest bridge capability. Cleartext/mixed content + a bridge that reads data or launches intents = **High**.

## PoC (authorized test device only)

Benign mitmproxy probe that only logs which bridges exist in the page:
```python
# mitmdump -s probe_bridges.py
from mitmproxy import http
NAMES = ["Bridge1", "Bridge2"]          # fill from Step 3
PROBE = (";(function(){var n=%r;console.log('[bridge-probe] '+location.origin+' '+"
         "n.filter(function(x){return typeof window[x]!=='undefined'}).join(','));})();" % NAMES).encode()
def response(flow: http.HTTPFlow):
    if flow.request.scheme == "http" and "javascript" in flow.response.headers.get("content-type", ""):
        flow.response.content += PROBE
```
Watch for it with `chrome://inspect` (debuggable build) or `adb logcat | grep bridge-probe`.

## Fixes to recommend

```xml
<base-config cleartextTrafficPermitted="false"/>
```
```kotlin
settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
settings.allowFileAccess = false
settings.allowContentAccess = false
WebViewCompat.addWebMessageListener(webView, "AppBridge", setOf("https://www.example.com")) { _, msg, origin, isMainFrame, reply ->
    if (isMainFrame) dispatch(msg.data, reply)
}
```
```kotlin
override fun onReceivedSslError(v: WebView, h: SslErrorHandler, e: SslError) { h.cancel() }
```

## Report format

Same as `android-exported-surface-audit`: ID, severity, evidence (file:line), root cause, attack scenario (attacker = on-path network / malicious page / injected iframe), PoC, fix. List the bridge methods as a table. Mark anything you haven't read as "not verified".
