---
name: android-security-regression-poc
description: Build automatable proof-of-control checks that confirm each security finding stays fixed — regression gates, not attacks. For every issue class (exported providers trusting package name, providers/activities reachable with no permission, custom-scheme deep-link reachability, fail-open auth redirects, cleartext/mixed-content policy, WebView JS-bridge exposure, insecure storage/secrets) it gives a script that asserts the SAFE outcome and exits non-zero when the control breaks, wired for CI or a nightly run on a test device/emulator. Authorized self-testing only — your own build, your own device. Use to turn a security review into repeatable checks, or to add a security gate to CI. Invoke with a finding ID/class or "all".
---

# Android security regression PoCs (proof-of-control)

Write each check to **assert the secure state and fail on breach**, so it doubles as a regression test. A passing run means the control still holds; a non-zero exit means something reopened the hole.

**Scope and ethics:** run only against your own app, on a device or emulator you control, in dev/CI. These confirm *your* controls; they are not for other people's devices or accounts. Keep probes benign (detect reachability, read nothing you don't own, exfiltrate nothing).

## Two layers

1. **Static gates** — fast, no device, run on every PR. Parse the manifest/config/source and fail on a dangerous pattern. These catch most regressions at review time.
2. **Dynamic gates** — need a device/emulator with the app installed; run nightly or pre-release. These confirm the control behaves at runtime.

Put static gates in CI first; they're cheap and catch the common regressions (a newly exported component, cleartext flipped back on).

---

## Static gates (CI, no device)

### G1 — No first-party component exported without a permission (practices 1, 2, 6)

Asserts: every `com.coupang.*` activity/provider/service/receiver that is exported carries an `android:permission`/`readPermission`/`writePermission`, OR is on a reviewed allowlist.

```bash
#!/usr/bin/env bash
# gate_exported.sh <AndroidManifest.xml> <allowlist.txt>
python3 -I - "$1" "$2" <<'EOF'
import sys, xml.etree.ElementTree as ET
A='{http://schemas.android.com/apk/res/android}'
mani, allow = sys.argv[1], sys.argv[2]
allowed=set(l.strip() for l in open(allow)) if len(sys.argv)>2 and __import__('os').path.exists(allow) else set()
app=ET.parse(mani).getroot().find('application'); bad=[]
for c in app:
    if c.tag not in('activity','activity-alias','service','receiver','provider'): continue
    name=c.get(A+'name') or ''
    if not name.startswith('com.coupang'): continue          # first-party only
    e=c.get(A+'exported'); f=c.findall('intent-filter')
    exported = e=='true' or (e is None and f)
    perm=c.get(A+'permission') or c.get(A+'readPermission')
    if exported and not perm and name not in allowed:
        bad.append(name)
for b in bad: print("EXPORTED-NO-PERM", b)
sys.exit(1 if bad else 0)
EOF
```
Maintain `security/exported-allowlist.txt` with the components that legitimately must be open (e.g. the SSO hubs), each added via review. A new unexpected export fails the build. **Pass:** exit 0.

### G2 — Cleartext and mixed-content policy (practice 3)

```bash
#!/usr/bin/env bash
# gate_transport.sh  (run from app module root)
fail=0
grep -q 'usesCleartextTraffic="true"' src/commonMain/AndroidManifest.xml && { echo "cleartext ON in manifest"; fail=1; }
grep -q 'cleartextTrafficPermitted="true"' src/commonMain/res/xml/network_security_config.xml 2>/dev/null \
  && ! grep -q '<domain-config' src/commonMain/res/xml/network_security_config.xml \
  && { echo "base-config cleartext ON with no domain-config scoping"; fail=1; }
# mixed content must never be ALWAYS_ALLOW
if grep -rn 'setMixedContentMode(0)\|MIXED_CONTENT_ALWAYS_ALLOW' src/commonMain/kotlin >/dev/null; then
  echo "MIXED_CONTENT_ALWAYS_ALLOW present:"; grep -rn 'setMixedContentMode(0)\|MIXED_CONTENT_ALWAYS_ALLOW' src/commonMain/kotlin; fail=1
fi
exit $fail
```
**Pass:** cleartext off (or scoped to a `<domain-config>`), no `MIXED_CONTENT_ALWAYS_ALLOW`.

