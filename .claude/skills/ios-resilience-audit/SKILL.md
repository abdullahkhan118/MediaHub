---
name: ios-resilience-audit
description: Review iOS anti-reversing / anti-tampering defenses (OWASP MASVS-RESILIENCE) — jailbreak detection, anti-debugging, reverse-engineering-tool detection, emulator/simulator and virtual-device detection, obfuscation, device binding, and source/storage integrity checks. These are DEFENSE-IN-DEPTH for apps handling sensitive data/functionality; their absence is NOT a vulnerability (MASTG is explicit). Use only after the baseline MASVS controls are reviewed, for apps that need tamper resistance (payment, auth, DRM). Invoke with a path or "all".
---

# iOS resilience audit (MASVS-RESILIENCE)

**Read this framing first.** Per OWASP MASTG: the lack of any of these measures does **not** cause a vulnerability — they increase resilience against reverse engineering and client-side tampering. None is 100% effective; an attacker with a jailbroken device and Frida will eventually bypass client-side checks. So:

- Never report a missing resilience control as a vulnerability. Report it as **optional hardening**, and only for apps whose risk model justifies it (payment, auth, DRM, high-value accounts).
- These are a complement to, never a replacement for, the baseline controls (STORAGE/CRYPTO/NETWORK/PLATFORM/AUTH/CODE). If a baseline control is weak, fix that first.
- Combine measures; single, well-known checks are trivially bypassed. Commercial RASP combines many, backend-verified.

Each item: **what it raises the cost of / how to assess / note**.

## 1. Jailbreak detection

**Raises cost of:** running the app on a device where sandbox/code-signing protections are off, easing dynamic analysis and secret extraction.
**Assess:** look for checks of jailbreak artifacts — presence of `/Applications/Cydia.app`, `/private/var/lib/apt`, `fork()` succeeding, writing outside the sandbox, suspicious dylibs (`_dyld_image_count`/`_dyld_get_image_name`), URL scheme `cydia://`. `grep -rnE 'cydia|/private/var|jailbr|canOpenURL|fork\(\)|dyld_image'`.
**Note:** easily bypassed (objection `ios jailbreak disable`, Frida). Value is in combining several checks and reporting status to the backend. Don't let detection hard-crash in a way that harms legitimate users.

## 2. Anti-debugging

**Raises cost of:** attaching a debugger to inspect/modify runtime.
**Assess:** `ptrace(PT_DENY_ATTACH)`, `sysctl` checks for `P_TRACED`, `getppid` checks. `grep -rnE 'PT_DENY_ATTACH|ptrace|P_TRACED|sysctl'`.
**Note:** bypassable by patching or early Frida hooks; pairs with `get-task-allow = false` (that's the real baseline — see `ios-code-build-audit` §1).

## 3. Reverse-engineering tool detection

**Raises cost of:** Frida/cycript/debugserver instrumentation.
**Assess:** checks for Frida ports/named pipes, suspicious loaded libraries, `DYLD_INSERT_LIBRARIES`. `grep -rnE 'frida|cycript|DYLD_INSERT|dylib' <src>`.
**Note:** cat-and-mouse; undocumented/varied checks resist longer than public ones.

## 4. Emulator / simulator / virtual-device detection

**Raises cost of:** scaled analysis on simulators/Corellium.
**Assess:** simulator env checks (`SIMULATOR_DEVICE_NAME`, `TARGET_OS_SIMULATOR`), hardware sanity checks.
**Note:** store apps don't run on the Simulator (ARM vs x86), but Corellium runs real binaries — detect separately (MASTG-KNOW-0135/0136).

## 5. Obfuscation

**Raises cost of:** static analysis / understanding the binary.
**Assess:** are sensitive routines (crypto, detection logic, key handling) obfuscated, strings encrypted? Rich symbols + readable strings = none.
**Note:** raises effort, not a guarantee; most useful on the detection logic itself so it's harder to find and patch.

## 6. Device binding

**Raises cost of:** lifting credentials/session to another device.
**Assess:** is the session/token bound to a device identity (Keychain `ThisDeviceOnly` item, `identifierForVendor`, DeviceCheck/App Attest)? `grep -rnE 'identifierForVendor|DeviceCheck|DCDevice|AppAttest|attestKey'`.
**Note:** **App Attest / DeviceCheck** is the strongest, backend-verified option — a hardware-backed assertion that the request comes from a genuine, unmodified app on a real device. Recommend it for high-value flows; it mitigates (not eliminates) fraud.

## 7. Integrity checks

**Raises cost of:** patching the binary or tampering with stored data.
**Assess:** does the app verify its own code signature/hash at runtime, and detect modification of integrity-sensitive storage?
**Note:** client-side integrity is bypassable; most valuable when the result is reported to and acted on by the backend.

## How to report

A short **hardening** section, separate from findings, only when the app's risk warrants it: list which measures are present/absent, and recommend a *combined*, backend-verified approach (App Attest + layered detection reporting status server-side) for sensitive flows. Explicitly state that absence of these is not a vulnerability and that baseline MASVS controls take priority. Do not assign vulnerability severities here.
