package com.horux.mediahub.presentation.library

import com.horux.mediahub.domain.model.MediaType

/**
 * The filter chips on the Library screen: All / Photos / Videos / Audio / Files.
 *
 * Chips are a UI concept, so this lives in presentation, not domain. [mediaType] is the
 * ONE place where a chip meets the domain: the ViewModel passes it to `GetLibraryUseCase`.
 *
 * An enum can have a constructor property: each entry passes its own value. This keeps the
 * mapping next to the entries, so adding a chip without a mapping is a compile error,
 * not a forgotten branch in a `when` somewhere else.
 *
 * In Swift: a class with static instances (`LibraryFilter.photos`), with `mediaType` as a
 * property. The chip order is `LibraryFilter.entries`. On iOS, use the exported `entries`
 * list rather than re-typing the chips.
 */
enum class LibraryFilter(val mediaType: MediaType?) {
    ALL(mediaType = null), // null = no type filter (see GetLibraryUseCase)
    PHOTOS(mediaType = MediaType.PHOTO),
    VIDEOS(mediaType = MediaType.VIDEO),
    AUDIO(mediaType = MediaType.AUDIO),
    FILES(mediaType = MediaType.FILE),
}
