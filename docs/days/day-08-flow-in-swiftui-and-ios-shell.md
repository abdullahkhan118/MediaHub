# Day 8: iOS 1 — Kotlin Flow in SwiftUI and the SwiftUI Shell

> **On hold (2026-12-02).** The project runs the shared Compose UI on iOS for now, and SwiftUI work is parked until the hybrid phase. Keep this guide as reference. Before using it, re-check versions and the iOS setup (`MainViewController`, umbrella wrappers).


**Goal for today:** the shared `LibraryViewModel` drives a SwiftUI app. The iOS app stops showing `Greeting` and shows the real library, with the five-tab shell and the Home and Library screens.

By the end of the day you should understand:
1. why a Kotlin `Flow` can't simply be iterated in Swift, and what SKIE / KMP-NativeCoroutines generate to fix it,
2. who owns a Kotlin `ViewModel` on iOS, and who clears it,
3. how Koin is started from Swift, and how the iOS app gets the same object graph as Android.

**Timebox:** one day, the densest of the plan. The plan allows the iOS block to grow; if today runs over, Home moves to Day 9.

| Block | Time | What |
|---|---|---|
| 1 | 1 h | Read the 📖 items (Swift concurrency first) |
| 2 | 1 h | The bridge-less attempt, then choose and add a bridge |
| 3 | 1 h | Umbrella: link data, `initKoin()`, a ViewModel accessor |
| 4 | 3 h | SwiftUI: theme, `TabView` + `NavigationStack`, Library grid, Home |
| 5 | 1 h | Experiments, learning log, commit + `day-8` tag |

---

## 1. The problem: Flow in Swift

From Day 1's cheat sheet: `Flow<T>` reaches Swift as an opaque `Kotlinx_coroutines_coreFlow` with a `collect(collector:completionHandler:)` method.

| What you want in Swift | What you get without a bridge |
|---|---|
| `for await state in vm.uiState { … }` | Implement a `FlowCollector` class by hand; values arrive as `Any?` (generics are lost on protocols) |
| Cancel when the view disappears | No cancellation: the collection runs until the ViewModel's scope dies |
| Exhaustive `switch` over `LibraryListState` | `if let c = state.list as? LibraryListState.Content` chains |

**Bridge-less attempt (1 h max):** write a `FlowCollector` in Swift that prints each `LibraryUiState`. Feel the two problems (types, cancellation), then stop. That's the whole lesson.

### Choose a bridge (both support Kotlin 2.4.21; checked 2026-12-01)

| | SKIE 0.10.16 | KMP-NativeCoroutines 1.0.7 |
|---|---|---|
| What it is | A compiler plugin that rewrites the generated Swift API | Annotations + a KSP processor + a small Swift library |
| Flow in Swift | `for await state in vm.uiState` directly (`AsyncSequence`) | `asyncSequence(for: vm.uiStateFlow)` (or Combine/RxSwift adapters) |
| Sealed types | **Exhaustive Swift enums** (`switch onEnum(of: state.list)`) | Unchanged (`as?` chains) |
| Enums, default args | Real Swift enums; default arguments supported | Unchanged |
| Setup | Gradle plugin on the umbrella | Annotate (`@NativeCoroutinesState`), KSP per target, Swift package in Xcode |
| Kotlin version coupling | Each SKIE release supports specific Kotlin versions | Artifacts suffixed per Kotlin version (`-kotlin-2.5.0-RC`) |

Suggested: **SKIE**, because it also fixes sealed types and enums, which MediaHub uses everywhere. Write your choice and the reason in the learning log (the plan asks for it).

---

## 2. Wiring the iOS composition root

### The umbrella gets `:shared:di` (not exported)

```kotlin
// shared/build.gradle.kts (umbrella)
commonMain.dependencies {
    api(project(":shared:domain")); api(project(":shared:presentation"))
    implementation(project(":shared:di"))   // brings data + auth transitively; linked into Shared.framework, NOT exported
}
```

`implementation` + no `export`: data's and auth's code is in the binary, but their classes aren't in `Shared.h`. They're `internal` since Day 4 anyway, so Swift couldn't use them even if they were. Check after building.

