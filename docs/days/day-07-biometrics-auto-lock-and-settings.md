# Day 7: Biometrics, Auto-lock, Settings and Sign-out (Android)

**Goal for today:** Phase 0 complete **on Android**:
- biometric unlock with the PIN as fallback (`BiometricAuth` port),
- auto-lock after the app has been in the background,
- a real Settings screen: account header, Security (biometrics toggle, auto-lock timeout), sign-out,
- a security audit of the auth code.

By the end of the day you should understand:
1. the difference between a biometric check that returns `true` and one that **releases a key** (and why only the second is security),
2. where the auto-lock *decision* lives (shared) vs where the lifecycle *signal* comes from (platform),
3. what sign-out must clear, and what it may keep.

**Timebox:** one day. iOS (Face ID, `scenePhase`) is Days 9–10.

| Block | Time | What |
|---|---|---|
| 1 | 45 min | Read the 📖 items |
| 2 | 2.5 h | `BiometricAuth` port + Android implementation, wired into unlock |
| 3 | 1.5 h | Auto-lock: shared policy + `ProcessLifecycleOwner` |
| 4 | 1.5 h | Settings screen + sign-out |
| 5 | 1.5 h | Audit, tests, learning log, commit + `day-7` tag |

---

## 1. Versions (checked 2026-12-01)

| Library | Coordinates | Version | Notes |
|---|---|---|---|
| Biometric | `androidx.biometric:biometric` | 1.1.0 (stable) | 1.4.0-rc01 exists; decide stable vs RC and note why |
| Lifecycle process | `androidx.lifecycle:lifecycle-process` | 2.11.1 | `ProcessLifecycleOwner`; `androidApp` only |

---

## 2. Biometrics

### On Android (you know the API; maybe not the security part)

`BiometricPrompt` + `PromptInfo` (`BIOMETRIC_STRONG`, negative button "Use PIN"). Two ways to use it:

| | Event-bound | Crypto-bound (suggested) |
|---|---|---|
| How | `authenticate(promptInfo)` → `onAuthenticationSucceeded` | `authenticate(promptInfo, CryptoObject(cipher))` with a Keystore key created with `setUserAuthenticationRequired(true)` |
| What success means | "the OS said OK" — a boolean | The OS **unlocked a key**; you can now decrypt the secret that opens the account |
| Bypass with a hooked app | Easy (flip the boolean) | Hard: no key, no secret |

Crypto-bound fits Day 6's design: encrypt an "unlock secret" with a biometric-bound Keystore key when the user enables biometrics; unlocking = decrypting it. Also set `setInvalidatedByBiometricEnrollment(true)`: a newly enrolled fingerprint invalidates the key, so the user must re-enter the PIN.

### On iOS (the native way, Day 9)

`LocalAuthentication`: `LAContext().evaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, …)` is the **event-bound** version (a boolean). The **key-bound** version is a Keychain item with `SecAccessControl` `.biometryCurrentSet`: reading the item triggers Face ID, and success returns the secret. `.biometryCurrentSet` is the iOS twin of `setInvalidatedByBiometricEnrollment`. Face ID requires `NSFaceIDUsageDescription` in Info.plist.

### What KMP shares

```
domain: interface BiometricAuth { fun availability(): BiometricAvailability; suspend fun unlockSecret(): BiometricResult }
        sealed BiometricResult { Success(secret); Cancelled; Fallback; Error(reason) }
auth:   DefaultAuthRepository.unlockWithBiometrics() uses it; enabling/disabling lives in AuthRepository
```

**Android trap:** `BiometricPrompt` needs a `FragmentActivity`. `MainActivity` is a `ComponentActivity` today; switch it to `FragmentActivity` (or `AppCompatActivity`). The Android implementation needs the current Activity: hold it via a small `ActivityProvider` set in `onResume`/cleared in `onPause`, not in a Koin `single` that outlives it.

**iOS debt list:** "BiometricAuth — Swift, LocalAuthentication + Keychain access control (Day 9)".

---

## 3. Auto-lock

| Piece | Where | What |
|---|---|---|
| Policy | shared (`auth`) | `AutoLockPolicy(timeout)`: `onBackground(now)`, `onForeground(now)` → lock if `now - backgroundedAt >= timeout` |
| Timeout setting | Multiplatform Settings | "Immediately / 1 min / 5 min" |
| Signal (Android) | `androidApp` | `ProcessLifecycleOwner.get().lifecycle` → `ON_STOP` / `ON_START` → call the policy |
| Signal (iOS, Day 10) | Swift | `scenePhase` `.background` / `.active` |
| Clock | injected | `kotlin.time.Clock` so tests control time |

`ProcessLifecycleOwner` fires for the whole app (not per Activity), with a short delay so rotation doesn't count as backgrounding.

