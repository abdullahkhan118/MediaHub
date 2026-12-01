package com.horux.mediahub.ui.navigation

import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.ui.shell.AppTab

/**
 * Every screen the app can show. A sealed type, so `when (destination)` in App() must handle
 * all of them, and a new screen won't compile until it's drawn somewhere.
 * Subtypes are nested (kmp-code-review Rule 20).
 *
 * Detail screens carry the whole [MediaItem]. That's simple and fine while navigation state
 * lives in memory. With Navigation Compose (Day 6+), routes carry only an ID, and a
 * ViewModel loads the item, because routes must be saveable in a Bundle.
 */
sealed interface Destination {

    /** Whether the five-tab bar shows under this screen (mockup: hidden on full-screen pages). */
    val showsBottomBar: Boolean get() = true

    /** Dark screens (camera, lock) paint the area behind the system bars dark too. */
    val isDark: Boolean get() = false

    // ── Tab roots ────────────────────────────────────────────────────────────────
    data object Home : Destination
    data object Downloads : Destination
    data object Capture : Destination {
        override val showsBottomBar get() = false
        override val isDark get() = true
    }
    data object Nearby : Destination {
        override val showsBottomBar get() = false
    }
    data object Settings : Destination

    // ── Pushed screens ───────────────────────────────────────────────────────────
    /** The grid. [startWithSearch]: opened from Home's search bar, so search starts open. */
    data class MediaLibrary(val startWithSearch: Boolean = false) : Destination

    data class MediaDetail(val item: MediaItem) : Destination {
        override val showsBottomBar get() = false
    }

    data class LocationMap(val item: MediaItem) : Destination {
        override val showsBottomBar get() = false
    }

    data object Transfer : Destination {
        override val showsBottomBar get() = false
    }

    data object Lock : Destination {
        override val showsBottomBar get() = false
        override val isDark get() = true
    }
}

/** The first screen of each tab's back stack. */
val AppTab.root: Destination
    get() = when (this) {
        AppTab.LIBRARY -> Destination.Home
        AppTab.DOWNLOADS -> Destination.Downloads
        AppTab.CAPTURE -> Destination.Capture
        AppTab.NEARBY -> Destination.Nearby
        AppTab.SETTINGS -> Destination.Settings
    }
