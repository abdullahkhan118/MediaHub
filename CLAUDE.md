# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

MediaHub is a Kotlin Multiplatform project (Android + iOS) that started from the JetBrains KMP wizard. Package/namespace root: `com.horux.mediahub`.

**Current state (end of Day 3):** the layered shared modules exist (domain model, use cases, `LibraryViewModel`, in-memory `DefaultMediaRepository`). The **Android app has Compose UI for every mockup screen** (built ahead of plan): Library, Home and Media Detail show real repository data, and the other screens use clearly marked sample data. The camera preview and maps are empty placeholder boxes. The iOS app hosts the shared Compose UI through `MainViewController()` (see the 2026-12-02 decision below).

It is a **learning project**: the goal is to learn KMP, the latest Kotlin tooling, and native iOS with SwiftUI. The full product plan and roadmap (Phases 0–8, target module layout `shared:domain`/`data`/`auth`/`presentation`/`hls`/`transfer` (domain, data, presentation, ui and the `shared` umbrella exist so far; `:shared:di` arrives on Day 4), Compose on both platforms for now, SwiftUI parked; hybrid later) is in `README.md`. The step-by-step learning path to the end of Phase 0 is `docs/START_PLAN.md` (the user follows it step by step; the UI mockup is `docs/images/ui-showcase.png`).

**Plan order (re-planned 2026-12-01): features first, SwiftUI last.** Days 4–7 build features in shared Kotlin plus their Android parts (Koin + Navigation, Room 3 + Settings, auth/PIN, biometrics/auto-lock/Settings). Days 8–10 are the iOS block (Flow bridge, SwiftUI app, Swift implementations of the shared ports, lock flow). **SwiftUI is parked (2026-12-02):** don't push SwiftUI work until the user brings it back. Shared code must still pass its tests on the iOS simulator and the `Shared` framework must still link every day. Each new platform interface goes on the **"iOS debt" list** in `docs/learning-log.md`.

## Working agreement (learning mode)

- Don't write implementation code unless the user explicitly asks. Explain, guide, and review instead.
- When code is written, comment it to teach *why* (KMP/Kotlin/Swift concepts), not just what.
- Suggest small hands-on experiments the user can run to deepen understanding.
- The user is an **Android native engineer** learning KMP and native iOS. They're following a **10-day plan** (`docs/START_PLAN.md`), where each day is at most one day of work.
- **Guides for Days 1–10 already exist in `docs/days/`** (Days 4–10 were written ahead, on 2026-12-01). When the user starts a day, re-check that guide's library versions and links (they may have moved), and update it before they begin. If a new day is ever added, write `docs/days/day-NN-<topic>.md`. Explain how the topic is done on Android (brief, since it's familiar), how it's done on iOS (detailed: Swift, SwiftUI, Xcode, Apple APIs), and what KMP shares. Include mapping tables, a time-boxed schedule, experiments, test ideas for OpenCode, pitfalls, and a "Done when" checklist. Follow the format of `docs/days/day-01-setup-and-kmp-basics.md`. Each guide ends with a **Reading** section (📖 before you start / 🔧 while building / 🔭 go deeper) linking official docs. Keep it in sync with `docs/READING_LIST.md`, and **only add links you have checked resolve** (Apple doc pages can be checked through `https://developer.apple.com/tutorials/data/documentation/<path>.json`).
- **Never write tests.** The user writes tests with OpenCode. Claude may suggest test cases and review tests (see the `kmp-testing` skill).
- Project skills: `kmp-code-review` (report-only review against project guidelines, including Rule 20: sealed subtypes are nested inside their sealed type), `kmp-testing` (testing guide), and the `android-*` / `ios-*` security-audit skills. `.claude/skills/references/` holds general Android architecture/Compose/Gradle/testing reference docs (Now-in-Android style — translate Hilt/JUnit specifics to Koin/`kotlin.test`).

## Commands

