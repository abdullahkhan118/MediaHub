package com.horux.mediahub.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.horux.mediahub.domain.model.MediaType
import com.horux.mediahub.ui.components.ActionIcon
import com.horux.mediahub.ui.components.MediaThumbnail
import com.horux.mediahub.ui.components.PlaceholderBox
import com.horux.mediahub.ui.theme.MediaHubTheme
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.capture_flash
import mediahub.shared.ui.generated.resources.capture_flip
import mediahub.shared.ui.generated.resources.capture_gallery
import mediahub.shared.ui.generated.resources.capture_mode_audio
import mediahub.shared.ui.generated.resources.capture_mode_photo
import mediahub.shared.ui.generated.resources.capture_mode_video
import mediahub.shared.ui.generated.resources.capture_settings
import mediahub.shared.ui.generated.resources.capture_shutter
import mediahub.shared.ui.generated.resources.ic_flash
import mediahub.shared.ui.generated.resources.ic_refresh
import mediahub.shared.ui.generated.resources.ic_settings
import mediahub.shared.ui.generated.resources.placeholder_camera
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// Capture (mockup: 6th phone). A black, full-screen camera UI with no bottom bar.
// The camera preview is an EMPTY BOX: CameraX (Android) / AVCaptureSession (iOS) arrive in
// Phase 3, along with permissions. The controls around it are real Compose, but they don't
// take pictures yet.

enum class CaptureMode(val label: StringResource) {
    PHOTO(Res.string.capture_mode_photo),
    VIDEO(Res.string.capture_mode_video),
    AUDIO(Res.string.capture_mode_audio),
}

@Composable
fun CaptureScreen(modifier: Modifier = Modifier) {
    var mode by rememberSaveable { mutableStateOf(CaptureMode.PHOTO) }

    Column(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // Top: flash on the left, settings on the right (white on black).
        Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
            ActionIcon(Res.drawable.ic_flash, stringResource(Res.string.capture_flash), onClick = {}, tint = Color.White)
            Box(Modifier.weight(1f))
            ActionIcon(Res.drawable.ic_settings, stringResource(Res.string.capture_settings), onClick = {}, tint = Color.White)
        }
        PlaceholderBox(
            label = stringResource(Res.string.placeholder_camera),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
            dark = true,
        )
        ModeSelector(selected = mode, onSelect = { mode = it })
        ShutterRow()
    }
}

@Composable
private fun ModeSelector(selected: CaptureMode, onSelect: (CaptureMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        CaptureMode.entries.forEach { mode ->
            FilterChip(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                label = { Text(stringResource(mode.label)) },
                shape = CircleShape,
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Transparent,
                    labelColor = Color.White,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = Color.White,
                ),
            )
        }
    }
}

/** Last-capture thumbnail, the big shutter ring, and the flip-camera button. */
@Composable
private fun ShutterRow() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val galleryLabel = stringResource(Res.string.capture_gallery)
        MediaThumbnail(
            type = MediaType.PHOTO,
            modifier = Modifier.size(48.dp).semantics { contentDescription = galleryLabel },
            glyphSize = 18.dp,
        )
        // The shutter: a white disc inside a white ring, drawn with two Boxes (no image needed).
        val shutterLabel = stringResource(Res.string.capture_shutter)
        Box(
            modifier = Modifier
                .size(76.dp)
                .border(4.dp, Color.White, CircleShape)
                .padding(8.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(role = Role.Button, onClickLabel = shutterLabel, onClick = {}),
        )
        Box(
            modifier = Modifier.size(48.dp).background(Color.White.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ActionIcon(Res.drawable.ic_refresh, stringResource(Res.string.capture_flip), onClick = {}, tint = Color.White)
        }
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun CapturePreview() {
    MediaHubTheme { CaptureScreen() }
}
