---
name: kmp-testing
description: Testing guide for MediaHub (Kotlin Multiplatform) — which source set a test belongs in (commonTest, androidHostTest, androidDeviceTest, iosTest), Gradle commands, kotlin.test + kotlinx-coroutines-test patterns for ViewModels/use cases/repositories, fakes instead of mocks, Flow and time-based tests, Ktor MockEngine and Room integration tests, Compose UI tests, what to cover per class type, naming, and common pitfalls. Use when planning or reviewing tests. Claude does not write tests in this project — the user writes them with OpenCode.
---

# KMP Testing (MediaHub)

This is a **learning project** (see `CLAUDE.md`). **Claude does not write tests here** — the user writes them (with OpenCode). Claude's role is to explain *what* to test and *how*, suggest cases, and review tests the user wrote. The snippets below are illustrations of patterns, not code to paste.

For deeper background on test doubles, Flow testing and test architecture, see `.claude/skills/references/testing.md` (Android/Now-in-Android oriented — translate Hilt/JUnit-specific parts to Koin/`kotlin.test`).

## Where tests live

| Source set | Runs on | Use for |
|---|---|---|
| `commonTest` | every target (JVM via Android host tests, iOS simulator) | Almost everything: use cases, ViewModels, HLS parser, segment planner, repositories with fakes |
| `androidHostTest` | JVM on your Mac | Android-specific logic that doesn't need a device |
| `androidDeviceTest` (`sharedUI`) | emulator / device | Compose UI tests, Room on a real SQLite driver, Keystore |
| `iosTest` | iOS simulator | iOS `actual` implementations in Kotlin |
| Xcode test target | simulator / device | Swift implementations of shared interfaces (Keychain, background URLSession) |

**Rule of thumb:** if a test can go in `commonTest`, put it there — it then runs on both platforms for free. That's the main payoff of sharing logic.

Packages mirror the code under test (`com.horux.mediahub...`). Name files `<ClassName>Test.kt`.

## Commands

```bash
./gradlew :sharedLogic:testAndroidHostTest :sharedUI:testAndroidHostTest   # commonTest + androidHostTest on JVM
./gradlew :sharedLogic:iosSimulatorArm64Test                               # commonTest + iosTest on the simulator
./gradlew :sharedLogic:allTests                                           # every target, aggregated report
./gradlew :sharedLogic:testAndroidHostTest --tests "com.horux.mediahub.SomeTest"            # one class
./gradlew :sharedLogic:testAndroidHostTest --tests "com.horux.mediahub.SomeTest.someMethod" # one test
```

## Libraries

- `kotlin.test` — `@Test`, `@BeforeTest`, `@AfterTest`, `assertEquals`, `assertTrue`, `assertFailsWith`. Multiplatform.
- `kotlinx-coroutines-test` — `runTest`, `StandardTestDispatcher`, `UnconfinedTestDispatcher`, `advanceUntilIdle`, `advanceTimeBy`, `Dispatchers.setMain`.
- Turbine (`app.cash.turbine`) — optional, makes Flow emission assertions readable. Multiplatform.
- `ktor-client-mock` — `MockEngine` for networking tests. Multiplatform.

**No Mockito / MockK in `commonTest`.** Mockito is JVM-only. Use hand-written **fakes** of your interfaces instead (e.g. `FakeDownloadEngine`, `FakeCredentialStore`). That's also what the plan prescribes (§9), and the interfaces-everywhere architecture makes fakes easy.

Check that a library version supports the project's Kotlin version before adding it.

## Patterns

### Fake instead of mock

```kotlin
class FakeDownloadEngine : DownloadEngine {
    val enqueued = mutableListOf<DownloadRequest>()          // record calls
    var failNext: Throwable? = null                          // program behavior
    private val tasks = MutableStateFlow<List<DownloadTask>>(emptyList())

    override suspend fun enqueue(request: DownloadRequest) {
        failNext?.let { failNext = null; throw it }
        enqueued += request
    }
    override fun observe(): Flow<List<DownloadTask>> = tasks
    fun emit(newTasks: List<DownloadTask>) { tasks.value = newTasks }  // drive state from the test
}
```

A fake is a small working implementation: it records what happened and lets the test drive state. Assert on outcomes (`enqueued`, emitted state) rather than "was method X called".

### ViewModel test with an injected dispatcher

```kotlin
class LibraryViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }   // viewModelScope uses Main
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `shows items after loading`() = runTest(dispatcher) {
        val repo = FakeMediaRepository(items = listOf(sampleItem))
        val viewModel = LibraryViewModel(GetLibraryUseCase(repo), ioDispatcher = dispatcher)

        advanceUntilIdle()                                         // let launched coroutines finish

        assertEquals(listOf(sampleItem), viewModel.uiState.value.items)
    }
}
```

- Pass the **same** test dispatcher to `setMain`, `runTest`, and the constructor so virtual time is shared.
- `StandardTestDispatcher` queues coroutines until you advance — good for asserting intermediate states (e.g. loading). `UnconfinedTestDispatcher` runs them eagerly — simpler, but hides ordering.
- Always reset Main in `@AfterTest`, or tests bleed into each other.

