package com.horux.mediahub.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.horux.mediahub.domain.model.MediaItem
import com.horux.mediahub.presentation.library.LibraryFilter
import com.horux.mediahub.presentation.library.LibraryListState
import com.horux.mediahub.presentation.library.LibraryUiEvent
import com.horux.mediahub.presentation.library.LibraryUiState
import com.horux.mediahub.presentation.library.LibraryViewModel
import com.horux.mediahub.ui.components.MediaThumbnail
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.filter_all
import mediahub.shared.ui.generated.resources.filter_audio
import mediahub.shared.ui.generated.resources.filter_files
import mediahub.shared.ui.generated.resources.filter_photos
import mediahub.shared.ui.generated.resources.filter_videos
import mediahub.shared.ui.generated.resources.ic_close
import mediahub.shared.ui.generated.resources.ic_location_on
import mediahub.shared.ui.generated.resources.ic_more_vert
import mediahub.shared.ui.generated.resources.ic_search
import mediahub.shared.ui.generated.resources.library_empty
import mediahub.shared.ui.generated.resources.library_has_location
import mediahub.shared.ui.generated.resources.library_menu_select
import mediahub.shared.ui.generated.resources.library_menu_sort
import mediahub.shared.ui.generated.resources.library_more
import mediahub.shared.ui.generated.resources.library_retry
import mediahub.shared.ui.generated.resources.library_search_close
import mediahub.shared.ui.generated.resources.library_search_hint
import mediahub.shared.ui.generated.resources.library_search_open
import mediahub.shared.ui.generated.resources.library_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// ═══════════════════════════════════════════════════════════════════════════════
// Media Library (mockup: 2nd phone, "Media Library").
//
// Two layers, the standard "route + screen" split:
//   LibraryRoute(viewModel)        — knows the ViewModel; collects state; forwards events.
//   LibraryScreen(state, onEvent)  — knows NOTHING about ViewModels or flows (Rule 5).
//
// No Scaffold here: App() owns it (system-bar insets + the bottom tab bar). This screen
// draws inside the `modifier` it's given, which already carries the shell's padding.
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Connects the ViewModel to the screen.
 *
 * `collectAsStateWithLifecycle()` collects ONLY while the lifecycle is at least STARTED, so in
 * the background the ViewModel's `WhileSubscribed(5 s)` stops the upstream.
 * `viewModel::onEvent` is a stable function reference: no new lambda on each recomposition.
 */
@Composable
fun LibraryRoute(
    viewModel: LibraryViewModel,
    onOpenItem: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    startWithSearch: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenItem = onOpenItem,
        startWithSearch = startWithSearch,
        modifier = modifier,
    )
}

/**
 * Layout, top to bottom (matching the mockup):
 * 1. Top bar: "Library", a search toggle, and an overflow menu.
 * 2. Search field: only while search is open.
 * 3. Pill filter chips: always visible.
 * 4. The list area, the only part that depends on [LibraryUiState.list].
 *
 * `isSearchOpen` is UI-only state: whether a text field is showing isn't screen LOGIC, so it
 * doesn't belong in the ViewModel. It starts open when Home's search bar opened this screen
 * ([startWithSearch]), or if there's already a query, so an active search is never hidden.
 *
 * [onOpenItem] is navigation, so it's a plain callback, not a UiEvent: moving between screens
 * is the navigator's job, not the ViewModel's.
 */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onEvent: (LibraryUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenItem: (MediaItem) -> Unit = {},
    startWithSearch: Boolean = false,
) {
    var isSearchOpen by rememberSaveable { mutableStateOf(startWithSearch || state.query.isNotEmpty()) }

    Column(modifier = modifier.fillMaxSize()) {
        LibraryTopBar(
            isSearchOpen = isSearchOpen,
            onToggleSearch = {
                if (isSearchOpen) {
                    // Closing search also clears it. Otherwise a hidden query would still be
                    // filtering the grid, and the user wouldn't see why.
                    onEvent(LibraryUiEvent.QueryChanged(""))
                }
                isSearchOpen = !isSearchOpen
            },
        )
        if (isSearchOpen) {
            SearchField(
                initialQuery = state.query,
                onQueryChange = { onEvent(LibraryUiEvent.QueryChanged(it)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        FilterChipRow(
            selected = state.filter,
            onSelect = { onEvent(LibraryUiEvent.FilterSelected(it)) },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
        // `weight(1f)`: the list area takes all the space left below the chips.
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LibraryListContent(
                list = state.list,
                onRetry = { onEvent(LibraryUiEvent.Retry) },
                onOpenItem = onOpenItem,
            )
        }
    }
}

// ── 1. Top bar ──────────────────────────────────────────────────────────────────

/**
 * A plain Row instead of Material's `TopAppBar`. That one still needs
 * `@OptIn(ExperimentalMaterial3Api::class)`, and this bar is simple: a title and two icons.
 */
@Composable
private fun LibraryTopBar(
    isSearchOpen: Boolean,
    onToggleSearch: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.library_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onToggleSearch) {
            Icon(
                painter = painterResource(if (isSearchOpen) Res.drawable.ic_close else Res.drawable.ic_search),
                // Icon-only buttons NEED a description, or TalkBack just says "button".
                contentDescription = stringResource(
                    if (isSearchOpen) Res.string.library_search_close else Res.string.library_search_open,
                ),
            )
        }
        OverflowMenu()
    }
}

/**
 * The ⋮ menu from the mockup. Its actions (sort, multi-select) need features that don't exist
 * yet, so the items are visible but disabled rather than pretending to work.
 * `expanded` is plain `remember`: an open menu shouldn't reopen after rotation.
 */
@Composable
private fun OverflowMenu() {
    var expanded by remember { mutableStateOf(false) }
    // The Box anchors the DropdownMenu: it opens next to the icon button.
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(Res.drawable.ic_more_vert), contentDescription = stringResource(Res.string.library_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(Res.string.library_menu_sort)) }, onClick = {}, enabled = false)
            DropdownMenuItem(text = { Text(stringResource(Res.string.library_menu_select)) }, onClick = {}, enabled = false)
        }
    }
}

