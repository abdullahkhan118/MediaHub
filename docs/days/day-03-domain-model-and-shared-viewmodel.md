# Day 3: Domain Model, Data Module, and the First Shared ViewModel

**Goal for today:**
- the README §5 models, a repository interface and two use cases in `:shared:domain`,
- a new `:shared:data` module with the repository's default implementation (in memory, with seed data),
- a `LibraryViewModel` in `:shared:presentation` that exposes **one** `StateFlow<LibraryUiState>` and knows only use cases, never a repository.

By the end of the day you should understand:
1. which Kotlin features make a good *shared* model, and how each one looks from Swift,
2. why presentation depends on domain but never on data, and who connects them,
3. why the ViewModel exposes one `StateFlow` and takes events through one function, and how it behaves without an Android lifecycle around it.

**Timebox:** one day. There's no UI today. Both apps keep showing the `Greeting` sample until Day 4 puts the library list on screen. Your proof that it works is tests passing on JVM **and** on the iOS simulator.

| Block | Time | What |
|---|---|---|
| 0 | 15 min | Housekeeping from Day 2 |
| 1 | 1 h | Read the 📖 items, study the class diagrams (section 2) and adjust them on paper |
| 2 | 1.5 h | Dependencies, then the domain model |
| 3 | 1.5 h | Repository interface and use cases (domain), then `:shared:data` and `DefaultMediaRepository` |
| 4 | 2 h | `LibraryViewModel`: state, events, the Flow pipeline |
| 5 | 1 h | Experiments (the header is the interesting part) |
| 6 | 1 h | Tests with OpenCode, learning log, commit + `day-3` tag |

---

## 0. Housekeeping

- **Skills leak.** Revert the `.claude/skills/` "resources" → "composeResources" rename from the Day 2 commit with `git restore --source=day-1 -- .claude/skills/`, and commit that separately.
- **Wizard tests.** `SharedLogic*Test` files still sit in both layer modules and test `Greeting`/`1 + 2`. Delete them, or leave them until Day 4 when `Greeting` goes. Today's real tests replace them either way.
- **Keep `Greeting` for now.** `App.kt` and `ContentView.swift` still call it. Delete `Greeting`, `GreetingUtil` and `Platform` on Day 4, when both UIs switch to the library list. That way both apps keep building tonight.

---

## 1. Modules and packages

### The module graph after today

```
                      ┌──────────────► :shared:domain ◄──────────────┐
                      │ api              (models, MediaRepository     │ api
                      │                   interface, use cases)       │
          :shared:presentation                                  :shared:data
          (LibraryViewModel, UiState,                           (DefaultMediaRepository,
           UiEvent — NO repository)                              seed data)
                      ▲                                               ▲
                      │ api                                           │
                  :shared:ui ◄── androidApp ──────────(Day 4)─────────┘
                                 (composition root: builds the repository,
                                  the use cases and the ViewModel)
```

- **Presentation never sees data.** The ViewModel's constructor takes **use cases**. The use cases take the `MediaRepository` **interface** from domain. Only the composition root knows that the interface is implemented by `DefaultMediaRepository`.
- **The composition root** is the place that calls the constructors: `androidApp` on Android, and on iOS (Day 4) a small factory in the umbrella's `iosMain`. On Day 5, Koin modules replace those hand-written constructor calls, and the graph stays the same.
- **iOS and data.** The umbrella will depend on `:shared:data` with `implementation` and **no `export`** (Day 4). Data's code is linked into `Shared.framework`, but Swift never sees `DefaultMediaRepository`. This is the CLAUDE.md rule "Swift should never see data".
- **Today nobody depends on `:shared:data`** except its own tests. Wiring it into the apps is Day 4.

### Packages

```
:shared:domain        com.horux.mediahub.domain
                      ├── model/        MediaId, MediaItem, MediaType, MediaSource, GeoInfo, PlaceLabel, MediaVisibility, LibraryStats
                      ├── repository/   MediaRepository        (interface only)
                      └── usecase/      GetLibraryUseCase, GetLibraryStatsUseCase

:shared:data          com.horux.mediahub.data
                      └── repository/   DefaultMediaRepository, SeedMedia (internal)

:shared:presentation  com.horux.mediahub.presentation
                      └── library/      LibraryViewModel, LibraryUiState, LibraryListState, LibraryUiEvent, LibraryFilter
```

### Creating `:shared:data`

Same recipe as `:shared:domain` on Day 2:

| Setting | Value | Why |
|---|---|---|
| `settings.gradle.kts` | `include(":shared:data")` | Folder `shared/data/` |
| Plugins | `kotlinMultiplatform` + `androidMultiplatformLibrary` | A KMP library like domain. Room (Day 8) will need the Android target |
| Targets | Android, `iosArm64`, `iosSimulatorArm64` | Must cover **every** target of each consumer (Day 2's variant matching): the umbrella is iOS, and `androidApp` is Android |
| `namespace` | `com.horux.mediahub.shared.data` | One per Android module |
| `binaries.framework` | none | Only the umbrella produces a framework |
| `commonMain.dependencies` | `api(project(":shared:domain"))` | `api`, because `DefaultMediaRepository`'s public supertype is `MediaRepository` from domain |
| Source sets | `commonMain` only today | Platform source sets arrive with Room's database builders on Day 8 |

### New dependencies

All versions were checked on Maven Central on 2026-12-01:

| Library | Catalog entry | Version | Module / source set | `api` or `implementation`? |
|---|---|---|---|---|
| `org.jetbrains.kotlinx:kotlinx-coroutines-core` | `kotlinx-coroutines-core` | 1.11.0 | domain `commonMain` | **`api`**: `Flow` appears in `MediaRepository`'s public signatures. Data and presentation get it transitively |
| `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel` | `androidx-lifecycle-viewmodel` (reuse the existing `androidx-lifecycle` version) | 2.11.0 | presentation `commonMain` | **`api`**: `LibraryViewModel`'s public supertype is `ViewModel` |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `kotlinx-coroutines-test` | 1.11.0 | `commonTest` of all three | `implementation` |
| `app.cash.turbine:turbine` (optional) | `turbine` | 1.2.1 | `commonTest` | `implementation` |

The rule behind the `api` column is the same one you met with `export` on Day 2: **if a type appears in your public API, consumers need it on their compile classpath.**

`org.jetbrains.androidx.lifecycle` is JetBrains' multiplatform publication of AndroidX Lifecycle. On the Android target it resolves to Google's `androidx.lifecycle:lifecycle-viewmodel`, so it's **the same `ViewModel` class** you know.

**Purity rules:** domain's allowlist is the Kotlin stdlib + `kotlinx-coroutines-core`. Data is *allowed* framework dependencies (Room, Ktor and Settings later); that's what it's for. But today it needs nothing beyond domain.

---

## 2. Class diagrams (UML)

Nested types are shown with short names: `Url` is `MediaSource.Url`, `Content` is `LibraryListState.Content`, and so on. **Project rule** (`kmp-code-review` Rule 20): sealed subtypes are always declared *inside* their sealed type, so `MediaSource.` lists every variant. `+` is public, `-` is private, `?` is nullable. Arrows: `<|..` implements, `<|--` extends, `*--` owns (composition), `o--` optionally has, `-->` uses.

### 2.1 Domain model (`domain.model`)

```mermaid
classDiagram
    direction LR

    class MediaItem {
        <<data class>>
        +id: MediaId
        +name: String
        +type: MediaType
        +filePath: String
        +sizeBytes: Long
        +createdAt: Instant
        +source: MediaSource
        +geo: GeoInfo?
    }
    class MediaId {
        <<value class>>
        +value: String
    }
    class MediaType {
        <<enumeration>>
        PHOTO
        VIDEO
        AUDIO
        FILE
    }
    class MediaSource {
        <<sealed interface>>
    }
    class Url {
        <<data class>>
        +url: String
    }
    class Hls {
        <<data class>>
        +playlistUrl: String
    }
    class Capture {
        <<data object>>
    }
    class Transfer {
        <<data class>>
        +peerName: String
    }
    class GeoInfo {
        <<data class>>
        +latitude: Double
        +longitude: Double
        +accuracyMeters: Double
        +altitudeMeters: Double?
        +headingDegrees: Double?
        +isMock: Boolean
        +gridCell: String?
        +place: PlaceLabel?
        +visibility: MediaVisibility = HIDDEN
    }
    class PlaceLabel {
        <<data class>>
        +country: String?
        +region: String?
        +city: String?
    }
    class MediaVisibility {
        <<enumeration>>
        HIDDEN
        AREA
        EXACT
    }
    class LibraryStats {
        <<data class>>
        +itemCount: Int
        +totalSizeBytes: Long
        +countByType: Map~MediaType, Int~
    }

    MediaItem *-- MediaId
    MediaItem --> MediaType
    MediaItem *-- MediaSource
    MediaItem o-- GeoInfo : 0..1
    MediaSource <|.. Url
    MediaSource <|.. Hls
    MediaSource <|.. Capture
    MediaSource <|.. Transfer
    GeoInfo o-- PlaceLabel : 0..1
    GeoInfo --> MediaVisibility
    LibraryStats --> MediaType
```

| Class | Its job | It does **not** |
|---|---|---|
| `MediaItem` | One file in the library, as the app thinks about it | Know about Room, JSON or files on disk. `filePath` is just a `String`, because `java.io.File` doesn't exist in `commonMain` |
| `MediaId` | A typed ID, so a `MediaId` can't be passed where another ID is expected. Zero cost on JVM. Create new ones from `kotlin.uuid.Uuid.random().toString()` | Generate itself. Whoever creates the item (data, capture) picks the ID |
| `MediaType` | The four kinds of media. A closed set with no data per case | Know about chips ("All" isn't a media type, see `LibraryFilter`) |
| `MediaSource` | Where the item came from. Each variant carries **different** data, which is why it's `sealed` and not an enum | Do the downloading |
| `GeoInfo` | Where it was captured, and who may see that | Format coordinates for display |
| `PlaceLabel` | Reverse-geocoded names (Phase 3); all nullable | Do geocoding |
| `MediaVisibility` | Per-item location privacy. The README says "area or hidden" by default; the suggested default is `HIDDEN` (privacy by default). Write the reason in KDoc. Not named `Visibility`: see Pitfalls | — |
| `LibraryStats` | The dashboard numbers ("128 items · 4.8 GB"). The "3 downloads" card has no domain yet (`DownloadTask` is Phase 1), so it's left out instead of faked | Format "4.8 GB": that's presentation |

`createdAt` is `kotlin.time.Instant` from the stdlib, not `java.time`. Write `MediaId` as `@JvmInline value class MediaId(val value: String)`. Both parts are required: **`@JvmInline`** and **exactly one** constructor property. Without them, Kotlin treats it as a *full* value class (Valhalla-style, possibly multi-field), which is experimental (see Pitfalls). `@JvmInline` comes from `kotlin.jvm`, which is part of the **stdlib**, not the JDK, so it's legal in `commonMain`, and Kotlin/Native ignores it. If the compiler asks for an `@OptIn` on `Uuid` or `Instant`, that's the API's stability signal: opt in at the smallest scope.

### 2.2 Repository, use cases, and data (`domain.repository`, `domain.usecase`, `data`)

```mermaid
classDiagram
    direction LR

    class MediaRepository {
        <<interface>>
        +observeItems() Flow~List~MediaItem~~
        +add(item: MediaItem) suspend Unit
    }
    class GetLibraryUseCase {
        -repository: MediaRepository
        +invoke(type: MediaType?, query: String) Flow~List~MediaItem~~
    }
    class GetLibraryStatsUseCase {
        -repository: MediaRepository
        +invoke() Flow~LibraryStats~
    }
    class DefaultMediaRepository {
        <<data module>>
        -items: MutableStateFlow~List~MediaItem~~
        +observeItems() Flow~List~MediaItem~~
        +add(item: MediaItem) suspend Unit
    }
    class SeedMedia {
        <<internal object>>
        +items: List~MediaItem~
    }

    GetLibraryUseCase --> MediaRepository
    GetLibraryStatsUseCase --> MediaRepository
    MediaRepository <|.. DefaultMediaRepository
    DefaultMediaRepository ..> SeedMedia : initial value
```

| Class | Its job | It does **not** |
|---|---|---|
| `MediaRepository` (domain) | The contract: "give me the library as a stream, and let me add to it". It returns a `Flow` because the library changes under the UI (downloads finish, captures arrive), and Room on Day 8 returns exactly this shape | Mention `Dispatchers`. Choosing threads is the implementation's job (`flowOn` inside it) |
| `GetLibraryUseCase` | The library rule: filter by type (`null` = all), case-insensitive name search, newest first | Know about chips, `ViewModel` or Compose. It takes a domain `MediaType?`, not `LibraryFilter` |
| `GetLibraryStatsUseCase` | Count, total bytes, count per type, recomputed on every emission | Format numbers |
| `DefaultMediaRepository` (data) | The real implementation, in memory for now: a private `MutableStateFlow` starting from `SeedMedia.items`. `add` updates it, and every collector receives the new list. Constructor: `DefaultMediaRepository(initialItems: List<MediaItem> = SeedMedia.items)`, so tests can start it empty | Survive an app restart. On **Day 8** its insides switch to a Room DAO, and its public API (the interface) stays the same |
| `SeedMedia` (data, `internal`) | About 12 items of mixed types and sizes, so the dashboard looks real. Use fixed `Instant.fromEpochMilliseconds(…)`, not `Clock.System.now()`, so the order is stable | Leak out of data: `internal` hides it from every other module, and from Swift |

**Android analogy:** this is Now in Android's `OfflineFirstNewsRepository` behind `NewsRepository`. The difference is where the interface lives: in NiA it sits next to the implementation in `:core:data`, while here it's in domain, so that domain depends on nothing and data depends on domain (dependency inversion, README §4).

**Why use cases at all?** The Android guide calls the domain layer optional. Here it's the point of the project: every rule written in a use case is a rule you **don't** write twice, once in Kotlin and once in Swift. Filtering is in memory for now. On Day 8 you can push it down into a DAO query without the ViewModel noticing, because the use case's signature doesn't change.

### 2.3 Presentation (`presentation.library`)

```mermaid
classDiagram
    direction LR

    class ViewModel {
        <<androidx.lifecycle>>
        #onCleared() Unit
    }
    class LibraryViewModel {
        -getLibrary: GetLibraryUseCase
        -getLibraryStats: GetLibraryStatsUseCase
        -filter: MutableStateFlow~LibraryFilter~
        -query: MutableStateFlow~String~
        -retryCount: MutableStateFlow~Int~
        +uiState: StateFlow~LibraryUiState~
        +onEvent(event: LibraryUiEvent) Unit
    }
    class LibraryUiState {
        <<data class>>
        +filter: LibraryFilter
        +query: String
        +stats: LibraryStats?
        +list: LibraryListState
    }
    class LibraryListState {
        <<sealed interface>>
    }
    class Loading {
        <<data object>>
    }
    class Empty {
        <<data object>>
    }
    class Content {
        <<data class>>
        +items: List~MediaItem~
    }
    class Error {
        <<data class>>
        +message: String
    }
    class LibraryUiEvent {
        <<sealed interface>>
    }
    class FilterSelected {
        <<data class>>
        +filter: LibraryFilter
    }
    class QueryChanged {
        <<data class>>
        +query: String
    }
    class Retry {
        <<data object>>
    }
    class LibraryFilter {
        <<enumeration>>
        ALL
        PHOTOS
        VIDEOS
        AUDIO
        FILES
        +mediaType: MediaType?
    }

    ViewModel <|-- LibraryViewModel
    LibraryViewModel --> GetLibraryUseCase
    LibraryViewModel --> GetLibraryStatsUseCase
    LibraryViewModel *-- LibraryUiState : emits
    LibraryViewModel ..> LibraryUiEvent : receives
    LibraryUiState *-- LibraryListState
    LibraryUiState --> LibraryFilter
    LibraryListState <|.. Loading
    LibraryListState <|.. Empty
    LibraryListState <|.. Content
    LibraryListState <|.. Error
    LibraryUiEvent <|.. FilterSelected
    LibraryUiEvent <|.. QueryChanged
    LibraryUiEvent <|.. Retry
```

| Class | Its job | It does **not** |
|---|---|---|
| `LibraryViewModel` | Turns user events + use-case flows into **one** UI state. Its constructor is `(getLibrary, getLibraryStats)`: use cases only | Know `MediaRepository` or `DefaultMediaRepository`, import Compose or SwiftUI, or expose anything mutable |
| `LibraryUiState` | Everything the screen draws. Chips and search are top-level fields, because they stay on screen in **every** list state. `stats` is `null` until the first emission | Contain logic. It's a snapshot |
| `LibraryListState` | The grid area only: `Loading`, `Empty`, `Content(items)`, `Error(message)` | Repeat `filter`/`query` in every variant (that's why it's nested, not top-level) |
| `LibraryUiEvent` | Every user action the screen can send, as a type you can list, log and test | Carry callbacks |
| `LibraryFilter` | The chips. Each entry maps to a domain `MediaType?` (`ALL` → `null`), which is the only place chips meet the domain | Filter anything itself |

**Why this state shape?** The alternative is sealed at the top (`Loading / Empty / Content(items, filter, query, …) / Error`), which forces every variant to repeat the chip fields. Before SKIE (Day 4), Swift needs an `as?` chain for each sealed check, and this shape keeps that to the grid area only. Write your choice in the learning log.

**Optional display model:** if you want "2.4 MB" labels, add `MediaItemUi(id, name, type, sizeLabel)` in presentation and make `Content.items` a `List<MediaItemUi>`. Formatting then lives once in shared code. `String.format` is JVM-only (experiment 3), so the byte formatter is a good pure-Kotlin exercise.

---

## 3. How it's done on each platform

### Models

**Android (you know this):** a `data class` per entity, an `enum class` for fixed sets, maybe `sealed` for variants, in a `:core:model` module. Room entities stay separate from the domain models (that's Day 8 for you too).

**iOS (the Swift way):** in pure Swift you'd reach for different tools:

| Concept | Swift | Note |
|---|---|---|
| A record of values | `struct MediaItem: Identifiable, Hashable, Codable` | **Value type**: assignment copies. Swift's default; `class` is the exception |
| Fixed set | `enum MediaType: String, CaseIterable` | A real enum: `switch` must be exhaustive |
| Variants with data | `enum MediaSource { case url(URL), case capture }` | Associated values = Kotlin's `sealed` with data subclasses |
| Typed ID | `struct MediaID: Hashable { let raw: String }` | No zero-cost wrapper keyword like `value class` |
| Time | `Date` (Foundation) | One type, an absolute point in time |
| Stable identity for lists | `Identifiable` (an `id` property) | `ForEach` and `List` need it, so Day 4 cares about this |

**What Swift actually gets from your Kotlin model** (revisit Day 1's cheat sheet) is not those Swift types. Kotlin/Native exports through Objective-C, so:
- a `data class` becomes a **`class`** (reference type) with `isEqual`/`hash` and a `doCopy(...)` method. `==` in Swift calls `isEqual`, so equality still works by value,
- an `enum class` becomes a class with static instances. `switch` over it isn't exhaustive until SKIE (Day 4),
- a `sealed interface` becomes a protocol plus classes. You check variants with `as?`,
- default argument values disappear: Swift must pass every argument.

That last bullet is why the ViewModel's API matters more than the model's: Swift mostly *reads* models, and Kotlin creates them.

### The ViewModel

**Android (you know this):** `ViewModel` + `viewModelScope` + `StateFlow<UiState>` + `collectAsStateWithLifecycle()`. The `ViewModelStoreOwner` (Activity, NavBackStackEntry) creates and clears it.

**iOS (the native way):**

| Android | iOS native (SwiftUI) |
|---|---|
| `class LibraryViewModel : ViewModel()` | `@Observable final class LibraryModel` (Observation framework, iOS 17+) |
| `StateFlow<UiState>` | Plain stored properties; SwiftUI tracks which ones a view **reads** and re-renders on change |
| `viewModelScope` | A `Task { }` stored on the model and cancelled in `deinit`, or `.task { }` on the view, which SwiftUI cancels when the view disappears |
| `ViewModelStoreOwner` decides lifetime | Whoever holds the reference. `@State private var model = LibraryModel()` in a view means "this view owns it" |
| `onCleared()` | `deinit` (ARC frees the object when the last strong reference goes) |
| `Dispatchers.Main` | `@MainActor` |
| Hilt/Koin builds the graph | Usually plain initializers at the app root, or environment injection |

There's no `ViewModelStore` and no configuration change on iOS: a SwiftUI view's `@State` survives re-renders, and rotation recreates nothing. So **who calls `clear()` on a Kotlin ViewModel on iOS?** Nobody, yet. That's a Day 4 decision. For today, note that `viewModelScope` keeps running until someone clears the ViewModel.

**What KMP shares:** the ViewModel is in `commonMain`, so Swift will own an instance of the *same* class Android uses. `viewModelScope` uses `Dispatchers.Main.immediate`, which is the main thread on Android and the **main dispatch queue** on iOS. That's why state updates arrive on the thread SwiftUI wants.

---

## 4. Building `LibraryViewModel`

### Events: one entry point

`fun onEvent(event: LibraryUiEvent)` instead of `onFilterSelected()`, `onQueryChanged()` and so on. On Android it's a matter of taste. For iOS, it's one method in the header, and every possible user action is a type you can list, log and test.

### The Flow pipeline, in words

Write it yourself. These are the steps in order, with the operator each one uses:

| Step | Operator | Why |
|---|---|---|
| 1. Hold the inputs | The private `MutableStateFlow`s for filter, query and retry count | Events only write these; they never touch the UI state directly |
| 2. React to all of them | `combine(filter, query, retryCount)` | Any input change produces a new combination |
| 3. (Optional) calm the typing | `debounce(300)` on the query only | Cut if behind. Needs `@OptIn(FlowPreview::class)` |
| 4. Switch to the new inputs | `flatMapLatest { (filter, query) -> … }` | Cancels the previous load when the inputs change. Needs `@OptIn(ExperimentalCoroutinesApi::class)` (still required in coroutines 1.11.0) |
| 5. Join with stats (**inside** the `flatMapLatest` lambda) | `combine(getLibrary(filter.mediaType, query), getLibraryStats())` | One state, built from two sources |
| 6. Build the state | the `combine` lambda | Empty list → `Empty`, otherwise `Content` |
| 7. Handle failure (**inside** the `flatMapLatest` lambda, on the inner flow) | `catch { emit(…Error(it.message)) }` | A failure then ends only *this* load, and the outer flow of inputs keeps running. If `catch` were placed after `flatMapLatest`, the exception would complete the whole outer flow, `stateIn` would hold `Error` forever, and Retry would do nothing |
| 8. Make it hot | `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)` | `initial` has `list = Loading` |

**Retry:** `Retry` increments `retryCount`, which is an input of step 2. `combine` emits a new (filter, query) pair, even an equal one, and `flatMapLatest` starts a fresh inner load. This works **only** because step 7's `catch` kept the outer flow alive. Think through what happens with `catch` in the other place before you look at `LibraryViewModel.kt`.

**`WhileSubscribed(5_000)` and iOS:** on Android, the 5 seconds ride out a configuration change, so a rotation doesn't restart the upstream flow. iOS has no configuration change, but the "subscriber" concept still matters: on Day 4 the Swift side becomes the subscriber, and when it stops collecting, the upstream stops 5 s later. That's a feature: background tabs stop doing work.

**Never expose a `MutableStateFlow`.** Expose `val uiState: StateFlow<LibraryUiState>`, and keep the mutable flows private. Otherwise Swift could write to them.

---

## 5. Android vs iOS: today's concepts side by side

| Concern | Android | iOS (native) | What KMP shares |
|---|---|---|---|
| Model type | `data class` (reference, value equality) | `struct` (value type) | Kotlin `data class` → an ObjC **class** in Swift |
| Closed set | `enum class` | `enum` (exhaustive `switch`) | Kotlin enum → class with static instances |
| Variants with data | `sealed interface` | `enum` with associated values | `sealed` → protocol + classes (`as?`) |
| Time | `java.time.Instant` | `Date` | `kotlin.time.Instant` (stdlib) |
| ID | `UUID` | `UUID` (Foundation) | `kotlin.uuid.Uuid` (stdlib) |
| Repository impl hidden from UI | `implementation` dependency, Hilt binds it | Protocol + initializer injection | Data isn't exported; the composition root binds it (Koin on Day 5) |
| State holder | `ViewModel` | `@Observable` class | The same `androidx.lifecycle.ViewModel` |
| Observable state | `StateFlow` + `collectAsStateWithLifecycle` | Observation tracking | `StateFlow`, bridged on Day 4 |
| Lifetime | `ViewModelStoreOwner` | ARC + whoever holds it | Undecided on iOS until Day 4 |
| Main thread | `Dispatchers.Main` (Looper) | `@MainActor` / main queue | `Dispatchers.Main` maps to each |
| Tests' main thread | `Dispatchers.setMain(…)` | — | `setMain` from `kotlinx-coroutines-test` works on every target |

---

## 6. Experiments

For the header experiments: `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64`, then open `shared/build/bin/iosSimulatorArm64/debugFramework/Shared.framework/Headers/Shared.h`. **Predict first, then look.**

1. **What Swift sees.** Find `MediaItem`, `MediaType`, `MediaSource`, `MediaId` and `GeoInfo`. Does `MediaId` survive as a type, or does Swift see the underlying `NSString`? What type is `createdAt`? Does `GeoInfo`'s initializer have a `visibility` parameter that Swift must pass? What's the Swift name of `MediaSource.Url`? Write the answers in the learning log, because Day 4 builds on them.
2. **Presentation can't see data.** Try to import `DefaultMediaRepository` in presentation. Then run `./gradlew :shared:presentation:dependencies --configuration commonMainCompileClasspath`, or the closest configuration it lists, and confirm `:shared:data` is absent. The boundary is enforced by Gradle, not by discipline.
3. **`String.format` isn't common.** Write `"%.1f GB".format(gb)` in presentation `commonMain`. Which compile fails, and with what message? Then write the byte formatter with plain arithmetic.
4. **`java.util.UUID` again.** Use `java.util.UUID.randomUUID()` in `SeedMedia`. Run `./gradlew :shared:data:compileAndroidMain`, then `:shared:data:compileCommonMainKotlinMetadata`. Swap in `kotlin.uuid.Uuid` and run both again.
5. **`internal` across modules.** Try to use `SeedMedia` from a presentation test. Then, on Day 4, search `Shared.h` for `SeedMedia` and `DefaultMediaRepository`. What does "not exported + internal" leave Swift with?
6. **`WhileSubscribed` in action.** Add `onStart { println("upstream start") }` and `onCompletion { println("upstream stop") }` to the repository's flow, or to a test fake's. In a test, collect `uiState` in `backgroundScope`, cancel the collection, and advance virtual time by 4 s, then by 6 s. When does "stop" print? Change to `SharingStarted.Eagerly` and compare.
7. **`catch` placement.** Make a test fake throw once, then succeed. Move `catch` from inside `flatMapLatest` to after it (still before `stateIn`), and send `Retry`. Does the state ever leave `Error`? Why not? (Hint: what happened to the `combine` of the inputs?)
8. **No main dispatcher.** In an Android host test, construct the ViewModel **without** `Dispatchers.setMain`. Read the error. Then run the same test on the iOS simulator. Is the behavior the same? Why might it differ?

---

## 7. Test ideas (write with OpenCode)

Put them in `commonTest`, so each test runs on JVM and on the iOS simulator. Use `kotlinx-coroutines-test` (`runTest`, `StandardTestDispatcher`/`UnconfinedTestDispatcher`, `Dispatchers.setMain`/`resetMain`), and Turbine if you added it (see the `kmp-testing` skill).

**About fakes:** there's no fake in production code. Test doubles are fine **in test source sets**: a small hand-written `MediaRepository` in presentation's `commonTest` lets each test control exactly what is emitted, including errors. That's better than using `DefaultMediaRepository` there, which presentation can't see anyway.

**Domain**
- `GeoInfo` without an explicit `visibility` defaults to `HIDDEN` (or whatever you chose).
- `MediaId` equality: two IDs with the same string are equal.
- `GetLibraryUseCase`: `null` type returns everything; each `MediaType` returns only its items; search is case-insensitive; results are newest first; empty repository → empty list.
- `GetLibraryStatsUseCase`: empty library → zeros; mixed library → correct count, total bytes and per-type counts.

**Data**
- `DefaultMediaRepository()` first emits the seed items; `DefaultMediaRepository(emptyList())` emits an empty list.
- After `add(item)`, `observeItems()` emits a list containing the item, and an existing collector receives it too.
- Seed sanity: IDs are unique, and every `MediaType` appears at least once (so every chip shows something).

**Presentation**
- The initial state has `list = Loading`.
- Empty repository → `Empty`; non-empty → `Content`; `stats` is filled in.
- `FilterSelected(PHOTOS)` → only photos, and `filter` in the state is `PHOTOS`.
- `QueryChanged` filters by name (and, if you added `debounce`, only after 300 ms of virtual time).
- The repository throws → `Error`; then `Retry` with a working repository → `Content`.
- Every `LibraryFilter` maps to the right `MediaType?`.

Run everything with `./gradlew :shared:domain:allTests :shared:data:allTests :shared:presentation:allTests`.

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| Host test: "Module with the Main dispatcher is missing" | `viewModelScope` uses `Dispatchers.Main`, and a JVM test has no Android `Looper` | `Dispatchers.setMain(testDispatcher)` before creating the ViewModel, and `resetMain()` after |
| Same error, but in the **running Android app** | No `kotlinx-coroutines-android` on the runtime classpath | Check `:androidApp:dependencies`. It normally arrives transitively through lifecycle/activity; add it to `androidMain` only if it doesn't |
| Test: state is stuck on `Loading` | `WhileSubscribed`: nothing is collecting, so the upstream never starts. Reading `.value` isn't a subscription | Collect in `backgroundScope` (or use Turbine's `test {}`), then assert |
| Compiles for Android, fails on iOS: "Unresolved reference 'java'" / "'format'" | A JDK API in `commonMain` (`UUID`, `File`, `java.time`, `String.format`) | Use the stdlib equivalent (`Uuid`, `Instant`) or write it by hand. Run `compileCommonMainKotlinMetadata` to catch it early |
| "The feature 'full value classes' is experimental and should be enabled explicitly … '-XXLanguage:+FullValueClasses'" | A `value class` **without `@JvmInline`**, or with **more than one** constructor property. Only single-property `@JvmInline` value classes are stable; anything else is the experimental "full value classes" feature | Add `@JvmInline` (`import kotlin.jvm.JvmInline` works in `commonMain`) and keep exactly one `val`. **Don't** add the `-XX` flag: `-XX` language flags have no stability guarantees, and a domain model shouldn't depend on one. If you need two fields, use a `data class` |
| "This declaration needs opt-in" on `flatMapLatest` / `debounce` / `Uuid` | Experimental or preview API | `@OptIn(…)` at the smallest scope that works, and note it in the learning log |
| `Retry` does nothing; the state stays `Error` | `catch` is placed after `flatMapLatest` (or after `stateIn`), so the exception completed the outer flow and nothing listens to the inputs anymore | Put `catch` on the inner flow inside `flatMapLatest`, and make the retry count an input of the outer `combine` |
| You're tempted to add `project(":shared:data")` to presentation | Presentation needs a repository to build the ViewModel | It doesn't: the ViewModel takes use cases. Construction happens in the composition root (Day 4), then Koin (Day 5) |
| Gradle: "No matching variant" for `:shared:data` | Data lacks a target its consumer has (e.g. no iOS targets when the umbrella depends on it on Day 4) | Give data the same targets as domain |
| Swift on Day 4: "'Visibility' is ambiguous" | SwiftUI has its own `Visibility` type, and `import SwiftUI` + `import Shared` both provide one | That's why the model uses `MediaVisibility`. Avoid names SwiftUI already uses (`Visibility`, `Image`, `Text`, `Label`, `Color`) in exported modules |
| Compile error in consumers about `Flow` or `ViewModel` | `kotlinx-coroutines-core` or `lifecycle-viewmodel` added as `implementation`, but their types are in public signatures | Make them `api` (section 1) |

---

## Done when

- [ ] Domain contains the models, `MediaRepository` and both use cases, with only `commonMain` code and dependencies limited to stdlib + coroutines
- [ ] `:shared:data` exists with `DefaultMediaRepository` (seeded, in memory), and presentation doesn't depend on it
- [ ] `LibraryViewModel` takes only use cases, exposes one `StateFlow<LibraryUiState>` and one `onEvent(...)`, and exposes no mutable state
- [ ] Your classes match the diagrams in section 2, or you've updated the diagrams to match your decisions
- [ ] Tests pass on JVM and on the iOS simulator: `./gradlew :shared:domain:allTests :shared:data:allTests :shared:presentation:allTests`
- [ ] Both apps still build (they still show `Greeting`)
- [ ] Experiment 1 answers are in the learning log, along with your `MediaVisibility` default and UI-state shape decisions
- [ ] Committed and tagged `day-3`

**Cut if behind:** search (`QueryChanged` and `debounce`). Keep the filter chips. Also optional: Turbine, and the `MediaItemUi` display model.

## Reading

Read the 📖 items **during block 1**, before writing the model. The full list with checkboxes is in [READING_LIST.md → Day 3](../READING_LIST.md#day-3-domain-model-and-the-first-shared-viewmodel).

📖 Before you start
- [State holders and UI state](https://developer.android.com/topic/architecture/ui-layer/stateholders): familiar from Android; it's the pattern you'll now share with iOS
- [ViewModel for KMP](https://developer.android.com/kotlin/multiplatform/viewmodel): how `androidx.lifecycle.ViewModel` works in `commonMain`, and what iOS needs. **The core page for section 4**
- [Share code on platforms](https://kotlinlang.org/docs/multiplatform/multiplatform-share-on-platforms.html): what belongs in `commonMain` vs platform code

🔧 While building
- [Domain layer](https://developer.android.com/topic/architecture/domain-layer): use cases, and why they're optional on Android (and not here)
- [Sealed classes and interfaces](https://kotlinlang.org/docs/sealed-classes.html), [Inline value classes](https://kotlinlang.org/docs/inline-classes.html) and [Data classes](https://kotlinlang.org/docs/data-classes.html): the building blocks of the model
- [`kotlin.time.Instant`](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.time/-instant/) and [`kotlin.uuid.Uuid`](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.uuid/-uuid/): the stdlib replacements for `java.time` and `java.util.UUID`
- [kotlinx-datetime](https://github.com/Kotlin/kotlinx-datetime): read the README section on `Instant` moving into the stdlib; you'll need the library itself on Day 7
- [StateFlow and SharedFlow](https://developer.android.com/kotlin/flow/stateflow-and-sharedflow): `stateIn` and `WhileSubscribed`
- [Interoperability with Swift/Objective-C](https://kotlinlang.org/docs/native-objc-interop.html): the mapping table for experiment 1
- [Choosing between structures and classes](https://developer.apple.com/documentation/swift/choosing-between-structures-and-classes) and [Enumerations (Swift book)](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/enumerations/): how Swift would model this natively
- [Run tests (KMP)](https://kotlinlang.org/docs/multiplatform/multiplatform-run-tests.html), [Testing coroutines](https://developer.android.com/kotlin/coroutines/test) and the [kotlinx-coroutines-test API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-test/): for reviewing the tests you write with OpenCode. [Turbine](https://github.com/cashapp/turbine) if you use it

🔭 Go deeper: [Asynchronous Flow](https://kotlinlang.org/docs/flow.html) (the full Flow guide; worth it before Day 4), [Observation](https://developer.apple.com/documentation/observation) (`@Observable`, what your SwiftUI side will wrap the ViewModel in), and [Structures and classes (Swift book)](https://docs.swift.org/swift-book/documentation/the-swift-programming-language/classesandstructures/).

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
