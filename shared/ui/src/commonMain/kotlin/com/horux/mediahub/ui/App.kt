package com.horux.mediahub.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.horux.mediahub.presentation.format.formatByteSize
import com.horux.mediahub.presentation.library.LibraryViewModel
import com.horux.mediahub.ui.auth.LockScreen
import com.horux.mediahub.ui.capture.CaptureScreen
import com.horux.mediahub.ui.detail.MediaDetailScreen
import com.horux.mediahub.ui.downloads.DownloadsScreen
import com.horux.mediahub.ui.downloads.SampleDownloads
import com.horux.mediahub.ui.home.HomeRoute
import com.horux.mediahub.ui.library.LibraryRoute
import com.horux.mediahub.ui.map.LocationMapScreen
import com.horux.mediahub.ui.navigation.AppNavigator
import com.horux.mediahub.ui.navigation.Destination
import com.horux.mediahub.ui.nearby.NearbyScreen
import com.horux.mediahub.ui.settings.SettingsScreen
import com.horux.mediahub.ui.shell.AppTab
import com.horux.mediahub.ui.shell.MediaHubBottomBar
import com.horux.mediahub.ui.theme.MediaHubTheme
import com.horux.mediahub.ui.transfer.SampleTransfer
import com.horux.mediahub.ui.transfer.TransferScreen
import org.koin.compose.viewmodel.koinViewModel

// Dark backdrop behind the system bars on dark screens (camera, lock).
private val DarkBackdrop = Color(0xFF07434B)

/**
 * One branch per [Destination]. `when` over a sealed type is exhaustive, so adding a
 * destination without drawing it here is a compile error.
 *
 * This is the hand-written equivalent of a NavHost's `composable<Route> { … }` entries.
 */
@Composable
private fun AppContent(
    destination: Destination,
    navigator: AppNavigator,
    libraryViewModel: LibraryViewModel,
    modifier: Modifier,
) {
    when (destination) {
        Destination.Home -> HomeRoute(
            viewModel = libraryViewModel,
            onSearch = { navigator.navigate(Destination.MediaLibrary(startWithSearch = true)) },
            onSeeAll = { navigator.navigate(Destination.MediaLibrary()) },
            onOpenItem = { navigator.navigate(Destination.MediaDetail(it)) },
            onAddUrl = { navigator.selectTab(AppTab.DOWNLOADS) },
            onCapture = { navigator.selectTab(AppTab.CAPTURE) },
            onTransfer = { navigator.selectTab(AppTab.NEARBY) },
            modifier = modifier,
        )

        is Destination.MediaLibrary -> LibraryRoute(
            viewModel = libraryViewModel,
            onOpenItem = { navigator.navigate(Destination.MediaDetail(it)) },
            startWithSearch = destination.startWithSearch,
            modifier = modifier,
        )

        is Destination.MediaDetail -> MediaDetailScreen(
            item = destination.item,
            onBack = navigator::back,
            onOpenMap = { navigator.navigate(Destination.LocationMap(destination.item)) },
            modifier = modifier,
        )

        is Destination.LocationMap -> LocationMapScreen(
            item = destination.item,
            onBack = navigator::back,
            onOpenItem = navigator::back, // the card leads back to the item's detail
            modifier = modifier,
        )

        Destination.Downloads -> DownloadsScreen(
            items = SampleDownloads.items,
            onBack = navigator::back,
            modifier = modifier,
        )

        Destination.Capture -> CaptureScreen(modifier = modifier)

        Destination.Nearby -> NearbyScreen(
            onBack = navigator::back,
            onStartTransfer = { navigator.navigate(Destination.Transfer) },
            modifier = modifier,
        )

        Destination.Transfer -> TransferScreen(
            transfer = SampleTransfer,
            onBack = navigator::back,
            modifier = modifier,
        )

        Destination.Settings -> {
            // Storage used is real: the same stats the dashboard shows.
            val state by libraryViewModel.uiState.collectAsStateWithLifecycle()
            SettingsScreen(
                storageUsed = state.stats?.let { formatByteSize(it.totalSizeBytes) } ?: "—",
                onOpenSecurity = { navigator.navigate(Destination.Lock) },
                modifier = modifier,
            )
        }

        Destination.Lock -> LockScreen(onUnlock = navigator::back, modifier = modifier)
    }
}

/**
 * The Compose app root: theme → shell (Scaffold + bottom tabs) → the current destination.
 *
 * It RECEIVES the LibraryViewModel (androidApp is the composition root; Koin from Day 5).
 * The [AppNavigator] is created here with `viewModel { }`, because it's UI state that no other
 * module needs. Being a ViewModel, it survives rotation.
 */
@Composable
fun App(navigator: AppNavigator) {
    val destination = navigator.current
    val libraryViewModel : LibraryViewModel = koinViewModel<LibraryViewModel>()
    // System back pops OUR stack first. When `canGoBack` is false (Library tab root), the
    // handler is disabled, and back falls through to the Activity, which closes the app.
//    BackHandler(enabled = navigator.canGoBack) { navigator.back() }

    MediaHubTheme {
        Scaffold(
            containerColor = if (destination.isDark) DarkBackdrop else MaterialTheme.colorScheme.background,
            bottomBar = {
                if (destination.showsBottomBar) {
                    MediaHubBottomBar(selected = navigator.currentTab, onSelect = navigator::selectTab)
                }
            },
        ) { innerPadding ->
            val screenModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)              // clear of status bar + bottom bar
                .consumeWindowInsets(innerPadding)  // ...and don't let children apply them again

            AppContent(
                destination = destination,
                navigator = navigator,
                libraryViewModel = libraryViewModel,
                modifier = screenModifier,
            )
        }
    }
}
