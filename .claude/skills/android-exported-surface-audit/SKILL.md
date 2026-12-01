---
name: android-exported-surface-audit
description: Audit an Android app's exported attack surface — exported activities/providers/services/receivers without permissions, content providers that authenticate callers by package name instead of signing certificate, custom-scheme deep links into payment/auth flows, intent redirection, dead exported components, and caller-controlled values written to logs. Works on source projects and JADX-decompiled APKs. Use when reviewing AndroidManifest.xml, any ContentProvider, any deep-link handler, or before a release. Invoke with a manifest path, component name, or "all".
---

# Android exported-surface audit

Find components that other apps can reach, then prove or disprove that each one is safe. Report only what you verified in code. Mark the rest "surface only — handler not audited".

**Why this whole class matters:** an exported component is an entry point any app on the device can invoke, with inputs the attacker chooses. If the OS doesn't gate it with a permission, the only thing between a malicious app and your code is whatever check you wrote inside it — so a missing or weak check means direct, unauthenticated access to whatever that component does (data reads/writes, privileged actions, internal navigation).

## Step 1 — Enumerate the surface

Locate the manifest (source: `app/src/main/AndroidManifest.xml`; decompiled: same path, merged manifest). Run:

```bash
python3 -I - path/to/AndroidManifest.xml <<'EOF'
import sys, xml.etree.ElementTree as ET
A='{http://schemas.android.com/apk/res/android}'
r=ET.parse(sys.argv[1]).getroot(); app=r.find('application')
perms={p.get(A+'name'):p.get(A+'protectionLevel') for p in r.findall('permission')}
for c in app:
    if c.tag not in('activity','activity-alias','service','receiver','provider'): continue
    f=c.findall('intent-filter'); e=c.get(A+'exported')
    exported = e=='true' or (e is None and f)          # pre-S default
    if not exported: continue
    p=c.get(A+'permission') or c.get(A+'readPermission')
    lvl=perms.get(p,'external/unknown') if p else None
    acts=[a.get(A+'name') for i in f for a in i.findall('action')]
    data=sorted({(d.get(A+'scheme'),d.get(A+'host')) for i in f for d in i.findall('data') if d.get(A+'scheme')})
    flag = 'NOPERM' if not p else ('WEAK('+str(lvl)+')' if lvl not in('signature','signatureOrSystem','knownSigner') else 'ok')
    print(f"{flag:12} {c.tag:9} {c.get(A+'name')}  actions={acts[:3]} data={data[:4]}"
          + (f" authorities={c.get(A+'authorities')} grantUri={c.get(A+'grantUriPermissions')}" if c.tag=='provider' else ''))
EOF
```

Ignore library components that ship this way by design and are protected by a system permission: FCM receivers (`c2dm.permission.SEND`), `InstallReferrer`, `androidx.profileinstaller` (`DUMP`), WorkManager diagnostics (`DUMP`). Focus on the app's own packages.

## Step 2 — Check each component class

### 2a. Content providers (highest value)

For each exported provider with no signature permission, open the class and read `query/insert/update/delete/openFile/call`.

**Why providers are the highest value:** they often serve identifiers, tokens, or user data, and a weak caller check hands that data to any app. A package-name check in particular fails to package-name squatting (an attacker ships an app under an allowlisted name, which installs whenever that sibling app is absent — `getCallingPackage()` then truthfully reports the allowlisted name, because the attacker genuinely owns it). The name is the one field the attacker controls for free; only the signing certificate is unforgeable.

| Pattern | Verdict |
|---|---|
| No caller check at all | **Vulnerable**: any app reads/writes |
| `getCallingPackage()` compared to a hard-coded list, no certificate check | **Vulnerable — package-name trust.** An app installed under an allowlisted name that isn't on the device passes |
| `hasSigningCertificate` / signature compare, or `checkCallingPermission` on a signature perm | OK |
| `openFile` with a path built from `uri.getPath()`/`getLastPathSegment()` | Check path traversal (`..%2F`) and canonicalization |
| `selection` concatenated into raw SQL | SQL injection |
| Values from `uri.getQueryParameter(...)` stored or logged as the caller's identity | **Log/identity spoofing**: use `getCallingPackage()` instead |

