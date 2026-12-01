package com.horux.mediahub.ui.components

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Instant

// Small display helpers for the UI. They're hand-written because `String.format` is
// JVM-only, and this module may target iOS one day.

private const val COORDINATE_SCALE = 10_000 // 4 decimal places ≈ 11 m, like the mockup

/** 37.7749 → "37.7749° N", -122.4194 → "122.4194° W". */
fun formatCoordinate(value: Double, positiveSuffix: Char, negativeSuffix: Char): String {
    val scaled = (abs(value) * COORDINATE_SCALE).roundToLong()
    val whole = scaled / COORDINATE_SCALE
    val fraction = (scaled % COORDINATE_SCALE).toString().padStart(4, '0')
    val suffix = if (value >= 0) positiveSuffix else negativeSuffix
    return "$whole.$fraction° $suffix"
}

/** 5.4 → "±5 m". */
fun formatAccuracy(meters: Double): String = "±${meters.roundToInt()} m"

/**
 * "2026-11-28": the UTC calendar date.
 *
 * Deliberately crude. A proper local, localized date ("Nov 28" in the user's time zone) needs
 * kotlinx-datetime's `TimeZone.currentSystemDefault()`, which isn't a dependency yet.
 * `Instant.toString()` is ISO-8601 ("2026-11-28T09:15:00Z"), so the part before 'T' is the date.
 */
fun formatDate(instant: Instant): String = instant.toString().substringBefore('T')
