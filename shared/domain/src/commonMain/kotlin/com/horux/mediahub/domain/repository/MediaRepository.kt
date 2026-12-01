package com.horux.mediahub.domain.repository

import com.horux.mediahub.domain.model.MediaItem
import kotlinx.coroutines.flow.Flow

interface MediaRepository {
    fun observeItems(): Flow<List<MediaItem>>
    suspend fun add(item: MediaItem)
}