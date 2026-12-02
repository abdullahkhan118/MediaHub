# Day 5: Persistence with Room 3 and Multiplatform Settings

**Goal for today:** the library survives a restart. The library moves from the in-memory `InMemoryMediaRepository` to a new **Room 3**-backed `RoomMediaRepository` (switched with **one line in `:shared:di`**), preferences go to **Multiplatform Settings**, and the library becomes editable (delete).

By the end of the day you should understand:
1. how Room works in KMP: one `@Database` in `commonMain`, a builder per platform, KSP per target,
2. why the repository's public API didn't change, and what that bought you,
3. the storage rule: **structured data → Room, preferences → Settings, secrets → neither** (Day 6).

**Timebox:** one day. Android runs it; the iOS database builder is Kotlin (`iosMain`), so you write it today and it must compile and pass the iOS simulator tests. The iOS *app* uses it on Day 9.

| Block | Time | What |
|---|---|---|
| 1 | 1 h | Read the 📖 items; check Room 3 release notes |
| 2 | 1 h | Gradle: KSP, Room 3 plugin, dependencies |
| 3 | 2.5 h | Entity, DAO, database, builders, `RoomMediaRepository` on the DAO + its factory, switch in `:shared:di`, first-launch seed |
| 4 | 1.5 h | Delete + recent media; Multiplatform Settings |
| 5 | 1 h | Experiments, tests, learning log, commit + `day-5` tag |

---

## 1. Versions (checked 2026-12-01)

| Library | Coordinates | Version | Notes |
|---|---|---|---|
| Room 3 runtime | `androidx.room3:room3-runtime` | 3.0.3 | `commonMain` of `:shared:data`. **Package is `androidx.room3`** (not `androidx.room`) |
| Room 3 compiler | `androidx.room3:room3-compiler` | 3.0.3 | via KSP, **per target** |
| Room 3 Gradle plugin | `androidx.room3:room3-gradle-plugin` | 3.0.3 | schema export directory |
| SQLite bundled driver | `androidx.sqlite:sqlite-bundled` | 2.7.1 | Room 3.0.3 requires sqlite 2.7.1. Same SQLite on both platforms |
| KSP | plugin `com.google.devtools.ksp` | 2.3.14 | KSP versions are no longer tied to the Kotlin version |
| Multiplatform Settings | `com.russhwolf:multiplatform-settings` (+ `-coroutines`) | 1.3.0 | `-coroutines` for Flow-based observation |

Room 2.8.5 also exists. The plan says Room 3, and 3.0.3 is stable, so use it. Read the Room 3 release notes first: they list what changed from Room 2 (package rename, driver-first APIs).

---

## 2. Room in KMP

### On Android (you know this)

`@Entity`, `@Dao` with `Flow` queries, `@Database`, `Room.databaseBuilder(context, …)`, KSP/kapt. Migrations with `@AutoMigration` or `Migration`.

### On iOS (the native way)

Apple's options are **SwiftData** (`@Model` classes, iOS 17+, the modern one) and **Core Data** (the older object graph). Both are Swift-only, so they can't be used from shared Kotlin. Using Room on iOS means **one schema and one set of queries for both platforms**, at the cost of not using Apple's framework. Interesting comparison for the learning log: `@Model` ≈ `@Entity`, `@Query` macro ≈ DAO `@Query`, `ModelContainer` ≈ `RoomDatabase`.

### What KMP shares

Everything except "where the database file lives":

