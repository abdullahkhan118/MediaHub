package com.horux.mediahub.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horux.mediahub.domain.model.MediaType
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.action_back
import mediahub.shared.ui.generated.resources.ic_arrow_back
import mediahub.shared.ui.generated.resources.ic_description
import mediahub.shared.ui.generated.resources.ic_image
import mediahub.shared.ui.generated.resources.ic_music_note
import mediahub.shared.ui.generated.resources.ic_play_arrow
import mediahub.shared.ui.generated.resources.media_type_audio
import mediahub.shared.ui.generated.resources.media_type_file
import mediahub.shared.ui.generated.resources.media_type_photo
import mediahub.shared.ui.generated.resources.media_type_video
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Building blocks shared by several screens. Anything used by only ONE screen stays private
// in that screen's file. Promote it here only when a second screen needs it.

/**
 * The mockup's screen header: optional back arrow, a title, and trailing action icons.
 *
 * A plain Row instead of Material's `TopAppBar`, which still needs
 * `@OptIn(ExperimentalMaterial3Api::class)`. `actions` is a slot (a composable lambda),
 * the same pattern TopAppBar uses, so each screen decides its own icons.
 */
@Composable
fun ScreenTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = if (onBack == null) 16.dp else 4.dp, end = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(Res.drawable.ic_arrow_back),
                    contentDescription = stringResource(Res.string.action_back),
                    tint = contentColor,
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/** An icon-only button. The description is REQUIRED, so TalkBack never says just "button". */
@Composable
fun ActionIcon(
    icon: DrawableResource,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    IconButton(onClick = onClick) {
        Icon(painterResource(icon), contentDescription = contentDescription, tint = tint)
    }
}

/**
 * Stand-in for a real thumbnail: a gradient per media type plus a centered glyph.
 * Videos get the dark play badge, and the other types a faint type icon.
 * Real images (Coil 3) replace the inside of this box later, and every caller keeps working.
 */
@Composable
fun MediaThumbnail(
    type: MediaType,
    modifier: Modifier = Modifier,
    glyphSize: Dp = 32.dp,
    // Rounded by default (grid tiles). The Detail hero passes RectangleShape to go full-bleed.
    shape: Shape = MaterialTheme.shapes.small,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(type.tileGradient)),
        contentAlignment = Alignment.Center,
    ) {
        if (type == MediaType.VIDEO) {
            PlayBadge(size = glyphSize + 4.dp)
        } else {
            Icon(
                painter = painterResource(type.icon),
                contentDescription = null, // decorative: the file name next to it identifies the item
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(glyphSize),
            )
        }
    }
}

/** White play triangle on a translucent dark circle: readable on any background. */
@Composable
fun PlayBadge(size: Dp = 36.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .background(Color.Black.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_play_arrow),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.6f),
        )
    }
}

/**
 * The empty box for features that need hardware or a map SDK (camera preview, map).
 * A dashed-looking outline and a label make it obvious that this is a placeholder.
 */
@Composable
fun PlaceholderBox(
    label: String,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
) {
    val background = if (dark) Color(0xFF1E1E1E) else MaterialTheme.colorScheme.surfaceVariant
    val content = if (dark) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(background)
            .border(1.dp, content.copy(alpha = 0.3f), MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = content)
    }
}

/** Small colored status pill ("Online", "Optional"). */
@Composable
fun StatusPill(text: String, container: Color, content: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = content,
        modifier = Modifier
            .background(container, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Section title inside a screen ("Recent Media", "Completed", "Available Transports"). */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier,
    )
}

/** A white rounded card (the mockup's "white rounded cards"). */
@Composable
fun WhiteCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(Color.White),
    ) {
        content()
    }
}

// ── MediaType presentation helpers (UI-only: labels, icons, colors) ────────────────

val MediaType.label: StringResource
    get() = when (this) {
        MediaType.PHOTO -> Res.string.media_type_photo
        MediaType.VIDEO -> Res.string.media_type_video
        MediaType.AUDIO -> Res.string.media_type_audio
        MediaType.FILE -> Res.string.media_type_file
    }

val MediaType.icon: DrawableResource
    get() = when (this) {
        MediaType.PHOTO -> Res.drawable.ic_image
        MediaType.VIDEO -> Res.drawable.ic_play_arrow
        MediaType.AUDIO -> Res.drawable.ic_music_note
        MediaType.FILE -> Res.drawable.ic_description
    }

// Placeholder gradients, one per type, in the mockup's tones (sky, forest, violet, amber).
val MediaType.tileGradient: List<Color>
    get() = when (this) {
        MediaType.PHOTO -> listOf(Color(0xFF8CC3DD), Color(0xFF3D7EA6))
        MediaType.VIDEO -> listOf(Color(0xFF6E9C86), Color(0xFF2E5A55))
        MediaType.AUDIO -> listOf(Color(0xFFA897E3), Color(0xFF5B4BA8))
        MediaType.FILE -> listOf(Color(0xFFE6BD74), Color(0xFFB07A2E))
    }
