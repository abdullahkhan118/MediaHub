package com.horux.mediahub.domain.model

/**
 * Where an item was captured, and who may see it.
 *
 * Precise [latitude]/[longitude] are owner-only data. What others may see is decided by
 * [visibility], using the coarse [gridCell] / [place] when it's AREA.
 */
data class GeoInfo(
    val latitude: Double,
    val longitude: Double,
    /** Radius of uncertainty in meters (the "±5 m" in the mockup). Always show it with the location. */
    val accuracyMeters: Double,
    val altitudeMeters: Double?,
    /** Compass heading in degrees, 0–360. Null when the device had no compass reading. */
    val headingDegrees: Double?,
    /** The OS reported a simulated location. A confidence signal, not proof (README §6.4). */
    val isMock: Boolean,
    /** Coarse public cell ID, safe to share. Null until grid snapping exists (Phase 3). */
    val gridCell: String?,
    val place: PlaceLabel?,
    /**
     * Defaults to HIDDEN: privacy by default, and the user opts in to sharing.
     *
     * The default lives in the MODEL, so Android and iOS can't disagree about it. But note:
     * Objective-C has no default arguments, so Swift's initializer still requires this
     * parameter. Check it in Shared.h (Day 3, experiment 1).
     */
    val visibility: MediaVisibility = MediaVisibility.HIDDEN,
)