| Part | Source set | Notes |
|---|---|---|
| `@Entity MediaEntity`, `@Dao MediaDao`, `@Database MediaHubDatabase` | `commonMain` | One schema |
| `expect object MediaHubDatabaseConstructor : RoomDatabaseConstructor<…>` | `commonMain` | Room generates the `actual`s (follow the Room KMP doc's `@ConstructedBy` setup) |
| Builder: Android | `androidMain` | `context.getDatabasePath("mediahub.db")` |
| Builder: iOS | `iosMain` | A path in the app's Documents or Application Support directory via `NSFileManager` (Kotlin/Native) |
| Driver | `commonMain` builder call | `.setDriver(BundledSQLiteDriver())` |
| Query dispatcher | `commonMain` | `.setQueryCoroutineContext(Dispatchers.IO)` (on Native, import `kotlinx.coroutines.IO`) |

**KSP per target:** in KMP, a plain `ksp(...)` dependency does nothing. Add the compiler to each target: `add("kspAndroid", …)`, `add("kspIosArm64", …)`, `add("kspIosSimulatorArm64", …)`.

### Mapping the model to tables

| Domain | Table design | Why |
|---|---|---|
| `MediaId` | `id TEXT PRIMARY KEY` | Value class → its `String` |
| `MediaType` | `type TEXT` (enum name) | Readable in the DB inspector; survives reordering the enum |
| `Instant` | `createdAtMillis INTEGER` | Indexable, sortable |
| `MediaSource` (sealed) | `sourceKind TEXT` + `sourceValue TEXT?` | Two columns, mapped in one `when` |
| `GeoInfo?` | **Flat nullable columns** (`latitude`, `longitude`, `accuracyMeters`, …, `visibility`) | Phase 3 queries by location; a JSON blob can't be indexed |

Mapping lives in data (`MediaEntity.toDomain()`, `MediaItem.toEntity()`). Domain never sees `MediaEntity`.

### `RoomMediaRepository` on the DAO

Follow Day 4's design: `internal class RoomMediaRepository(dao, io)` plus a public factory that returns the interface, e.g. `fun roomMediaRepository(db: MediaDatabase): MediaRepository`. The factory's parameter types must be public, so either make `MediaDatabase` public (simple) or keep it `internal` and expose a `createMediaDatabase(builder)` factory that `:shared:di` also binds. Then in `:shared:di`, change `single<MediaRepository> { inMemoryMediaRepository() }` to `{ roomMediaRepository(get()) }`. Nothing outside `:shared:di` changes. Delete the in-memory implementation afterwards, or keep it for a before/after experiment.


| Method | `InMemoryMediaRepository` | `RoomMediaRepository` |
|---|---|---|
| `observeItems()` | the `MutableStateFlow` | `dao.observeAll().map { it.map(MediaEntity::toDomain) }` |
| `observeItem(id)` (Day 4) | `map { find }` | `dao.observeById(id)` |
| `add(item)` (upsert) | `filterNot + item` | `@Upsert` |
| `delete(id)` (new) | — | `@Query("DELETE …")` |

The `MediaRepository` interface is unchanged, so the use cases, ViewModels and every screen keep working, and the switch was one line in `:shared:di`. That's the payoff of the Day 3 layering plus Day 4's factory functions; note it in the learning log. The database builders are platform-specific (`androidMain` needs a `Context`), so bind them in `:shared:di`'s `androidMain` (and, on Day 8, in the umbrella's iOS module).

**First-launch seed:** insert `SeedMedia.items` once. Either a `RoomDatabase.Callback.onCreate`, or a flag in Settings (`seeded = true`). The Settings flag is easier to test and teaches Settings; the callback is more "correct" (it's tied to the DB file's creation). Pick one, note why.

---

## 3. Delete and recent media

- Domain: `delete(id)` on `MediaRepository`, `DeleteMediaUseCase`, and `GetRecentMediaUseCase(limit)` (`ORDER BY createdAtMillis DESC LIMIT n`, or `take(n)` in the use case).
- Media Detail's **Delete** button calls it (confirm with an `AlertDialog`), then navigates back. Day 4's "not found" state covers the moment between delete and pop.
- Home's "Recent Media" uses `GetRecentMediaUseCase`, so it stops following the grid's chip filter (the Day 3 shortcut).

---

## 4. Multiplatform Settings

| Platform | Backed by |
|---|---|
| Android | `SharedPreferences` (or DataStore with the `-datastore` module) |
| iOS | `NSUserDefaults` |

Good uses today: the seeded flag, and the **last selected library filter** (restore the chip on launch). **Never** tokens, PINs or keys: `NSUserDefaults` and `SharedPreferences` are plain files. Day 6's `CredentialStore` handles secrets.

