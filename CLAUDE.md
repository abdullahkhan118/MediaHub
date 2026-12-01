# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

MediaHub is a Kotlin Multiplatform project (Android + iOS) generated from the JetBrains KMP wizard. Package/namespace root: `com.horux.mediahub`. It is still essentially the template — expect to replace the `Greeting`/`Platform` sample code.

It is a **learning project**: the goal is to learn KMP, the latest Kotlin tooling, and native iOS with SwiftUI. The full product plan and roadmap (Phases 0–8, target module layout `shared:domain`/`data`/`auth`/`presentation`/`hls`/`transfer` (domain, data, presentation, ui and the `shared` umbrella exist so far), Compose on Android + SwiftUI on iOS) is in `README.md`. The step-by-step learning path to the end of Phase 0 is `docs/START_PLAN.md` (the user follows it step by step; the UI mockup is `docs/images/ui-showcase.png`).

## Working agreement (learning mode)

- Don't write implementation code unless the user explicitly asks. Explain, guide, and review instead.
- When code is written, comment it to teach *why* (KMP/Kotlin/Swift concepts), not just what.
- Suggest small hands-on experiments the user can run to deepen understanding.
- The user is an **Android native engineer** learning KMP and native iOS. They're following a **10-day plan** (`docs/START_PLAN.md`), where each day is at most one day of work.
- **When starting each plan day, write `docs/days/day-NN-<topic>.md`.** Explain how the topic is done on Android (brief, since it's familiar), how it's done on iOS (detailed: Swift, SwiftUI, Xcode, Apple APIs), and what KMP shares. Include mapping tables, a time-boxed schedule, experiments, test ideas for OpenCode, pitfalls, and a "Done when" checklist. Follow the format of `docs/days/day-01-setup-and-kmp-basics.md`. Each guide ends with a **Reading** section (📖 before you start / 🔧 while building / 🔭 go deeper) linking official docs. Keep it in sync with `docs/READING_LIST.md`, and **only add links you have checked resolve** (Apple doc pages can be checked through `https://developer.apple.com/tutorials/data/documentation/<path>.json`).
- **Never write tests.** The user writes tests with OpenCode. Claude may suggest test cases and review tests (see the `kmp-testing` skill).
- Project skills: `kmp-code-review` (report-only review against project guidelines), `kmp-testing` (testing guide), and the `android-*` / `ios-*` security-audit skills. `.claude/skills/references/` holds general Android architecture/Compose/Gradle/testing reference docs (Now-in-Android style — translate Hilt/JUnit specifics to Koin/`kotlin.test`).

## Commands

- Gradle needs a JDK. A system JDK is required for Xcode builds (Zulu 21 via `brew install --cask zulu@21`; check with `/usr/libexec/java_home`). Xcode doesn't read the shell's `JAVA_HOME`.
- Build Android debug APK: `./gradlew :androidApp:assembleDebug`
- Android host (JVM) tests: `./gradlew :shared:domain:testAndroidHostTest :shared:data:testAndroidHostTest :shared:presentation:testAndroidHostTest :shared:ui:testAndroidHostTest`
- iOS simulator tests: `./gradlew :shared:domain:iosSimulatorArm64Test :shared:data:iosSimulatorArm64Test :shared:presentation:iosSimulatorArm64Test`
- All targets of one module: `./gradlew :shared:presentation:allTests`
- Single test: append `--tests "<fully.qualified.Class>"` (or `...Class.method`) to a test task, e.g. `./gradlew :shared:presentation:testAndroidHostTest --tests "com.horux.mediahub.SharedLogicCommonTest.example"`
- Build the iOS framework: `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64` → `shared/build/bin/iosSimulatorArm64/debugFramework/Shared.framework` (open `Headers/Shared.h` to see what Swift sees)
- iOS app: open `iosApp/` in Xcode and run. The Xcode build phase calls `./gradlew :shared:embedAndSignAppleFrameworkForXcode` (skipped if `OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED=YES`). Set `TEAM_ID` in `iosApp/Configuration/Config.xcconfig` for device builds.

No lint/detekt/ktlint is configured; code style is `kotlin.code.style=official`. Gradle configuration cache and build cache are enabled (`gradle.properties`) — build logic must stay configuration-cache compatible.

## Architecture

Gradle modules, with dependencies managed via the version catalog `gradle/libs.versions.toml` (AGP 9, Kotlin 2.4, Compose Multiplatform 1.12, JVM target 11, minSdk 24 / compileSdk 37). Layered per README §4. The other planned layers (`auth`, `hls`, `transfer`) are added on the plan days that need them.

```
androidApp ──► :shared:ui ──api──► :shared:presentation ──api──► :shared:domain ◄──api── :shared:data
iosApp (SwiftUI) ──links──► Shared.framework ◄── :shared (umbrella: exports presentation + domain; data linked, not exported)
```

- **`:shared:domain`** (`shared/domain`): pure business logic. KMP with Android + `iosArm64`/`iosSimulatorArm64` targets. **Only `commonMain`/`commonTest`, no platform source sets, and no framework dependencies** (stdlib, plus later coroutines). Package `com.horux.mediahub.domain`.
- **`:shared:data`** (`shared/data`): implementations of domain's repository interfaces. KMP, Android + iOS targets, `api(:shared:domain)`. `DefaultMediaRepository` is in memory, seeded from an `internal` `SeedMedia`, and becomes Room-backed on Day 8 with the same public API. **No fake repositories in production code**; test doubles live only in test source sets. Framework dependencies (Room, Ktor, Settings) are allowed here. Package `com.horux.mediahub.data`. Wired into the apps on Day 4: `androidApp` depends on it, and the umbrella uses `implementation` with **no `export`**.
- **`:shared:presentation`** (`shared/presentation`): screen logic without any UI toolkit (ViewModels, `UiState`, `UiEvent`). KMP, Android + iOS targets, `api(:shared:domain)`. **No Compose plugins or dependencies**: it's exported to iOS. **Never depends on `:shared:data`**: ViewModels take use cases only. Holds the wizard `Platform` `expect`/`actual` sample until Day 4. Package `com.horux.mediahub.presentation`.
- **`:shared:ui`** (`shared/ui`): Compose UI (`App()` in `commonMain`), `api(:shared:presentation)`. **Android target only** for now (sharing the UI with iOS may be revisited later). It's **not** part of the `Shared` framework. Compose resources live in `shared/ui/src/commonMain/composeResources`, accessed via the generated `mediahub.shared.ui.generated.resources.Res`. The `Res` package follows the module path. Package `com.horux.mediahub.ui`.
- **`:shared`** (`shared/`): **iOS-only umbrella**. Only the `kotlinMultiplatform` plugin. It produces the single static **`Shared`** framework (`binaries.framework { baseName = "Shared" }`) and `export(...)`s domain and presentation, which must be `api` dependencies. It has one placeholder source file (`src/iosMain/.../SharedFramework.kt`), because without any source the compile and link tasks are `NO-SOURCE` and no framework is produced. Never add logic here, and never make Android depend on it.
- **`androidApp`**: thin Android application shell (`com.android.application`). Depends on `:shared:ui`, and `MainActivity` calls `setContent { App() }`.
- **`iosApp`**: native SwiftUI Xcode project. `ContentView.swift` does `import Shared`.

Rules:
- Dependency direction: `presentation → domain ← data`. Presentation and data never see each other. The composition root (`androidApp`, the umbrella's `iosMain`, then Koin from Day 5) binds domain interfaces to data implementations.
- One Kotlin framework per iOS app. Anything Swift needs goes in an exported `:shared:*` module. Swift should never see `data` (don't export it).
- Logic needed on both platforms goes in `:shared:domain` / `:shared:presentation` `commonMain`. A KMP module's `commonMain` only rejects JDK APIs when compiled for a non-JVM target (iOS or `compileCommonMainKotlinMetadata`). The Android compile alone lets `java.*` through.
- Only the Android/iOS UI modules may use UI toolkits. Compose in a module that's exported to iOS gets compiled into `Shared.framework` (it measured 243 MB vs 23 MB without).

**Decided target (2026-12-01): iOS UI is SwiftUI only, with no Compose on iOS** (Option A). Done on Day 2: `sharedLogic`/`sharedUI` were replaced by the `:shared:*` modules above.
