package com.horux.mediahub.domain.usecase

import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.domain.model.MediaType
import com.horux.mediahub.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The library rule, written once for both platforms: which items to show, in which order.
 *
 * Filtering happens in memory today. On Day 8 it can move into a Room query (WHERE type = ?)
 * without the ViewModel noticing, because this signature stays the same. That's the payoff
 * of putting the rule behind a use case.
 */
class GetLibraryUseCase(
    private val repository: MediaRepository,
) {
    /**
     * @param type `null` means "all types". It's a domain `MediaType?`, not presentation's
     *   `LibraryFilter`: domain doesn't know that filter chips exist. The ViewModel maps
     *   chip → type (`LibraryFilter.ALL` → `null`).
     * @param query case-insensitive match on the item name. Blank means "no search".
     * @return the matching items, newest first. A new list is emitted every time the repository
     *   changes.
     */
    operator fun invoke(type: MediaType?, query: String): Flow<List<MediaItem>> {
        // Normalize ONCE, outside the lambda: `map` runs on every emission, so there's no need
        // to trim the same string again each time.
        val search = query.trim()
        return repository.observeItems().map { items ->
            items
                // `type == null ||` short-circuits: with no type selected, every item passes.
                .filter { type == null || it.type == type }
                // `contains(…, ignoreCase = true)` is stdlib and works on every target.
                // (`lowercase()` on both sides would also work, but allocates two strings per item.)
                .filter { search.isEmpty() || it.name.contains(search, ignoreCase = true) }
                // `Instant` is Comparable, so it can be a sort key directly. Descending = newest first.
                .sortedByDescending { it.createdAt }
        }
    }
}
