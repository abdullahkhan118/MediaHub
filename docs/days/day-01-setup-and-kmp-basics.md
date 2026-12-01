# Day 1: Environment, and How KMP Reaches iOS

**Goal for today:** a working toolchain, a git history, and a clear mental model of three things:
1. how the Kotlin you write ends up callable from Swift,
2. how an Xcode project maps onto an Android project,
3. how SwiftUI maps onto Compose.

**Timebox:** one day. You'll write very little code today; it's about understanding the machinery you'll use for the next nine days.

| Block | Time | What |
|---|---|---|
| 1 | 45 min | Environment and git |
| 2 | 1.5 h | Tour: the KMP Gradle setup |
| 3 | 1.5 h | Tour: the Xcode project and the iOS app |
| 4 | 1.5 h | Swift and SwiftUI crash course, mapped to Kotlin and Compose |
| 5 | 2 h | Experiments |
| 6 | 30 min | Learning log and commit |

---

## 1. Environment and git

1. Install a system-wide JDK: `brew install --cask zulu@21`, then check that `/usr/libexec/java_home` prints a path. Xcode's build phase runs `./gradlew`, and Xcode doesn't read your shell's `JAVA_HOME` (Android Studio's terminal sets one, but Terminal.app and Xcode don't). See the PhaseScriptExecution row in Common pitfalls.
2. `git init`, then check what would be committed with `git status`. The wizard's `.gitignore` already excludes `build/`, `.gradle`, `.kotlin`, `local.properties`, `xcuserdata` and `.idea`. Make your first commit.
3. Run the Android app from Android Studio.
4. Open `iosApp/iosApp.xcodeproj` in Xcode, pick an iPhone simulator, and press Run (⌘R). The first build is slow, because Gradle compiles Kotlin/Native.

---

## 2. The KMP Gradle setup

You know Gradle from Android. KMP adds one idea on top: **targets and source sets**.

### Android vs KMP Gradle

| You know (Android) | In KMP |
|---|---|
| `com.android.library` | `org.jetbrains.kotlin.multiplatform` plus `com.android.kotlin.multiplatform.library` (the new AGP plugin for KMP libraries) |
| `android { ... }` at the top level | `kotlin { android { ... } }`, since Android is one target among several |
| `src/main`, `src/test`, `src/androidTest` | `src/commonMain`, `src/androidMain`, `src/iosMain`, `src/commonTest`, `src/androidHostTest` (JVM unit tests), `src/androidDeviceTest` (instrumented) |
| `dependencies { implementation(...) }` | `sourceSets { commonMain.dependencies { ... } }`, so dependencies are declared per source set |
| One output: an AAR or APK | One output per target: an Android library, plus an **Apple framework** for each iOS target |

Open `sharedLogic/build.gradle.kts` and find:
- `iosArm64()` and `iosSimulatorArm64()`: the two iOS targets (a real iPhone, and the simulator on an Apple Silicon Mac).
- `binaries.framework { baseName = "SharedLogic"; isStatic = true }`: package the iOS build as a framework called `SharedLogic`, linked statically into the app.
- `android { ... }`: the Android target, with namespace, SDK levels and host tests.

### Source sets and `expect` / `actual`

```
commonMain        ← pure Kotlin, compiled for every target
├── androidMain   ← can use android.* and Java APIs
└── iosMain       ← can use Apple APIs (platform.UIKit, platform.Foundation…)
    ├── iosArm64Main
    └── iosSimulatorArm64Main   (rarely used directly; iosMain covers both)
```

Look at the sample:
- `commonMain/Platform.kt` declares `interface Platform` and `expect fun getPlatform(): Platform`.
- `androidMain/Platform.android.kt` provides `actual fun getPlatform()` using `Build.VERSION.SDK_INT`.
- `iosMain/Platform.ios.kt` provides `actual fun getPlatform()` using `UIDevice.currentDevice` from Kotlin, without any Swift.

**Android analogy:** `expect`/`actual` is like having different implementations in `src/debug` and `src/release`, except the compiler checks that every target provides one.

**Note on `iosMain`:** Kotlin calls Apple's Objective-C APIs directly (`platform.UIKit.UIDevice`). That's handy for small things. For anything complex, the plan prefers a Kotlin interface implemented in **Swift** (README §4.4). You'll do that on Day 5.

---

## 3. The Xcode project

### Android project → Xcode project