### G3 — WebView file access and SSL handlers (practices 3, 4)

```bash
# fail if any file sets allowFileAccess(true), or sets it twice (last-wins reopen)
for f in $(grep -rl 'setAllowFileAccess' src/commonMain/kotlin); do
  grep -q 'setAllowFileAccess(true)' "$f" && echo "allowFileAccess(true) in $f" && fail=1
done
# fail if any onReceivedSslError proceeds
grep -rn -A10 'onReceivedSslError' src/commonMain/kotlin | grep -q 'proceed()' && { echo "SSL error handler proceeds"; fail=1; }
```

### G4 — Bridge inventory is reviewed (practice 4)

Asserts the set of `addJavascriptInterface` names matches a checked-in snapshot, so a *new* bridge forces a review.
```bash
grep -rhoE 'addJavascriptInterface\([^,]+,\s*"[^"]+"' src/commonMain/kotlin | grep -oE '"[^"]+"$' | sort -u > /tmp/bridges.now
diff security/bridges.approved /tmp/bridges.now || { echo "JS bridge set changed — review origin gating"; exit 1; }
```

### G5 — No hardcoded secrets / PII logging (storage class)

```bash
grep -rniE 'AIza[0-9A-Za-z_-]{35}|AKIA[0-9A-Z]{16}|sk_live_|-----BEGIN|client_secret\s*=' src/commonMain \
  | grep -v -i 'test\|example' && { echo "possible hardcoded secret"; exit 1; }
grep -rnE 'Log\.(d|v|i)\(' src/commonMain/kotlin | grep -iE 'token|password|card|authorization' \
  && { echo "PII in log"; exit 1; }
```

---

## Dynamic gates (test device / emulator with the app installed)

Prereqs: `adb` connected to a device/emulator running the build under test. Some checks need a tiny helper APK; keep it in `security/poc-verifier/` and build it in CI with the emulator.

### D1 — Exported provider rejects an untrusted caller (practices 1, 2)

Asserts a non-sibling caller gets **nothing**. `adb shell` runs as the `shell` UID (package `com.android.shell`), which is not on any sibling allowlist, so a correct provider returns no rows.

```bash
#!/usr/bin/env bash
# assert_provider_denies.sh <authority>
out=$(adb shell content query --uri "content://$1/" 2>&1)
echo "$out"
# A denied query prints "No result found." or an empty set; a served one prints a Row.
if echo "$out" | grep -q 'Row:'; then echo "FAIL: provider served the shell UID ($1)"; exit 1; fi
echo "PASS: $1 denied untrusted caller"
```
Run for each sensitive authority (`com.coupang.mobile.deviceuuid.provider`, `com.coupang.mobile.offsite`). **This is the key regression check for F2/F7:** if someone widens the caller check or drops the permission, `shell` starts getting rows and the gate fails.

**Stronger version (package-name squatting):** build the verifier APK with `applicationId` set to an *absent* sibling name (`com.coupang.mobile.play`) and have it query the provider. A signature-protected provider returns null even though the name matches; a name-only provider serves it. This is the exact F2 condition.
```kotlin
// security/poc-verifier : asserts the provider does NOT serve a package-name squatter
val c = contentResolver.query(Uri.parse("content://com.coupang.mobile.deviceuuid.provider/"),
                              null, null, null, null)
val served = (c?.use { it.moveToFirst() } == true)
// Test asserts served == false; the app must verify signature, not name.
check(!served) { "REGRESSION: provider served a package-name squatter" }
```
Gate it as a `connectedAndroidTest` so CI fails on `served == true`.

### D2 — Sensitive activities are not launchable from outside (practices 2, 6)

Asserts a payment/auth activity cannot be started by an external, unprivileged caller. `adb shell am start` runs as `shell`; a properly non-exported or permission-protected activity refuses with a `SecurityException`/`Permission Denial`.
```bash
#!/usr/bin/env bash
# assert_activity_protected.sh <pkg>/<activity>
out=$(adb shell am start -n "$1" 2>&1)
echo "$out"
echo "$out" | grep -qi 'Permission Denial\|SecurityException\|not exported' \
  && { echo "PASS: $1 protected"; exit 0; }
echo "FAIL: $1 started by external caller"; exit 1
```
Use for components that *should* be internal. (Skip the ones intentionally exported; cover those with D3.)

