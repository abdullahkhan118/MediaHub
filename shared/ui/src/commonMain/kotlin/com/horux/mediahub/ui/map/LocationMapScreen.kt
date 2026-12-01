package com.horux.mediahub.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.presentation.format.formatByteSize
import com.horux.mediahub.ui.components.ActionIcon
import com.horux.mediahub.ui.components.MediaThumbnail
import com.horux.mediahub.ui.components.PlaceholderBox
import com.horux.mediahub.ui.components.ScreenTopBar
import com.horux.mediahub.ui.components.WhiteCard
import com.horux.mediahub.ui.components.formatDate
import com.horux.mediahub.ui.sample.previewMediaItems
import com.horux.mediahub.ui.theme.MediaHubTheme
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.ic_chevron_right
import mediahub.shared.ui.generated.resources.ic_near_me
import mediahub.shared.ui.generated.resources.map_my_location
import mediahub.shared.ui.generated.resources.map_show_nearby
import mediahub.shared.ui.generated.resources.map_title
import mediahub.shared.ui.generated.resources.placeholder_map
import org.jetbrains.compose.resources.stringResource

// Location Map (mockup: bottom-left phone). The map itself is an EMPTY BOX for now: a real
// map needs an SDK decision (Maps Compose or MapLibre on Android, MapKit on iOS; README §6.4).
// The card at the bottom shows the item that opened this screen.

@Composable
fun LocationMapScreen(
    item: MediaItem,
    onBack: () -> Unit,
    onOpenItem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(Res.string.map_title), onBack = onBack) {
            ActionIcon(Res.drawable.ic_near_me, stringResource(Res.string.map_my_location), onClick = {})
        }
        // The map takes all remaining space; the card and button are drawn over its bottom.
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            PlaceholderBox(
                label = stringResource(Res.string.placeholder_map),
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp),
            )
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SelectedItemCard(item = item, onClick = onOpenItem)
                FilledTonalButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.map_show_nearby))
                }
            }
        }
    }
}

/** "Mountain View.jpg · Jun 12 · 2.4 MB  >". Tapping goes back to that item's detail. */
@Composable
private fun SelectedItemCard(item: MediaItem, onClick: () -> Unit) {
    WhiteCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MediaThumbnail(type = item.type, modifier = Modifier.size(56.dp), glyphSize = 18.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${formatDate(item.createdAt)} · ${formatByteSize(item.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ActionIcon(Res.drawable.ic_chevron_right, item.name, onClick = onClick)
        }
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun LocationMapPreview() {
    MediaHubTheme { Surface { LocationMapScreen(item = previewMediaItems[0], onBack = {}, onOpenItem = {}) } }
}