- Gradle needs a JDK. A system JDK is required for Xcode builds (Zulu 21 via `brew install --cask zulu@21`; check with `/usr/libexec/java_home`). Xcode doesn't read the shell's `JAVA_HOME`.
- Build Android debug APK: `./gradlew :androidApp:assembleDebug`
- Android host (JVM) tests: `./gradlew :shared:domain:testAndroidHostTest :shared:data:testAndroidHostTest :shared:presentation:testAndroidHostTest :shared:ui:testAndroidHostTest`
- iOS simulator tests: `./gradlew :shared:domain:iosSimulatorArm64Test :shared:data:iosSimulatorArm64Test :shared:presentation:iosSimulatorArm64Test`
- All targets of one module: `./gradlew :shared:presentation:allTests`
- Daily "still works on iOS" check: `./gradlew :shared:domain:allTests :shared:data:allTests :shared:presentation:allTests :shared:ui:compileKotlinIosSimulatorArm64 :shared:linkDebugFrameworkIosSimulatorArm64`, then run `iosApp` on a simulator and click through the screens
- Single test: append `--tests "<fully.qualified.Class>"` (or `...Class.method`) to a test task, e.g. `./gradlew :shared:presentation:testAndroidHostTest --tests "com.horux.mediahub.SharedLogicCommonTest.example"`
- Build the iOS framework: `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64` → `shared/build/bin/iosSimulatorArm64/debugFramework/Shared.framework` (open `Headers/Shared.h` to see what Swift sees)
- iOS app: open `iosApp/` in Xcode and run. The Xcode build phase calls `./gradlew :shared:embedAndSignAppleFrameworkForXcode` (skipped if `OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED=YES`). Set `TEAM_ID` in `iosApp/Configuration/Config.xcconfig` for device builds.

No lint/detekt/ktlint is configured; code style is `kotlin.code.style=official`. Gradle configuration cache and build cache are enabled (`gradle.properties`) — build logic must stay configuration-cache compatible.

## Architecture

Gradle modules, with dependencies managed via the version catalog `gradle/libs.versions.toml` (AGP 9, Kotlin 2.4, Compose Multiplatform 1.12, JVM target 11, minSdk 24 / compileSdk 37). Layered per README §4. `:shared:di` arrives on Day 4, `:shared:auth` on Day 6; `hls` and `transfer` in later phases.

```
androidApp ──► :shared:ui ──api──► :shared:presentation ──api──► :shared:domain ◄──api── :shared:data
iosApp (SwiftUI) ──links──► Shared.framework ◄── :shared (umbrella: exports presentation + domain; data linked, not exported)

From Day 4 (DI design, decided 2026-12-02):
:shared:di ──impl──► :shared:data, :shared:presentation (+ :shared:auth from Day 6)   — the ONLY shared module that knows Koin
androidApp ──► :shared:ui, :shared:di          (no direct :shared:data)
:shared (umbrella) ──impl──► :shared:di, :shared:ui   (exports only domain + presentation; wraps MainViewController + initKoinIos)
```

