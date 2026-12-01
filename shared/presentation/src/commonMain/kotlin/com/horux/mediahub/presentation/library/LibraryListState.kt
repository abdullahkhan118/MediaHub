package com.horux.mediahub.presentation.library

import com.horux.mediahub.domain.model.MediaItem

/**
 * The state of the GRID AREA only. The chips and search bar stay on screen in every state,
 * so they live in [LibraryUiState], not here.
 *
 * Variants are nested (kmp-code-review Rule 20): `LibraryListState.` lists them all.
 *
 * UI code switches on this:
 * - Compose: `when (state.list) { … }`. It's exhaustive, so adding a variant breaks the build
 *   until every screen handles it.
 * - Swift (before SKIE): `if let content = state.list as? LibraryListState.Content`, which is
 *   NOT exhaustive. SKIE fixes this on Day 4.
 */
sealed interface LibraryListState {

    /** Before the first emission. The ViewModel's `stateIn` starts here. */
    data object Loading : LibraryListState

    /**
     * Nothing matches the current filter/search, or the library is empty.
     * Kept separate from `Content(emptyList())` so the UI can't forget to show an
     * empty-state message.
     */
    data object Empty : LibraryListState

    /** At least one item, already filtered and sorted (newest first) by `GetLibraryUseCase`. */
    data class Content(
        val items: List<MediaItem>,
    ) : LibraryListState

    /**
     * Loading failed. [message] is for display; the user can send `LibraryUiEvent.Retry`.
     *
     * Named `Error` on purpose: nested, it's `LibraryListState.Error`. Inside this interface
     * it shadows `kotlin.Error`; outside, you always write the qualified name, so there's no
     * confusion. That's one benefit of nesting.
     */
    data class Error(
        val message: String,
    ) : LibraryListState
}