DETECT:
```bash
grep -rln 'extends ContentProvider' <src> | xargs grep -L 'hasSigningCertificate\|checkCallingPermission\|enforceCallingPermission'
grep -rn 'getCallingPackage()' <src> | grep -v hasSigningCertificate
```

PoC template (test device only):
```bash
adb shell content query --uri content://<authority>/
```
```kotlin
// Test app: set applicationId to an allowlisted-but-absent package to prove package-name trust
contentResolver.query(Uri.parse("content://<authority>/"), null, null, null, null)?.use { c ->
    Log.i("PoC", "rows=${c.count}")
}
// Android 11+: <queries><provider android:authorities="<authority>"/></queries>
```

FIX: `android:readPermission`/`writePermission` with a `signature`-level permission, or `packageManager.hasSigningCertificate(pkg, sha256, CERT_INPUT_SHA256)`.

### 2b. Activities with deep links / custom actions

**Why custom-scheme deep links are dangerous:** a custom scheme (`myapp://`) has no ownership — any app or web page can send one, with parameters the attacker picks. So every value from the link is attacker-controlled input arriving at an exported entry point. If it flows into a WebView URL, an `Intent`, or a payment parameter, the attacker is driving that sink.

For each, open `onCreate`/`onNewIntent` and follow `getIntent().getData()`, `getQueryParameter`, `get*Extra` into sinks:

| Sink | Vulnerability | Look for |
|---|---|---|
| `WebView.loadUrl(x)` | WebView URL injection | Missing scheme+host allowlist on `x` |
| `startActivity(getParcelableExtra(...))` | Intent redirection to non-exported components | Any `Intent` taken from extras |
| `setResult(RESULT_OK, data)` with tokens | Token leak to the caller | No `getCallingActivity()` + signature check |
| Order/amount/merchant from the link | Payment tampering | Values not re-fetched from the server |
| `return_url`/`redirect`/`next` params | Open redirect | No allowlist |

Custom schemes (`myapp://`) have no ownership. Treat them as untrusted input from any app or web page. Verified App Links (`https` + `autoVerify="true"`) are stronger but still untrusted input.

DETECT:
```bash
grep -rn 'getParcelableExtra\|getParcelable(' <src> | grep -i intent
grep -rn 'getQueryParameter("\(url\|redirect\|return\|next\|target\|landing\)' -i <src>
```

PoC template:
```bash
adb shell am start -W -a android.intent.action.VIEW -d '<scheme>://<host>/<path>?url=https%3A%2F%2Fexample.org' -n <pkg>/<activity>
```

### 2c. Dead or unconstrained exported components

- An exported activity/service whose `onCreate` only calls `finish()`/`stopSelf()`: dead surface. It still wakes the process and runs Application init. → `exported="false"` or remove it.
- `<intent-filter>` with `VIEW` and **no** `<data>`: matches any explicit `VIEW`, so extras parsing is reachable. → constrain or unexport.
- `activity-alias` launcher icons are fine.

### 2d. Receivers and services

Exported receivers with no permission and custom actions: check that `onReceive` doesn't trust extras for privileged actions. Exported bound services: check `onBind` for caller checks.

## Step 3 — Report

For each finding:

```
### <ID> — <one-line title>
Severity: High | Medium | Low      Evidence: Manifest | Code (file:line)
Root cause: <the exact manifest attribute + code lines>
Attack scenario: <numbered steps, attacker capability stated (installed app / web page / network)>
PoC: <adb or minimal app code; harmless, proves reachability>
Fix: <manifest/code diff>
```

Rate a provider leaking a persistent identifier or token, or reachable payment/auth logic, as **High**. Rate a dead component as **Low**. Don't claim a handler is exploitable until you have read its code.