- **`:shared:domain`** (`shared/domain`): pure business logic. KMP with Android + `iosArm64`/`iosSimulatorArm64` targets. **Only `commonMain`/`commonTest`, no platform source sets, and no framework dependencies.** Allowlist: the stdlib + `kotlinx-coroutines-core` (`api`, because `Flow` is in public signatures). Domain stays **Koin-free**. Holds the models (`MediaItem`, `MediaId` value class, sealed `MediaSource`, `GeoInfo`, `MediaVisibility`, `LibraryStats`), `MediaRepository`, and the use cases. **Platform ports** (interfaces that a platform implements, in Kotlin `iosMain` for now and possibly Swift later, e.g. `StorageInfoProvider`, `CredentialStore`, `BiometricAuth`) also go here, because domain is exported. Package `com.horux.mediahub.domain`.
- **`:shared:data`** (`shared/data`): implementations of domain's repository interfaces. KMP, Android + iOS targets, `api(:shared:domain)`. `DefaultMediaRepository` (upsert semantics) is in memory, seeded from an `internal` `SeedMedia`. **From Day 4, implementations are `internal` and data's public API is factory functions that return domain interfaces** (`fun inMemoryMediaRepository(): MediaRepository`; Day 5 adds `roomMediaRepository(...)`, and `:shared:di` switches one line). **No Koin here.** **No fake repositories in production code**; test doubles live only in test source sets. Framework dependencies (Room, Ktor, Settings) are allowed here. Package `com.horux.mediahub.data`. Until Day 4 `androidApp` depends on it directly; from Day 4 only `:shared:di` does. Swift never sees it (not exported).
- **`:shared:presentation`** (`shared/presentation`): screen logic without any UI toolkit (ViewModels, `UiState`, `UiEvent`). KMP, Android + iOS targets, `api(:shared:domain)`. **No Compose plugins or dependencies**: it's exported to iOS. **Never depends on `:shared:data`**: ViewModels take use cases only. **No Koin here** (bindings live in `:shared:di`). Depends on `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel` (`api`). Holds `LibraryViewModel` (one `StateFlow<LibraryUiState>`, one `onEvent`; `catch` sits on the inner flow inside `flatMapLatest` so Retry works) and `formatByteSize` (shared, so both UIs show the same numbers). The wizard `Greeting`/`Platform` sample is unused now that iOS `ContentView` shows the Compose UI, so it can be deleted. Package `com.horux.mediahub.presentation`.
- **`:shared:ui`** (`shared/ui`): the whole Compose app, **shared by Android and iOS** (Android + `iosArm64`/`iosSimulatorArm64` targets), `api(:shared:presentation)`. **`commonMain` must stay free of Android-only APIs** (`androidx.activity.*`, `android.*`, `java.*`): those go in `androidMain`. iOS entry point: `MainViewController()` in `iosMain`, which the umbrella wraps. It's linked into `Shared.framework` but **not exported** (Swift only needs the entry point). Package `com.horux.mediahub.ui`, laid out by feature:
  - `App.kt`: `MediaHubTheme` → `Scaffold` (owns system-bar insets and the bottom bar) → the current destination.
  - `theme/`: the teal palette and shapes from the mockup.
  - `shell/`: `AppTab` and the bottom bar.
  - `navigation/`: the hand-written `Destination` + `AppNavigator` (one back stack per tab, `BackHandler`). **Replaced by Navigation 3 or Navigation Compose on Day 4.**
  - `components/`: shared building blocks and the display formatters.
  - one package per screen (`home`, `library`, `detail`, `map`, `downloads`, `capture`, `nearby`, `transfer`, `settings`, `auth`). Each screen is stateless (state + callbacks) with a `@Preview`.
  - From Day 4, `koinViewModel()` is called only at navigation entries / screen roots, never inside stateless screen composables (previews stay Koin-free).
  - `sample/`: preview-only data. Screens without a feature behind them use clearly labeled `Sample…` objects.
  - **`auth/LockScreen.kt` is UI only, not security.** It's reachable only from Settings → Security until Day 6.
  - Strings and icons are Compose resources in `src/commonMain/composeResources` (`values/strings.xml`, Material vector drawables), accessed via the generated `mediahub.shared.ui.generated.resources.Res` (its package follows the module path).
