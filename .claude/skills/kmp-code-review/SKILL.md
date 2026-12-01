---
name: kmp-code-review
description: Review MediaHub Kotlin (KMP shared modules + androidApp) source against the project's architecture and runtime-safety guidelines — shared-code platform purity, single StateFlow<UiState> ViewModels, UiState/UiEvent Composable contract, UseCase/Repository layering, explicit dispatchers, no LiveData, persistence and secret-storage rules, Compose state hygiene and theming, Android framework constructor and BroadcastReceiver safety, foreground-service justification, magic literals and naming, sealed subtypes nested in their parent. Report-only and teaching-oriented. Invoke with a file path, class name, module, or "all".
---

# KMP Code Review

Review Kotlin source against MediaHub's guidelines. Every rule follows the same WHAT / WHY / DETECT / REMEDIATE shape so new rules can be appended without changing the workflow.

This is a **learning project** (see `CLAUDE.md`). The review's job is to teach: each finding explains *why* it matters, and the user applies the fix themselves unless they explicitly ask you to.

## Inputs

In order of precedence:

- A file path, class name, or module (`sharedLogic`, `sharedUI`, `androidApp`) → review just that scope.
- `"all"` → every `.kt` file under `*/src/*Main/` (`commonMain`, `androidMain`, `iosMain`, …) and `androidApp/src/main/`.
- Nothing → if the repo is a git repo, files changed versus the default branch (`git diff <default>...HEAD --name-only -- '*.kt'` plus uncommitted changes); otherwise ask for a scope.

Skip `build/`, generated code, and test source sets (`*Test/`).

## Workflow

1. **Resolve scope** to a concrete file list.
2. **Apply each rule's detect step.** `grep` only finds candidates — read the file to confirm before reporting.
3. **Report** in one of two shapes:

   No issues:
   ```
   Code review: no issues found across <N> file(s).
   ```

   Issues — one block per violation, then a summary line:
   ```
   [Rule N] <relative/path>:<line> — <one-line description>
     Why: <the consequence, in one or two lines — this is the teaching part>
     Fix: <direction of the fix, not a full patch>
   <X> issue(s) across <Y> file(s).
   ```
4. **Don't auto-fix.** Report only. Apply changes only when the user asks.

## Extending

Append a `### Rule N` section in the same shape. Validate the detect pattern against a real violation before relying on it — false positives erode trust fast.

---

## Shared-code rules

### Rule 1: No platform APIs in `commonMain`; platform work goes behind an interface

**What:** `commonMain` code must not depend on `android.*`, `java.*`, `platform.*` (Apple), or JVM-only libraries. Platform behavior (downloads, camera, location, keychain/keystore, Bluetooth) is defined as an interface in `commonMain` and implemented per platform — in Kotlin (`androidMain` / `androidApp`) or in Swift (injected into Koin at iOS app start). Small, stateless platform values may use `expect`/`actual`.

**Why:** The compiler already rejects most of this in `commonMain`, but the subtle failure is *design*: leaking platform types into shared signatures (e.g. a `java.io.File` or `android.net.Uri` parameter) or pushing complex OS behavior into `expect fun` instead of an interface. Interfaces keep shared logic testable with fakes and let iOS implement hard parts natively in Swift (plan §4.4).

**Detect:**
```bash
grep -rnE "^import (android\.|java\.|javax\.|platform\.)" */src/commonMain/
grep -rn "expect fun\|expect class" */src/commonMain/
```
For each `expect`, ask: is this a small value/function, or a stateful OS integration that should be an interface?

**Remediate:** Define an interface in `commonMain` using shared types (`String` paths, own data classes, `Flow`). Implement it per platform and provide it via DI.

---

### Rule 2: Composables don't call platform APIs directly

**What:** Files containing `@Composable` functions must not import `android.*` / `androidx.core.content.*` / `androidx.core.app.*` or call `startActivity`, `getSystemService`, `ContextCompat`, etc. Side effects happen in the ViewModel or in the host (Activity / platform layer) in response to a `UiEvent`.

**Allowed:** `androidx.compose.*`, `collectAsStateWithLifecycle`, `BackHandler`, navigation-compose, and Compose resource readers (`stringResource`, `painterResource`, …).

**Why:** Composables in `sharedUI/commonMain` can't touch Android anyway; keeping the same discipline in `androidApp` Composables means any screen can move into shared code later, and side effects stay testable.

**Detect:**
```bash
grep -lr "@Composable" --include=*.kt . | xargs grep -nE "^import (android\.|androidx\.core\.(content|app))|\b(getSystemService|ContextCompat|startActivity|sendBroadcast)\b"
```

**Remediate:** Pass what the UI needs through `UiState`; emit a `UiEvent` for actions; let the host translate events into platform calls.