// ── 2. Search ───────────────────────────────────────────────────────────────────

/**
 * Rounded, filled search field ("Search your media…"), like the mockup's Home search bar.
 *
 * It keeps its OWN text state and only SENDS QueryChanged. Rendering `state.query` would make
 * every keystroke a round trip through the ViewModel, and the cursor can jump.
 * `rememberSaveable` keeps the text across rotation.
 *
 * Focus: when the field appears (the search icon was tapped), the keyboard should open right
 * away. `LaunchedEffect(Unit)` runs once when this composable enters the composition, and it
 * asks the FocusRequester for focus.
 */
@Composable
private fun SearchField(
    initialQuery: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable { mutableStateOf(initialQuery) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    TextField(
        value = text,
        onValueChange = { newText ->
            text = newText
            onQueryChange(newText)
        },
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
        placeholder = { Text(stringResource(Res.string.library_search_hint)) },
        leadingIcon = { Icon(painterResource(Res.drawable.ic_search), contentDescription = null) },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // Filled pill, with no underline in either state.
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

// ── 3. Filter chips ─────────────────────────────────────────────────────────────

/**
 * Pill chips: the selected one is filled teal with white text, and the others are plain text
 * with no border (as in the mockup). `LibraryFilter.entries` decides which chips exist and in
 * what order. `horizontalScroll` covers narrow phones.
 */
@Composable
private fun FilterChipRow(
    selected: LibraryFilter,
    onSelect: (LibraryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LibraryFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(stringResource(filter.label)) },
                shape = CircleShape,
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.Transparent,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

/** Exhaustive `when`: a new LibraryFilter entry won't compile until it has a label. */
private val LibraryFilter.label: StringResource
    get() = when (this) {
        LibraryFilter.ALL -> Res.string.filter_all
        LibraryFilter.PHOTOS -> Res.string.filter_photos
        LibraryFilter.VIDEOS -> Res.string.filter_videos
        LibraryFilter.AUDIO -> Res.string.filter_audio
        LibraryFilter.FILES -> Res.string.filter_files
    }

// ── 4. List area: one branch per LibraryListState ──────────────────────────────

@Composable
private fun LibraryListContent(
    list: LibraryListState,
    onRetry: () -> Unit,
    onOpenItem: (MediaItem) -> Unit,
) {
    when (list) {
        LibraryListState.Loading -> CenteredBox { CircularProgressIndicator() }
        LibraryListState.Empty -> CenteredBox {
            Text(
                text = stringResource(Res.string.library_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is LibraryListState.Error -> CenteredBox {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = list.message, style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(Res.string.library_retry))
                }
            }
        }
        is LibraryListState.Content -> MediaGrid(items = list.items, onOpenItem = onOpenItem)
    }
}

/**
 * Three square tiles per row with thin gaps, like the mockup's photo grid.
 * `key = { it.id.value }`: a stable identity, so cells move instead of being rebuilt when the
 * filter changes. Keys must be unique (the repository's upsert guarantees that).
 */
@Composable
private fun MediaGrid(items: List<MediaItem>, onOpenItem: (MediaItem) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(items = items, key = { it.id.value }) { item ->
            MediaTile(item = item, onClick = { onOpenItem(item) })
        }
    }
}

/**
 * One square tile: the shared [MediaThumbnail] (gradient + glyph, a stand-in for real
 * thumbnails), with the file name and a location pin drawn over it.
 * `matchParentSize()` makes the thumbnail fill the Box WITHOUT affecting the Box's own size,
 * which comes from `aspectRatio(1f)`.
 */
@Composable
private fun MediaTile(item: MediaItem, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)                    // square, whatever the column width
            .clip(MaterialTheme.shapes.small)   // so the click ripple is rounded too
            .clickable(onClick = onClick),
    ) {
        MediaThumbnail(type = item.type, modifier = Modifier.matchParentSize())
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, end = 22.dp, bottom = 4.dp), // end: room for the pin
        )
        if (item.geo != null) {
            Icon(
                painter = painterResource(Res.drawable.ic_location_on),
                contentDescription = stringResource(Res.string.library_has_location),
                tint = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(14.dp),
            )
        }
    }
}

/** Centers loading/empty/error content in the list area. */
@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        content()
    }
}
