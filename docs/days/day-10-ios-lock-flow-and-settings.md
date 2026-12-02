# Day 10: iOS 3 — Lock Flow, Auto-lock and Settings (Phase 0 done)

> **On hold (2026-12-02).** The project runs the shared Compose UI on iOS for now, and SwiftUI work is parked until the hybrid phase. Keep this guide as reference. Before using it, re-check versions and the iOS setup (`MainViewController`, umbrella wrappers).


**Goal for today:** finish Phase 0 on iOS: the sign-up / unlock flow in SwiftUI (PIN pad + Face ID), auto-lock with `scenePhase`, the Settings screen with sign-out, and a security audit. Then check the Phase 0 list on **both** platforms.

By the end of the day you should understand:
1. how SwiftUI switches whole app states (locked / unlocked) from one shared `StateFlow`,
2. `scenePhase` vs `ProcessLifecycleOwner`, and the app-switcher privacy problem on iOS,
3. how far "the same shared logic, two native UIs" got you, measured on real features.

**Timebox:** one day.

| Block | Time | What |
|---|---|---|
| 1 | 45 min | Read the 📖 items |
| 2 | 2.5 h | `AuthModel` + sign-up and unlock screens (PIN pad, Face ID) |
| 3 | 1 h | Auto-lock + privacy overlay |
| 4 | 1.5 h | Settings + Security + sign-out |
| 5 | 1.5 h | Audit, Phase 0 checklist on both platforms, learning log, commit + `day-10` tag |

---

## 1. The root switches on `AuthState`

```swift
struct RootView: View {
    @State private var auth = AuthModel()          // wraps the shared auth ViewModel (Day 8 pattern)
    var body: some View {
        Group {
            switch onEnum(of: auth.state) {         // SKIE: exhaustive over the sealed AuthState
            case .noAccount: SignUpView(model: auth)
            case .locked:    UnlockView(model: auth)
            case .unlocked:  MainTabView()
            }
        }
        .task { await auth.start() }
    }
}
```

Same shape as Compose's `App()` on Day 6: one `when`/`switch` above the tab shell. The **logic** (attempts, lockout, hashing, biometrics enabled) is all shared; Swift only draws.

### Screens

| Compose (Day 3 visuals, Day 6 logic) | SwiftUI |
|---|---|
| Teal vertical gradient background | `LinearGradient(colors: […], startPoint: .top, endPoint: .bottom).ignoresSafeArea()` |
| White rounded card | `.background(.white, in: RoundedRectangle(cornerRadius: 24))` |
| PIN dots | `HStack { ForEach(0..<4) { Circle().fill(i < count ? .teal : .clear).stroke(…) } }` |
| Keypad (3×4) | `Grid` with `GridRow`s of `Button`s |
| Canvas fingerprint | SF Symbol `faceid` / `touchid` (pick by `biometryType`) |
| Error text for wrong PIN / lockout | From `UnlockResult` (sealed → SKIE enum) |

Don't use `SecureField` for a 4-digit pad (it brings up the keyboard); a custom pad is standard for PIN UIs. **Do** use `SecureField` if you add a passphrase option.

---

## 2. Auto-lock and the app switcher

| | Android (Day 7) | iOS |
|---|---|---|
| Signal | `ProcessLifecycleOwner` ON_STOP / ON_START | `@Environment(\.scenePhase)`: `.background` / `.active` (`.inactive` in between) |
| Where | `androidApp` | The root `App` / `RootView` with `.onChange(of: scenePhase)` |
| Decision | Shared `AutoLockPolicy` | The same `AutoLockPolicy` |
| Hide content in recents | `FLAG_SECURE` | Overlay a cover view while `scenePhase != .active`: iOS snapshots the UI when entering background |

`.inactive` happens for Control Center, the app switcher, and incoming calls. Show the privacy cover on `.inactive`, but only *lock* on `.background`, or every swipe-down locks the app.

---

## 3. Settings and sign-out

