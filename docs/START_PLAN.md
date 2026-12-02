# MediaHub: 10-Day Start Plan

Ten days from the wizard scaffold to the end of **Phase 0** (see the roadmap in [README.md](../README.md#8-roadmap)). Each day is at most one day of work. The plan is written for an **Android native engineer** learning **KMP** and **native iOS / SwiftUI**.

![KMP Media Hub UI showcase](images/ui-showcase.png)

## How this works

- **One day, one topic.** Each day gets a guide in [`docs/days/`](days/), written by Claude when you start that day. Each guide explains the topic three ways: how you'd do it on Android (what you already know), how it's done on iOS, and what is shared through KMP.
- **You write the code.** Claude explains, answers questions, and reviews. Say "review day N" to get a `kmp-code-review` pass.
- **You write tests with OpenCode.** Each day lists test ideas, and Claude can review the tests you write.
- **Timebox hard.** Each day has a **"Cut if behind"** list. If you're over time, drop those items and move on. Phase 1 matters more than polishing Phase 0.
- **Commit at the end of every day** (`git tag day-N` makes it easy to compare days later).
- **Read before you build.** Each day has a reading list in [READING_LIST.md](READING_LIST.md): 📖 read first, 🔧 reference while building, 🔭 optional depth. After each 📖 item, write three bullets in your learning log.
- **Keep a learning log** in `docs/learning-log.md`: a few lines per day on what surprised you. These notes become the articles in README §12.
- **Check library versions before adding a library.** Your Kotlin is 2.4.21, and KMP libraries often lag new Kotlin releases.


## The 10 days at a glance

> **Plan change (2026-12-02): Compose UI on both platforms for now, SwiftUI parked, hybrid later.** Every day's "Done when" now also means: the shared Compose UI compiles for iOS and runs on the iOS simulator. Days 8–10 below (SwiftUI shell, Flow bridge, Swift ports, SwiftUI lock flow) are **on hold**; their guides stay as reference for when the hybrid phase starts.

> **Plan change (2026-12-01): features first, SwiftUI last.** Days 1–3 are done, and the Android UI for every mockup screen already exists (built ahead of plan, with sample data where features are missing). Days 4–7 now build the **features** in shared Kotlin plus their Android parts. Days 8–10 are the **iOS block**: the Flow bridge, the SwiftUI app, and the Swift implementations of the shared interfaces. The iOS app keeps showing the wizard's `Greeting` until then.

| Day | Topic | Mockup screens touched | Guide |
|---|---|---|---|
| 1 | Environment, git, how KMP reaches iOS, Xcode and SwiftUI basics | — | [day-01](days/day-01-setup-and-kmp-basics.md) |
| 2 | Modules and the `Shared` umbrella framework | — | [day-02](days/day-02-modules-and-umbrella-framework.md) |
| 3 | Domain model, use cases, the first shared ViewModel (+ the Android UI, built ahead) | All (Android, sample data) | [day-03](days/day-03-domain-model-and-shared-viewmodel.md) |
| 4 | Koin DI and Navigation Compose (Android); real storage numbers | Home, Settings → Storage | [day-04](days/day-04-koin-and-navigation.md) |
| 5 | Persistence: Room KMP and Multiplatform Settings; delete media | Home, Media Library, Media Detail | [day-05](days/day-05-persistence.md) |
| 6 | Accounts, secure storage and PIN (Android Keystore) | Authentication (PIN) | [day-06](days/day-06-accounts-secure-storage-and-pin.md) |
| 7 | Biometrics, auto-lock, Settings, and sign-out (Android) | Authentication, Settings | [day-07](days/day-07-biometrics-auto-lock-and-settings.md) |
| 8 | **iOS 1:** Kotlin Flow in SwiftUI, Koin from Swift, the SwiftUI shell and Library | Tab bar, Home, Media Library | [day-08](days/day-08-flow-in-swiftui-and-ios-shell.md) |
| 9 | **iOS 2:** Swift implementing Kotlin interfaces (storage, Keychain, LocalAuthentication) | Authentication, Settings → Storage | [day-09](days/day-09-swift-implementing-kotlin.md) |
| 10 | **iOS 3:** lock flow, auto-lock, Settings in SwiftUI; Phase 0 parity | Authentication, Settings | [day-10](days/day-10-ios-lock-flow-and-settings.md) |

**Moved out of Phase 0 to fit 10 days:** the Android AccountManager account type. You already know Android well, so it has the least learning value per hour. Treat it as a stretch goal, or do it at the start of Phase 1.

### Rules while iOS is deferred (Days 4–7)

- **Shared code must keep compiling and passing tests for iOS every day.** "Done when" always includes `./gradlew :shared:domain:allTests :shared:data:allTests :shared:presentation:allTests` (JVM **and** iOS simulator) and `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64`. Skipping SwiftUI must not let JVM-only code leak into `commonMain`.
- **Every platform interface gets its iOS side later, not never.** When a day adds an interface with an Android implementation (`StorageInfoProvider`, `CredentialStore`, `BiometricAuth`, …), add a line to an **"iOS debt" list** at the end of `docs/learning-log.md`. Days 8–10 work through that list.
- **Kotlin/Native `iosMain` code is not SwiftUI.** Things like Room's iOS database builder are Kotlin, so they're written on the day the feature arrives; only Swift/SwiftUI waits.
- **The iOS block may need more than three days.** Learning SwiftUI is a stated goal of this project, so extend it rather than cut it.

---

## Reading the UI mockup

| Screen | Phase | Notes |
|---|---|---|
| Authentication (fingerprint / PIN) | 0 (Days 6–7 Android, 9–10 iOS) | Two states: biometric prompt and PIN pad |
| Settings | 0 (Day 7 Android, Day 10 iOS) | Account, Security, Storage, Notifications, Location Privacy, About |
| Home / Library Dashboard | 0 (Days 4–5 Android, Day 8 iOS) | Stats cards, quick actions, recent media |
| Media Library | 0 (Day 5 Android, Day 8 iOS) | Filter chips (All/Photos/Videos/Audio/Files) and a grid |
| Download Manager | 1–2 | Active / Queue / Completed tabs; HLS "Parsing playlist…" state |
| Media Detail | 1, 3 | Metadata, location with accuracy (±5 m), source, actions |
| Capture | 3 | Photo / Video / Audio modes |
| Location Map | 3 | Your own media on a map |
| Nearby Devices | 4 | QR pairing, transports (Wi-Fi LAN online, BLE optional) |
| Transfer Progress | 4 | Android ↔ iPhone, progress, speed, cancel |

**App shell:** five bottom tabs: Library, Downloads, Capture, Nearby, Settings. **Design language:** teal primary color, white rounded cards, pill chips, and a dark teal gradient on the lock screens.

**Android status (end of Day 3):** every screen above exists in Compose (`:shared:ui`). Library, Home and Detail show real data; the rest use clearly marked sample data, and the camera preview and maps are empty boxes until their phases.

---

## Day 1: Environment and how KMP reaches iOS

**Goal:** a working toolchain, a git history, and a clear mental model of how Kotlin code ends up callable from Swift.

**Reading:** [READING_LIST.md → Day 1](READING_LIST.md#day-1-environment-and-how-kmp-reaches-ios)

**Do**
- Put a JDK on your PATH permanently, `git init`, make the first commit, and run both apps.
- Take a tour of the Xcode project and of the KMP Gradle setup.
- Experiments: read the generated Objective-C header, make a function `internal` and watch it vanish, add a field to `Platform` and follow the `actual`s, and add a `sealed interface` and a `suspend fun` to see how they look in Swift.

**Done when:** both apps run, you have your first commit, and you can explain in your learning log how Kotlin reaches Swift.

**Cut if behind:** the `sealed` / `suspend` experiment (it comes back on Day 8).

---

## Day 2: Modules and the umbrella framework

**Goal:** the plan's layered modules, starting small, with iOS linking a single `Shared` framework.

**Reading:** [READING_LIST.md → Day 2](READING_LIST.md#day-2-modules-and-the-umbrella-framework)

**Decision (made 2026-12-01): Option A. iOS UI is SwiftUI only.** A thin `shared` umbrella module exports the shared modules as one `Shared` framework. `sharedUI` stays Android-only Compose.

**Where you start from:** Xcode links `SharedLogic` (build phase `:sharedLogic:embedAndSignAppleFrameworkForXcode`, `import SharedLogic` in Swift).

**Do**
1. Create `shared:domain` and `shared:presentation` only. Add `data`, `auth`, `hls` and `transfer` on the days that need them.
2. Create the `shared` umbrella module: iOS targets, a static framework named `Shared`, and `export(...)` of the modules Swift needs. Exported modules must be `api` dependencies.
3. Remove `sharedLogic`'s own framework. Fold its sample code into the new modules or delete it.
4. Point Xcode's "Compile Kotlin Framework" build phase at `:shared:embedAndSignAppleFrameworkForXcode`, and change the Swift import to `import Shared`.
5. Clean-build both apps.

**Done when:** both apps build, and Swift imports only `Shared`.

**Cut if behind:** convention plugins (`build-logic/`). Copy-paste the module build config for now.

---

## Day 3: Domain model and the first shared ViewModel

**Goal:** README §5 models in `shared:domain`, plus a `LibraryViewModel` in `shared:presentation` that exposes one `StateFlow<LibraryUiState>` and depends only on use cases, plus `shared:data` with `DefaultMediaRepository` (in memory, seeded). No fake repository in production code.

**Reading:** [READING_LIST.md → Day 3](READING_LIST.md#day-3-domain-model-and-the-first-shared-viewmodel)

**Do**
- Models: `MediaItem`, `MediaType`, `MediaSource`, `GeoInfo` / `Visibility`, and value-class IDs.
- `MediaRepository` interface, `GetLibraryUseCase`, and `GetLibraryStatsUseCase` (for the "128 items / 3 downloads / 4.8 GB" cards).
- `LibraryViewModel` with UI state for loading, empty, content and error, and events for filter-chip selection and search.

**Test ideas (OpenCode):** stats on an empty and a mixed library, filtering per chip, the default `Visibility`, and ViewModel state for each event.

**Done when:** tests pass on JVM and on the iOS simulator (`:allTests`).

**Cut if behind:** search. Keep the filter chips only.

---
---

## Day 4: Koin and Navigation Compose (Android)

**Goal:** replace the two hand-written stand-ins from Day 3, `AppGraph` (manual DI) and `AppNavigator` (manual back stacks), with Koin and Navigation Compose. Add the first platform interface.

**Reading:** [READING_LIST.md → Koin](READING_LIST.md#day-5-koin-and-swift-implementing-kotlin) and [→ app shell](READING_LIST.md#day-6-design-system-and-app-shell) (the Swift parts of those sections wait for Days 8–9).

**Do**
- Koin modules per layer (`data`, `domain`, `presentation`), started from `androidApp`; `koinViewModel()` in Compose. Delete `AppGraph.kt`.
- Navigation Compose with type-safe routes and a nested graph per tab. Detail routes carry a `MediaId`, not the whole item, and a `MediaDetailViewModel` loads it. Delete `AppNavigator`.
- `StorageInfoProvider` interface in shared code, Android implementation with `StatFs`. It drives "4.8 GB used of 64 GB" in Settings and on Home. Add the iOS side to the iOS debt list.
- Make the Home stat cards clickable (Items → Library, Downloads → Downloads, Used → Settings).

**Test ideas (OpenCode):** Koin module verification; `MediaDetailViewModel` loading an existing and a missing ID.

**Done when:** the app behaves as before with Koin and Navigation Compose, the storage numbers are real on Android, and shared tests pass on JVM and the iOS simulator.

**Cut if behind:** nested per-tab graphs (one flat graph is fine for now).

---

## Day 5: Persistence

**Goal:** move `DefaultMediaRepository` from in-memory to Room, add Multiplatform Settings, and make the library editable.

**Reading:** [READING_LIST.md → Persistence](READING_LIST.md#day-8-persistence)

**Do**
- In `shared:data`: entities, DAOs, `DefaultMediaRepository` backed by the DAO, a database builder per platform (the `iosMain` builder is Kotlin, so write it now), and the first-launch seed (reuse `SeedMedia`).
- Check the current status of Room KMP for the version the plan names (Room 3) before starting.
- `DeleteMediaUseCase` wired to Media Detail's Delete button; a dedicated "recent media" flow so Home no longer follows the grid's chip filter.
- Rule: structured data goes in Room, preferences in Settings, and secrets never in either.

**Test ideas (OpenCode):** DAO insert and read-back, filtering, Flow emission on insert and delete.

**Done when:** the library survives an app restart on Android, and the shared tests (including an in-memory Room test) pass on JVM and the iOS simulator.

**Cut if behind:** the migration experiment.

---

## Day 6: Accounts, secure storage and PIN (Android)

**Goal:** `shared:auth` plus a working PIN sign-up and unlock on Android.

**Reading:** [READING_LIST.md → Secure storage and PIN](READING_LIST.md#day-9-secure-storage-and-pin)

**Do**
- Interfaces: `Account`, `AccountSession` (as a Flow), `AuthRepository`, `CredentialStore`, and `BiometricAuth` (Day 7).
- `CredentialStore` on Android: a Keystore key encrypting values in DataStore. Check the current guidance, because Jetpack security-crypto is deprecated. The iOS Keychain implementation (in Swift) goes on the iOS debt list.
- PIN hashing in shared code: a salted, slow hash or a derived key, never the PIN itself. Check which KMP crypto library supports Kotlin 2.4.21.
- Replace the UI-only lock screen with the real flow: sign-up on first launch, unlock afterwards.

**Test ideas (OpenCode):** `AuthRepository` with a fake `CredentialStore`: sign-up, wrong PIN, lockout after N attempts.

**Done when:** a new user can create a PIN and unlock on Android, the PIN survives a restart, and shared tests pass on JVM and the iOS simulator.

**Cut if behind:** lockout timing; keep a simple attempt counter.

---

## Day 7: Biometrics, auto-lock, Settings, sign-out (Android)

**Goal:** finish the Phase 0 features on Android.

**Reading:** [READING_LIST.md → Biometrics, auto-lock and Settings](READING_LIST.md#day-10-biometrics-auto-lock-and-settings)

**Do**
- `BiometricAuth` with `BiometricPrompt`, with the PIN as fallback.
- Auto-lock when the app goes to the background (`ProcessLifecycleOwner`).
- Settings: account header, Security row, and sign-out that clears credentials.
- Run the `android-storage-secrets-audit` skill on your auth code.

**Done when:** every Phase 0 checklist item is true **on Android**, and the iOS debt list is complete.

**Cut if behind:** Settings rows other than Account, Security and Sign out.

---

## Day 8: iOS 1 — Flow in SwiftUI and the SwiftUI shell

**Goal:** the shared `LibraryViewModel` driving a SwiftUI app.

**Reading:** [READING_LIST.md → Kotlin Flow in SwiftUI](READING_LIST.md#day-4-kotlin-flow-in-swiftui) and [→ app shell](READING_LIST.md#day-6-design-system-and-app-shell)

**Do**
- Try collecting the Flow from Swift *without* a bridge library first, so you understand the problem. Then choose SKIE or KMP-NativeCoroutines (check Kotlin 2.4.21 support, write down why).
- Decide who owns the ViewModel on iOS, and when it gets cleared.
- Start Koin from Swift; the umbrella links `:shared:data` with `implementation` and no `export`.
- SwiftUI theme tokens, `TabView` + `NavigationStack`, and the Home and Library screens (`LazyVGrid`, chips wired to `LibraryUiEvent`).

**Done when:** both platforms show the same library from the same ViewModel, and the filter chips behave the same.

**Cut if behind:** the bridge-less attempt (read about it instead); the Home dashboard (Library first).

---

## Day 9: iOS 2 — Swift implementing Kotlin

**Goal:** work through the iOS debt list: Swift classes implementing the shared interfaces, injected into Koin.

**Reading:** [READING_LIST.md → Koin and Swift implementing Kotlin](READING_LIST.md#day-5-koin-and-swift-implementing-kotlin) and [→ Secure storage](READING_LIST.md#day-9-secure-storage-and-pin)

**Do**
- `StorageInfoProvider` with `FileManager`.
- `CredentialStore` with the Keychain (`kSecAttrAccessibleWhenUnlockedThisDeviceOnly`), clearing stale items on a fresh install.
- `BiometricAuth` with `LocalAuthentication`.
- Run the library on Room's iOS builder and check that it survives a restart.

**Done when:** every interface on the iOS debt list has a Swift implementation, and data survives a restart on iOS.

**Cut if behind:** the comparison experiment (implementing one interface in Kotlin/Native `iosMain` instead of Swift).

---

## Day 10: iOS 3 — Lock flow, auto-lock and Settings

**Goal:** finish Phase 0 on iOS.

**Reading:** [READING_LIST.md → Biometrics, auto-lock and Settings](READING_LIST.md#day-10-biometrics-auto-lock-and-settings)

**Do**
- PIN sign-up and unlock screens in SwiftUI, with Face ID / Touch ID and PIN fallback.
- Auto-lock with `scenePhase`.
- Settings in SwiftUI: account header, Security row, sign-out.
- Run the `ios-storage-keychain-audit` skill on your auth code.

**Done when:** you meet the checklist below on both platforms.

**Cut if behind:** the SwiftUI versions of the Phase 1+ screens (Downloads, Capture, Nearby…); they arrive with their features.

---

## Phase 0 done checklist

- [ ] A list screen backed by a shared ViewModel works on both platforms
- [ ] A new user can create a local account and unlock with a PIN and biometrics on both platforms
- [ ] The app locks again after being backgrounded
- [ ] Stored credentials survive a restart and are cleared on sign-out
- [ ] `kmp-code-review` on `all` reports no issues you haven't consciously accepted
- [ ] Tests pass on JVM and the iOS simulator
- [ ] One guide per day in `docs/days/`, and a learning log with notes from each day

## After the 10 days

Phase 1 (core downloader) is where the platforms diverge most: WorkManager plus a foreground service or user-initiated data transfer job on Android, and a background `URLSession` written in Swift on iOS. Plan it as another series of one-day steps, starting with the stretch goal you skipped (AccountManager) only if you have time.