---

### Rule 3: No `LiveData`

**What:** Don't declare or expose `LiveData` / `MutableLiveData` / `MediatorLiveData`. Use `StateFlow` / `SharedFlow` / `Flow`.

**Why:** LiveData is Android-only — it can't live in shared ViewModels, and SwiftUI can't observe it. `StateFlow` works in `commonMain`, in Compose (`collectAsStateWithLifecycle`) and in Swift through a Flow bridge (SKIE or KMP-NativeCoroutines).

**Detect:**
```bash
grep -rnE "\b(MutableLiveData|MediatorLiveData|LiveData)\s*<" --include=*.kt .
```

**Remediate:** Private `MutableStateFlow<T>`, exposed as `StateFlow<T>` via `asStateFlow()`.

---

## ViewModel and UI contract

### Rule 4: A ViewModel exposes exactly one `StateFlow<UiState>`

**What:** Each screen ViewModel exposes one public `StateFlow` of a screen-specific `UiState` (data class or sealed type). One-off effects (navigation, toasts) may use a separate `Flow` of effects, but screen *state* lives in one place.

**Why:** One source of truth makes recomposition predictable, makes tests a matter of asserting one value, and gives SwiftUI a single thing to observe — which matters a lot when bridging Flow to Swift.

**Detect:** In ViewModel files, count public `StateFlow` / `Flow` properties representing state.

**Remediate:** Combine into a single `UiState`; use `combine(...)` internally when state comes from several sources.

---

### Rule 5: Screen Composables take one `UiState` and one `(UiEvent) -> Unit`

**What:** A top-level screen Composable takes exactly `state: XUiState` and `onEvent: (XUiEvent) -> Unit`, where `XUiEvent` is a sealed type. No per-action lambdas (`onClickA`, `onClickB`).

**Why:** A uniform contract makes screens easy to preview, test and evolve — adding an action means adding a sealed variant, not changing every call site. The same state/event shape maps cleanly onto a SwiftUI view driven by the same shared ViewModel.

**Detect:** Inspect top-level `@Composable` screen functions for more than one state parameter or more than one event lambda.

**Remediate:** `sealed interface XUiEvent` with one variant per action; dispatch with `when` in the ViewModel.

---

### Rule 6: `UiState` contains only what the UI reads

**What:** No fields in `UiState` that the screen doesn't consume (raw API responses, debug flags, internal bookkeeping).

**Why:** Every extra field can trigger recomposition, leaks ViewModel internals into the view contract, and also crosses the Swift bridge for nothing.

**Detect:** For each `UiState` field, search the screen's Composable (and SwiftUI view) for usage.

**Remediate:** Remove it; keep ViewModel-internal data as private properties.

---

### Rule 7: ViewModels depend on UseCases, not Repositories

**What:** ViewModels take use cases (from `shared:domain`) as constructor dependencies, not repositories.

**Why:** Keeps the boundary `ViewModel → UseCase → Repository`. Business rules live in use cases, which are pure Kotlin and easy to test; ViewModels stay thin presentation logic.

**Detect:** ViewModel constructor parameters or fields whose type ends in `Repository`.

**Remediate:** Add a use case that wraps the repository call and inject that.

---

### Rule 8: Repositories don't use the HTTP client directly

**What:** Repositories call a remote data source (an API class wrapping Ktor), not `HttpClient` directly.

**Why:** Keeps transport details (URLs, headers, serialization, error mapping) in one layer; repositories focus on caching and aggregation and can be tested with a fake data source.

**Detect:** In `*Repository*` files, look for `HttpClient`, `.get(`, `.post(`, or Ktor imports.

**Remediate:** Move the call into a `*RemoteDataSource` / `*Api` class with a typed method.

---

## Coroutines

### Rule 9: Threading choices are explicit and injectable

**What:** Don't hardcode `Dispatchers.IO` / `Dispatchers.Default` deep inside ViewModels, use cases or repositories. Inject a dispatcher (or a small dispatchers holder) and use it at the call site with `withContext(...)` or `launch(...)`.

**Why:** A hardcoded dispatcher can't be replaced in tests, so tests become slow or flaky. Making the choice explicit at the call site also makes blocking work on the main thread visible in review. (Note: `viewModelScope.launch {}` defaults to `Dispatchers.Main.immediate`.)

**Detect:**
```bash
grep -rnE "Dispatchers\.(IO|Default|Main)" --include=*.kt */src/*Main/
```
Hits outside DI setup are candidates.

**Remediate:** Inject a `CoroutineDispatcher` via the constructor and provide the real one in the Koin module; tests pass a `StandardTestDispatcher`.

---

## Compose

### Rule 10: Composable locals must be remembered or collected