### Flow and time

```kotlin
@Test
fun `retries with backoff`() = runTest {
    val emitted = mutableListOf<Int>()
    val job = launch { retryingFlow().toList(emitted) }

    advanceTimeBy(3_000)                // virtual time — the test doesn't actually wait

    assertEquals(listOf(1, 2, 3), emitted)
    job.cancel()
}
```

### Networking with Ktor `MockEngine`

```kotlin
val engine = MockEngine { request ->
    assertEquals("/playlist.m3u8", request.url.encodedPath)
    respond(content = fixturePlaylist, status = HttpStatusCode.OK)
}
val api = PlaylistApi(HttpClient(engine))
```

Cover: success parsing, HTTP errors (401, 404, 500), malformed bodies, timeouts. Never hit real servers in tests.

### Integration boundaries

| Test kind | Real | Faked |
|---|---|---|
| Repository integration | Repository + mappers | Remote API (MockEngine), DAO or in-memory DB |
| UseCase + Repository | UseCase, Repository | Remote API, DAO |
| ViewModel + UseCase | ViewModel, UseCase, Repository | Remote API, DAO |
| Network layer | Ktor client, serialization, API class | Server (MockEngine) |

### Room

- DAO tests: use an in-memory database; check insert/read-back, conflict strategy, update/delete, query ordering/filtering/empty results, Flow emission on insert, `@TypeConverter` round-trips.
- Migration tests: rows preserved, new columns defaulted, dropped columns gone, indices exist. Write migrations explicitly and bump the version — and test each one.
- Room on a real SQLite driver belongs in a device test; check the current Room KMP docs for what runs in `commonTest`.

### Compose UI (Android device tests)

- Rule: `createComposeRule()` for a plain Composable; `createAndroidComposeRule<Activity>()` when an Activity is needed.
- Screen Composables take `(UiState, onEvent)`, so test them with a fixed state and a recording lambda — no ViewModel needed.
- Selector preference: `onNodeWithText` / `onNodeWithContentDescription` (also checks accessibility) → `onNodeWithTag` as a last resort.
- Use `waitUntil { }` for async UI, never `Thread.sleep`.

### SwiftUI / Swift

Swift implementations of shared interfaces (Keychain, background URLSession, camera) are tested in an Xcode test target. Background behavior must be tested by really suspending and killing the app on a device (plan §9).

## What to cover

| Target | Cases |
|---|---|
| ViewModel | initial state, loading → success, loading → error, each `UiEvent` |
| UseCase | valid input, empty/blank/null input, boundary values |
| Repository | cache hit, cache miss, remote error, save after fetch |
| Parser (HLS) | master + media playlists, relative URLs, byte ranges, init segments, AES-128 key tags, DRM key tags → unsupported, malformed input |
| Download queue | state transitions, progress rollup from segments, retry count, pause/resume |
| Serializable models | JSON round-trip, unknown fields, missing optional fields |

Skip: plain data classes without logic, DI modules, generated code.

## Naming

Backticked sentences that read like requirements:
- `` `reports DRM playlist as unsupported` ``
- `` `resumes from last byte after network loss` ``

Avoid `test1`, `testFoo`. Tests are documentation — someone should understand the feature by reading the test names.

## Rules for whoever writes the tests (also the review checklist)

- If a test fails because of a real bug, **report it** — never weaken the assertion to make it pass.
- If code is hard to test (hidden platform calls, hardcoded dispatchers, singletons), prefer the smallest behavior-preserving refactor (inject a dependency, extract a pure function) and call it out separately in the report so the user can review it.
- Don't remove or rewrite existing tests.
- Run the tests and report: files written, cases covered, anything skipped and why.

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| `Module with the Main dispatcher had failed to initialize` | `viewModelScope` / `Dispatchers.Main` in a test | `Dispatchers.setMain(testDispatcher)` in `@BeforeTest` |
| Test passes alone, fails in the suite | Main not reset, or shared mutable state | `resetMain()` in `@AfterTest`; fresh fakes per test |
| Coroutine never completes / state never updates | Code uses a different dispatcher than the test | Inject the dispatcher; use one test dispatcher everywhere |
| Assertion sees the old state | Coroutines still queued | `advanceUntilIdle()` before asserting |
| Test really waits for a delay | Code ran on a real dispatcher | Make sure the delay runs on the test dispatcher (virtual time) |
| Test works on JVM, fails on iOS | Platform differences (e.g. string formatting, file paths) or a JVM-only library | Run `iosSimulatorArm64Test` too; keep `commonTest` free of JVM-only libraries |

## Coverage (not set up yet)

If you want coverage later, Kover (`org.jetbrains.kotlinx.kover`) is the Kotlin/KMP tool (JaCoCo is JVM-only). A useful practice: store a baseline percentage in the repo and compare after each change, looking at uncovered lines in the *changed* files rather than the overall number.
