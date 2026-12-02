package com.horux.mediahub.data.repository

import com.horux.mediahub.domain.repository.MediaRepository

/*
 * data's PUBLIC entry points for repositories. The implementations are `internal`, so these
 * functions are the only way another module (in practice :shared:di) can get one.
 *
 * The return type is the domain INTERFACE, not the class. Callers can't depend on anything
 * implementation-specific, and :shared:di switches implementations by calling a different
 * function here: the type it binds (MediaRepository) stays the same. This is a "static
 * factory method" (Effective Java, Item 1); `MutableStateFlow()` and `Job()` work the same way.
 */

/** The real in-memory repository (starts empty). Becomes Room-backed on Day 5. */
fun inMemoryMediaRepository(): MediaRepository = DefaultMediaRepository()

/** An in-memory repository pre-filled with [SeedMedia], for development and demos. */
fun mockMediaRepository(): MediaRepository = MockMediaRepository()