**App-switcher snapshot:** while locked or in the background, recents shows the last frame. `WindowManager.LayoutParams.FLAG_SECURE` hides it (and blocks screenshots). Decide whether to set it always, or only on sensitive screens; note why.

---

## 4. Settings and sign-out

- `SettingsViewModel` (from Day 4) gains: account (name), biometrics enabled + availability, auto-lock timeout, storage.
- Security row → a Security screen: biometrics toggle (enabling asks for the PIN first, then creates the biometric-bound key), auto-lock picker.
- **Sign-out** (with confirmation): clear `CredentialStore`, delete Keystore keys, reset auth Settings → `AuthState.NoAccount`. **Decide** whether the media library is deleted too (it's "your data", but sign-out on a shared device should not leave it readable). Write the decision down.

---

## 5. Audit

Run the `android-storage-secrets-audit` skill on `shared/auth` and `androidApp`. Fix or consciously accept each finding; record accepted ones in the learning log.

---

## 6. Android vs iOS: today's concepts

| Concern | Android | iOS | Shared |
|---|---|---|---|
| Biometric prompt | `BiometricPrompt` | `LAContext` | `BiometricAuth` port |
| Key released by biometrics | Keystore key, `setUserAuthenticationRequired` | Keychain item with `SecAccessControl` | — |
| New fingerprint/face invalidates | `setInvalidatedByBiometricEnrollment` | `.biometryCurrentSet` | — |
| App backgrounded | `ProcessLifecycleOwner` | `scenePhase` | `AutoLockPolicy` |
| Hide app-switcher snapshot | `FLAG_SECURE` | Overlay on `.inactive` | — |

---

## 7. Experiments

1. **Enroll a new fingerprint** (emulator: Settings → Security; `adb -e emu finger touch 1`). Does biometric unlock still work? It shouldn't, until the PIN is entered.
2. **Event-bound vs crypto-bound.** Temporarily use plain `authenticate(promptInfo)`. What would an attacker need to bypass each?
3. **Rotation vs background.** Rotate the phone with a 0-second timeout. Does it lock? Then press Home and return.
4. **Recents.** Toggle `FLAG_SECURE` and compare the app-switcher thumbnail.

---

## 8. Test ideas (write with OpenCode)

- `AutoLockPolicy` with a fake clock: background then foreground before/at/after the timeout; "Immediately" locks on any background.
- `DefaultAuthRepository.unlockWithBiometrics` with a fake `BiometricAuth`: success → Unlocked; cancel → stays Locked; fallback → PIN expected.
- Sign-out: credential store empty, state `NoAccount`, biometrics disabled.

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| `BiometricPrompt` crash: needs FragmentActivity | `MainActivity` is a `ComponentActivity` | Extend `FragmentActivity` |
| `KeyPermanentlyInvalidatedException` | Biometric enrollment changed | Expected: disable biometrics, ask for PIN, recreate key |
| Locks on every rotation | Listening to Activity lifecycle | `ProcessLifecycleOwner` |
| Leaked Activity | Activity captured by a Koin `single` | Provide it per call, clear on pause |
| Unlock state survives process death | Persisted "unlocked" flag | Keep it in memory only |

---

## Done when

- [ ] Biometric unlock (crypto-bound) works with PIN fallback, and a new enrollment forces the PIN
- [ ] The app locks after the chosen background timeout
- [ ] Settings shows account, security and storage; sign-out clears credentials
- [ ] The audit has no unexplained findings
- [ ] **Every Phase 0 checklist item is true on Android**; the iOS debt list is complete
- [ ] Shared tests pass on JVM and the iOS simulator; the framework links
- [ ] Committed and tagged `day-7`

**Cut if behind:** the timeout picker (fix it at "Immediately"), Settings rows other than Account, Security and Sign out.

## Reading

📖 Before you start
- [Show a biometric authentication dialog](https://developer.android.com/identity/sign-in/biometric-auth): including the CryptoObject section
- [ProcessLifecycleOwner](https://developer.android.com/reference/androidx/lifecycle/ProcessLifecycleOwner)

🔧 While building
- [Biometric release notes](https://developer.android.com/jetpack/androidx/releases/biometric): stable vs RC
- [Android Keystore system](https://developer.android.com/privacy-and-security/keystore): user-authentication-bound keys

🔭 Go deeper (iOS, Day 9–10): [LocalAuthentication](https://developer.apple.com/documentation/localauthentication), [Logging a user into your app with Face ID or Touch ID](https://developer.apple.com/documentation/localauthentication/logging-a-user-into-your-app-with-face-id-or-touch-id), [ScenePhase](https://developer.apple.com/documentation/swiftui/scenephase), and [OWASP MASVS](https://mas.owasp.org/MASVS/) (AUTH).

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
