package com.horux.mediahub.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.horux.mediahub.domain.model.MediaType
import com.horux.mediahub.presentation.format.formatByteSize
import com.horux.mediahub.ui.components.ActionIcon
import com.horux.mediahub.ui.components.MediaThumbnail
import com.horux.mediahub.ui.components.ScreenTopBar
import com.horux.mediahub.ui.components.SectionTitle
import com.horux.mediahub.ui.components.WhiteCard
import com.horux.mediahub.ui.theme.MediaHubTheme
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.action_more
import mediahub.shared.ui.generated.resources.downloads_done
import mediahub.shared.ui.generated.resources.downloads_empty
import mediahub.shared.ui.generated.resources.downloads_parsing
import mediahub.shared.ui.generated.resources.downloads_pause
import mediahub.shared.ui.generated.resources.downloads_progress
import mediahub.shared.ui.generated.resources.downloads_resume
import mediahub.shared.ui.generated.resources.downloads_section_completed
import mediahub.shared.ui.generated.resources.downloads_tab_active
import mediahub.shared.ui.generated.resources.downloads_tab_completed
import mediahub.shared.ui.generated.resources.downloads_tab_queue
import mediahub.shared.ui.generated.resources.downloads_title
import mediahub.shared.ui.generated.resources.downloads_waiting
import mediahub.shared.ui.generated.resources.ic_check_circle
import mediahub.shared.ui.generated.resources.ic_more_vert
import mediahub.shared.ui.generated.resources.ic_pause
import mediahub.shared.ui.generated.resources.ic_play_arrow
import mediahub.shared.ui.generated.resources.ic_schedule
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Download Manager (mockup: 3rd phone). SAMPLE DATA ONLY: the download engine (WorkManager /
// background URLSession, HLS parsing) is Phase 1–2. The UI models below are shaped like what
// a future DownloadsViewModel would expose, so wiring real data later replaces SampleDownloads
// and nothing else.

/** One row in the Download Manager. The status is sealed, so each kind of row is drawn differently. */
data class DownloadUi(
    val id: String,
    val name: String,
    val type: MediaType,
    val status: Status,
) {
    sealed interface Status {
        /** Actively transferring. [progress] is 0f..1f. */
        data class Running(val progress: Float, val bytesDone: Long, val bytesTotal: Long, val timeLeft: String, val paused: Boolean = false) : Status
        /** HLS: the playlist is being read before segments are queued (README §6.2). */
        data object ParsingPlaylist : Status
        /** Queued behind a network policy ("Wi-Fi only"). */
        data object WaitingForWifi : Status
        data class Completed(val sizeBytes: Long, val date: String) : Status
    }
}

/** The three chips. Which rows each one shows is decided in [rowsFor]. */
enum class DownloadsTab { ACTIVE, QUEUE, COMPLETED }

/** Temporary sample data, matching the mockup's rows. */
object SampleDownloads {
    val items = listOf(
        DownloadUi("d1", "Big Buck Bunny.mp4", MediaType.VIDEO, DownloadUi.Status.Running(0.68f, 1_932_735_283, 2_791_728_742, "3 min")),
        DownloadUi("d2", "HLS Stream.m3u8", MediaType.VIDEO, DownloadUi.Status.ParsingPlaylist),
        DownloadUi("d3", "podcast_ep43.mp3", MediaType.AUDIO, DownloadUi.Status.WaitingForWifi),
        DownloadUi("d4", "Coastal Walk.mp4", MediaType.VIDEO, DownloadUi.Status.Completed(641_728_512, "Jun 5")),
    )

    /** Everything that isn't finished. The dashboard's "3 Downloads" card. */
    val activeCount: Int get() = items.count { it.status !is DownloadUi.Status.Completed }
}

private fun List<DownloadUi>.rowsFor(tab: DownloadsTab): List<DownloadUi> = filter {
    when (tab) {
        DownloadsTab.ACTIVE -> it.status is DownloadUi.Status.Running
        DownloadsTab.QUEUE -> it.status is DownloadUi.Status.ParsingPlaylist || it.status is DownloadUi.Status.WaitingForWifi
        DownloadsTab.COMPLETED -> it.status is DownloadUi.Status.Completed
    }
}

@Composable
fun DownloadsScreen(
    items: List<DownloadUi>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // UI-only state: which chip is selected. Saved across rotation.
    var tab by rememberSaveable { mutableStateOf(DownloadsTab.ACTIVE) }
    // Pausing is local and visual only until a real engine exists.
    var pausedIds by rememberSaveable { mutableStateOf(setOf<String>()) }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(Res.string.downloads_title), onBack = onBack) {
            ActionIcon(Res.drawable.ic_more_vert, stringResource(Res.string.action_more), onClick = {})
        }
        DownloadsTabs(
            selected = tab,
            activeCount = items.rowsFor(DownloadsTab.ACTIVE).size,
            queueCount = items.rowsFor(DownloadsTab.QUEUE).size,
            onSelect = { tab = it },
        )
        val rows = items.rowsFor(tab)
        val completed = items.rowsFor(DownloadsTab.COMPLETED)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (rows.isEmpty()) {
                item { Text(stringResource(Res.string.downloads_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(rows, key = { it.id }) { download ->
                DownloadRow(
                    download = download,
                    paused = download.id in pausedIds,
                    onTogglePause = {
                        pausedIds = if (download.id in pausedIds) pausedIds - download.id else pausedIds + download.id
                    },
                )
            }
            // The mockup shows recent completions under the active list.
            if (tab == DownloadsTab.ACTIVE && completed.isNotEmpty()) {
                item { SectionTitle(stringResource(Res.string.downloads_section_completed), Modifier.padding(top = 8.dp)) }
                items(completed, key = { "done-${it.id}" }) { download ->
                    DownloadRow(download = download, paused = false, onTogglePause = {})
                }
            }
        }
    }
}

@Composable
private fun DownloadsTabs(
    selected: DownloadsTab,
    activeCount: Int,
    queueCount: Int,
    onSelect: (DownloadsTab) -> Unit,
) {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DownloadsTab.entries.forEach { tab ->
            val label = when (tab) {
                DownloadsTab.ACTIVE -> stringResource(Res.string.downloads_tab_active, activeCount)
                DownloadsTab.QUEUE -> stringResource(Res.string.downloads_tab_queue, queueCount)
                DownloadsTab.COMPLETED -> stringResource(Res.string.downloads_tab_completed)
            }
            FilterChip(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                label = { Text(label) },
                shape = CircleShape,
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

/** A white card: thumbnail, name, then a status-specific line and trailing control. */
@Composable
private fun DownloadRow(
    download: DownloadUi,
    paused: Boolean,
    onTogglePause: () -> Unit,
) {
    WhiteCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MediaThumbnail(type = download.type, modifier = Modifier.size(56.dp), glyphSize = 18.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(download.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                StatusLine(download.status)
            }
            TrailingControl(status = download.status, paused = paused, onTogglePause = onTogglePause)
        }
    }
}

/** `when` over the sealed status: each kind of download gets its own second line. */
@Composable
private fun StatusLine(status: DownloadUi.Status) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when (status) {
        is DownloadUi.Status.Running -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // The lambda form of `progress` is read during drawing, not composition, so an
                // animating value redraws the bar without recomposing the row.
                LinearProgressIndicator(
                    progress = { status.progress },
                    modifier = Modifier.weight(1f),
                    strokeCap = StrokeCap.Round,
                )
                Text("${(status.progress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(
                stringResource(Res.string.downloads_progress, formatByteSize(status.bytesDone), formatByteSize(status.bytesTotal), status.timeLeft),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        DownloadUi.Status.ParsingPlaylist ->
            Text(stringResource(Res.string.downloads_parsing), style = MaterialTheme.typography.bodySmall, color = muted)
        DownloadUi.Status.WaitingForWifi ->
            Text(stringResource(Res.string.downloads_waiting), style = MaterialTheme.typography.bodySmall, color = muted)
        is DownloadUi.Status.Completed ->
            Text("${formatByteSize(status.sizeBytes)} · ${status.date}", style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

@Composable
private fun TrailingControl(status: DownloadUi.Status, paused: Boolean, onTogglePause: () -> Unit) {
    when (status) {
        is DownloadUi.Status.Running -> IconButton(onClick = onTogglePause) {
            Icon(
                painterResource(if (paused) Res.drawable.ic_play_arrow else Res.drawable.ic_pause),
                contentDescription = stringResource(if (paused) Res.string.downloads_resume else Res.string.downloads_pause),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        DownloadUi.Status.ParsingPlaylist, DownloadUi.Status.WaitingForWifi -> Row {
            Icon(painterResource(Res.drawable.ic_schedule), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(painterResource(Res.drawable.ic_more_vert), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        is DownloadUi.Status.Completed -> Icon(
            painterResource(Res.drawable.ic_check_circle),
            contentDescription = stringResource(Res.string.downloads_done),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun DownloadsScreenPreview() {
    MediaHubTheme { Surface { DownloadsScreen(items = SampleDownloads.items, onBack = {}) } }
}
