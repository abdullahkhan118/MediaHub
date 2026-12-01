package com.horux.mediahub.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.horux.mediahub.domain.model.LibraryStats
import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.presentation.format.formatByteSize
import com.horux.mediahub.presentation.library.LibraryListState
import com.horux.mediahub.presentation.library.LibraryUiState
import com.horux.mediahub.presentation.library.LibraryViewModel
import com.horux.mediahub.ui.components.ActionIcon
import com.horux.mediahub.ui.components.MediaThumbnail
import com.horux.mediahub.ui.components.SectionTitle
import com.horux.mediahub.ui.components.ScreenTopBar
import com.horux.mediahub.ui.components.WhiteCard
import com.horux.mediahub.ui.downloads.SampleDownloads
import com.horux.mediahub.ui.sample.previewMediaItems
import com.horux.mediahub.ui.theme.MediaHubTheme
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.action_more
import mediahub.shared.ui.generated.resources.action_search
import mediahub.shared.ui.generated.resources.home_action_add_url
import mediahub.shared.ui.generated.resources.home_action_capture
import mediahub.shared.ui.generated.resources.home_action_transfer
import mediahub.shared.ui.generated.resources.home_recent
import mediahub.shared.ui.generated.resources.home_see_all
import mediahub.shared.ui.generated.resources.home_stat_downloads
import mediahub.shared.ui.generated.resources.home_stat_items
import mediahub.shared.ui.generated.resources.home_stat_used
import mediahub.shared.ui.generated.resources.home_title
import mediahub.shared.ui.generated.resources.ic_camera
import mediahub.shared.ui.generated.resources.ic_download
import mediahub.shared.ui.generated.resources.ic_folder
import mediahub.shared.ui.generated.resources.ic_link
import mediahub.shared.ui.generated.resources.ic_more_vert
import mediahub.shared.ui.generated.resources.ic_search
import mediahub.shared.ui.generated.resources.ic_swap_horiz
import mediahub.shared.ui.generated.resources.library_search_hint
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Home / Library Dashboard (mockup: 1st phone). The Library tab's root screen.
//
// It reads the SAME LibraryViewModel as the grid, so the numbers and recent items are real
// (seeded by DefaultMediaRepository). Only the "Downloads" count is sample data, because
// downloads don't exist in the domain yet (Phase 1).

private const val RECENT_COUNT = 6

@Composable
fun HomeRoute(
    viewModel: LibraryViewModel,
    onSearch: () -> Unit,
    onSeeAll: () -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onAddUrl: () -> Unit,
    onCapture: () -> Unit,
    onTransfer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        activeDownloads = SampleDownloads.activeCount,
        onSearch = onSearch,
        onSeeAll = onSeeAll,
        onOpenItem = onOpenItem,
        onAddUrl = onAddUrl,
        onCapture = onCapture,
        onTransfer = onTransfer,
        modifier = modifier,
    )
}

/**
 * Navigation callbacks (`onSeeAll`, `onOpenItem`, …) are plain lambdas, not UiEvents: going to
 * another screen is the NAVIGATOR's job, not the ViewModel's. This is the same split Now in
 * Android uses (`onTopicClick` and so on).
 *
 * Known shortcut: "Recent Media" comes from the grid's current list, so if a chip filter is
 * active in the grid, recent items are filtered too. A dedicated `recent` flow in presentation
 * fixes that when the dashboard gets its own ViewModel.
 */
