package com.horux.mediahub.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.horux.mediahub.domain.model.LibraryStats
import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.domain.usecase.GetLibraryStatsUseCase
import com.horux.mediahub.domain.usecase.GetLibraryUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// How long the upstream keeps running after the last collector leaves (kmp-code-review Rule 18).
// Android: rides out a rotation without restarting the repository flow.
// iOS: no rotation, but when SwiftUI stops observing (Day 4), work stops 5 s later.
private const val STOP_TIMEOUT_MILLIS = 5_000L

// Shown when an exception has no message. A plain string for now; localized strings come later.
private const val UNKNOWN_ERROR_MESSAGE = "Something went wrong"

/**
 * Screen logic for the Library: turns user events + use-case flows into ONE [LibraryUiState].
 *
 * It's the SAME class on Android and iOS: `androidx.lifecycle.ViewModel` from commonMain.
 * - Android: created by a ViewModelStoreOwner, and cleared when that owner is destroyed for good.
 * - iOS: Swift owns it, and who calls `clear()` is a Day 4 decision. Until then,
 *   `viewModelScope` lives as long as the object.
 *
 * Its constructor takes USE CASES only (kmp-code-review Rule 7). It doesn't know
 * `MediaRepository` or `DefaultMediaRepository`; presentation doesn't even depend on
 * :shared:data. The composition root builds the graph (Day 4), and Koin does it from Day 5.
 */