**What:** Mutable state inside a Composable must be wrapped in `remember { }` / `rememberSaveable { }` / `derivedStateOf` / `produceState`; flows must be collected with `collectAsState()` / `collectAsStateWithLifecycle()`.

**Why:** A bare `val x = mutableStateOf(...)` or `var count = 0` is recreated on every recomposition — the UI silently never updates.

**Detect:**
```bash
grep -rn "mutableStateOf(" --include=*.kt . | grep -v remember
```

**Remediate:** `remember { mutableStateOf(...) }`, or hoist the state to the ViewModel.

---

### Rule 11: Content is wrapped in the app theme; text uses typography

**What:** Every Compose root (`setContent { }`, `ComposeUIViewController { }`, `Dialog { }`) has the app theme as the outermost Composable. Text sizes come from `MaterialTheme.typography.*`, not hardcoded `.sp` literals.

**Why:** Outside the theme, Material falls back to defaults — wrong fonts, colors, and sizes that look "almost right". Typography roles also respect the user's font-scale setting consistently.

**Detect:**
```bash
grep -rnE "setContent\s*\{|ComposeUIViewController\s*\{" --include=*.kt .
grep -rnE "\b[0-9]+(\.[0-9]+)?\.sp\b" --include=*.kt .
```

**Remediate:** Wrap in the theme; replace `fontSize = 16.sp` with `style = MaterialTheme.typography.bodyLarge` (or `.copy(...)`).

---

### Rule 12: No `ConstraintLayout` in Compose

**What:** Don't use `androidx.constraintlayout.compose`.

**Why:** It is Android-only (not available in Compose Multiplatform) and heavier than needed. `Row`, `Column`, `Box`, `Spacer`, and `Modifier.weight` cover everything.

**Detect:** `grep -rn "androidx.constraintlayout.compose" --include=*.kt .`

**Remediate:** Rebuild with standard layout primitives.

---

### Rule 13: Screen Composables have a `@Preview`

**What:** Each screen Composable (Rule 5 shape) has a private `@Preview` that calls it with a sample `UiState` and `onEvent = {}`, wrapped in the app theme.

**Why:** Because screens take plain state, previews are trivial to write and catch layout bugs (long text, empty lists, loading/error states) without running the app. Add one preview per important state.

**Detect:** Screen Composables with no sibling `@Preview` function calling them.

**Remediate:** Add previews for the main states.

---

## Persistence and secrets

### Rule 14: Structured data in Room; preferences in Multiplatform Settings; secrets only in the credential store

**What:**
- Structured data → Room (with explicit migrations; bump the `@Database` version and write the migration).
- Simple user preferences → Multiplatform Settings (or DataStore).
- Tokens, keys, passwords, PINs → only the `CredentialStore` / `SecureKeyStore` (Android Keystore / iOS Keychain). Never in Room, settings, files, or logs.

**Why:** Preferences have no schema or migration story; Room without explicit migrations loses user data on upgrade; secrets anywhere other than the hardware-backed store are readable from backups or a rooted/jailbroken device (plan §7).

**Detect:** New `SharedPreferences` / `NSUserDefaults` usage; settings or Room fields named like `token`, `secret`, `password`, `pin`, `key`; logging of those values.

**Remediate:** Move to the right store; route through a repository rather than exposing the storage primitive to ViewModels.

---

## Android platform safety (androidApp / androidMain)

### Rule 15: Android framework subclasses have no-arg constructors

**What:** Classes extending `Activity`, `Fragment`, `Service`, `BroadcastReceiver`, or `ContentProvider` must not declare constructor parameters.

**Why:** Android instantiates these by reflection with the no-arg constructor — after process death, configuration change, or a broadcast. A parameterized constructor compiles but crashes with `InstantiationException` later, usually in production.

**Detect:**
```bash
grep -rnE "class \w+\([^)]+\)\s*:\s*\w*(Activity|Fragment|Service|BroadcastReceiver|ContentProvider)\b" --include=*.kt .
```

**Remediate:** Get dependencies from Koin (`by inject()` / `koinViewModel()`); pass Fragment arguments through a `Bundle`.

---

### Rule 16: `BroadcastReceiver.onReceive` only parses and hands off

**What:** `onReceive` may read intent extras, optionally dismiss a notification, and enqueue a WorkManager job — nothing else (no network, database, coroutines, or `runBlocking`).

**Why:** `onReceive` runs on the main thread with ~10 seconds before an ANR, and the process may die as soon as it returns, silently dropping work. WorkManager survives process death — relevant for download pause/resume/retry actions from notifications.

**Detect:** Read every `: BroadcastReceiver` class's `onReceive` (and private helpers it calls).

