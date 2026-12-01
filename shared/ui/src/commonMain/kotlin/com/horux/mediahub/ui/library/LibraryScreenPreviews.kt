package com.horux.mediahub.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.horux.mediahub.domain.model.GeoInfo
import com.horux.mediahub.domain.model.MediaId
import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.domain.model.MediaSource
import com.horux.mediahub.domain.model.MediaType
import com.horux.mediahub.presentation.library.LibraryFilter
import com.horux.mediahub.presentation.library.LibraryListState
import com.horux.mediahub.presentation.library.LibraryUiState
import com.horux.mediahub.ui.shell.AppTab
import com.horux.mediahub.ui.shell.MediaHubBottomBar
import com.horux.mediahub.ui.theme.MediaHubTheme
import kotlin.time.Instant

// One preview per list state (kmp-code-review Rule 13), plus a phone-sized one with the bottom
// bar, to compare against the mockup. They're cheap because LibraryScreen takes plain state.
//
// Preview data lives here, not in SeedMedia: SeedMedia is `internal` to :shared:data, and
// :shared:ui doesn't depend on data at all.

private val somewhere = GeoInfo(
    latitude = 0.0,
    longitude = 0.0,
    accuracyMeters = 5.0,
    altitudeMeters = null,
    headingDegrees = null,
    isMock = false,
    gridCell = null,
    place = null,
)

private val previewItems = listOf(
    previewItem("p1", "lake.jpg", MediaType.PHOTO, geo = somewhere),
    previewItem("v1", "forest_walk.mp4", MediaType.VIDEO),
    previewItem("p2", "city_skyline.jpg", MediaType.PHOTO),
    previewItem("p3", "dog.jpg", MediaType.PHOTO),
    previewItem("v2", "mountain_timelapse_with_a_long_name.mp4", MediaType.VIDEO, geo = somewhere),
    previewItem("a1", "voice_note_01.m4a", MediaType.AUDIO),
    previewItem("f1", "manual.pdf", MediaType.FILE),
    previewItem("v3", "harbor.mp4", MediaType.VIDEO),
    previewItem("p4", "flower.jpg", MediaType.PHOTO, geo = somewhere),
)

private fun previewItem(id: String, name: String, type: MediaType, geo: GeoInfo? = null) = MediaItem(
    id = MediaId(id),
    name = name,
    type = type,
    filePath = "preview/$name",
    sizeBytes = 1_000_000,
    createdAt = Instant.parse("2026-11-28T09:00:00Z"),
    source = MediaSource.Capture,
    geo = geo,
)

// Wrapped in the app theme like the real root (Rule 11). Surface paints the theme background.
@Composable
private fun PreviewLibrary(state: LibraryUiState) {
    MediaHubTheme {
        Surface {
            LibraryScreen(state = state, onEvent = {})
        }
    }
}

/** Closest to the mockup: the screen plus the bottom bar, at a phone size. */
@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun LibraryWithShellPreview() {
    MediaHubTheme {
        Surface {
            Column {
                LibraryScreen(
                    state = LibraryUiState(list = LibraryListState.Content(previewItems)),
                    onEvent = {},
                    modifier = Modifier.weight(1f),
                )
                MediaHubBottomBar(selected = AppTab.LIBRARY, onSelect = {})
            }
        }
    }
}

@Preview
@Composable
private fun LibraryContentPreview() = PreviewLibrary(
    LibraryUiState(list = LibraryListState.Content(previewItems)),
)

@Preview
@Composable
private fun LibrarySearchPreview() = PreviewLibrary(
    LibraryUiState(query = "dog", list = LibraryListState.Content(previewItems.filter { it.name.contains("dog") })),
)

@Preview
@Composable
private fun LibraryLoadingPreview() = PreviewLibrary(LibraryUiState())

@Preview
@Composable
private fun LibraryEmptyPreview() = PreviewLibrary(
    LibraryUiState(filter = LibraryFilter.AUDIO, list = LibraryListState.Empty),
)

@Preview
@Composable
private fun LibraryErrorPreview() = PreviewLibrary(
    LibraryUiState(list = LibraryListState.Error("Couldn't read the library")),
)
