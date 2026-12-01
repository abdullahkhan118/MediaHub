package com.horux.mediahub.ui.sample

import com.horux.mediahub.domain.model.GeoInfo
import com.horux.mediahub.domain.model.MediaId
import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.domain.model.MediaSource
import com.horux.mediahub.domain.model.MediaType
import com.horux.mediahub.domain.model.MediaVisibility
import com.horux.mediahub.domain.model.PlaceLabel
import kotlin.time.Instant

// PREVIEW-ONLY media items, shared by the @Preview functions of several screens.
//
// Why not SeedMedia? It's `internal` to :shared:data, and :shared:ui doesn't depend on data
// at all (only androidApp, the composition root, does). `internal` keeps it out of ui code.
// The running app never uses this list: it shows the repository's data.

internal val previewGeo = GeoInfo(
    latitude = 37.7749,
    longitude = -122.4194,
    accuracyMeters = 5.0,
    altitudeMeters = 16.0,
    headingDegrees = null,
    isMock = false,
    gridCell = null,
    place = PlaceLabel(country = "United States", region = "California", city = "San Francisco"),
    visibility = MediaVisibility.AREA,
)

internal val previewMediaItems: List<MediaItem> = listOf(
    previewItem("p1", "lake.jpg", MediaType.PHOTO, 2_516_582, geo = previewGeo),
    previewItem("v1", "coastal_walk.mp4", MediaType.VIDEO, 641_728_512, geo = previewGeo),
    previewItem("p2", "city_skyline.jpg", MediaType.PHOTO, 3_145_728),
    previewItem("p3", "dog.jpg", MediaType.PHOTO, 1_887_436),
    previewItem("v2", "mountain_timelapse_with_a_long_name.mp4", MediaType.VIDEO, 312_475_648),
    previewItem("a1", "voice_note_01.m4a", MediaType.AUDIO, 3_145_728),
    previewItem("f1", "manual.pdf", MediaType.FILE, 12_582_912),
    previewItem("v3", "harbor.mp4", MediaType.VIDEO, 98_566_144),
    previewItem("p4", "flower.jpg", MediaType.PHOTO, 2_202_009, geo = previewGeo),
)

private fun previewItem(
    id: String,
    name: String,
    type: MediaType,
    size: Long,
    geo: GeoInfo? = null,
) = MediaItem(
    id = MediaId(id),
    name = name,
    type = type,
    filePath = "preview/$name",
    sizeBytes = size,
    createdAt = Instant.parse("2026-06-05T09:00:00Z"),
    source = MediaSource.Capture,
    geo = geo,
)
