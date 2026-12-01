# Day 2: Modules and the Umbrella Framework

**Goal for today:** split the shared code into the plan's layered modules, and make iOS link **one** `Shared` framework through a thin umbrella module.

By the end of the day you should understand:
1. why iOS gets a single Kotlin framework, while Android simply depends on modules,
2. what `export(...)` does to the Objective-C header, and why it needs `api`,
3. how Xcode finds and links the framework Gradle builds.

**Timebox:** one day. Most of the work is Gradle and Xcode plumbing. You'll move a little sample code, but you won't write features.

| Block | Time | What |
|---|---|---|
| 0 | 15 min | Finish Day 1: first commit and tag |
| 1 | 1 h | Read the 📖 items and plan the module graph on paper |
| 2 | 2 h | Create `:shared:domain` and `:shared:presentation`, and move the sample code |
| 3 | 1.5 h | Create the `:shared` umbrella and switch Xcode to `Shared` |
| 4 | 30 min | Remove `sharedLogic`, then clean-build both apps |
| 5 | 1.5 h | Experiments |
| 6 | 30 min | Learning log and commit |

---

## 0. Finish Day 1 first

`git status` reports **"No commits yet"**. Make the Day 1 commit and run `git tag day-1` **before** touching Gradle. Today you'll delete a module and edit `project.pbxproj`; with a commit, `git diff day-1` shows exactly what changed, and you can recover from a broken Xcode project.

---

## 1. Where you start, and where you're going

**Today (from the wizard):**

```
androidApp ──► sharedUI (Compose, Android-only) ──api──► sharedLogic (Android + iOS)
iosApp (Xcode) ──links──► SharedLogic.framework  ◄── :sharedLogic:embedAndSignAppleFrameworkForXcode
```

**End of Day 2:**

```
androidApp ──► sharedUI ──api──► :shared:presentation ──api──► :shared:domain

iosApp (Xcode) ──links──► Shared.framework
                              ▲
                  :shared  (umbrella, iOS targets only, one placeholder file, no logic)
                    ├── api + export ──► :shared:presentation
                    └── api + export ──► :shared:domain
```

Two things to notice:
- **Android never touches `:shared`.** Gradle already resolves the module graph for Android, and the APK contains everything. The umbrella exists only because of how Apple linking works (section 3).
- **Only two layer modules today.** `data`, `auth`, `hls` and `transfer` from the README layout arrive on the days that need them. An empty module is configuration you have to maintain and get nothing for.

### Directory and project-path layout

`include(":shared:domain")` in `settings.gradle.kts` maps to the folder `shared/domain/` by default. Because `:shared` is the parent path, `shared/` itself becomes a project too, which is exactly the umbrella you want:

```
shared/
├── build.gradle.kts            ← the umbrella (:shared)
├── domain/
│   ├── build.gradle.kts        ← :shared:domain
│   └── src/commonMain/...
└── presentation/
    ├── build.gradle.kts        ← :shared:presentation
    └── src/commonMain/...
```

**Android analogy:** this is the same nested-module layout as `:core:data` and `:core:ui` in Now in Android, where the `core/` folder holds the children. The difference is that here the parent has its own build file and its own job.

---

## 2. The layer modules: `:shared:domain` and `:shared:presentation`

Each is a KMP library with the **same targets as `sharedLogic` has today**: Android (the `com.android.kotlin.multiplatform.library` plugin), `iosArm64` and `iosSimulatorArm64`. Use `sharedLogic/build.gradle.kts` as your template, with these changes:

| Setting | `sharedLogic` today | Layer modules | Why |
|---|---|---|---|
| `binaries.framework { … }` | yes, `SharedLogic` | **remove it** | Only the umbrella produces a framework. Layer modules produce **klibs**: Kotlin/Native libraries, the iOS equivalent of an AAR |
| `namespace` | `com.horux.mediahub.sharedLogic` | `com.horux.mediahub.shared.domain`, `…shared.presentation` | AGP requires a unique namespace per Android module |
| `androidResources { enable = true }` | yes | drop it unless the module ships Android resources | Domain and presentation have none |
| Dependency between them | — | presentation: `commonMain.dependencies { api(project(":shared:domain")) }` | `api`, because presentation's public types (ViewModels, UI state) will expose domain types |