### Koin from Swift

In the umbrella's `iosMain` (finally some real code in that module):

| Kotlin (`iosMain`) | Called from Swift |
|---|---|
| `fun initKoin(platform: IosPlatform)` → `startKoin { modules(sharedModules + iosPlatformModule(platform)) }`. `sharedModules` comes from `:shared:di`, the same list Android uses. `iosPlatformModule` binds `platform.storage` etc. | `iOSApp.init()` |
| `class IosPlatform(val storage: StorageInfoProvider, val credentials: CredentialStore, val biometrics: BiometricAuth)` | Swift passes its implementations (Day 9; today, simple stubs) |
| `object ViewModels : KoinComponent { fun library(): LibraryViewModel = get() }` | `ViewModels.shared.library()` |

### Who owns and clears the ViewModel

On Android, `ViewModelStoreOwner` creates and clears it. On iOS:

```swift
@Observable @MainActor
final class LibraryModel {
    private(set) var state: LibraryUiState
    private let vm = ViewModels.shared.library()
    init() { state = vm.uiState.value }
    func start() async { for await s in vm.uiState { state = s } }   // SKIE: AsyncSequence
    func send(_ e: LibraryUiEvent) { vm.onEvent(event: e) }
    deinit { /* clear the Kotlin ViewModel: see below */ }
}
```

- The **view** owns the model: `@State private var model = LibraryModel()`.
- `.task { await model.start() }` on the view: SwiftUI cancels the task when the view disappears, which cancels the `for await`, which stops collecting, and `WhileSubscribed(5 s)` stops the upstream. The same chain as `collectAsStateWithLifecycle`.
- **Clearing:** `ViewModel.clear()` isn't public API. The supported way is a `ViewModelStore` (public, has `clear()`): give each Swift model its own store, put the Kotlin ViewModel in it, and call `store.clear()` in `deinit`. Wrap that in a small Kotlin helper in `iosMain` so Swift doesn't need the lifecycle types. Write down how you did it.

---

## 3. SwiftUI shell and screens

### Compose → SwiftUI, for what you built on Day 3

| Compose (`:shared:ui`) | SwiftUI |
|---|---|
| `MediaHubTheme` (color scheme, shapes) | An asset-catalog **AccentColor** + `extension Color { static let mhTeal = … }`, `.tint(.mhTeal)` at the root |
| `Scaffold` + `NavigationBar` | `TabView { … .tabItem { Label("Library", systemImage: "house") } }` |
| One back stack per tab | One `NavigationStack(path:)` **inside** each tab |
| `LazyVerticalGrid(GridCells.Fixed(3))` | `LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 3))` |
| `items(key = { it.id.value })` | `ForEach(items, id: \.id.value)` |
| Pill `FilterChip` row in `horizontalScroll` | `ScrollView(.horizontal) { HStack { ForEach(LibraryFilter.entries …) { Button … .background(Capsule()…) } } }` |
| `when (list)` over `LibraryListState` | `switch onEnum(of: state.list)` (SKIE) |
| `rememberSaveable` search text | `@State var query` + `.searchable(text:)` |
| `stringResource(Res.string…)` | `Localizable.xcstrings` (String Catalog) |
| Material icons (vector XML) | **SF Symbols** (`Image(systemName: "magnifyingglass")`) |
| `formatByteSize` | The same Kotlin function: `ByteSizeFormatterKt.formatByteSize(bytes:)` |

**Today's screens:** the tab shell (other tabs: a `Text` placeholder), **Library** (top bar via `.navigationTitle` + `.toolbar`, chips, grid, states), and **Home** (stats from `LibraryStats`, quick actions, recent media). Detail can be a simple pushed view showing the name, if time allows.

---

## 4. Android vs iOS: today's concepts

