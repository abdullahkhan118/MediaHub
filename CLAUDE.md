# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

MediaHub is a Kotlin Multiplatform project (Android + iOS) generated from the JetBrains KMP wizard. Package/namespace root: `com.horux.mediahub`. It is still essentially the template — expect to replace the `Greeting`/`Platform` sample code.

It is a **learning project**: the goal is to learn KMP, the latest Kotlin tooling, and native iOS with SwiftUI. The full product plan and roadmap (Phases 0–8, target module layout `shared:domain`/`data`/`auth`/`presentation`/`hls`/`transfer`, Compose on Android + SwiftUI on iOS) is in `README.md`. The step-by-step learning path to the end of Phase 0 is `docs/START_PLAN.md` (the user follows it step by step; the UI mockup is `docs/images/ui-showcase.png`).

## Working agreement (learning mode)

- Don't write implementation code unless the user explicitly asks. Explain, guide, and review instead.
- When code is written, comment it to teach *why* (KMP/Kotlin/Swift concepts), not just what.
- Suggest small hands-on experiments the user can run to deepen understanding.
- The user is an **Android native engineer** learning KMP and native iOS. They're following a **10-day plan** (`docs/START_PLAN.md`), where each day is at most one day of work.
- **When starting each plan day, write `docs/days/day-NN-<topic>.md`.** Explain how the topic is done on Android (brief, since it's familiar), how it's done on iOS (detailed: Swift, SwiftUI, Xcode, Apple APIs), and what KMP shares. Include mapping tables, a time-boxed schedule, experiments, test ideas for OpenCode, pitfalls, and a "Done when" checklist. Follow the format of `docs/days/day-01-setup-and-kmp-basics.md`. Each guide ends with a **Reading** section (📖 before you start / 🔧 while building / 🔭 go deeper) linking official docs. Keep it in sync with `docs/READING_LIST.md`, and **only add links you have checked resolve** (Apple doc pages can be checked through `https://developer.apple.com/tutorials/data/documentation/<path>.json`).
- **Never write tests.** The user writes tests with OpenCode. Claude may suggest test cases and review tests (see the `kmp-testing` skill).
- Project skills: `kmp-code-review` (report-only review against project guidelines), `kmp-testing` (testing guide), and the `android-*` / `ios-*` security-audit skills. `.claude/skills/references/` holds general Android architecture/Compose/Gradle/testing reference docs (Now-in-Android style — translate Hilt/JUnit specifics to Koin/`kotlin.test`).

## Commands

- Gradle needs a JDK; if `java` isn't on PATH: `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`
- Build Android debug APK: `./gradlew :androidApp:assembleDebug`
- Android host (JVM) tests: `./gradlew :sharedUI:testAndroidHostTest :sharedLogic:testAndroidHostTest`
- iOS simulator tests: `./gradlew :sharedLogic:iosSimulatorArm64Test`
- Single test: append `--tests "com.horux.mediahub.SharedLogicCommonTest"` (or `...ClassName.methodName`) to a test task, e.g. `./gradlew :sharedLogic:testAndroidHostTest --tests "com.horux.mediahub.SharedLogicCommonTest.example"`
- Build iOS framework: `./gradlew :sharedLogic:linkDebugFrameworkIosSimulatorArm64`
- iOS app: open `iosApp/` in Xcode and run. The Xcode build phase calls `./gradlew :sharedLogic:embedAndSignAppleFrameworkForXcode` (skipped if `OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED=YES`). Set `TEAM_ID` in `iosApp/Configuration/Config.xcconfig` for device builds.

No lint/detekt/ktlint is configured; code style is `kotlin.code.style=official`. Gradle configuration cache and build cache are enabled (`gradle.properties`) — build logic must stay configuration-cache compatible.

## Architecture

Three Gradle modules, dependencies managed via the version catalog `gradle/libs.versions.toml` (AGP 9, Kotlin 2.4, Compose Multiplatform 1.12, JVM target 11, minSdk 24 / compileSdk 37):

- **`sharedLogic`** — pure Kotlin business logic. Targets: Android (`com.android.kotlin.multiplatform.library` plugin, the new AGP KMP `kotlin { android { ... } }` DSL) and `iosArm64` / `iosSimulatorArm64`. Exported to iOS as the static **`SharedLogic`** framework, which the iOS app links. Platform-specific code uses `expect`/`actual` (see `Platform.kt` with `Platform.android.kt` / `Platform.ios.kt`). Test source sets: `commonTest`, `androidHostTest`, `iosTest`.
- **`sharedUI`** — Compose Multiplatform UI (`App()` composable in `commonMain`). Depends on `sharedLogic` via `api(...)`. **Android-only** — no iOS targets, by design. Compose resources live under `sharedUI/src/commonMain/composeResources` and are accessed via generated `mediahub.sharedui.generated.resources.Res`.
- **`androidApp`** — thin Android application shell (`com.android.application`); `MainActivity` just calls `setContent { App() }`.
- **`iosApp`** — native SwiftUI Xcode project; `ContentView.swift` does `import SharedLogic`.

Logic needed on both platforms goes in `sharedLogic/commonMain`.

**Decided target (2026-12-01): iOS UI is SwiftUI only, with no Compose on iOS.** iOS should link a single `Shared` umbrella framework from a thin `shared` module that exports the shared modules. `sharedUI` stays Android-only Compose. Until the user creates the `shared` umbrella in START_PLAN Step 2, iOS links `SharedLogic`.
