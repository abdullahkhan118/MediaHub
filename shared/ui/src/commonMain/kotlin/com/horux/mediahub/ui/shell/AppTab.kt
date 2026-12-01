package com.horux.mediahub.ui.shell

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.ic_camera
import mediahub.shared.ui.generated.resources.ic_download
import mediahub.shared.ui.generated.resources.ic_home
import mediahub.shared.ui.generated.resources.ic_nearby
import mediahub.shared.ui.generated.resources.ic_settings
import mediahub.shared.ui.generated.resources.tab_capture
import mediahub.shared.ui.generated.resources.tab_downloads
import mediahub.shared.ui.generated.resources.tab_library
import mediahub.shared.ui.generated.resources.tab_nearby
import mediahub.shared.ui.generated.resources.tab_settings
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The five bottom tabs from the mockup ("App shell: five bottom tabs").
 *
 * An enum with properties keeps each tab's label and icon next to the tab itself, and
 * `AppTab.entries` gives the bar its order. It's a UI-only concept, so it lives in :shared:ui,
 * not presentation. SwiftUI's `TabView` will declare its own five tabs.
 */
enum class AppTab(val label: StringResource, val icon: DrawableResource) {
    LIBRARY(Res.string.tab_library, Res.drawable.ic_home),
    DOWNLOADS(Res.string.tab_downloads, Res.drawable.ic_download),
    CAPTURE(Res.string.tab_capture, Res.drawable.ic_camera),
    NEARBY(Res.string.tab_nearby, Res.drawable.ic_nearby),
    SETTINGS(Res.string.tab_settings, Res.drawable.ic_settings),
}

/**
 * The bottom bar. White background (`surfaceContainer` in the theme), teal for the selected
 * tab, and grey for the rest. The mockup has no pill behind the selected icon, so the
 * indicator is transparent.
 */
@Composable
fun MediaHubBottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
) {
    NavigationBar {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                // `contentDescription = null`: the label right below already says it, so a
                // screen reader would otherwise read the tab name twice.
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = Color.Transparent,
                ),
            )
        }
    }
}
