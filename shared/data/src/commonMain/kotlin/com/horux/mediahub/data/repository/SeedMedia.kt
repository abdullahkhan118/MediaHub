package com.horux.mediahub.data.repository

import com.horux.mediahub.domain.model.GeoInfo
import com.horux.mediahub.domain.model.MediaId
import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.domain.model.MediaSource
import com.horux.mediahub.domain.model.MediaType
import com.horux.mediahub.domain.model.MediaVisibility
import com.horux.mediahub.domain.model.PlaceLabel
import kotlin.time.Instant

// Named sizes instead of magic numbers (kmp-code-review Rule 18). `const val` works in
// commonMain: it's a compile-time constant inlined at each use, on every target.
// Binary units (1 KB = 1024 B), the same convention as Android's Formatter and iOS's
// ByteCountFormatter `.binary` style. Keep it in mind when you write the "4.8 GB" formatter.
private const val KB = 1_024L
private const val MB = 1_024L * KB
private const val GB = 1_024L * MB

/**
 * The library's first-launch content: 12 items covering every [MediaType] and every
 * [MediaSource] variant, so every filter chip shows something and the dashboard has
 * believable numbers (about 4.7 GB in total).
 *
 * `internal object`:
 * - `object`: one shared, immutable list. No instances are needed, so there's no `class`.
 * - `internal`: visible only inside `:shared:data`. Presentation can't reach it (it doesn't
 *   even depend on data), and Swift never sees it: internal declarations are left out of
 *   Shared.h even when the module is linked into the framework.
 *
 * Everything is FIXED (IDs, dates, sizes), never `Uuid.random()` or `Clock.System.now()`:
 * - tests can assert exact values ("12 items", "newest is trip_vlog.mp4"),
 * - the list order is the same on every launch and on both platforms.
 *
 * Day 8: Room's first-launch callback inserts these same items into the database, so
 * this object survives the move to persistence.
 */
internal object SeedMedia {

