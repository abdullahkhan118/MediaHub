package com.horux.mediahub.domain.model

import kotlin.jvm.JvmInline

/**
 * A typed ID: the compiler won't let you pass a `MediaId` where another ID (say a
 * future `DownloadTaskId`) is expected, even though both are just Strings underneath.
 *
 * Both parts are required for a stable value class:
 * - `@JvmInline`: on JVM, the wrapper is erased, so at runtime it's a plain String (zero cost).
 *   It's from `kotlin.jvm`, which is part of the stdlib (not the JDK), so it's legal in
 *   commonMain. Kotlin/Native ignores it.
 * - EXACTLY ONE property. Without `@JvmInline`, or with two properties, Kotlin treats it as an
 *   experimental "full value class" (the '-XXLanguage:+FullValueClasses' error).
 *
 * New IDs: `MediaId(Uuid.random().toString())` with `kotlin.uuid.Uuid`, not `java.util.UUID`.
 *
 * Experiment: open Shared.h and check whether Swift sees `MediaId` or a plain `NSString`.
 */
@JvmInline
value class MediaId(
    val value: String,
)