---

## 5. Android vs iOS: today's concepts

| Concern | Android | iOS native | In MediaHub |
|---|---|---|---|
| Structured data | Room | SwiftData / Core Data | Room 3 on both |
| Preferences | DataStore / SharedPreferences | `UserDefaults` / `@AppStorage` | Multiplatform Settings |
| Secrets | Keystore + encrypted storage | Keychain | `CredentialStore` (Day 6, Day 9) |
| DB file location | `getDatabasePath` | Application Support / Documents | `androidMain` / `iosMain` builders |
| Observe a query | `Flow` from DAO | `@Query` in SwiftUI | `Flow` → (Day 8 bridge) |

---

## 6. Experiments

1. **Schema export.** Open the exported JSON schema. Add a column, bump the version, and see what Room asks for. Then try `@AutoMigration`.
2. **Main-thread query.** Remove `setQueryCoroutineContext`. Does anything break? (Hint: Flow queries vs one-shot queries.)
3. **Restart test.** Delete an item, kill the app, reopen. Clear app data: is the seed back?
4. **Inspector.** Open App Inspection → Database Inspector and run `SELECT type, COUNT(*) FROM media GROUP BY type`. Compare with `LibraryStats`.

---

## 7. Test ideas (write with OpenCode)

- DAO with an **in-memory** database (needs a builder in `androidHostTest` and `iosTest`): insert → read back; upsert replaces; delete removes; `observeAll` emits after insert and delete.
- Mapping round trip: `item.toEntity().toDomain() == item` for every `MediaSource` variant, with and without `GeoInfo`.
- `RoomMediaRepository` + DAO: seed happens exactly once (data's tests can construct the `internal` class directly).
- `:shared:di` graph test still passes after the switch (needs a test database binding).
- `GetRecentMediaUseCase`: newest first, limit respected.
- Settings: use `MapSettings` from `multiplatform-settings-test` as the fake.

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| Room classes unresolved; nothing generated | Compiler added with plain `ksp(...)` | `kspAndroid`, `kspIosArm64`, `kspIosSimulatorArm64` |
| `Cannot find implementation for MediaHubDatabase` | Missing `@ConstructedBy` / `expect object` constructor | Follow the Room KMP setup exactly |
| iOS link error about SQLite | No driver, or the bundled driver missing on iOS | `BundledSQLiteDriver()` + `sqlite-bundled` in `commonMain` |
| Imports from `androidx.room.*` don't resolve | Room 3 renamed the package | `androidx.room3.*` |
| Seed inserted twice | Seed runs on every start | Settings flag or `onCreate` callback |
| Secrets in Settings | "It's just a string" | Never. Day 6 |

---

## Done when

- [ ] The library survives an app restart on Android, and delete persists
- [ ] Home's recent media no longer follows the grid filter
- [ ] The iOS database builder compiles; shared tests (including an in-memory Room test) pass on JVM and the iOS simulator; the framework links
- [ ] iOS debt list: "Room on iOS — verify in the running iOS app (Day 9)"
- [ ] Committed and tagged `day-5`

**Cut if behind:** the migration experiment, and restoring the last filter from Settings.

## Reading

📖 Before you start
- [Room (Kotlin Multiplatform)](https://developer.android.com/kotlin/multiplatform/room): the KMP setup, builders per platform
- [Room 3 release notes](https://developer.android.com/jetpack/androidx/releases/room3): what changed from Room 2

🔧 While building
- [SQLite (Kotlin Multiplatform)](https://developer.android.com/kotlin/multiplatform/sqlite): drivers, `BundledSQLiteDriver`
- [KSP with Kotlin Multiplatform](https://kotlinlang.org/docs/ksp-multiplatform.html): per-target processors
- [Multiplatform Settings](https://github.com/russhwolf/multiplatform-settings)
- [Migrating Room databases](https://developer.android.com/training/data-storage/room/migrating-db-versions)

🔭 Go deeper: [Run tests (KMP)](https://kotlinlang.org/docs/multiplatform/multiplatform-run-tests.html) for the in-memory DB tests on both targets.

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
