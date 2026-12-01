# Day 4: Koin, Navigation, and the First Platform Interface

**Goal for today:** replace the two hand-written stand-ins from Day 3 with real tools, and add the first interface whose implementation is platform-specific:
- `AppGraph` (manual dependency injection) → **Koin**
- `AppNavigator` (manual back stacks) → **Navigation 3** (or Navigation Compose 2.10; see section 3)
- `StorageInfoProvider` (Android: `StatFs`) → real "4.8 GB used of 64 GB" numbers

By the end of the day you should understand:
1. where Koin modules live in a layered KMP project, and why **domain stays Koin-free**,
2. how a navigation library maps onto the `AppNavigator` you already have,
3. the "port" pattern: an interface in shared code, an implementation per platform, bound at the composition root.

**Timebox:** one day. Android + shared code only. iOS gets the Swift side on Day 9 (see the iOS debt list).

| Block | Time | What |
|---|---|---|
| 0 | 15 min | Day 3 leftovers (cleanups, `day-3` tag) |
| 1 | 1 h | Read the 📖 items |
| 2 | 2 h | Koin: modules per layer, `startKoin`, `koinViewModel()`, delete `AppGraph` |
| 3 | 2 h | Navigation: routes, per-tab stacks, `MediaDetailViewModel`, delete `AppNavigator` |
| 4 | 1 h | `StorageInfoProvider` + clickable Home stats |
| 5 | 1 h | Experiments, tests with OpenCode, learning log, commit + `day-4` tag |

---

## 0. Before you start

- Finish Day 3: tests, learning log, `git add -A shared/domain` (the staged-but-deleted `Url.kt`/`Hls.kt`), move `shared/data/src/commonMain/kotlin/com.horux.mediahub.data/` into nested `com/horux/mediahub/data/` folders, delete `compose_multiplatform.xml`, tag `day-3`.
- Create `docs/learning-log.md` if it doesn't exist, with an **"iOS debt"** heading at the end. Today adds its first line.

---

## 1. Versions (checked on Maven Central / Google Maven, 2026-12-01)

| Library | Coordinates | Version | Where |
|---|---|---|---|
| Koin BOM | `io.insert-koin:koin-bom` | 4.2.2 | `platform(...)` in each module that uses Koin |
| Koin core | `io.insert-koin:koin-core` | (BOM) | data, presentation `commonMain` |
| Koin ViewModel DSL | `io.insert-koin:koin-core-viewmodel` | (BOM) | presentation `commonMain` (`viewModelOf`) |
| Koin Compose VM | `io.insert-koin:koin-compose-viewmodel` | (BOM) | `:shared:ui` (`koinViewModel()`) |
| Koin Android | `io.insert-koin:koin-android` | (BOM) | `androidApp` (`androidContext()`) |
| Koin test | `io.insert-koin:koin-test` | (BOM) | `androidHostTest` (module verification) |
| Navigation 3 | `org.jetbrains.androidx.navigation3:navigation3-ui` | 1.2.0 | `:shared:ui` |
| — or Navigation Compose | `org.jetbrains.androidx.navigation:navigation-compose` | 2.10.0 | `:shared:ui` (+ the `kotlinx-serialization` plugin, = Kotlin version) |

Koin 4.3.0 is in beta; stay on 4.2.2. The JetBrains (`org.jetbrains.androidx.*`) publications match the lifecycle libraries already in the catalog. On Android they resolve to Google's artifacts, exactly like `lifecycle-viewmodel` on Day 3.

---

## 2. Koin

### On Android (you know this)

Hilt: `@HiltAndroidApp`, `@Module @InstallIn`, `@Inject constructor`, `hiltViewModel()`. Compile-time graph, annotation processing, Android-only.

### On iOS (the native way, preview of Day 8)

There's no standard DI framework. SwiftUI apps mostly use **initializer injection** from the app root (`LibraryModel(repository: repo)`), and SwiftUI's **`@Environment`** to pass shared objects down the view tree. Libraries exist (Factory, Swinject), but many teams don't use one.

### What KMP shares

**Koin is plain Kotlin**: no annotation processing, no reflection on Native. The same module definitions run on Android and iOS. On Day 8, Swift starts Koin through a Kotlin function, and asks it for ViewModels.

### Where the modules go

