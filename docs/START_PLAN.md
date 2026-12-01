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

| Day | Topic | Mockup screens touched | Guide |
|---|---|---|---|
| 1 | Environment, git, how KMP reaches iOS, Xcode and SwiftUI basics | — | [day-01](days/day-01-setup-and-kmp-basics.md) |
| 2 | Modules and the `Shared` umbrella framework | — | [day-02](days/day-02-modules-and-umbrella-framework.md) |
| 3 | Domain model, use cases, and the first shared ViewModel | — | [day-03](days/day-03-domain-model-and-shared-viewmodel.md) |
| 4 | Bridging Kotlin Flow into SwiftUI | Library (bare list) | written on Day 4 |
| 5 | Koin DI, and Swift implementing a Kotlin interface | Dashboard storage card | written on Day 5 |
| 6 | Design system and the five-tab app shell | Tab bar, placeholders | written on Day 6 |
| 7 | Library and Dashboard screens with fake data | Home, Media Library | written on Day 7 |
| 8 | Persistence: Room KMP and Multiplatform Settings | Home, Media Library | written on Day 8 |
| 9 | Secure storage and PIN: Keystore vs Keychain | Authentication (PIN) | written on Day 9 |
| 10 | Biometrics, auto-lock, Settings, and sign-out | Authentication, Settings | written on Day 10 |

**Moved out of Phase 0 to fit 10 days:** the Android AccountManager account type. You already know Android well, so it has the least learning value per hour. Treat it as a stretch goal, or do it at the start of Phase 1.

---

## Reading the UI mockup

| Screen | Phase | Notes |
|---|---|---|
| Authentication (fingerprint / PIN) | 0 (Days 9–10) | Two states: biometric prompt and PIN pad |
| Settings | 0 (Day 10) | Account, Security, Storage, Notifications, Location Privacy, About |
| Home / Library Dashboard | 0 (Days 7–8) | Stats cards, quick actions, recent media |
| Media Library | 0 (Days 7–8) | Filter chips (All/Photos/Videos/Audio/Files) and a grid |
| Download Manager | 1–2 | Active / Queue / Completed tabs; HLS "Parsing playlist…" state |
| Media Detail | 1, 3 | Metadata, location with accuracy (±5 m), source, actions |
| Capture | 3 | Photo / Video / Audio modes |
| Location Map | 3 | Your own media on a map |
| Nearby Devices | 4 | QR pairing, transports (Wi-Fi LAN online, BLE optional) |
| Transfer Progress | 4 | Android ↔ iPhone, progress, speed, cancel |

**App shell:** five bottom tabs: Library, Downloads, Capture, Nearby, Settings. **Design language:** teal primary color, white rounded cards, pill chips, and a dark teal gradient on the lock screens.

---

## Day 1: Environment and how KMP reaches iOS

**Goal:** a working toolchain, a git history, and a clear mental model of how Kotlin code ends up callable from Swift.