**Rule for layers** (README §4): `domain` depends on nothing project-internal. `presentation` depends on `domain`. Later, `data` will depend on `domain` too, and `presentation` won't see `data` at all. Koin wires them together on Day 5.

### Moving the sample code

You need *something* in the modules to prove the pipeline works end to end. Move the wizard sample rather than deleting it; Day 3 replaces it with the real domain model.

| File (now in `sharedLogic`) | Move to | Reason |
|---|---|---|
| `GreetingUtil.kt` | `:shared:domain` (`commonMain`) | Pure function with no platform knowledge, so it belongs in domain |
| `Platform.kt` + `Platform.android.kt` + `Platform.ios.kt` | `:shared:presentation` (`commonMain`, `androidMain`, `iosMain`) | It touches `android.os.Build` and `UIDevice`, which are platform frameworks. **Domain stays `commonMain`-only**, with no `androidMain` or `iosMain` |
| `Greeting.kt` | `:shared:presentation` | It's what the UIs call, and it calls `sayHello` from domain, so it proves the dependency works |

**Domain purity rule:** `:shared:domain` has only `commonMain` (and `commonTest`), and no dependencies except the Kotlin stdlib and, later, `kotlinx-coroutines-core`. The KMP and Android plugins in its build file are build tooling: they decide what the code is compiled *for*, not what it may import. `commonMain` can't see `android.*` or `platform.UIKit`, so it's actually stricter than a `kotlin("jvm")` module, which can import the whole JDK.

Keep the Kotlin **package** `com.horux.mediahub` for now, so `sharedUI`'s `App.kt` keeps compiling. Rename packages on Day 3 when the real code arrives.

The wizard tests in `sharedLogic/src/*Test` move with the code they test, or get deleted. That's your call with OpenCode.

Then, in `sharedUI/build.gradle.kts`, change `api(project(":sharedLogic"))` to `api(project(":shared:presentation"))`. The Android side is now done: `androidApp` → `sharedUI` → `presentation` → `domain`.

---

## 3. The umbrella module and the iOS side

### Why one framework, not one per module?

This is the key concept today. On Android, ten modules become one APK, and the JVM shares one runtime and one copy of `kotlin.String`. On iOS, **each Kotlin framework is a self-contained binary**:

| Each Kotlin/Native framework contains… | Consequence of linking two |
|---|---|
| its own copy of the Kotlin runtime and garbage collector | two GCs and two runtimes in one app: wasted size and memory |
| its own copy of the standard library and every dependency | `kotlinx.coroutines` is compiled into both |
| its own copy of every Kotlin class it contains | `Greeting` from framework A is **a different type** from `Greeting` from framework B. You can't pass an object from one to the other |

So the rule from Kotlin's docs is: **an app links exactly one Kotlin framework.** If you need several modules visible to Swift, you build an umbrella module that depends on all of them and produces that single framework.

**Android analogy:** imagine shipping an SDK to another company as one AAR. You'd make a "fat AAR" module that bundles your internal modules, because they can't resolve your Gradle graph. Xcode is that other company: it can't read Gradle, it only takes a finished binary.

### What the umbrella's build file needs

| Piece | What it does | Notes |
|---|---|---|
| plugin `kotlinMultiplatform` only | It's an iOS-only KMP module | No Android plugin: Android never depends on it |
| `iosArm64()`, `iosSimulatorArm64()` | The two iOS targets | Same as in Day 1 |
| `binaries.framework { baseName = "Shared"; isStatic = true }` | Produces `Shared.framework` | `baseName` is the Swift module name, so `import Shared` |
| `export(project(":shared:domain"))` and `export(project(":shared:presentation"))` inside the framework block | Puts those modules' **public API** into the Objective-C header | See below |
| `commonMain.dependencies { api(project(":shared:domain")); api(project(":shared:presentation")) }` | Makes them part of the build | `export` only works on `api` dependencies. Gradle fails the build if you `export` an `implementation` one |
| **One** placeholder file, e.g. `src/iosMain/kotlin/…/SharedFramework.kt` (only a `package` line and a comment) | Kotlin/Native skips a module with zero source files: compile and link report `NO-SOURCE`, no `Shared.framework` is produced, and Xcode's copy step fails | Keep logic out of it. It's purely a packaging step |

