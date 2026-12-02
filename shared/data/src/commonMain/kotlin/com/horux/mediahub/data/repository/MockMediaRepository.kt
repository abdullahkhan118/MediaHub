package com.horux.mediahub.data.repository

import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The app's implementation of domain's [MediaRepository]: in memory for now, starting from
 * [SeedMedia]. On Day 8 its insides switch to a Room DAO; the public API (the interface)
 * stays the same, so the use cases and ViewModel don't change.
 *
 * Who sees this class: only :shared:data. It's `internal`, so no other module can write
 * `MockMediaRepository()` and create a second, separate copy of the library. Everyone else
 * gets it as a [MediaRepository] from the factory function in `MediaRepositories.kt`, which
 * `:shared:di` binds as a Koin `single`. (Same reason it isn't in Shared.h for Swift.)
 *
 * @param initialItems what the library starts with. The default is the seed data, for the
 *   app. Tests pass `emptyList()` or their own items to control the starting point.
 *   A PUBLIC constructor may use the `internal` SeedMedia as a default value: the default is
 *   computed inside this module, so callers never touch SeedMedia themselves.
 */
internal class MockMediaRepository(
    initialItems: List<MediaItem> = SeedMedia.items,
) : MediaRepository {

    // The single source of truth for the library while it's in memory.
    // StateFlow fits a repository well: it always has a value, so a new collector gets the
    // current list immediately, and it only emits when the list actually changes (it skips
    // values that are `==` to the current one).
    private val items = MutableStateFlow(initialItems)

    /**
     * `asStateFlow()` returns a read-only view. Returning `items` directly (typed as `Flow`)
     * would let a caller cast it back with `as MutableStateFlow` and write to it.
     * The view costs nothing extra; it wraps the same flow.
     */
    override fun observeItems(): Flow<List<MediaItem>> = items.asStateFlow()

    /**
     * Adds [item]. If an item with the same id already exists, it's REPLACED instead of
     * duplicated (an upsert). Two reasons:
     * - IDs must be unique: Compose's `LazyVerticalGrid(key = { it.id })` and SwiftUI's
     *   `ForEach` both rely on stable, unique IDs, and Compose crashes on duplicate keys.
     * - Room's `@Insert(onConflict = REPLACE)` on Day 8 behaves the same way, so the
     *   behavior won't change when the storage does.
     *
     * `update { current -> … }` is an atomic compare-and-set loop. If another coroutine
     * changed the list in between, the lambda runs again with the NEW `current`. That's why
     * the lambda must build the result from its parameter, never from `items.value`, which
     * could be stale and silently drop a concurrent add.
     *
     * `suspend` although nothing suspends today: the interface is shaped for Room on Day 8,
     * where inserts are suspend calls. Changing a signature later would ripple to every caller.
     */
    override suspend fun add(item: MediaItem) {
        items.update { current ->
            // Both operators create NEW lists. StateFlow needs a new instance to see a change:
            // mutating the same list in place would leave it `==` to itself, and no emission
            // would happen.
            current.filterNot { it.id == item.id } + item
        }
    }
}
