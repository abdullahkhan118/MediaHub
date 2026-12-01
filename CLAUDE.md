# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

MediaHub is a Kotlin Multiplatform project (Android + iOS) that started from the JetBrains KMP wizard. Package/namespace root: `com.horux.mediahub`.

**Current state (end of Day 3):** the layered shared modules exist (domain model, use cases, `LibraryViewModel`, in-memory `DefaultMediaRepository`). The **Android app has Compose UI for every mockup screen** (built ahead of plan): Library, Home and Media Detail show real repository data, and the other screens use clearly marked sample data. The camera preview and maps are empty placeholder boxes. The **iOS app still shows the wizard `Greeting`** until the iOS block (Day 8).

It is a **learning project**: the goal is to learn KMP, the latest Kotlin tooling, and native iOS with SwiftUI. The full product plan and roadmap (Phases 0–8, target module layout `shared:domain`/`data`/`auth`/`presentation`/`hls`/`transfer` (domain, data, presentation, ui and the `shared` umbrella exist so far), Compose on Android + SwiftUI on iOS) is in `README.md`. The step-by-step learning path to the end of Phase 0 is `docs/START_PLAN.md` (the user follows it step by step; the UI mockup is `docs/images/ui-showcase.png`).

**Plan order (re-planned 2026-12-01): features first, SwiftUI last.** Days 4–7 build features in shared Kotlin plus their Android parts (Koin + Navigation, Room 3 + Settings, auth/PIN, biometrics/auto-lock/Settings). Days 8–10 are the iOS block (Flow bridge, SwiftUI app, Swift implementations of the shared ports, lock flow). Until Day 8, don't push SwiftUI work. Shared code must still pass its tests on the iOS simulator and the `Shared` framework must still link every day. Each new platform interface goes on the **"iOS debt" list** in `docs/learning-log.md`.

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
- Daily "still works on iOS" check (Days 4–7): `./gradlew :shared:domain:allTests :shared:data:allTests :shared:presentation:allTests :shared:linkDebugFrameworkIosSimulatorArm64`
- Single test: append `--tests "<fully.qualified.Class>"` (or `...Class.method`) to a test task, e.g. `./gradlew :shared:presentation:testAndroidHostTest --tests "com.horux.mediahub.SharedLogicCommonTest.example"`
- Build the iOS framework: `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64` → `shared/build/bin/iosSimulatorArm64/debugFramework/Shared.framework` (open `Headers/Shared.h` to see what Swift sees)
- iOS app: open `iosApp/` in Xcode and run. The Xcode build phase calls `./gradlew :shared:embedAndSignAppleFrameworkForXcode` (skipped if `OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED=YES`). Set `TEAM_ID` in `iosApp/Configuration/Config.xcconfig` for device builds.

No lint/detekt/ktlint is configured; code style is `kotlin.code.style=official`. Gradle configuration cache and build cache are enabled (`gradle.properties`) — build logic must stay configuration-cache compatible.

## Architecture

Gradle modules, with dependencies managed via the version catalog `gradle/libs.versions.toml` (AGP 9, Kotlin 2.4, Compose Multiplatform 1.12, JVM target 11, minSdk 24 / compileSdk 37). Layered per README §4. `:shared:auth` arrives on Day 6; `hls` and `transfer` in later phases.

```
androidApp ──► :shared:ui ──api──► :shared:presentation ──api──► :shared:domain ◄──api── :shared:data
iosApp (SwiftUI) ──links──► Shared.framework ◄── :shared (umbrella: exports presentation + domain; data linked, not exported)
```

