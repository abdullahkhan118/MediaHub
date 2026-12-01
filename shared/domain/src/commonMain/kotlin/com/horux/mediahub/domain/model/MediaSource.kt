package com.horux.mediahub.domain.model

/**
 * Where a [MediaItem] came from.
 *
 * Why `sealed` and not an `enum`? Each variant carries DIFFERENT data (a URL, a
 * playlist URL, a peer name, or nothing). An enum constant can't do that per case.
 * Swift's equivalent is an `enum` with associated values.
 *
 * Project rule (kmp-code-review Rule 20): subtypes are NESTED inside the sealed type.
 * - Typing `MediaSource.` in the IDE lists every variant, so the hierarchy is discoverable.
 * - Call sites read as `MediaSource.Url(…)` rather than a bare, clash-prone `Url(…)`
 *   (Ktor has a `Url` class too, and that arrives later).
 * - The whole hierarchy lives in one file, so adding a variant is one place to look.
 *
 * In Swift (no SKIE yet) this becomes a protocol `MediaSource` plus one class per variant.
 * Experiment: find the Swift name of `MediaSource.Url` in Shared.h. Is it `MediaSource.Url`
 * or `MediaSourceUrl`? Then `if let url = source as? <that name> { … }`. There's no
 * exhaustive `switch` until SKIE (Day 4).
 */
sealed interface MediaSource {

    /** Downloaded from a direct file URL. `String`, not `java.net.URL`: that's JDK-only. */
    data class Url(
        val url: String,
    ) : MediaSource

    /** Downloaded from an HLS stream; [playlistUrl] is the master or media playlist (.m3u8). */
    data class Hls(
        val playlistUrl: String,
    ) : MediaSource

    /**
     * Captured on this device.
     *
     * `data object`: no fields, so one instance is enough. Unlike a plain `object`, it gets a
     * readable toString() ("Capture") and a proper equals/hashCode, which is useful in logs and tests.
     * In Swift it's a class with a `shared` instance.
     */
    data object Capture : MediaSource

    /** Received from another device over Wi-Fi/BLE (Phase 4). [peerName] is what the user saw when pairing. */
    data class Transfer(
        val peerName: String,
    ) : MediaSource
}
