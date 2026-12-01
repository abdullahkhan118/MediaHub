package com.horux.mediahub.presentation.library

import com.horux.mediahub.domain.model.LibraryStats

/**
 * Everything the Library screen draws, as one immutable snapshot.
 *
 * The ViewModel exposes exactly one `StateFlow<LibraryUiState>` (kmp-code-review Rule 4).
 * A new snapshot is created with `copy(...)` and replaces the old one; nobody mutates it.
 *
 * Shape: a data class with a sealed part. [filter] and [query] are top-level because the
 * chips and search bar are visible in EVERY list state (loading, empty, content, error). Only
 * the grid area changes, so only [list] is sealed.
 *
 * Default values make `LibraryUiState()` the initial state (`stateIn`'s `initialValue`).
 * Swift won't see these defaults (Objective-C has no default arguments), but Swift only
 * READS this state, and Kotlin creates it.
 */
data class LibraryUiState(
    /** The selected chip. ALL on first open. */
    val filter: LibraryFilter = LibraryFilter.ALL,
    /** The search text exactly as typed (the use case trims it). */
    val query: String = "",
    /**
     * The dashboard numbers. `null` until the stats flow emits for the first time. That's
     * different from "0 items", so the UI can show a placeholder instead of a misleading "0".
     */
    val stats: LibraryStats? = null,
    val list: LibraryListState = LibraryListState.Loading,
)