Where `export` goes is slightly unusual. It sits inside the framework block, so it's per binary, not per module:

```kotlin
iosTarget.binaries.framework {
    baseName = "Shared"
    isStatic = true
    export(project(":shared:domain"))        // these modules' public API
    export(project(":shared:presentation"))  // appears in Shared.h with clean names
}
```

### `export` vs just depending

| Dependency is… | In `Shared.h` |
|---|---|
| `api` **and** `export`ed | Every public class and function, with a clean Swift name |
| a dependency, but not exported | **Only** the types that appear in signatures of exported code, with a longer prefixed name. Everything else is compiled into the binary but invisible to Swift |

**Why `export` requires `api`:** `api` means "consumers of my module see this module's types" (Gradle's API vs implementation separation). Exporting into the header is the strongest form of that: Swift becomes a consumer. Exporting something marked `implementation`, meaning "private to me", is a contradiction, so the Kotlin Gradle plugin refuses.

**Rule of thumb for this project:** export modules whose types Swift touches (domain models, ViewModels and UI state). Don't export `data` when it arrives: Swift should never see repositories or DAOs. Fewer exports also means a smaller header and faster Xcode indexing.

### Static vs dynamic (you're keeping static)

| | Static (`isStatic = true`, this project) | Dynamic |
|---|---|---|
| How it's linked | Copied into the app binary at link time | A separate binary loaded at launch, which must be embedded in the `.app` |
| Launch time | Faster | Slower: the dynamic loader has more work |
| When you'd change it | Rarely | Multiple app extensions sharing one copy (the Phase 4 Share Extension may revisit this) |

### Xcode changes

There are exactly **two** references to `SharedLogic` in the Xcode project. Make both changes in Xcode, not by editing `project.pbxproj` in a text editor:

1. **Build phase.** Target `iosApp` → **Build Phases** → *Compile Kotlin Framework*. Change the last line to:
   ```bash
   ./gradlew :shared:embedAndSignAppleFrameworkForXcode
   ```
2. **Swift import.** In `ContentView.swift`, change `import SharedLogic` to `import Shared`. `Greeting()` keeps its name, because Swift names come from the Kotlin class names, not the module.

### How Xcode finds the framework (no search paths needed)

Neither the project nor `Config.xcconfig` mentions a framework search path. That's because of where `embedAndSignAppleFrameworkForXcode` puts its output. I checked your last build, and it is here:

```
~/Library/Developer/Xcode/DerivedData/iosApp-…/Build/Products/Debug-iphonesimulator/SharedLogic.framework
```

That folder is Xcode's `BUILT_PRODUCTS_DIR`, the place where every target in a build leaves its products. The compiler and linker search it automatically, and Swift's `import` auto-links the module it finds there.

The task reads Xcode's environment variables (`CONFIGURATION`, `SDK_NAME`, `ARCHS`, `BUILT_PRODUCTS_DIR`) to decide what to build and where to copy it. That's why you can't run it from a plain terminal: those variables only exist inside an Xcode build.

**Watch out for leftovers:** the old `SharedLogic.framework` stays in DerivedData until you clean. If you forget to change the import, Xcode may still find the stale framework and build successfully, hiding your mistake. Always clean (⇧⌘K) after renaming a framework.

### Other build settings worth knowing about

- `ENABLE_USER_SCRIPT_SANDBOXING = NO` (Build Settings). Xcode 15+ sandboxes build scripts by default, so a script can only touch files listed as inputs or outputs. Gradle reads the whole repo and writes to `build/` and `~/.gradle`, so the wizard turns the sandbox off. Leave it off.
- The run-script phase must stay **above** *Compile Sources*. Build phases run top to bottom, and Swift can't compile `import Shared` before the framework exists.

---

## 4. Removing `sharedLogic`

When `:shared:domain` and `:shared:presentation` hold all the code:
1. Delete `include(":sharedLogic")` from `settings.gradle.kts`, and add `include(":shared")`, `include(":shared:domain")` and `include(":shared:presentation")`.
2. Delete the `sharedLogic/` folder.
3. Sync Gradle in Android Studio, then:
   ```bash
   ./gradlew :androidApp:assembleDebug
   ./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
   ```
4. In Xcode: ⇧⌘K, then ⌘R.
5. Update `CLAUDE.md` and the README commands that mention `sharedLogic`. Ask me to do this if you like; it's documentation, not code.

---

## 5. Android vs iOS: what you did today, side by side

| Concern | Android | iOS | KMP piece |
|---|---|---|---|
| Unit of reuse | Gradle module → AAR | Kotlin module → klib, packaged into a **framework** | `kotlin { iosArm64() … }` |
| How the app gets shared code | `implementation(project(":sharedUI"))`, transitively | Links **one** prebuilt binary | Umbrella `:shared` + `binaries.framework` |
| Visibility to the app | `api` vs `implementation` | `export(...)` controls the header; everything else is hidden | `export` requires `api` |
| Who triggers the build | Gradle builds everything | Xcode runs a script that calls Gradle | `embedAndSignAppleFrameworkForXcode` |
| Where the output goes | `build/outputs/` | `BUILT_PRODUCTS_DIR` in DerivedData | The task copies it there |
| Release flavor | Build type (debug/release) | Configuration (Debug/Release) | The task builds the matching `debugFramework`/`releaseFramework` from `CONFIGURATION` |

---

## 6. Experiments

Build the header after each change: `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64`, then open `shared/build/bin/iosSimulatorArm64/debugFramework/Shared.framework/Headers/Shared.h`.

1. **What does `export` change?** Remove `export(project(":shared:domain"))` but keep the `api` dependency. Rebuild and search the header for `sayHello` and `GreetingUtilKt`. Are they still there? Now remove `export(project(":shared:presentation"))` instead: what happens to `Greeting` and `Platform`? (Hint: is a type visible if no exported signature mentions it?) Restore both afterwards.
2. **`export` without `api`.** Change the umbrella's `api(project(":shared:domain"))` to `implementation(...)` and keep the `export`. Read the Gradle error carefully; it's one of the clearer ones.
3. **`internal` across modules.** Make `sayHello` `internal` in `:shared:domain`. Does `Greeting` in `:shared:presentation` still compile? Compare with Day 1 experiment 1. `internal` means "this **module**", and you've just made module boundaries real.
4. **Two frameworks, two types.** Thought experiment only, no need to build it: if `presentation` and `domain` each produced their own framework and Swift got a `Greeting` from each, could you pass one into a function expecting the other? Write your answer in the learning log, then check it against the "Choosing a project configuration" page.
5. **Stale framework trap.** After switching to `Shared`, temporarily put `import SharedLogic` back and build **without** cleaning. Then clean (⇧⌘K) and build again. Explain the difference.
6. **Dependency graph.** Run `./gradlew :androidApp:dependencies --configuration debugRuntimeClasspath | grep "project :"` and find `:shared:presentation` and `:shared:domain`. They arrive transitively through `sharedUI`, and `:shared` is absent. That confirms the umbrella is iOS-only.

---

## 7. Test ideas (write with OpenCode)

- Move `SharedLogicCommonTest` to `:shared:domain`'s `commonTest`: `sayHello("X")` returns `"Hello, X!"`.
- In `:shared:presentation`'s `commonTest`, check that `Greeting().greet()` starts with `"Hello, "`. It's a cross-module test that runs on both JVM and iOS.
- Run everything with `./gradlew allTests`. Notice that `:shared` (the umbrella) has no tests: there's nothing in it to test.

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| Gradle: "…cannot be exported because it's not an api dependency" (or similar) | `export(...)` on an `implementation` dependency | Use `api(...)` in the umbrella's `commonMain.dependencies` |
| Xcode: "No such module 'Shared'" | The build phase still calls `:sharedLogic:…`, the Gradle task failed, or the run-script phase sits below *Compile Sources* | Check the build phase text and order, then read the Run Script log (⌘9) |
| Xcode builds, but with the old framework | Stale `SharedLogic.framework` in DerivedData | ⇧⌘K. If that's not enough, delete DerivedData (Xcode → Settings → Locations → arrow next to DerivedData) |
| Swift: "Cannot find 'Greeting' in scope" (or similar) | The module that declares it isn't exported | Add the missing `export(project(...))` for that module |
| Gradle: namespace clash or "Namespace … is used in multiple modules" | Two Android modules share a `namespace` | One namespace per module (`…shared.domain`, `…shared.presentation`) |
| Gradle can't find `:shared:domain` | Missing `include` in `settings.gradle.kts`, or the folder isn't `shared/domain/` | Check both, then sync |
| Android Studio shows red imports after the move | IDE index lag after module changes | File → Sync Project with Gradle Files. Running the build is the real test |
| Xcode: "A problem was found with the configuration of task ':shared:assembleDebugAppleFrameworkForXcodeIosSimulatorArm64' (type 'FrameworkCopy')" | The umbrella has no source files, so `linkDebugFrameworkIosSimulatorArm64` is `NO-SOURCE` and there's no framework to copy | Add one placeholder `.kt` file to the umbrella's `iosMain` (section 3). Check with `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64 --console=plain`: the link task must say something other than `NO-SOURCE` |
| Kotlin/Native: "IrPropertySymbolImpl is already bound" at the link step | The same class (same package and name) exists in two modules that are linked into one framework | Each file lives in exactly one module |
| Linker: duplicate symbols, or two Kotlin runtimes | Two Kotlin frameworks linked into the app | Link only `Shared`. Exactly one Kotlin framework per app |

---

## Done when

- [ ] `day-1` tag exists, and `day-2` is tagged at the end of the day
- [ ] `settings.gradle.kts` includes `:shared`, `:shared:domain` and `:shared:presentation`, and no `:sharedLogic`
- [ ] Both apps build after a clean, and Swift imports only `Shared`
- [ ] You can explain, without notes: why one framework, what `export` does, and why it needs `api`
- [ ] Experiments 1–3 done (4–6 if time allows)
- [ ] Learning log entry: the Android vs iOS difference that surprised you most today

**Cut if behind:** convention plugins (`build-logic/`). Copy-paste the module build config for now; the duplication is three files.

## Reading

Read the 📖 items **during block 1**, before you create any module. The full list with checkboxes is in [READING_LIST.md → Day 2](../READING_LIST.md#day-2-modules-and-the-umbrella-framework).

📖 Before you start
- [Hierarchical project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-hierarchy.html): how `iosMain` covers both iOS targets
- [Build final native binaries](https://kotlinlang.org/docs/multiplatform/multiplatform-build-native-binaries.html): frameworks, `export(...)`, static vs dynamic. **The core page for section 3**

🔧 While building
- [Choosing a project configuration](https://kotlinlang.org/docs/multiplatform/multiplatform-project-configuration.html): module layouts and the single-framework rule (experiment 4)
- [Adding dependencies on multiplatform libraries](https://kotlinlang.org/docs/multiplatform/multiplatform-add-dependencies.html): per-source-set dependencies, including project dependencies
- [Java Library plugin: API and implementation separation](https://docs.gradle.org/current/userguide/java_library_plugin.html): why `export` requires `api`
- [Version catalogs](https://docs.gradle.org/current/userguide/version_catalogs.html): how `libs.versions.toml` works
- [Running custom scripts during a build](https://developer.apple.com/documentation/xcode/running-custom-scripts-during-a-build): the build phase you edit today

🔭 Go deeper: [Sharing build logic between subprojects](https://docs.gradle.org/current/userguide/sharing_build_logic_between_subprojects.html) (convention plugins, your future `build-logic/`) and [Customizing the build schemes for a project](https://developer.apple.com/documentation/xcode/customizing-the-build-schemes-for-a-project).

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