| Android | iOS / Xcode | In this repo |
|---|---|---|
| `build.gradle.kts` (app module) | `.xcodeproj` (open with Xcode; don't hand-edit `project.pbxproj` except for tiny changes) | `iosApp/iosApp.xcodeproj` |
| Module | **Target** (app, tests, extensions such as the future Share Extension) | target `iosApp` |
| Run configuration | **Scheme** | `iosApp` scheme |
| Build types (debug/release) | **Configurations** (Debug/Release) | |
| `gradle.properties`, `buildConfigField` | **`.xcconfig`** files | `iosApp/Configuration/Config.xcconfig` (`TEAM_ID`, bundle ID, version) |
| `applicationId` | **Bundle identifier** | `com.horux.mediahub.MediaHub…` |
| `AndroidManifest.xml` (permissions, metadata) | **`Info.plist`** (permission *usage strings*, background modes, Bonjour services…) | `iosApp/iosApp/Info.plist` |
| Manifest features and special permissions | **Entitlements** / Signing & Capabilities (Keychain groups, App Groups, background modes) | none yet; arrives with the Keychain on Day 9 |
| `res/drawable`, `mipmap`, `colors.xml` | **`Assets.xcassets`** (images, app icon, named colors) | `iosApp/iosApp/Assets.xcassets` |
| Signing config and keystore | **Team, certificates and provisioning profiles**. Simulator builds need none; a real device needs your Apple ID team | |
| Gradle tasks | **Build Phases** (compile sources, link, *run script*) | "Compile Kotlin Framework" run script |
| Gradle / Maven dependencies | **Swift Package Manager** (or CocoaPods) | none yet |
| Emulator | **Simulator**: runs a Mac build of the app, not an emulated phone. That's why there's a separate `iosSimulatorArm64` target | |
| Android Studio Profiler | **Instruments** | |
| Logcat | Xcode console / Console.app | |

### How Kotlin gets into the iOS app

In Xcode, select the `iosApp` target, open **Build Phases**, then **Compile Kotlin Framework**. The script runs:

```bash
cd "$SRCROOT/.."
./gradlew :sharedLogic:embedAndSignAppleFrameworkForXcode
```

Each time you press Run, Xcode calls Gradle. Gradle reads Xcode's environment variables (simulator or device, Debug or Release, architecture), compiles the matching Kotlin/Native framework, and places it where Xcode links it. Then `import SharedLogic` works in Swift.

```
Kotlin (commonMain + iosMain)
   │  Kotlin/Native compiler (LLVM) → native machine code, no JVM
   ▼
SharedLogic.framework  (binary + Objective-C header)
   │  Swift reads the Objective-C header
   ▼
Swift: import SharedLogic
```

**Key insight:** Swift sees Kotlin **through Objective-C**. That explains most of the rough edges you'll meet: generics on interfaces are lost, there's no exhaustive `switch` over sealed classes, no default arguments, and `Flow` isn't an `AsyncSequence`. Tools like SKIE (Day 4) smooth this over. Kotlin also has a newer, experimental direct *Swift export*. Check its status for your Kotlin version, but don't depend on it yet.

### What Swift actually sees: the real header from this project

From `sharedLogic/build/bin/iosSimulatorArm64/debugFramework/SharedLogic.framework/Headers/SharedLogic.h`:

| Kotlin | Swift sees | Why |
|---|---|---|
| `class Greeting` | `Greeting` | Classes keep their name for Swift (`swift_name`) |
| `interface Platform` | `protocol Platform` | Interfaces become protocols |
| `class IOSPlatform : Platform` | `IOSPlatform` | Public `actual` classes are visible too |
| top-level `fun sayHello(to: String)` in `GreetingUtil.kt` | `GreetingUtilKt.sayHello(to:)` | Top-level functions become static methods on a `<FileName>Kt` class |
| `actual fun getPlatform()` in `Platform.ios.kt` | `Platform_iosKt.getPlatform()` | The class is named after the file holding the **actual** |

The Objective-C names carry the framework prefix (`SharedLogicGreeting`), but `swift_name` gives Swift the clean name.

### Kotlin types in Swift (cheat sheet)

| Kotlin | Swift |
|---|---|
| `String` | `String` |
| `Int`, `Long`, `Boolean` | `Int32`, `Int64`, `Bool` |
| `Int?` (nullable primitive) | `KotlinInt?`, a boxed object. Use `.int32Value` |
| `List<T>`, `Map<K, V>` | `[T]`, `[K: V]` |
| `interface` | `protocol` |
| `sealed class` / `sealed interface` | a class hierarchy; `switch` isn't exhaustive (SKIE fixes this) |
| `enum class` | a class with static instances (SKIE turns it into a Swift enum) |
| `suspend fun` | a completion handler, also callable with `async`/`await`; cancellation does not propagate |
| `Flow<T>` | an opaque object you can't iterate. The Day 4 topic |
| default arguments | not available, so pass every argument |

---

## 4. Swift and SwiftUI for a Kotlin and Compose developer

### Swift language, mapped to Kotlin

| Kotlin | Swift | Notes |
|---|---|---|
| `val` / `var` | `let` / `var` | |
| `String?`, `?.`, `?:` | `String?`, `?.`, `??` | Same idea |
| `x?.let { … }` | `if let x { … }` | |
| `val y = x ?: return` | `guard let y = x else { return }` | `guard` is used everywhere in Swift |
| `data class` (reference type) | **`struct`** (value type, copied on assignment) | Big difference: SwiftUI views and most models are structs |
| `class` | `class` (reference type) | |
| `interface` | `protocol` | |
| extension functions | `extension Type { … }` | Can also add protocol conformance |
| `sealed class` with data | `enum` with associated values | `switch` is exhaustive |
| lambda `{ x -> … }` | closure `{ x in … }` | Trailing closures work like Kotlin's |
| `suspend fun` | `func … async` | |
| `launch { }` | `Task { }` | |
| `withContext(Dispatchers.Main)` | `@MainActor` / `await MainActor.run { }` | |
| Garbage collector | **ARC** (reference counting) | Cycles leak. In escaping closures that hold `self`, use `[weak self]`. There's no GC to save you |

### SwiftUI, mapped to Compose

| Compose | SwiftUI |
|---|---|
| `@Composable fun Screen()` | `struct Screen: View { var body: some View { … } }` |
| `Column` / `Row` / `Box` | `VStack` / `HStack` / `ZStack` |
| `LazyColumn` / `LazyVerticalGrid` | `List` or `LazyVStack` / `LazyVGrid` |
| `Modifier.padding(16.dp)` | `.padding(16)` (order matters in both) |
| `remember { mutableStateOf(false) }` | `@State private var show = false` |
| State hoisting `(value, onValueChange)` | `@Binding` |
| `CompositionLocal` | `@Environment` |
| ViewModel + `collectAsStateWithLifecycle()` | `@Observable` / `ObservableObject` model held in `@State` / `@StateObject` |
| `LaunchedEffect(key) { }` | `.task(id: key) { }` (cancelled when the view disappears) |
| `@Preview` | `#Preview { … }` |
| `AnimatedVisibility` / `animate*AsState` | `if` plus `.transition(…)` inside `withAnimation { }` |
| `NavHost` | `NavigationStack` |
| `Scaffold` + `NavigationBar` | `TabView` |
| `Activity` + `setContent` | `@main struct App: App { WindowGroup { ContentView() } }` |
| `ProcessLifecycleOwner` | `@Environment(\.scenePhase)` |

Now read `iosApp/iosApp/iOSApp.swift` and `ContentView.swift`. With the table above, you can map every line to its Compose equivalent. Compare them with `sharedUI/.../App.kt`, which is the same screen in Compose.

---

## 5. Experiments

Build the header first: `./gradlew :sharedLogic:linkDebugFrameworkIosSimulatorArm64`, then open the header file given in section 3.

1. **Visibility.** Make `sayHello` in `GreetingUtil.kt` `internal`. Rebuild and check the header. Is `GreetingUtilKt` still there? Does the app still compile? Revert afterwards.
2. **`expect` / `actual`.** Add `val isTablet: Boolean` to `interface Platform`. Follow the compiler errors to each implementation. On iOS, use `UIDevice.currentDevice.userInterfaceIdiom`. On Android, use the `smallestScreenWidthDp` configuration, which shows why `Context` becomes a problem in shared code. Show the value in both UIs.
3. **Edit once, see it twice.** Change `sayHello`'s text and run both apps.
4. **Interop edges.** Add a `sealed interface LoadState` (with `Loading`, `Loaded(val count: Int)` and `Failed(val message: String)`), a function with a default argument, and a `suspend fun` to `commonMain`. Rebuild and find them in the header. Write down how each would feel to use from Swift. *(Cut this if you're behind; Day 4 revisits it.)*
5. **Swift warm-up.** In `ContentView.swift`, add a `@State` counter and a button that increments it. Then pull the button out into its own view that takes a `@Binding`. That's state hoisting, SwiftUI style.

---

## 6. Test ideas (write with OpenCode)

- `commonTest`: `sayHello("X")` returns `"Hello, X!"`.
- `iosTest`: `getPlatform().name` starts with `"iOS"`, or with `"iPadOS"` on an iPad simulator. Check what the simulator actually returns.
- Run them with `./gradlew :sharedLogic:allTests`, so the same `commonTest` runs on the JVM **and** the iOS simulator.

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| "Unable to locate a Java Runtime" in Terminal | No JDK on PATH in this shell | Set `JAVA_HOME` as in section 1 |
| Xcode: **"Command PhaseScriptExecution failed with a nonzero exit code"** | Xcode's generic message for "a build-phase script failed". Here the Run Script runs `./gradlew` to compile Kotlin into `SharedLogic.framework`, and `gradlew` needs a JDK to start. Xcode doesn't read your shell's `JAVA_HOME`, so a Terminal-only fix doesn't help | Find the real error first: **⌘9** (Report navigator) → latest build → expand the red *Run Script* line. If it says "Unable to locate a Java Runtime", install a system-wide JDK (`brew install --cask zulu@21`, the same vendor and version as the daemon, or symlink Android Studio's `jbr` into `/Library/Java/JavaVirtualMachines/`). Check with `/usr/libexec/java_home`, then restart Xcode and run ⇧⌘K. The project's Java versions don't need to match it: the launcher JDK only starts Gradle, `gradle/gradle-daemon-jvm.properties` pins the daemon to JDK 21, and `jvmTarget` 11 is only the bytecode target |
| Xcode: "No such module 'SharedLogic'" | The Kotlin build phase failed or didn't run | Read the build log for the Gradle error, then clean (⇧⌘K) and rebuild |
| A Swift change doesn't show up | Stale build | Clean build folder (⇧⌘K) |
| A Kotlin change doesn't show up in iOS | `OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED=YES` skips the Gradle step | Unset it, or build from Android Studio's iOS run configuration |
| Xcode lists no iPhone to run on | The simulator runtime that matches Xcode's iOS SDK isn't installed. Xcode 26.3 ships SDK 26.2 | Xcode → Settings → Components → install **iOS 26.2** (or run `xcodebuild -downloadPlatform iOS`). It needs several GB of free disk |
| First iOS build takes minutes | Kotlin/Native compilation, plus first-time toolchain downloads to `~/.konan` | Normal. Later builds are incremental |

---

## Done when

- [ ] Both apps run, and the first commit (`git tag day-1`) exists
- [ ] You can explain, without notes, the path Kotlin → Kotlin/Native → framework + Objective-C header → Swift
- [ ] Experiments 1–3 are done (4 and 5 if time allows)
- [ ] Learning log entry: what surprised you about Xcode, Swift and the header

## Reading

Read the 📖 items **before block 2**. The full list with checkboxes is in [READING_LIST.md → Day 1](../READING_LIST.md#day-1-environment-and-how-kmp-reaches-ios).

📖 Before you start
- [Kotlin Multiplatform: Get started](https://kotlinlang.org/docs/multiplatform/get-started.html)
- [Basics of project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-discover-project.html): for section 2
- [A Swift Tour](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/guidedtour/): for section 4

🔧 While building
- [Interoperability with Swift/Objective-C](https://kotlinlang.org/docs/native-objc-interop.html): the key page for section 3 and the experiments
- [Expected and actual declarations](https://kotlinlang.org/docs/multiplatform/multiplatform-expect-actual.html): experiment 2
- [Direct integration with Xcode](https://kotlinlang.org/docs/multiplatform/multiplatform-direct-integration.html): the build-phase script
- [Projects and workspaces (Xcode)](https://developer.apple.com/documentation/xcode/projects-and-workspaces)
- [Downloading and installing additional Xcode components](https://developer.apple.com/documentation/xcode/downloading-and-installing-additional-xcode-components): simulator runtimes
- [Android Gradle plugin for KMP](https://developer.android.com/kotlin/multiplatform/plugin)

🔭 Go deeper: [SwiftUI Tutorials](https://developer.apple.com/tutorials/swiftui) (chapter 1) and [Structures and Classes](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/classesandstructures/).

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