- `SettingsView`: a `List` with sections (account header, Security, Storage, Notifications, Location Privacy, About) and `NavigationLink`s, the iOS-native version of the Compose rows.
- Security screen: `Toggle` for Face ID (enabling asks for the PIN, then creates the access-controlled Keychain item), a `Picker` for the auto-lock timeout.
- Sign-out: `.confirmationDialog`, then the shared sign-out (clears the Keychain through `CredentialStore`, the biometric item, auth settings) → `AuthState.noAccount` → the root shows sign-up.

---

## 4. Audit

Run the `ios-storage-keychain-audit` skill (and `ios-local-auth-audit` for Face ID) on `iosApp` and the umbrella's `iosMain`. Fix or consciously accept each finding; record accepted ones.

---

## 5. Phase 0, both platforms

Go through the checklist in [START_PLAN.md](../START_PLAN.md#phase-0-done-checklist) for Android **and** iOS. Then write the learning-log entry that matters most: **what did sharing actually save?** Count the Kotlin files used by both apps vs the per-platform files, and note where the shared design helped (rules written once) and where it fought you (Swift interop friction).

---

## 6. Experiments

1. **`.inactive` vs `.background`.** Log `scenePhase` changes while opening Control Center, the app switcher, and the Home screen.
2. **App-switcher snapshot.** Without the cover view, open the switcher while Library is showing. Then add the cover and compare.
3. **Same bug, both platforms.** Introduce a deliberate bug in `AutoLockPolicy` (e.g. `>` instead of `>=`). Do both apps show it? Fix it once. That's the shared-logic payoff in one minute.
4. **Face ID cancel.** Cancel the Face ID sheet: does the PIN pad take over cleanly?

---

## 7. Test ideas

- Shared logic is already tested. If any auth rule changed for iOS, add the test in `commonTest` so it runs on both.
- Optional: a UI test (XCUITest) that signs up, backgrounds the app, returns, and expects the unlock screen.

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| Locks on every Control Center swipe | Locking on `.inactive` | Lock on `.background`; only cover on `.inactive` |
| Sensitive screen visible in the app switcher | No cover before the snapshot | Cover view when `scenePhase != .active` |
| Root flickers between screens at launch | Initial state rendered before the first emission | Start from `vm.uiState.value` (a StateFlow always has one) |
| Face ID prompt appears twice | Triggered in both `onAppear` and `.task` | One trigger, in `.task` |
| Sign-out leaves a working Face ID item | Biometric item not deleted | Clear it in the shared sign-out via the port |

---

## Done when

- [ ] Sign-up, PIN unlock, Face ID unlock and lockout work on iOS
- [ ] The app locks after the background timeout on iOS, and the app switcher shows a cover
- [ ] Settings and sign-out work on iOS
- [ ] The audits have no unexplained findings
- [ ] **Every Phase 0 checklist item is true on both platforms**
- [ ] Learning log: "what did sharing save?"
- [ ] Committed and tagged `day-10`

**Cut if behind:** the SwiftUI versions of the Phase 1+ screens (Downloads, Capture, Nearby, Transfer, Map); they arrive with their features. Settings rows other than Account, Security and Sign out.

## Reading

📖 Before you start
- [ScenePhase](https://developer.apple.com/documentation/swiftui/scenephase)
- [Logging a user into your app with Face ID or Touch ID](https://developer.apple.com/documentation/localauthentication/logging-a-user-into-your-app-with-face-id-or-touch-id)

🔧 While building
- [SecureField](https://developer.apple.com/documentation/swiftui/securefield) (for a passphrase option)
- [Environment](https://developer.apple.com/documentation/swiftui/environment): reading `scenePhase`
- [NSFaceIDUsageDescription](https://developer.apple.com/documentation/bundleresources/information-property-list/nsfaceidusagedescription)
- [SKIE: Sealed classes](https://skie.touchlab.co/features/sealed): switching on `AuthState`

🔭 Go deeper: [OWASP MASVS](https://mas.owasp.org/MASVS/) (AUTH, STORAGE, PLATFORM) before Phase 1.

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