- **`:shared:di`** (`shared/di`, from Day 4): the **shared composition wiring**, the only shared module that knows Koin. KMP, Android + iOS targets, `implementation` on data and presentation (and auth from Day 6), `api` on Koin core (`sharedModules: List<Module>` is public). `commonMain` holds `sharedModules` (repositories via data's factory functions, `factoryOf` use cases, `viewModelOf` ViewModels); `androidMain` holds `androidPlatformModule` (Android port implementations via data's factories). Tests: `verify()` + a `startKoin`/`get()` check in `androidHostTest`. Never exported to Swift. Package `com.horux.mediahub.di`.
- **`:shared`** (`shared/`): **iOS-only umbrella**. Plugins: `kotlinMultiplatform`, plus the Compose Multiplatform plugin **only so `syncComposeResourcesForIos` copies `:shared:ui`'s resources into the iOS app bundle** (no Compose code or Compose dependencies here). It produces the single static **`Shared`** framework (`binaries.framework { baseName = "Shared" }`) and `export(...)`s only what Swift uses directly (domain and presentation, `api` dependencies). `:shared:ui` and `:shared:di` are `implementation`: Swift gets them only through small wrappers in the umbrella's `iosMain` (`MainViewController`, `initKoinIos`). It has one placeholder source file (`src/iosMain/.../SharedFramework.kt`), because without any source the compile and link tasks are `NO-SOURCE` and no framework is produced. Never add logic here, and never make Android depend on it. From Day 8 its `iosMain` is the **iOS composition root**: `initKoin(platform)` (Swift passes its port implementations) using `:shared:di`'s `sharedModules`, plus a small `ViewModels` facade. Wiring only, no app logic.
- **`androidApp`**: thin Android application shell (`com.android.application`). It's the **Android composition root**: today it depends on `:shared:ui` and `:shared:data`, and `AppGraph.kt` (hand-written DI, one shared repository) builds the use cases and `LibraryViewModel`. `MainActivity` does `setContent { App(viewModel { AppGraph.libraryViewModel() }) }`. **On Day 4 Koin replaces `AppGraph`**: `MediaHubApplication` calls `startKoin { androidContext(..); modules(sharedModules + androidPlatformModule) }`, and `androidApp` depends on `:shared:di` instead of `:shared:data`.
- **`iosApp`**: Xcode project (SwiftUI shell). `ContentView` hosts the shared Compose UI through a `UIViewControllerRepresentable` around `MainViewController()`. No SwiftUI screens for now.

Rules:
- Dependency direction: `presentation → domain ← data`. Presentation and data never see each other. The composition root (today `androidApp`'s `AppGraph`; Koin from Day 4, started from `androidApp` and, on Day 8, from the umbrella's `iosMain`) binds domain interfaces to data implementations.
- **DI (from Day 4):** all bindings live in `:shared:di`. Domain, data and presentation never depend on Koin. Only `:shared:di`, `:shared:ui` (`koinViewModel()` at screen roots), `androidApp` (`startKoin`) and the umbrella's `iosMain` (`initKoin`) know Koin.
- **Hide implementations:** data (and auth) implementations are `internal`; the module exposes **factory functions returning the domain interface** (static factory method, *Effective Java* Item 1). Only `:shared:di` calls them; switching an implementation is a one-line change there. `public` ≠ `open`: the point is to stop construction outside DI (a second repository instance), not inheritance. Keep factory parameter types public-anyway types (domain types, `CoroutineDispatcher`, `Context`).
- Navigation is a UI concern: screens take navigation callbacks (`onOpenItem`, `onBack`), not UiEvents. Routes should carry IDs, not whole objects (Day 4).
- Platform-specific capabilities are **interfaces in domain** with per-platform implementations bound at the composition root. Prefer them over `expect`/`actual`, so Swift can implement them.
- Sealed subtypes are nested in their sealed type (`MediaSource.Url`, `LibraryListState.Error`).
- No fake implementations in production code. Sample data lives only in `:shared:ui` and is labeled as such.
- One Kotlin framework per iOS app. Anything Swift needs goes in an exported `:shared:*` module. Swift should never see `data` (don't export it).
- Logic needed on both platforms goes in `:shared:domain` / `:shared:presentation` `commonMain`. A KMP module's `commonMain` only rejects JDK APIs when compiled for a non-JVM target (iOS or `compileCommonMainKotlinMetadata`). The Android compile alone lets `java.*` through.
- Only `:shared:ui` (and the platform apps) may use UI toolkits. Never put Compose in `domain`, `presentation`, `data` or `di`. Compose in the framework measured 243 MB (debug) vs 23 MB without; accepted for now. Don't `export` `:shared:ui`.

**Decided target (2026-12-02): Compose UI on both platforms for now; a hybrid (SwiftUI shell and/or some native screens) comes later; SwiftUI concerns are parked.** This replaces the 2026-12-01 "SwiftUI only" (Option A). Consequences: (1) every day, the Compose UI must compile and be checked on the **iOS simulator** too, not only on Android; (2) Days 8–10 (Flow bridge, SwiftUI screens, Swift ports) are on hold. Platform ports (`StorageInfoProvider`, `CredentialStore`, `BiometricAuth`) still need iOS implementations: write them in Kotlin `iosMain` (bound in the umbrella) until Swift implementations return; (3) keep the `Shared`-framework link and shared tests green daily.
