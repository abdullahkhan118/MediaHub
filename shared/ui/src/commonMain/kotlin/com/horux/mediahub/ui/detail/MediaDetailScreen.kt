package com.horux.mediahub.ui.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.horux.mediahub.domain.model.GeoInfo
import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.domain.model.MediaSource
import com.horux.mediahub.domain.model.MediaVisibility
import com.horux.mediahub.presentation.format.formatByteSize
import com.horux.mediahub.ui.components.ActionIcon
import com.horux.mediahub.ui.components.MediaThumbnail
import com.horux.mediahub.ui.components.PlaceholderBox
import com.horux.mediahub.ui.components.SectionTitle
import com.horux.mediahub.ui.components.formatAccuracy
import com.horux.mediahub.ui.components.formatCoordinate
import com.horux.mediahub.ui.components.formatDate
import com.horux.mediahub.ui.components.label
import com.horux.mediahub.ui.sample.previewMediaItems
import com.horux.mediahub.ui.theme.MediaHubTheme
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.action_back
import mediahub.shared.ui.generated.resources.action_more
import mediahub.shared.ui.generated.resources.detail_cast
import mediahub.shared.ui.generated.resources.detail_delete
import mediahub.shared.ui.generated.resources.detail_edit
import mediahub.shared.ui.generated.resources.detail_location
import mediahub.shared.ui.generated.resources.detail_no_location
import mediahub.shared.ui.generated.resources.detail_open
import mediahub.shared.ui.generated.resources.detail_share
import mediahub.shared.ui.generated.resources.detail_source
import mediahub.shared.ui.generated.resources.detail_source_capture
import mediahub.shared.ui.generated.resources.detail_source_hls
import mediahub.shared.ui.generated.resources.detail_source_transfer
import mediahub.shared.ui.generated.resources.detail_source_url
import mediahub.shared.ui.generated.resources.detail_visibility_area
import mediahub.shared.ui.generated.resources.detail_visibility_exact
import mediahub.shared.ui.generated.resources.detail_visibility_hidden
import mediahub.shared.ui.generated.resources.ic_arrow_back
import mediahub.shared.ui.generated.resources.ic_cast
import mediahub.shared.ui.generated.resources.ic_location_on
import mediahub.shared.ui.generated.resources.ic_more_vert
import mediahub.shared.ui.generated.resources.ic_share
import mediahub.shared.ui.generated.resources.placeholder_map
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Media Detail (mockup: 4th phone). Shows a REAL MediaItem (from the library), so everything
// here except the hero image and the map comes from the data module.
//
// The action buttons (Share/Open/Edit/Delete) are visible but not wired: each needs a feature
// that doesn't exist yet (share sheet, file opening, editing, a delete use case).

@Composable
fun MediaDetailScreen(
    item: MediaItem,
    onBack: () -> Unit,
    onOpenMap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Hero(item = item, onBack = onBack)
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(item.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            MetaRow(item)
            LocationSection(geo = item.geo, onOpenMap = onOpenMap)
            SourceSection(item.source)
            ActionRow()
        }
    }
}

/**
 * The big image at the top, with the icons drawn OVER it (white, like the mockup).
 * A Box stacks its children: the thumbnail first (bottom layer), then the icon row on top.
 * The hero is full-bleed, so it passes RectangleShape instead of the tiles' rounded corners.
 */
@Composable
private fun Hero(item: MediaItem, onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
        MediaThumbnail(
            type = item.type,
            modifier = Modifier.fillMaxSize(),
            glyphSize = 56.dp,
            shape = RectangleShape,
        )
        Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
            ActionIcon(Res.drawable.ic_arrow_back, stringResource(Res.string.action_back), onBack, tint = Color.White)
            Box(Modifier.weight(1f))
            ActionIcon(Res.drawable.ic_cast, stringResource(Res.string.detail_cast), onClick = {}, tint = Color.White)
            ActionIcon(Res.drawable.ic_share, stringResource(Res.string.detail_share), onClick = {}, tint = Color.White)
            ActionIcon(Res.drawable.ic_more_vert, stringResource(Res.string.action_more), onClick = {}, tint = Color.White)
        }
    }
}

/** "612 MB · Video · 2026-06-05". Duration and resolution need media metadata (Phase 3). */
@Composable
private fun MetaRow(item: MediaItem) {
    Text(
        text = "${formatByteSize(item.sizeBytes)}  ·  ${stringResource(item.type.label)}  ·  ${formatDate(item.createdAt)}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LocationSection(geo: GeoInfo?, onOpenMap: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(Res.string.detail_location))
        if (geo == null) {
            Text(stringResource(Res.string.detail_no_location), color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconLabel(Res.drawable.ic_location_on)
            Text(
                "${formatCoordinate(geo.latitude, 'N', 'S')}, ${formatCoordinate(geo.longitude, 'E', 'W')}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(formatAccuracy(geo.accuracyMeters), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            stringResource(geo.visibility.description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Empty box where the map goes. Tapping it opens the full Location Map screen.
        PlaceholderBox(
            label = stringResource(Res.string.placeholder_map),
            modifier = Modifier.fillMaxWidth().height(120.dp).clickable(onClick = onOpenMap),
        )
    }
}

/** Exhaustive `when` over the sealed MediaSource: every origin has a human sentence. */
@Composable
private fun SourceSection(source: MediaSource) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle(stringResource(Res.string.detail_source))
        Text(
            text = when (source) {
                is MediaSource.Url -> stringResource(Res.string.detail_source_url)
                is MediaSource.Hls -> stringResource(Res.string.detail_source_hls)
                MediaSource.Capture -> stringResource(Res.string.detail_source_capture)
                is MediaSource.Transfer -> stringResource(Res.string.detail_source_transfer, source.peerName)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ActionRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Res.string.detail_share, Res.string.detail_open, Res.string.detail_edit, Res.string.detail_delete).forEach { label ->
            OutlinedButton(onClick = {}, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun IconLabel(icon: DrawableResource) {
    Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
}

private val MediaVisibility.description
    get() = when (this) {
        MediaVisibility.HIDDEN -> Res.string.detail_visibility_hidden
        MediaVisibility.AREA -> Res.string.detail_visibility_area
        MediaVisibility.EXACT -> Res.string.detail_visibility_exact
    }

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun MediaDetailPreview() {
    MediaHubTheme { Surface { MediaDetailScreen(item = previewMediaItems[1], onBack = {}, onOpenMap = {}) } }
}
