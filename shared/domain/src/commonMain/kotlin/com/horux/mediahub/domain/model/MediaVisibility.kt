package com.horux.mediahub.domain.model

/**
 * Who may see an item's location (README: "hidden, area or exact").
 *
 * Not named `Visibility`: SwiftUI already has a `Visibility` type, and a Swift file that
 * imports both SwiftUI and Shared would get "'Visibility' is ambiguous".
 *
 * In Swift a Kotlin enum is a class with static instances (`MediaVisibility.hidden`), not a
 * Swift enum, so `switch` over it isn't exhaustive until SKIE (Day 4).
 */
enum class MediaVisibility {
    /** Location is never shown to anyone but the owner. The default (see [GeoInfo.visibility]). */
    HIDDEN,

    /** Only a coarse area (the public grid cell / place label) is shown. */
    AREA,

    /** Precise coordinates are shown. */
    EXACT,
}