**Remediate:** Move the logic into a `CoroutineWorker`; `onReceive` becomes a one-line enqueue. Don't use `goAsync()` as a fix — it doesn't survive process death.

---

### Rule 17: Foreground services need a declared type and a reason

**What:** A foreground service is only added when WorkManager (expedited work, `setForeground` from a worker) or a user-initiated data transfer job can't do the job. It declares the correct `foregroundServiceType` and permission.

**Why:** Each Android release tightens FGS rules (type declarations, time limits, start restrictions, Play policy review). Getting it wrong produces OEM-specific crashes like `ForegroundServiceStartNotAllowedException`. The plan's downloader legitimately needs long-running work — so the rule is "justify and declare correctly", not "never".

**Detect:**
```bash
grep -rnE "startForeground\s*\(|ServiceCompat\.startForeground" --include=*.kt .
grep -rn "foregroundServiceType" --include=AndroidManifest.xml .
```

**Remediate:** Prefer WorkManager / user-initiated data transfer jobs; if an FGS is truly needed, declare the type in the manifest and request the matching permission.

---

## Readability

### Rule 18: No magic literals; meaningful names

**What:**
- **18a** — Numbers and strings used in branching, timeouts, retries, thresholds, URLs, header names or keys are hoisted into named constants. Allowed inline: `0`, `1`, `-1`, `""`, `.dp` values in UI, serialization annotation values (`@SerialName("...")`), exception messages.
- **18b** — Names convey intent: no single letters (except loop counters and `it`/`e`), no `tmp`/`data1`/`flag`/`obj`, no type prefixes (`strName`, `mUser`).

**Why:** An inline `3` or `5000L` has no meaning and drifts when copy-pasted. A named constant (`MAX_RETRY_ATTEMPTS`, `SEGMENT_TIMEOUT_MS`) documents itself and has one place to change.

**Detect:**
```bash
grep -rnE "(if|when)\s*\([^)]*[<>=!]=?\s*-?[0-9]{2,}\b" --include=*.kt */src/*Main/
grep -rnE "\b(val|var)\s+(tmp|temp|foo|bar|obj|flag|data1|data2)\b" --include=*.kt .
```

**Remediate:** `private const val MAX_RETRY_ATTEMPTS = 3`; rename by role, not type.

---

### Rule 19: Kotlin only; no XML layouts

**What:** No new `.java` files. No XML layout files — UI is Compose (Android) or SwiftUI (iOS).

**Why:** Java can't be shared in KMP and loses null-safety, coroutines and sealed types; XML layouts can't be shared either.

**Detect:** `find . -name "*.java" -not -path "*/build/*"`; `find . -path "*/res/layout*" -name "*.xml" -not -path "*/build/*"`.

**Remediate:** Rewrite in Kotlin / Compose.

---

### Rule 20: Sealed subtypes are nested inside their sealed type

**What:** Every direct subtype of a `sealed interface` / `sealed class` is declared **inside** its body, so it's referenced as `SealedName.Variant`. No top-level subtypes, and no subtypes in separate files, even though Kotlin allows both (same package and module).
```kotlin
sealed interface MediaSource {
    data class Url(val url: String) : MediaSource
    data object Capture : MediaSource
}
```

**Why:**
- Typing `SealedName.` in the IDE lists every subtype, so the whole hierarchy is discoverable from one name.
- Call sites say what they are (`MediaSource.Url`, `LibraryListState.Error`) instead of bare, clash-prone names (`Url` vs Ktor's `Url`, `Error` vs `kotlin.Error`).
- The hierarchy lives in one file, so adding a variant means one place to look and one `when` to update.
- In Swift, nested classes are exported under names derived from the parent, so they're grouped in `Shared.h` too.

**Detect:** for each sealed type, unindented (top-level) lines that name it as a supertype. Nested subtypes are indented, so they don't match. This catches multi-line headers ending in `) : Type`:
```bash
for t in $(grep -rhoE "^(public |internal )?sealed (interface|class) [A-Z][A-Za-z0-9]*" \
             --include="*.kt" --exclude-dir=build . | awk '{print $NF}' | sort -u); do
  grep -rnE "^[^[:space:]/*].*[:,] *$t([ ({<,]|$)" --include="*.kt" --exclude-dir=build . \
    | grep -vE "^[^:]+:[0-9]+:((public|internal|private) )?(fun|val|var|import|typealias|sealed) "
done
```
Validated on 2026-12-01 against top-level `Url`/`Hls`/`Transfer : MediaSource`. It found all three and no false positives (an indented `val source: MediaSource` and a nested `data object Capture : MediaSource` were not reported).

**Remediate:** move each subtype into the sealed type's body, delete its separate file, and update call sites to `SealedName.Variant` (or `import …SealedName.Variant` where the short name is unambiguous).