| Koin module | Lives in | Contains | Why there |
|---|---|---|---|
| `dataModule` | `:shared:data` `commonMain` | `single<MediaRepository> { DefaultMediaRepository() }` | Data owns its implementations |
| `androidDataModule` | `:shared:data` `androidMain` | `single<StorageInfoProvider> { AndroidStorageInfoProvider(androidContext()) }` | Platform implementations bind per platform |
| `presentationModule` | `:shared:presentation` `commonMain` | `factoryOf(::GetLibraryUseCase)`, …, `viewModelOf(::LibraryViewModel)`, … | Presentation already depends on domain, so it can construct use cases |
| — | **not** in `:shared:domain` | — | **Domain stays Koin-free.** Its allowlist is stdlib + coroutines. Use cases are plain classes with constructor parameters; *someone else* wires them |

`startKoin` goes in `androidApp`: a `MediaHubApplication : Application` (register it in the manifest) with `startKoin { androidContext(this@MediaHubApplication); modules(dataModule, androidDataModule, presentationModule) }`. Then delete `AppGraph.kt`, and `MainActivity` stops constructing anything.

**`single` vs `factory`:** the repository is a `single` (one source of truth, as `AppGraph` did with `by lazy`). Use cases are stateless, so `factory` is fine. ViewModels use `viewModelOf`, so their lifetime is the `ViewModelStoreOwner`'s, not Koin's.

**In Compose:** `val vm: LibraryViewModel = koinViewModel()`. It replaces `viewModel { AppGraph.libraryViewModel() }`.

### Module verification

`koin-test`'s `verify()` checks, in a plain JVM test, that every definition's constructor parameters can be resolved. It catches a missing binding before you run the app. Put it in `androidHostTest`, because it uses JVM reflection, so it can't run on iOS.

---

## 3. Navigation

### Choose: Navigation 3 or Navigation Compose 2.10

| | Navigation 3 (suggested) | Navigation Compose 2.10 |
|---|---|---|
| Back stack | **A list you own** (`SnapshotStateList` of keys). You push and pop it yourself | Owned by `NavController`; you call `navigate()`/`popBackStack()` |
| Routes | Any key type; `@Serializable` keys if you want them saved | `@Serializable` route classes (type-safe routes) |
| Your `AppNavigator` | Almost the same design: per-tab lists of destinations | Different: the controller hides the stack |
| Maturity | Stable 1.2.x | Stable for years, most tutorials use it |

Suggested: **Navigation 3**. You already wrote its core idea by hand on Day 3 (one list per tab, push and pop), so you'll recognize what the library adds (saved state, scenes, transitions, `ViewModel` scoping per entry). Write your choice and the reason in the learning log.

### What changes

- **Routes carry IDs, not objects.** `Destination.MediaDetail(item: MediaItem)` becomes `MediaDetailKey(id: String)`, because keys must be saveable (Bundle on Android). This is also why Day 3's in-memory navigator could cheat.
- **`MediaDetailViewModel`** loads the item by ID. Domain needs `fun observeItem(id: MediaId): Flow<MediaItem?>` on `MediaRepository`, and a `GetMediaItemUseCase`. `null` means "deleted or missing", and the screen shows a message (Day 5 makes deletion real).
- Koin passes the ID: `koinViewModel { parametersOf(id) }` and `viewModel { params -> MediaDetailViewModel(params.get(), get()) }`.
- **Per-tab stacks** stay: one back stack per `AppTab`, as today.

### On iOS (preview of Day 8)

SwiftUI's `NavigationStack(path: $path)` takes a **path you own**, the same idea as Navigation 3. A `TabView` with one `NavigationStack` per tab gives per-tab stacks for free.

---

## 4. `StorageInfoProvider`: the first port

```
domain:  interface StorageInfoProvider { suspend fun storageInfo(): StorageInfo }
         data class StorageInfo(val totalBytes: Long, val availableBytes: Long)
         class GetStorageInfoUseCase(provider)
data/androidMain: class AndroidStorageInfoProvider(context): uses StatFs(context.filesDir.path)
iOS (Day 9):      a Swift class implementing the same interface with FileManager
```

**Why the interface is in domain:** Swift will implement it on Day 9, so it must be in an **exported** module (domain is). An interface in `:shared:data` would be invisible to Swift.

