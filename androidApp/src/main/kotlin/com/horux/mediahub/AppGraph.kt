package com.horux.mediahub

import com.horux.mediahub.data.repository.DefaultMediaRepository
import com.horux.mediahub.domain.repository.MediaRepository
import com.horux.mediahub.domain.usecase.GetLibraryStatsUseCase
import com.horux.mediahub.domain.usecase.GetLibraryUseCase
import com.horux.mediahub.presentation.library.LibraryViewModel

/**
 * The Android COMPOSITION ROOT: the one place that knows which implementation goes behind
 * each interface. It's hand-written dependency injection, and it's temporary: on Day 5 a
 * Koin module replaces this file line for line.
 *
 * Why here, in androidApp?
 * - It's the only Android module that sees BOTH data (the implementation) and presentation
 *   (the ViewModel). Presentation and ui deliberately can't see data.
 * - `object` = one instance per process, so every screen shares ONE repository, which means
 *   one source of truth. A repository per ViewModel would give each screen its own copy of
 *   the library.
 *
 * Typed as the INTERFACE (`MediaRepository`), so nothing downstream can depend on
 * DefaultMediaRepository-specific API by accident.
 */
object AppGraph {

    // `by lazy`: created on first use, not at app start, and thread-safe by default.
    private val mediaRepository: MediaRepository by lazy { DefaultMediaRepository() }

    // Use cases hold no state, so a new instance per ViewModel is fine and cheap.
    fun libraryViewModel(): LibraryViewModel =
        LibraryViewModel(
            getLibrary = GetLibraryUseCase(mediaRepository),
            getLibraryStats = GetLibraryStatsUseCase(mediaRepository),
        )
}