| Concern | Android | iOS |
|---|---|---|
| Observe state | `collectAsStateWithLifecycle()` | `for await` in `.task` (bridge) into an `@Observable` |
| Stop when hidden | Lifecycle STARTED | `.task` cancellation |
| ViewModel lifetime | `ViewModelStoreOwner` | Swift model's `deinit` → `ViewModelStore.clear()` |
| DI start | `Application.onCreate` → `startKoin` | `App.init` → `initKoin(platform:)` |
| Tabs + stacks | `NavigationBar` + per-tab stacks | `TabView` + per-tab `NavigationStack` |

---

## 5. Experiments

1. **Header before and after the bridge.** Diff `Shared.h` (and SKIE's generated Swift) for `LibraryListState` and `uiState`.
2. **Cancellation.** Add `onCompletion { println("stopped") }` to the repository flow. Switch tabs away from Library and wait 5 s. Does "stopped" print? Remove `.task` and use `Task { }` in `init` instead: what changes?
3. **Data not exported.** Search `Shared.h` for `InMemoryMediaRepository`/`RoomMediaRepository`, `SeedMedia` and `Koin`. Which Koin names (if any) leak through the `ViewModels : KoinComponent` facade, and why?
4. **Main thread.** Print `Thread.isMainThread` inside the `for await` loop. Which Kotlin dispatcher made that true?

---

## 6. Test ideas

No new Kotlin tests needed (the shared ViewModel is already tested on the iOS simulator). Optional: an XCTest for `LibraryModel` that sends `FilterSelected` and waits for the state; compare the experience with `runTest`.

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| SKIE build error after a Kotlin bump | SKIE version doesn't support that Kotlin version | Use the SKIE release that lists your Kotlin version |
| "'Visibility' is ambiguous" | SwiftUI type name clash | Already avoided: `MediaVisibility` (Day 3) |
| State never updates | Collection started outside `.task`, or on a deallocated model | `.task { await model.start() }`; model owned by `@State` |
| Purple "Publishing changes from background threads" warning | Mutating `@Observable` off the main actor | `@MainActor` on the model (the Kotlin side already emits on main) |
| `KoinApplication has not been started` from Swift | `initKoin` not called before the first `ViewModels` access | Call it in `App.init()` |
| Two Kotlin runtimes / duplicate symbols | Linking another Kotlin framework | Still exactly one: `Shared` |

---

## Done when

- [ ] Both platforms show the same library from the same ViewModel; the filter chips behave the same
- [ ] The iOS app has the five-tab shell; Library and Home are SwiftUI
- [ ] The Kotlin ViewModel is cleared when its SwiftUI screen goes away (verified with a log)
- [ ] Learning log: bridge choice and ViewModel-ownership decision
- [ ] Committed and tagged `day-8`

**Cut if behind:** the bridge-less attempt (read about it instead), Home (move to Day 9).

## Reading

📖 Before you start
- [Concurrency (Swift book)](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/concurrency/): `async`/`await`, `Task`, `AsyncSequence`
- [Managing model data in your app](https://developer.apple.com/documentation/swiftui/managing-model-data-in-your-app): `@Observable` + `@State`
- [SKIE: Flows](https://skie.touchlab.co/features/flows) **and** [KMP-NativeCoroutines](https://github.com/rickclephas/KMP-NativeCoroutines): read both before choosing

🔧 While building
- [SKIE introduction](https://skie.touchlab.co/intro) and [SKIE: Sealed classes](https://skie.touchlab.co/features/sealed)
- [Observation](https://developer.apple.com/documentation/observation), [State](https://developer.apple.com/documentation/swiftui/state), [AsyncSequence](https://developer.apple.com/documentation/swift/asyncsequence)
- [TabView](https://developer.apple.com/documentation/swiftui/tabview), [NavigationStack](https://developer.apple.com/documentation/swiftui/navigationstack), [LazyVGrid](https://developer.apple.com/documentation/swiftui/lazyvgrid)
- [Koin for Kotlin Multiplatform](https://insert-koin.io/docs/reference/koin-mp/kmp/): starting Koin on iOS

🔭 Go deeper: [SwiftUI tutorials](https://developer.apple.com/tutorials/swiftui) and [Interoperability with Swift/Objective-C](https://kotlinlang.org/docs/native-objc-interop.html).

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