@Composable
fun HomeScreen(
    state: LibraryUiState,
    activeDownloads: Int,
    onSearch: () -> Unit,
    onSeeAll: () -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onAddUrl: () -> Unit,
    onCapture: () -> Unit,
    onTransfer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // `verticalScroll`: the dashboard is a short, fixed set of sections, so a scrolling
    // Column is enough. A Lazy list only pays off for long or unbounded content.
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTopBar(title = stringResource(Res.string.home_title)) {
            ActionIcon(Res.drawable.ic_search, stringResource(Res.string.action_search), onSearch)
            ActionIcon(Res.drawable.ic_more_vert, stringResource(Res.string.action_more), onClick = {})
        }
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SearchBarButton(onClick = onSearch)
            StatsRow(stats = state.stats, activeDownloads = activeDownloads)
            QuickActionsRow(onAddUrl = onAddUrl, onCapture = onCapture, onTransfer = onTransfer)
            RecentHeader(onSeeAll = onSeeAll)
            RecentRow(
                items = (state.list as? LibraryListState.Content)?.items.orEmpty().take(RECENT_COUNT),
                onOpenItem = onOpenItem,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * Looks like a search field, but it's a BUTTON: tapping it opens the grid with search active.
 * A real field here would duplicate the grid's search state. This is a common pattern (the
 * Play Store's home search works the same way).
 */
@Composable
private fun SearchBarButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painterResource(Res.drawable.ic_search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(Res.string.library_search_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "128 Items · 3 Downloads · 4.8 GB Used". `stats == null` (still loading) shows dashes. */
@Composable
private fun StatsRow(stats: LibraryStats?, activeDownloads: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DashboardTile(
            icon = Res.drawable.ic_folder,
            value = stats?.itemCount?.toString() ?: "—",
            label = stringResource(Res.string.home_stat_items),
            modifier = Modifier.weight(1f),
        )
        DashboardTile(
            icon = Res.drawable.ic_download,
            value = activeDownloads.toString(),
            label = stringResource(Res.string.home_stat_downloads),
            modifier = Modifier.weight(1f),
        )
        DashboardTile(
            icon = Res.drawable.ic_folder,
            value = stats?.let { formatByteSize(it.totalSizeBytes) } ?: "—",
            label = stringResource(Res.string.home_stat_used),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun QuickActionsRow(onAddUrl: () -> Unit, onCapture: () -> Unit, onTransfer: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DashboardTile(Res.drawable.ic_link, label = stringResource(Res.string.home_action_add_url), modifier = Modifier.weight(1f), onClick = onAddUrl)
        DashboardTile(Res.drawable.ic_camera, label = stringResource(Res.string.home_action_capture), modifier = Modifier.weight(1f), onClick = onCapture)
        DashboardTile(Res.drawable.ic_swap_horiz, label = stringResource(Res.string.home_action_transfer), modifier = Modifier.weight(1f), onClick = onTransfer)
    }
}

/**
 * One white square card: teal icon, optional big value, small label.
 * Used for both the stats (no click) and the quick actions (clickable).
 * `weight(1f)` from the caller makes the three cards equal width.
 */
@Composable
private fun DashboardTile(
    icon: DrawableResource,
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    onClick: (() -> Unit)? = null,
) {
    WhiteCard(modifier = modifier.aspectRatio(1f)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            if (value != null) {
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun RecentHeader(onSeeAll: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(stringResource(Res.string.home_recent), modifier = Modifier.weight(1f))
        Text(
            text = stringResource(Res.string.home_see_all),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onSeeAll).padding(6.dp),
        )
    }
}

/** Three thumbnails per row (wraps to a second row). Tapping opens Media Detail. */
@Composable
private fun RecentRow(items: List<MediaItem>, onOpenItem: (MediaItem) -> Unit) {
    // `chunked(3)`: a tiny fixed grid without a Lazy grid inside a scrolling Column
    // (nesting a LazyVerticalGrid in verticalScroll crashes: infinite height constraints).
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { item ->
                    MediaThumbnail(
                        type = item.type,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clickable { onOpenItem(item) },
                    )
                }
                // Keep cells the same width when the last row isn't full.
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun HomeScreenPreview() {
    MediaHubTheme {
        Surface {
            HomeScreen(
                state = LibraryUiState(
                    stats = LibraryStats(128, 5_153_960_755, emptyMap()),
                    list = LibraryListState.Content(previewMediaItems),
                ),
                activeDownloads = 3,
                onSearch = {}, onSeeAll = {}, onOpenItem = {}, onAddUrl = {}, onCapture = {}, onTransfer = {},
            )
        }
    }
}