### D3 — Deep-link handler validates its input (practice 6)

For an intentionally-exported `coupang://` handler, assert it does **not** load an off-domain URL. Point it at a local sentinel and check the WebView never navigates there.
```bash
# Launch with a hostile url param pointing at a host you control/observe
adb shell am start -a android.intent.action.VIEW \
  -d 'coupang://<host>/<path>?url=http%3A%2F%2F127.0.0.1%3A9999%2Fpoc'
# PASS if the app does NOT request 127.0.0.1:9999 (watch with: nc -lk 9999, or an on-device proxy).
# A request arriving = the handler loaded attacker-controlled URL → FAIL.
```
Automate the observation with a tiny listener and assert zero connections within N seconds.

### D4 — Auth redirect fails closed (practice 5)

Assert that when redirect validation can't complete, the app does **not** redirect. Drive the SSO hub with an unregistered `redirectUri` while blocking the validation endpoint, and assert the browser never opens it.
```bash
# 1) start a proxy that kills the validation call (mitmdump -s fail_validation.py)
# 2) launch the hub with an attacker redirect
adb shell am start -a android.intent.action.VIEW \
  -d 'coupangssov3://ssoauth?clientId=TEST&redirectUri=https%3A%2F%2F127.0.0.1%3A9999%2Fcb&state=poc'
# PASS: no connection to 127.0.0.1:9999 (flow closed). FAIL: it opens the redirect.
```
```python
# fail_validation.py
from mitmproxy import http
def request(flow: http.HTTPFlow):
    p = flow.request.path.lower()
    if "redirect" in p and "valid" in p:
        flow.kill()
```

### D5 — Runtime bridge-origin check holds (practice 4)

With a dev build and an on-device proxy, inject a benign probe into an HTTP response and assert the native bridge is **not** callable from that origin.
```python
# probe_bridges.py — asserts bridges are gated; logs origins that CAN reach them
from mitmproxy import http
NAMES=["CoupangApp","CoupangAppUtil","CoupangWebView"]
PROBE=(";(function(){var n=%r,f=n.filter(function(x){return typeof window[x]!=='undefined'});"
       "if(f.length)console.log('[REGRESSION] bridge reachable from '+location.origin+': '+f.join(','));})();"%NAMES).encode()
def response(flow):
    if flow.request.scheme=="http" and "javascript" in flow.response.headers.get("content-type",""):
        flow.response.content+=PROBE
```
`adb logcat | grep REGRESSION` must stay empty for non-allowlisted origins. Any line = a reachable bridge = FAIL.

---

## Wiring it up

- **CI (every PR):** run G1–G5. They need only the source tree. Fail the build on non-zero exit.
- **Nightly / pre-release (emulator job):** install the build, run D1–D2 as shell scripts and D1-strong/D3–D5 as `connectedAndroidTest` or scripted jobs with the proxy. Publish a pass/fail summary.
- **Snapshots to maintain under `security/`:** `exported-allowlist.txt`, `bridges.approved`. Changing either requires a reviewed PR — that review *is* the control.
- **Report:** one line per gate — `GATE · PASS/FAIL · what it asserts · evidence`. On FAIL, point to the exact file:line or component so the regression is actionable.

## How each gate maps to a practice

| Gate | Practice / class | Asserts |
|---|---|---|
| G1, D1, D2 | 1, 2 | exported first-party components are permission-gated; providers deny untrusted + squatting callers |
| G2, G3 | 3 | cleartext off/scoped; no mixed-content-always; no file access; SSL handlers cancel |
| G4, D5 | 4 | bridge set is reviewed; bridges unreachable from untrusted origins |
| D4 | 5 | auth/redirect checks fail closed |
| D3 | 6 | deep-link handlers reject off-domain URLs |
| G5 | storage/secrets | no hardcoded secrets; no PII in logs |

Keep every check asserting the **safe** outcome. That way the suite is a security regression net: green = controls hold, red = a specific control just broke, with the evidence attached.