- **`:shared:domain`** (`shared/domain`): pure business logic. KMP with Android + `iosArm64`/`iosSimulatorArm64` targets. **Only `commonMain`/`commonTest`, no platform source sets, and no framework dependencies.** Allowlist: the stdlib + `kotlinx-coroutines-core` (`api`, because `Flow` is in public signatures). Domain stays **Koin-free**. Holds the models (`MediaItem`, `MediaId` value class, sealed `MediaSource`, `GeoInfo`, `MediaVisibility`, `LibraryStats`), `MediaRepository`, and the use cases. **Platform ports** (interfaces that Swift will implement on Day 9, e.g. `StorageInfoProvider`, `CredentialStore`, `BiometricAuth`) also go here, because domain is exported. Package `com.horux.mediahub.domain`.
- **`:shared:data`** (`shared/data`): implementations of domain's repository interfaces. KMP, Android + iOS targets, `api(:shared:domain)`. `DefaultMediaRepository` (upsert semantics) is in memory, seeded from an `internal` `SeedMedia`, and becomes Room 3-backed on Day 5 with the same public API. **No fake repositories in production code**; test doubles live only in test source sets. Framework dependencies (Room, Ktor, Settings) are allowed here. Package `com.horux.mediahub.data`. `androidApp` depends on it. The umbrella will use `implementation` with **no `export`** (Day 8).
- **`:shared:presentation`** (`shared/presentation`): screen logic without any UI toolkit (ViewModels, `UiState`, `UiEvent`). KMP, Android + iOS targets, `api(:shared:domain)`. **No Compose plugins or dependencies**: it's exported to iOS. **Never depends on `:shared:data`**: ViewModels take use cases only. Depends on `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel` (`api`). Holds `LibraryViewModel` (one `StateFlow<LibraryUiState>`, one `onEvent`; `catch` sits on the inner flow inside `flatMapLatest` so Retry works) and `formatByteSize` (shared, so both UIs show the same numbers). The wizard `Greeting`/`Platform` sample stays until Day 8, because iOS `ContentView` still uses it. Package `com.horux.mediahub.presentation`.
- **`:shared:ui`** (`shared/ui`): the whole Android Compose app, `api(:shared:presentation)`. **Android target only** (iOS uses SwiftUI), so Android-only artifacts like `activity-compose` are fine here. It's **not** part of the `Shared` framework. Package `com.horux.mediahub.ui`, laid out by feature:
  - `App.kt`: `MediaHubTheme` → `Scaffold` (owns system-bar insets and the bottom bar) → the current destination.
  - `theme/`: the teal palette and shapes from the mockup.
  - `shell/`: `AppTab` and the bottom bar.
  - `navigation/`: the hand-written `Destination` + `AppNavigator` (one back stack per tab, `BackHandler`). **Replaced by Navigation 3 or Navigation Compose on Day 4.**
  - `components/`: shared building blocks and the display formatters.
  - one package per screen (`home`, `library`, `detail`, `map`, `downloads`, `capture`, `nearby`, `transfer`, `settings`, `auth`). Each screen is stateless (state + callbacks) with a `@Preview`.
  - `sample/`: preview-only data. Screens without a feature behind them use clearly labeled `Sample…` objects.
  - **`auth/LockScreen.kt` is UI only, not security.** It's reachable only from Settings → Security until Day 6.
  - Strings and icons are Compose resources in `src/commonMain/composeResources` (`values/strings.xml`, Material vector drawables), accessed via the generated `mediahub.shared.ui.generated.resources.Res` (its package follows the module path).
- **`:shared`** (`shared/`): **iOS-only umbrella**. Only the `kotlinMultiplatform` plugin. It produces the single static **`Shared`** framework (`binaries.framework { baseName = "Shared" }`) and `export(...)`s domain and presentation, which must be `api` dependencies. It has one placeholder source file (`src/iosMain/.../SharedFramework.kt`), because without any source the compile and link tasks are `NO-SOURCE` and no framework is produced. Never add logic here, and never make Android depend on it.
- **`androidApp`**: thin Android application shell (`com.android.application`). It's the **composition root**: it depends on `:shared:ui` and `:shared:data`, and `AppGraph.kt` (hand-written DI, one shared repository) builds the use cases and `LibraryViewModel`. `MainActivity` does `setContent { App(viewModel { AppGraph.libraryViewModel() }) }`. **Koin replaces `AppGraph` on Day 4.**
- **`iosApp`**: native SwiftUI Xcode project. `ContentView.swift` does `import Shared` and still shows `Greeting` until Day 8.

Rules:
- Dependency direction: `presentation → domain ← data`. Presentation and data never see each other. The composition root (today `androidApp`'s `AppGraph`; Koin from Day 4, started from `androidApp` and, on Day 8, from the umbrella's `iosMain`) binds domain interfaces to data implementations.
- Navigation is a UI concern: screens take navigation callbacks (`onOpenItem`, `onBack`), not UiEvents. Routes should carry IDs, not whole objects (Day 4).
- Platform-specific capabilities are **interfaces in domain** with per-platform implementations bound at the composition root. Prefer them over `expect`/`actual`, so Swift can implement them.
- Sealed subtypes are nested in their sealed type (`MediaSource.Url`, `LibraryListState.Error`).
- No fake implementations in production code. Sample data lives only in `:shared:ui` and is labeled as such.
- One Kotlin framework per iOS app. Anything Swift needs goes in an exported `:shared:*` module. Swift should never see `data` (don't export it).
- Logic needed on both platforms goes in `:shared:domain` / `:shared:presentation` `commonMain`. A KMP module's `commonMain` only rejects JDK APIs when compiled for a non-JVM target (iOS or `compileCommonMainKotlinMetadata`). The Android compile alone lets `java.*` through.
- Only the Android/iOS UI modules may use UI toolkits. Compose in a module that's exported to iOS gets compiled into `Shared.framework` (it measured 243 MB vs 23 MB without).

**Decided target (2026-12-01): iOS UI is SwiftUI only, with no Compose on iOS** (Option A). Done on Day 2: `sharedLogic`/`sharedUI` were replaced by the `:shared:*` modules above.
