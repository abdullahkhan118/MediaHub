package com.horux.mediahub.domain.model

/**
 * The dashboard numbers ("128 items · 4.8 GB").
 *
 * Raw numbers only. Turning bytes into "4.8 GB" is presentation's job, because it's display
 * formatting (and `String.format` doesn't exist in commonMain anyway).
 *
 * "3 downloads" is deliberately missing: downloads have no domain model until Phase 1.
 */
data class LibraryStats(
    val itemCount: Int,
    val totalSizeBytes: Long,
    /**
     * In Swift: `[MediaType: KotlinInt]`. Map values are boxed objects (`KotlinInt`), because an
     * Objective-C dictionary can't hold a primitive Int. Read with `.intValue`.
     */
    val countByType: Map<MediaType, Int>,
)
