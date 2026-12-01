package com.horux.mediahub.domain.model

/**
 * Human-readable place names from reverse geocoding (Phase 3).
 * All nullable: geocoders often return only some levels (e.g. no city at sea).
 */
data class PlaceLabel(
    val country: String?,
    val region: String?,
    val city: String?,
)