**Reading:** [READING_LIST.md → Day 1](READING_LIST.md#day-1-environment-and-how-kmp-reaches-ios)

**Do**
- Put a JDK on your PATH permanently, `git init`, make the first commit, and run both apps.
- Take a tour of the Xcode project and of the KMP Gradle setup.
- Experiments: read the generated Objective-C header, make a function `internal` and watch it vanish, add a field to `Platform` and follow the `actual`s, and add a `sealed interface` and a `suspend fun` to see how they look in Swift.

**Done when:** both apps run, you have your first commit, and you can explain in your learning log how Kotlin reaches Swift.

**Cut if behind:** the `sealed` / `suspend` experiment (it comes back on Day 4).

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

## Day 4: Kotlin Flow in SwiftUI

**Goal:** a SwiftUI list that renders `LibraryViewModel.uiState` and updates when the state changes.

**Reading:** [READING_LIST.md → Day 4](READING_LIST.md#day-4-kotlin-flow-in-swiftui)

**Do**
- Try collecting the Flow from Swift *without* a bridge library first, so you understand the problem.
- Choose SKIE or KMP-NativeCoroutines. Check which supports Kotlin 2.4.21, and write down why you chose it.
- Decide who owns the ViewModel on iOS, and when it gets cleared.
- Build the same bare list on Android with `collectAsStateWithLifecycle`.

**Done when:** both platforms show the same list from the same ViewModel.

**Cut if behind:** the bridge-less attempt. Read about it instead of building it.

---

## Day 5: Koin, and Swift implementing Kotlin

**Goal:** Koin on both platforms, and your first Swift class that implements a Kotlin interface.

**Reading:** [READING_LIST.md → Day 5](READING_LIST.md#day-5-koin-and-swift-implementing-kotlin)

**Do**
- Koin modules for the domain and presentation layers, `koinViewModel()` on Android, and starting Koin from Swift.
- A `StorageInfoProvider` interface: a Kotlin implementation on Android (`StatFs`) and a Swift implementation on iOS (`FileManager`), injected into the Koin graph. It drives the "4.8 GB used" card.

**Done when:** the storage number is real on both platforms, and Koin's module verification passes.

**Cut if behind:** the comparison experiment (implementing the same interface in Kotlin/Native `iosMain`).

---

## Day 6: Design system and app shell

**Goal:** the five-tab shell from the mockup on both platforms.

**Reading:** [READING_LIST.md → Day 6](READING_LIST.md#day-6-design-system-and-app-shell)

**Do**
- Design tokens (colors, typography, radii, spacing), implemented as a Compose `MaterialTheme` and a SwiftUI theme.
- Tab bar and placeholder screens: Navigation Compose / `NavigationBar` on Android, `TabView` + `NavigationStack` on iOS.
- Reusable components: stat card, quick-action tile, filter chip, and media thumbnail with a duration badge.

**Done when:** every tab works on both platforms, and the shell looks close to the mockup.

**Cut if behind:** dark mode and pixel-perfect styling.

---

## Day 7: Library and Dashboard screens

**Goal:** the Home dashboard and the Media Library grid, on both platforms, using fake data from Day 3.

**Reading:** [READING_LIST.md → Day 7](READING_LIST.md#day-7-library-and-dashboard-screens)

**Do:** `LazyVerticalGrid` vs `LazyVGrid`, filter chips wired to `LibraryUiEvent`, recent media, and empty and loading states. Load images with Coil 3 on Android and `AsyncImage` on iOS.

**Done when:** the filter chips behave the same on both platforms through the shared logic.

**Cut if behind:** the dashboard's quick-action tiles (Add URL, Capture and Transfer have no features behind them yet).

---

## Day 8: Persistence

**Goal:** move `DefaultMediaRepository` from in-memory to Room, and add Multiplatform Settings.

**Reading:** [READING_LIST.md → Day 8](READING_LIST.md#day-8-persistence)

**Do**
- In `shared:data` (created on Day 3): entities, DAOs, `DefaultMediaRepository` backed by the DAO, a database builder per platform, and the first-launch seed (reuse `SeedMedia`).
- Check the current status of Room KMP for the version the plan names (Room 3) before starting.
- Rule: structured data goes in Room, preferences in Settings, and secrets never in either.

**Test ideas (OpenCode):** DAO insert and read-back, filtering, and Flow emission on insert.

**Done when:** the library survives an app restart on both platforms.

**Cut if behind:** the migration experiment.

---

## Day 9: Secure storage and PIN

**Goal:** `shared:auth` plus a working PIN sign-up and unlock on both platforms.

**Reading:** [READING_LIST.md → Day 9](READING_LIST.md#day-9-secure-storage-and-pin)

**Do**
- Interfaces: `Account`, `AccountSession` (as a Flow), `AuthRepository`, `CredentialStore`, and `BiometricAuth` (Day 10).
- `CredentialStore` on Android: a Keystore key encrypting values in DataStore. Check the current guidance, because Jetpack security-crypto is deprecated.
- `CredentialStore` on iOS, **in Swift**: Keychain with `kSecAttrAccessibleWhenUnlockedThisDeviceOnly`, and clearing stale items on a fresh install.
- PIN sign-up and unlock screens. Store only a salted, slow hash or a derived key, never the PIN itself.

**Test ideas (OpenCode):** `AuthRepository` with a fake `CredentialStore`: sign-up, wrong PIN, lockout after N attempts.

**Done when:** a new user can create a PIN and unlock on both platforms, and the PIN survives a restart.

**Cut if behind:** the keychain access group for the future Share Extension. Note it as a to-do for Phase 1.

---

## Day 10: Biometrics, auto-lock, and Settings

**Goal:** finish Phase 0.

**Reading:** [READING_LIST.md → Day 10](READING_LIST.md#day-10-biometrics-auto-lock-and-settings)

**Do**
- Biometrics: `BiometricPrompt` and `LocalAuthentication`, with the PIN as fallback.
- Auto-lock when the app goes to the background: `ProcessLifecycleOwner` on Android, `scenePhase` on iOS.
- The Settings screen: account header, Security row, and sign-out that clears credentials.
- Run the `android-storage-secrets-audit` and `ios-storage-keychain-audit` skills on your auth code.

**Done when:** you meet the checklist below.

**Cut if behind:** Settings rows other than Account, Security and Sign out.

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
