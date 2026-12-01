# Reading List: 10-Day Plan

Official documentation for each day of [START_PLAN.md](START_PLAN.md). All links were checked on **2026-12-01**. If one breaks, search the page title on the same site.

## How to use this list

> **Section names follow the original plan.** After the 2026-12-01 re-plan (features first, SwiftUI last), [START_PLAN.md](START_PLAN.md) links each day to the sections it uses: Koin → Day 4, Persistence → Day 5, Secure storage → Day 6, Biometrics → Day 7, and the Swift/SwiftUI parts of every section → Days 8–10. Each day's guide in `docs/days/` has its own checked Reading list.

Each day has three tiers:
- **📖 Before you start** (about 30–60 min): read these first, before writing code. They give you the mental model.
- **🔧 While building**: reference pages. Open them when you reach that part of the day.
- **🔭 Go deeper** (optional): for evenings, or if you finish early.

**Building the reading habit**
- Read the 📖 items *before* asking Claude or searching for snippets. Official docs first, then answers.
- After each 📖 item, write **three bullet points** in `docs/learning-log.md`: one thing you learned, one thing that maps onto Android, and one question.
- On the Apple side, read the **code listings** carefully. Apple's docs teach mostly through examples, and reading Swift is how you get fluent in it.
- Tick the boxes as you go.

---

## Day 1: Environment, and how KMP reaches iOS

