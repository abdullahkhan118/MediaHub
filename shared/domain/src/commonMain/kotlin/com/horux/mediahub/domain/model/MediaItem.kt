package com.horux.mediahub.domain.model

import kotlin.time.Instant

data class MediaItem(
    val id: MediaId,
    val name: String,
    val type: MediaType,
    val filePath: String,
    val sizeBytes: Long,
    val createdAt: Instant,
    val source: MediaSource,
    val geo: GeoInfo?,
)