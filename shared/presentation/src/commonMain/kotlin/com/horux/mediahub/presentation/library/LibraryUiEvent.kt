package com.horux.mediahub.presentation.library

/**
 * Every action the user can take on the Library screen, as a type.
 *
 * The ViewModel has ONE entry point, `onEvent(event: LibraryUiEvent)`, instead of
 * `onFilterSelected()`, `onQueryChanged()` and so on (kmp-code-review Rule 5):
 * - adding an action = adding a variant here; the compiler then points at the `when`,
 * - for iOS, it's one method in Shared.h, and Swift sends e.g. `LibraryUiEvent.Retry.shared`,
 * - every action can be logged and tested the same way.
 */
sealed interface LibraryUiEvent {

    /** A filter chip was tapped. */
    data class FilterSelected(
        val filter: LibraryFilter,
    ) : LibraryUiEvent

    /** The search text changed (every keystroke; any debouncing happens in the ViewModel). */
    data class QueryChanged(
        val query: String,
    ) : LibraryUiEvent

    /** The user tapped "Try again" on the error state. */
    data object Retry : LibraryUiEvent
}
