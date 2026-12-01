package com.horux.mediahub.domain.usecase

import com.horux.mediahub.domain.model.LibraryStats
import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.domain.model.MediaType
import com.horux.mediahub.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The dashboard numbers ("128 items · 4.8 GB"), kept up to date as the library changes.
 *
 * It returns a `Flow`, not a one-shot value: whenever the repository emits a new list
 * (an item is added, or a download finishes), new stats follow automatically. Android and
 * iOS share this rule, so the two dashboards can't disagree about the numbers.
 */
class GetLibraryStatsUseCase(
    private val repository: MediaRepository,
) {
    /**
     * `operator fun invoke` makes the instance callable like a function:
     * `getLibraryStats()` instead of `getLibraryStats.invoke()`. That's the usual use-case
     * convention on Android.
     *
     * Swift has no Kotlin operators, so on iOS it's a plain method: `useCase.invoke()`.
     *
     * Cold flow: nothing runs until someone collects it (the ViewModel's `stateIn`).
     * `map` transforms each emitted list. The repository decides which thread emits; this
     * function adds no `Dispatchers` (CLAUDE.md: domain stays free of threading choices).
     */
    operator fun invoke(): Flow<LibraryStats> =
        repository.observeItems().map { items -> items.toLibraryStats() }
}

/**
 * Pure function: same list in, same stats out, so it's trivial to test.
 * `private` to this file: it's an implementation detail, not domain API, and keeping it
 * private also keeps it out of Shared.h.
 */
private fun List<MediaItem>.toLibraryStats(): LibraryStats =
    LibraryStats(
        itemCount = size,
        // sumOf over Longs returns a Long. Sizes are in bytes, and 4.8 GB overflows an Int.
        totalSizeBytes = sumOf { it.sizeBytes },
        // EVERY MediaType gets a key, with 0 when there are no items of that type.
        // `groupingBy { it.type }.eachCount()` would be shorter, but it leaves out types with
        // no items. The UI would then have to handle "missing" vs "0" separately, and in
        // Swift a missing key is nil, which is one more optional to unwrap.
        // `MediaType.entries` (Kotlin 1.9+) replaces the older `values()`, which allocated a
        // new array on every call.
        countByType = MediaType.entries.associateWith { type -> count { it.type == type } },
    )
