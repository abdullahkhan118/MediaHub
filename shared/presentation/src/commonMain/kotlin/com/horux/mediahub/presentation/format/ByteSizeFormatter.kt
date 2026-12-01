package com.horux.mediahub.presentation.format

import kotlin.math.roundToLong

// Binary units, matching SeedMedia and the platforms' own "binary" byte formatters.
private const val BYTES_PER_UNIT = 1_024.0
private val UNITS = listOf("B", "KB", "MB", "GB", "TB")

// One decimal place: multiply by 10, round, then split into whole and tenths.
private const val DECIMAL_SCALE = 10

/**
 * Formats a byte count for display: 0 → "0 B", 24_576 → "24 KB", 5_046_586_573 → "4.7 GB".
 *
 * Why it's in PRESENTATION, not :shared:ui: Android's Compose screen uses it today, and
 * SwiftUI calls the very same function on Day 4, so both apps always show the same
 * numbers. It's a top-level function, so in Swift it's `ByteSizeFormatterKt.formatByteSize(bytes:)`:
 * the generated class is named after the file.
 *
 * Why not `"%.1f".format(x)`? `String.format` is JVM-only, so it would compile for Android
 * and fail for iOS (Day 3, experiment 3). The rounding is done by hand with common
 * `kotlin.math` instead.
 *
 * Not localized: the decimal separator is always "." for now. Real apps use the platform
 * formatter (Formatter.formatShortFileSize / ByteCountFormatter); that trade-off is worth a
 * line in your learning log.
 */
fun formatByteSize(bytes: Long): String {
    if (bytes < BYTES_PER_UNIT) return "$bytes ${UNITS.first()}"

    // Divide by 1024 until the number is below 1024, or we run out of units.
    var value = bytes.toDouble()
    var unitIndex = 0
    while (value >= BYTES_PER_UNIT && unitIndex < UNITS.lastIndex) {
        value /= BYTES_PER_UNIT
        unitIndex++
    }

    val tenths = (value * DECIMAL_SCALE).roundToLong() // 4.66 → 47
    val whole = tenths / DECIMAL_SCALE                 // 47 → 4
    val fraction = tenths % DECIMAL_SCALE              // 47 → 7
    val number = if (fraction == 0L) "$whole" else "$whole.$fraction" // "24", not "24.0"
    return "$number ${UNITS[unitIndex]}"
}
