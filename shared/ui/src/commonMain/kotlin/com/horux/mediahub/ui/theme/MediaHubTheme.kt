package com.horux.mediahub.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// ── Palette (picked from docs/images/ui-showcase.png) ───────────────────────────
// Named colors, not inline hex in screens (kmp-code-review Rule 18). Screens read ROLES
// (`MaterialTheme.colorScheme.primary`), never these values directly, so a rebrand or a dark
// theme only changes this file.
private val Teal = Color(0xFF0E6F7B)            // selected chip, selected tab, buttons
private val TealContainer = Color(0xFFD3EEF1)   // soft teal backgrounds
private val TealDeep = Color(0xFF00363D)        // text on TealContainer
private val Canvas = Color(0xFFF6F9FA)          // screen background (slightly off-white)
private val Ink = Color(0xFF1A1C1D)             // primary text
private val InkMuted = Color(0xFF5B6466)        // secondary text, unselected tabs
private val Field = Color(0xFFEDF2F3)           // search field and card fills
private val Outline = Color(0xFFC4CCCE)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = TealDeep,
    secondary = Teal,
    onSecondary = Color.White,
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealDeep,
    background = Canvas,
    onBackground = Ink,
    surface = Canvas,
    onSurface = Ink,
    surfaceVariant = Field,
    onSurfaceVariant = InkMuted,
    surfaceContainer = Color.White, // NavigationBar's background: white bar, as in the mockup
    outline = Outline,
)

// Rounded everything ("white rounded cards, pill chips"). Components pick a size by role:
// small for thumbnails, medium for cards, large for sheets.
private val MediaHubShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * The MediaHub theme. Every Compose root wraps its content in this (kmp-code-review Rule 11),
 * so components pick up the teal palette and rounded shapes without per-screen styling.
 *
 * Light only for now. A `darkColorScheme` + `isSystemInDarkTheme()` switch is a small
 * addition once the light screens are confirmed.
 *
 * SwiftUI equivalent (Day 4+): an asset-catalog accent color plus a few `Color`/`ShapeStyle`
 * extensions. Themes don't share across platforms. Only the hex values in this file do.
 */
@Composable
fun MediaHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        shapes = MediaHubShapes,
        content = content,
    )
}