    val items: List<MediaItem> = listOf(
        // ── Photos ────────────────────────────────────────────────────────────
        MediaItem(
            id = MediaId("seed-photo-01"),
            name = "IMG_0001.jpg",
            type = MediaType.PHOTO,
            // A RELATIVE path: the real base directory differs per platform (app files dir
            // on Android, Application Support on iOS) and is only known at runtime.
            filePath = "media/photos/IMG_0001.jpg",
            sizeBytes = 4 * MB,
            // Instant.parse takes ISO-8601 in UTC ("Z"). It's stdlib `kotlin.time`, not
            // java.time, so it compiles for iOS too.
            createdAt = Instant.parse("2026-11-28T09:15:00Z"),
            source = MediaSource.Capture,
            geo = GeoInfo(
                latitude = 48.8584,
                longitude = 2.2945,
                accuracyMeters = 5.0,
                altitudeMeters = 35.0,
                headingDegrees = 270.0,
                isMock = false,
                gridCell = null,
                place = PlaceLabel(country = "France", region = "Île-de-France", city = "Paris"),
                visibility = MediaVisibility.EXACT, // the user chose to share the exact spot
            ),
        ),
        MediaItem(
            id = MediaId("seed-photo-02"),
            name = "IMG_0002.heic",
            type = MediaType.PHOTO,
            filePath = "media/photos/IMG_0002.heic",
            sizeBytes = 3 * MB,
            createdAt = Instant.parse("2026-11-27T18:40:00Z"),
            source = MediaSource.Capture,
            geo = GeoInfo(
                latitude = 37.8199,
                longitude = -122.4783,
                accuracyMeters = 12.0,
                altitudeMeters = null,
                headingDegrees = null,
                isMock = false,
                gridCell = null,
                place = PlaceLabel(country = "United States", region = "California", city = "San Francisco"),
                // `visibility` is omitted on purpose, so the model's default (HIDDEN) applies.
                // A test can check that this item's visibility is HIDDEN.
            ),
        ),
        MediaItem(
            id = MediaId("seed-photo-03"),
            name = "sunset.jpg",
            type = MediaType.PHOTO,
            filePath = "media/photos/sunset.jpg",
            sizeBytes = 6 * MB,
            createdAt = Instant.parse("2026-11-20T07:05:00Z"),
            source = MediaSource.Url(url = "https://example.com/images/sunset.jpg"),
            geo = null, // downloaded files have no capture location
        ),

        // ── Videos (most of the total size) ─────────────────────────────────────
        MediaItem(
            id = MediaId("seed-video-01"),
            name = "trip_vlog.mp4",
            type = MediaType.VIDEO,
            filePath = "media/videos/trip_vlog.mp4",
            sizeBytes = 1_400 * MB,
            createdAt = Instant.parse("2026-11-29T16:30:00Z"), // the newest item
            source = MediaSource.Capture,
            geo = GeoInfo(
                latitude = 35.6586,
                longitude = 139.7454,
                accuracyMeters = 8.0,
                altitudeMeters = 40.0,
                headingDegrees = 90.0,
                isMock = false,
                gridCell = null,
                place = PlaceLabel(country = "Japan", region = "Tokyo", city = "Tokyo"),
                visibility = MediaVisibility.AREA, // others see "Tokyo", not the coordinates
            ),
        ),
        MediaItem(
            id = MediaId("seed-video-02"),
            name = "lecture_01.ts",
            type = MediaType.VIDEO,
            filePath = "media/videos/lecture_01.ts",
            sizeBytes = 1_200 * MB,
            createdAt = Instant.parse("2026-11-18T11:00:00Z"),
            // HLS downloads merge into a .ts file (README §6.2) until remuxing exists.
            source = MediaSource.Hls(playlistUrl = "https://example.com/streams/lecture_01/master.m3u8"),
            geo = null,
        ),
        MediaItem(
            id = MediaId("seed-video-03"),
            name = "clip_from_pixel.mp4",
            type = MediaType.VIDEO,
            filePath = "media/videos/clip_from_pixel.mp4",
            sizeBytes = 850 * MB,
            createdAt = Instant.parse("2026-11-15T20:45:00Z"),
            source = MediaSource.Transfer(peerName = "Pixel 9"),
            geo = null,
        ),

        // ── Audio ────────────────────────────────────────────────────────────
        MediaItem(
            id = MediaId("seed-audio-01"),
            name = "voice_note_01.m4a",
            type = MediaType.AUDIO,
            filePath = "media/audio/voice_note_01.m4a",
            sizeBytes = 3 * MB,
            createdAt = Instant.parse("2026-11-26T08:20:00Z"),
            source = MediaSource.Capture,
            geo = null, // the user didn't grant location for this recording
        ),
        MediaItem(
            id = MediaId("seed-audio-02"),
            name = "podcast_ep42.mp3",
            type = MediaType.AUDIO,
            filePath = "media/audio/podcast_ep42.mp3",
            sizeBytes = 68 * MB,
            createdAt = Instant.parse("2026-11-22T06:00:00Z"),
            source = MediaSource.Url(url = "https://example.com/podcasts/ep42.mp3"),
            geo = null,
        ),
        MediaItem(
            id = MediaId("seed-audio-03"),
            name = "interview.m4a",
            type = MediaType.AUDIO,
            filePath = "media/audio/interview.m4a",
            sizeBytes = 120 * MB,
            createdAt = Instant.parse("2026-11-12T14:10:00Z"),
            source = MediaSource.Transfer(peerName = "iPhone 17"),
            geo = null,
        ),

        // ── Files ────────────────────────────────────────────────────────────
        MediaItem(
            id = MediaId("seed-file-01"),
            name = "manual.pdf",
            type = MediaType.FILE,
            filePath = "media/files/manual.pdf",
            sizeBytes = 12 * MB,
            createdAt = Instant.parse("2026-11-25T10:00:00Z"),
            source = MediaSource.Url(url = "https://example.com/docs/manual.pdf"),
            geo = null,
        ),
        MediaItem(
            id = MediaId("seed-file-02"),
            name = "dataset.zip",
            type = MediaType.FILE,
            filePath = "media/files/dataset.zip",
            sizeBytes = 1 * GB,
            createdAt = Instant.parse("2026-11-10T13:30:00Z"),
            source = MediaSource.Url(url = "https://example.com/data/dataset.zip"),
            geo = null,
        ),
        MediaItem(
            id = MediaId("seed-file-03"),
            name = "notes.txt",
            type = MediaType.FILE,
            filePath = "media/files/notes.txt",
            sizeBytes = 24 * KB,
            createdAt = Instant.parse("2026-11-08T22:05:00Z"), // the oldest item
            source = MediaSource.Transfer(peerName = "Galaxy S25"),
            geo = null,
        ),
    )
}