📖 **Before you start**
- [ ] [Kotlin Multiplatform: Get started](https://kotlinlang.org/docs/multiplatform/get-started.html). The official entry point for KMP.
- [ ] [Basics of project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-discover-project.html). Targets, source sets and `commonMain`: the vocabulary for the whole project.
- [ ] [A Swift Tour](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/guidedtour/). Swift in one long page. Read it with the Kotlin ↔ Swift table from the Day 1 guide next to you.

🔧 **While building**
- [ ] [Expected and actual declarations](https://kotlinlang.org/docs/multiplatform/multiplatform-expect-actual.html). The rules behind `Platform.kt` and its `actual`s.
- [ ] [Interoperability with Swift/Objective-C](https://kotlinlang.org/docs/native-objc-interop.html). **Key page.** Explains every name you'll see in the generated header (`GreetingUtilKt`, `Platform_iosKt`, …).
- [ ] [Direct integration with Xcode](https://kotlinlang.org/docs/multiplatform/multiplatform-direct-integration.html). How `embedAndSignAppleFrameworkForXcode` works.
- [ ] [Projects and workspaces (Xcode)](https://developer.apple.com/documentation/xcode/projects-and-workspaces). The Xcode equivalent of learning the Gradle project model.
- [ ] [Downloading and installing additional Xcode components](https://developer.apple.com/documentation/xcode/downloading-and-installing-additional-xcode-components). Installing simulator runtimes.
- [ ] [Android Gradle plugin for KMP](https://developer.android.com/kotlin/multiplatform/plugin). The `com.android.kotlin.multiplatform.library` plugin your modules use, and why tests are `androidHostTest` / `androidDeviceTest`.

🔭 **Go deeper**
- [ ] [SwiftUI Tutorials](https://developer.apple.com/tutorials/swiftui). Apple's official hands-on course. Do the first chapter this week.
- [ ] [Develop in Swift tutorials](https://developer.apple.com/tutorials/develop-in-swift). A beginner path that teaches Swift and Xcode together.
- [ ] [Structures and Classes](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/classesandstructures/). Value vs reference types, the biggest mindset shift from Kotlin.
- [ ] [Kotlin Multiplatform on Android Developers](https://developer.android.com/kotlin/multiplatform). Google's view of KMP, and which Jetpack libraries support it.

---

## Day 2: Modules and the umbrella framework

📖 **Before you start**
- [ ] [Hierarchical project structure](https://kotlinlang.org/docs/multiplatform/multiplatform-hierarchy.html). How `iosMain` covers both iOS targets, and the default hierarchy template.
- [ ] [Build final native binaries](https://kotlinlang.org/docs/multiplatform/multiplatform-build-native-binaries.html). Frameworks, `export(...)`, and static vs dynamic. **Core to today's decision.**

🔧 **While building**
- [ ] [Adding dependencies on multiplatform libraries](https://kotlinlang.org/docs/multiplatform/multiplatform-add-dependencies.html). Per-source-set dependencies.
- [ ] [Choosing a project configuration](https://kotlinlang.org/docs/multiplatform/multiplatform-project-configuration.html). Module layouts and how to structure the iOS framework.
- [ ] [Java Library plugin: API and implementation separation](https://docs.gradle.org/current/userguide/java_library_plugin.html). Why `export` requires `api`.
- [ ] [Version catalogs](https://docs.gradle.org/current/userguide/version_catalogs.html). How `libs.versions.toml` works.
- [ ] [Running custom scripts during a build](https://developer.apple.com/documentation/xcode/running-custom-scripts-during-a-build). Xcode build phases; you'll edit one today.

🔭 **Go deeper**
- [ ] [Sharing build logic between subprojects](https://docs.gradle.org/current/userguide/sharing_build_logic_between_subprojects.html). Convention plugins (`build-logic/`).
- [ ] [Customizing the build schemes for a project](https://developer.apple.com/documentation/xcode/customizing-the-build-schemes-for-a-project). Xcode's equivalent of run configurations.

---

## Day 3: Domain model and the first shared ViewModel

📖 **Before you start**
- [ ] [State holders and UI state](https://developer.android.com/topic/architecture/ui-layer/stateholders). Familiar from Android; it's the pattern you'll now share with iOS.
- [ ] [ViewModel for KMP](https://developer.android.com/kotlin/multiplatform/viewmodel). How `androidx.lifecycle.ViewModel` works in `commonMain`, and what iOS needs.
- [ ] [Share code on platforms](https://kotlinlang.org/docs/multiplatform/multiplatform-share-on-platforms.html). What belongs in `commonMain` vs platform code.

🔧 **While building**
- [ ] [Domain layer](https://developer.android.com/topic/architecture/domain-layer). Use cases, and why they're optional on Android but central here.
- [ ] [Sealed classes and interfaces](https://kotlinlang.org/docs/sealed-classes.html), [Inline value classes](https://kotlinlang.org/docs/inline-classes.html), and [Data classes](https://kotlinlang.org/docs/data-classes.html). The building blocks of the domain model.
- [ ] [`kotlin.time.Instant`](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.time/-instant/) and [`kotlin.uuid.Uuid`](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.uuid/-uuid/). Stdlib replacements for `java.time` and `java.util.UUID`.
- [ ] [kotlinx-datetime](https://github.com/Kotlin/kotlinx-datetime). Calendar types (time zones, `LocalDate`) for display on Day 7; its README explains `Instant` moving into the stdlib.
- [ ] [Interoperability with Swift/Objective-C](https://kotlinlang.org/docs/native-objc-interop.html). How each model type looks from Swift.
- [ ] [Choosing between structures and classes](https://developer.apple.com/documentation/swift/choosing-between-structures-and-classes) and [Enumerations (Swift book)](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/enumerations/). How Swift would model this natively.
- [ ] [Serialization](https://kotlinlang.org/docs/serialization.html). kotlinx.serialization basics.
- [ ] [StateFlow and SharedFlow](https://developer.android.com/kotlin/flow/stateflow-and-sharedflow).
- [ ] [Run tests (KMP)](https://kotlinlang.org/docs/multiplatform/multiplatform-run-tests.html). `commonTest` on every target.
- [ ] [Testing coroutines](https://developer.android.com/kotlin/coroutines/test) and the [kotlinx-coroutines-test API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-test/). Needed for reviewing the tests you write with OpenCode. Optionally [Turbine](https://github.com/cashapp/turbine) for Flow assertions.

🔭 **Go deeper**
- [ ] [Asynchronous Flow](https://kotlinlang.org/docs/flow.html). The full Flow guide; worth reading before Day 4.
- [ ] [Observation](https://developer.apple.com/documentation/observation) and [Structures and classes (Swift book)](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/classesandstructures/). The native iOS side of state holders and models.

---

## Day 4: Kotlin Flow in SwiftUI

📖 **Before you start**
- [ ] [Concurrency (Swift book)](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/concurrency/). `async`/`await`, `Task`, actors and `AsyncSequence`: what a Flow must turn into.
- [ ] [Managing model data in your app](https://developer.apple.com/documentation/swiftui/managing-model-data-in-your-app). SwiftUI's version of "ViewModel + state", with the `@Observable` approach.
- [ ] [SKIE: Flows](https://skie.touchlab.co/features/flows) **and** [KMP-NativeCoroutines](https://github.com/rickclephas/KMP-NativeCoroutines). Read both before choosing, and check each one's Kotlin version support.

🔧 **While building**
- [ ] [Observation framework](https://developer.apple.com/documentation/observation). `@Observable`.
- [ ] [State](https://developer.apple.com/documentation/swiftui/state). Who owns a view model in SwiftUI.
- [ ] [SKIE: Sealed classes](https://skie.touchlab.co/features/sealed). Exhaustive `switch` over Kotlin sealed types.
- [ ] [Use Kotlin coroutines with lifecycle-aware components](https://developer.android.com/topic/libraries/architecture/coroutines). The Android side: `collectAsStateWithLifecycle` and `repeatOnLifecycle`.
- [ ] [Interop: suspending functions](https://kotlinlang.org/docs/native-objc-interop.html). Revisit the suspend and Flow sections of the Day 1 key page.

🔭 **Go deeper**
- [ ] [Swift export (experimental)](https://kotlinlang.org/docs/native-swift-export.html). Where Kotlin → Swift interop is heading.
- [ ] [Kotlin/Native memory management](https://kotlinlang.org/docs/native-memory-manager.html). How Kotlin objects live inside a Swift app.

---

## Day 5: Koin, and Swift implementing Kotlin

📖 **Before you start**
- [ ] [Koin for Kotlin Multiplatform](https://insert-koin.io/docs/reference/koin-mp/kmp/). Module setup and starting Koin on iOS.
- [ ] [Protocols (Swift book)](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/protocols/). Kotlin interfaces arrive in Swift as protocols, and today you implement one.

🔧 **While building**
- [ ] [Koin and Compose](https://insert-koin.io/docs/reference/koin-compose/compose/). `koinViewModel()`.
- [ ] [Verifying your Koin configuration](https://insert-koin.io/docs/reference/koin-test/verify/).
- [ ] [Use platform-specific APIs](https://kotlinlang.org/docs/multiplatform/multiplatform-connect-to-apis.html). `expect`/`actual` vs interfaces with DI, which is today's trade-off.
- [ ] [FileManager](https://developer.apple.com/documentation/foundation/filemanager) and [volumeAvailableCapacityForImportantUsage](https://developer.apple.com/documentation/foundation/urlresourcevalues/volumeavailablecapacityforimportantusage). The iOS side of the storage card.
- [ ] [StatFs](https://developer.android.com/reference/android/os/StatFs). The Android side.

🔭 **Go deeper**
- [ ] [Automatic Reference Counting](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/automaticreferencecounting/). Swift objects held by Kotlin (and the other way round) need care with retain cycles.

---

## Day 6: Design system and app shell

📖 **Before you start**
- [ ] [Human Interface Guidelines](https://developer.apple.com/design/human-interface-guidelines/). Skim the foundations. iOS users expect iOS conventions, so don't copy Material onto iOS blindly.
- [ ] [HIG: Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars). The guidelines for today's shell.

🔧 **While building**
- [ ] [Material Design 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3) and [Custom design systems in Compose](https://developer.android.com/develop/ui/compose/designsystems/custom).
- [ ] [Material 3 guidelines](https://m3.material.io/).
- [ ] [TabView](https://developer.apple.com/documentation/swiftui/tabview) and [NavigationStack](https://developer.apple.com/documentation/swiftui/navigationstack).
- [ ] [ViewModifier](https://developer.apple.com/documentation/swiftui/viewmodifier). How to build reusable styles in SwiftUI.
- [ ] [Environment](https://developer.apple.com/documentation/swiftui/environment). SwiftUI's `CompositionLocal`, used for theme values.
- [ ] [Navigation with Compose](https://developer.android.com/develop/ui/compose/navigation).
- [ ] [Previews in Xcode](https://developer.apple.com/documentation/swiftui/previews-in-xcode) vs [Compose previews](https://developer.android.com/develop/ui/compose/tooling/previews).

---

## Day 7: Library and Dashboard screens

📖 **Before you start**
- [ ] [Lists and grids (Compose)](https://developer.android.com/develop/ui/compose/lists). Refresh what you know.
- [ ] [LazyVGrid](https://developer.apple.com/documentation/swiftui/lazyvgrid). The SwiftUI equivalent; compare the APIs side by side.

🔧 **While building**
- [ ] [AsyncImage](https://developer.apple.com/documentation/swiftui/asyncimage).
- [ ] [Coil](https://coil-kt.github.io/coil/). Image loading on Android (it also supports KMP).
- [ ] [searchable(text:placement:prompt:)](https://developer.apple.com/documentation/swiftui/view/searchable(text:placement:prompt:)). Search on iOS.
- [ ] [Binding](https://developer.apple.com/documentation/swiftui/binding). Passing chip-selection state down to child views.

🔭 **Go deeper**
- [ ] [Compose performance](https://developer.android.com/develop/ui/compose/performance). For the 5,000-item scrolling experiment.

---

## Day 8: Persistence

📖 **Before you start**
- [ ] [Room for KMP](https://developer.android.com/kotlin/multiplatform/room). **Key page.** Setup, the database builder per platform, and the SQLite driver.
- [ ] [Multiplatform Settings](https://github.com/russhwolf/multiplatform-settings). Key/value preferences: `SharedPreferences` on Android, `NSUserDefaults` on iOS.

🔧 **While building**
- [ ] [Migrating Room databases](https://developer.android.com/training/data-storage/room/migrating-db-versions).
- [ ] [UserDefaults](https://developer.apple.com/documentation/foundation/userdefaults). What Multiplatform Settings uses on iOS, and why it must never hold secrets.
- [ ] [DataStore](https://developer.android.com/topic/libraries/architecture/datastore). An alternative; also used tomorrow for encrypted values.

---

## Day 9: Secure storage and PIN

📖 **Before you start**
- [ ] [Android Keystore system](https://developer.android.com/privacy-and-security/keystore). Familiar ground; read it with today's iOS comparison in mind.
- [ ] [Keychain services](https://developer.apple.com/documentation/security/keychain-services). **Key page.** The iOS equivalent, though it works very differently: it's a database of secrets, not just keys.
- [ ] [OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html). How to store a PIN verifier (Argon2id, scrypt, PBKDF2).

🔧 **While building**
- [ ] [kSecAttrAccessibleWhenUnlockedThisDeviceOnly](https://developer.apple.com/documentation/security/ksecattraccessiblewhenunlockedthisdeviceonly). The accessibility class the plan requires.
- [ ] [Storing keys in the keychain](https://developer.apple.com/documentation/security/storing-keys-in-the-keychain).
- [ ] [CryptoKit](https://developer.apple.com/documentation/cryptokit). Apple's modern crypto API.
- [ ] [Cryptography (Android)](https://developer.android.com/privacy-and-security/cryptography). Recommended algorithms.
- [ ] [Capabilities (Xcode)](https://developer.apple.com/documentation/xcode/capabilities). Keychain sharing and App Groups, needed later for the Share Extension.

🔭 **Go deeper**
- [ ] [OWASP MASVS](https://mas.owasp.org/MASVS/). The standard behind the project's security-audit skills.

---

## Day 10: Biometrics, auto-lock, and Settings

📖 **Before you start**
- [ ] [Show a biometric authentication dialog](https://developer.android.com/identity/sign-in/biometric-auth). `BiometricPrompt`, including `CryptoObject`.
- [ ] [Logging a user into your app with Face ID or Touch ID](https://developer.apple.com/documentation/localauthentication/logging-a-user-into-your-app-with-face-id-or-touch-id). The iOS walkthrough.
- [ ] [Accessing keychain items with Face ID or Touch ID](https://developer.apple.com/documentation/localauthentication/accessing-keychain-items-with-face-id-or-touch-id). **Key page.** Biometrics that actually protect a secret, rather than just returning a yes/no answer that can be bypassed.

🔧 **While building**
- [ ] [LocalAuthentication](https://developer.apple.com/documentation/localauthentication) and [LAContext](https://developer.apple.com/documentation/localauthentication/lacontext).
- [ ] [SecAccessControl](https://developer.apple.com/documentation/security/secaccesscontrol). Binding a keychain item to biometrics.
- [ ] [NSFaceIDUsageDescription](https://developer.apple.com/documentation/bundleresources/information-property-list/nsfaceidusagedescription). Without this `Info.plist` key, Face ID crashes the app.
- [ ] [ScenePhase](https://developer.apple.com/documentation/swiftui/scenephase) vs [ProcessLifecycleOwner](https://developer.android.com/reference/androidx/lifecycle/ProcessLifecycleOwner). Detecting when the app goes to the background, for auto-lock.

🔭 **Go deeper**
- [ ] [Migrate an existing app to KMP](https://developer.android.com/kotlin/multiplatform/migrate). Useful perspective for your day job after these 10 days.