class LibraryViewModel(
    private val getLibrary: GetLibraryUseCase,
    private val getLibraryStats: GetLibraryStatsUseCase,
) : ViewModel() {

    // ── Inputs ────────────────────────────────────────────────────────────────
    // Private and mutable. Events write these, and NOTHING else writes state. The public
    // state is derived from them, so it can't get out of sync with what the user chose.
    //
    // ORDER MATTERS: these must be declared ABOVE `uiState`. Properties initialize top to
    // bottom, and `uiState`'s initializer calls `loadRequests()`, which reads these. Declared
    // below it, they'd still be null at that moment: a crash that no compiler error warns
    // you about.
    private val filter = MutableStateFlow(LibraryFilter.ALL)
    private val query = MutableStateFlow("")

    // Not data the UI shows: incrementing it just makes `combine` emit again, which restarts
    // the loading pipeline (see Retry in onEvent).
    private val retryCount = MutableStateFlow(0)

    // ── Output ────────────────────────────────────────────────────────────────
    /**
     * The one public state (kmp-code-review Rule 4). Typed as read-only `StateFlow`, so
     * neither Compose nor Swift can write to it.
     *
     * Reads as a sentence: "for every load request, load the library (dropping the previous
     * load), and keep the latest state".
     *
     * - `flatMapLatest`: for each new request, CANCEL the running load and start a new one.
     *   That's the "Latest": a stale search can never overwrite a newer one.
     *   It's still `@ExperimentalCoroutinesApi` in coroutines 1.11.0, so `@OptIn` goes on this
     *   one property, the smallest scope that uses it.
     * - `stateIn`: make it hot and remember the latest value, so the UI can read `.value`.
     *   - viewModelScope: cancelled when the ViewModel is cleared; runs on
     *     Dispatchers.Main.immediate (main thread on Android, main queue on iOS).
     *   - WhileSubscribed: the upstream runs only while someone collects (+ the timeout).
     *   - LibraryUiState(): the initial value (filter ALL, query "", stats null, Loading).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<LibraryUiState> =
        loadRequests()
            .flatMapLatest { request -> loadLibrary(request) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = LibraryUiState(),
            )

    // ── Events ────────────────────────────────────────────────────────────────
    /**
     * The ONE entry point for user actions (kmp-code-review Rule 5). Swift calls e.g.
     * `viewModel.onEvent(event: LibraryUiEvent.Retry.shared)`.
     *
     * `when` on a sealed type used as a statement must still be exhaustive (Kotlin 1.7+).
     * Adding a variant to LibraryUiEvent breaks the build here until it's handled.
     */
    fun onEvent(event: LibraryUiEvent) {
        when (event) {
            // Assigning `value` on a MutableStateFlow is thread-safe. If the value is equal to
            // the current one, StateFlow doesn't emit, so tapping the same chip twice costs nothing.
            is LibraryUiEvent.FilterSelected -> filter.value = event.filter

            // Note for the UI (Day 4/7): give the search TextField its own local text state, and
            // send QueryChanged from it. If the field rendered `uiState.query`, each keystroke
            // would make a round trip through this pipeline, and the cursor can jump.
            is LibraryUiEvent.QueryChanged -> query.value = event.query

            // `update` is an atomic read-modify-write: two quick taps both count.
            // (`retryCount.value++` is a read, then a separate write, and can lose one.)
            // `it + 1`, not `++it`: `it` is a lambda PARAMETER, and parameters are `val`, so `++`
            // (which assigns back) doesn't compile. `update` wants the NEW value RETURNED.
            LibraryUiEvent.Retry -> retryCount.update { it + 1 }
        }
    }

    // ── Pipeline steps (private) ────────────────────────────────────────────────

    /**
     * Step 1: one [LoadRequest] per input change.
     *
     * `retryCount` is only a trigger, so its value is ignored (`_`). `combine` emits even when
     * the new request equals the last one, which is exactly what Retry needs: the same request
     * again, so the load runs again.
     */
    private fun loadRequests(): Flow<LoadRequest> =
        combine(filter, query, retryCount) { filter, query, _ ->
            LoadRequest(filter = filter, query = query)
        }

    /**
     * Step 2: load the library for ONE request. Emits a new state whenever the items OR the
     * stats change. `combine` waits until both use cases have emitted once, then emits on
     * every change of either.
     *
     * `catch` belongs HERE, on this inner flow (not after `flatMapLatest` in `uiState`):
     * - Here, a failure ends only THIS load. The outer flow of requests keeps running, so Retry
     *   or a new filter starts a fresh load.
     * - After `flatMapLatest`, the exception would complete the whole outer flow. `stateIn`
     *   would hold the Error forever, and Retry would do nothing, because nobody listens to the
     *   inputs anymore.
     * `catch` only sees exceptions from UPSTREAM of it. Cancellation isn't swallowed, so
     * `flatMapLatest` can still cancel this load.
     */
    private fun loadLibrary(request: LoadRequest): Flow<LibraryUiState> =
        combine(
            getLibrary(request.filter.mediaType, request.query),
            getLibraryStats(),
        ) { items, stats ->
            request.toLoadedState(items, stats)
        }.catch { throwable ->
            emit(request.toErrorState(throwable))
        }

    /**
     * What the screen asked for: the inputs of one load. A named class instead of
     * `Pair<LibraryFilter, String>`, so code reads `request.query`, not `pair.second`.
     *
     * Nested and private: it exists only inside this ViewModel, so it never reaches Shared.h.
     */
    private data class LoadRequest(
        val filter: LibraryFilter,
        val query: String,
    )

    // Step 3: turning results into UI state. These are pure functions (same input, same output,
    // no flows), so they're trivial to reason about. They're extensions on LoadRequest, because
    // every state echoes back the filter and query that produced it.

    /** A successful load: the matching items (or Empty) plus the dashboard stats. */
    private fun LoadRequest.toLoadedState(
        items: List<MediaItem>,
        stats: LibraryStats,
    ): LibraryUiState =
        LibraryUiState(
            filter = filter,
            query = query,
            stats = stats,
            list = items.toListState(),
        )

    /** A failed load. `stats` stays null: there's nothing trustworthy to show. */
    private fun LoadRequest.toErrorState(throwable: Throwable): LibraryUiState =
        LibraryUiState(
            filter = filter,
            query = query,
            list = LibraryListState.Error(throwable.message ?: UNKNOWN_ERROR_MESSAGE),
        )

    /** No items → Empty (so the UI must show an empty message), otherwise → Content. */
    private fun List<MediaItem>.toListState(): LibraryListState =
        if (isEmpty()) LibraryListState.Empty else LibraryListState.Content(this)
}