**Why not `expect`/`actual`:** `expect fun storageInfo()` would force the iOS side to be Kotlin/Native. An interface lets Swift implement it, which is the point of Day 9. (Day 9's comparison experiment tries the `iosMain` Kotlin version too.)

Use it in a new `SettingsViewModel` (Settings → Storage row) and on Home ("4.8 GB Used"). Make the Home stat cards clickable: Items → Library, Downloads → Downloads tab, Used → Settings.

**iOS debt list:** add "StorageInfoProvider — Swift, FileManager (Day 9)".

---

## 5. Android vs iOS: today's concepts

| Concern | Android | iOS | KMP piece |
|---|---|---|---|
| DI | Hilt / Koin | Initializer injection, `@Environment` | Koin modules in shared code |
| ViewModel creation | `hiltViewModel()` / `koinViewModel()` | Swift creates it (Day 8) | `viewModelOf(::X)` |
| Back stack | Navigation 3 list / `NavController` | `NavigationStack(path:)` | Not shared: navigation is UI |
| Per-tab stacks | One stack per tab | One `NavigationStack` per `TabView` tab | — |
| Storage numbers | `StatFs` | `FileManager` resource values | `StorageInfoProvider` interface |

---

## 6. Experiments

1. **Missing binding.** Remove `factoryOf(::GetLibraryStatsUseCase)`. Does the app crash at start, or when the screen opens? Does `verify()` catch it? Put it back.
2. **`single` vs `factory`.** Make the repository a `factory`. Add an item on the Library screen (or in a test), then open Home. Explain what you see.
3. **Saved keys.** With "Don't keep activities" on (Developer options), open a detail screen, background the app, return. With ID keys it survives. Why couldn't the Day 3 navigator do this?
4. **Domain purity.** Try adding Koin to domain's `commonMain`. Does your Day 2 purity check (if you added it) fail? Remove it.

---

## 7. Test ideas (write with OpenCode)

- Koin module verification (`androidHostTest`).
- `MediaDetailViewModel`: existing ID → item; missing ID → "not found" state; the item disappearing later (fake repository emits without it) → "not found".
- `GetStorageInfoUseCase` with a fake `StorageInfoProvider`: used = total − available.
- `SettingsViewModel` formats storage via `formatByteSize`.

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| `NoDefinitionFoundException` at runtime | A constructor parameter has no binding | Add it to a module; run `verify()` |
| `KoinApplication has not been started` | `startKoin` never ran: `Application` not registered in the manifest | `android:name=".MediaHubApplication"` |
| ViewModel loses state on rotation | Created with `get()` instead of `koinViewModel()` | `koinViewModel()` scopes it to the `ViewModelStoreOwner` |
| Detail screen crashes after process death | Route holds an object, not an ID | Keys carry IDs; ViewModels load data |
| `Serializer for class … is not found` | `@Serializable` key without the serialization plugin | Add `kotlin("plugin.serialization")` (same version as Kotlin) |
| Swift can't see `StorageInfoProvider` (Day 9) | Interface placed in a non-exported module | Ports live in domain |

---

## Done when

- [ ] `AppGraph.kt` and `AppNavigator.kt` are deleted; the app behaves as before
- [ ] Koin `verify()` passes
- [ ] Settings → Storage and Home's "Used" show real device numbers on Android
- [ ] Home stat cards navigate
- [ ] Shared tests pass on JVM **and** the iOS simulator; `:shared:linkDebugFrameworkIosSimulatorArm64` succeeds
- [ ] iOS debt list has its first entry; learning log has your navigation choice
- [ ] Committed and tagged `day-4`

**Cut if behind:** per-tab back stacks (one flat stack is fine for a day), and the clickable stat cards.

## Reading

📖 Before you start
- [Koin for Kotlin Multiplatform](https://insert-koin.io/docs/reference/koin-mp/kmp/): modules in shared code, starting Koin per platform
- [Navigation 3](https://developer.android.com/guide/navigation/navigation-3): the back stack you own
- [Koin with Compose](https://insert-koin.io/docs/reference/koin-compose/compose/): `koinViewModel()`

🔧 While building
- [Koin ViewModel](https://insert-koin.io/docs/reference/koin-android/viewmodel/) and [Verifying Koin modules](https://insert-koin.io/docs/reference/koin-test/verify/)
- [Type safety in Navigation](https://developer.android.com/guide/navigation/design/type-safety) and [Navigation with Compose](https://developer.android.com/develop/ui/compose/navigation) (if you choose Navigation Compose)
- [Back stack](https://developer.android.com/guide/navigation/backstack)
- [Serialization](https://kotlinlang.org/docs/serialization.html): `@Serializable` keys
- [StatFs](https://developer.android.com/reference/android/os/StatFs)

🔭 Go deeper (iOS preview): [NavigationStack](https://developer.apple.com/documentation/swiftui/navigationstack), [TabView](https://developer.apple.com/documentation/swiftui/tabview), [Environment](https://developer.apple.com/documentation/swiftui/environment)

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
