package com.horux.mediahub.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.horux.mediahub.ui.components.ActionIcon
import com.horux.mediahub.ui.theme.MediaHubTheme
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.action_search
import mediahub.shared.ui.generated.resources.ic_chevron_right
import mediahub.shared.ui.generated.resources.ic_folder
import mediahub.shared.ui.generated.resources.ic_info
import mediahub.shared.ui.generated.resources.ic_location_on
import mediahub.shared.ui.generated.resources.ic_lock
import mediahub.shared.ui.generated.resources.ic_notifications
import mediahub.shared.ui.generated.resources.ic_person
import mediahub.shared.ui.generated.resources.ic_search
import mediahub.shared.ui.generated.resources.settings_about
import mediahub.shared.ui.generated.resources.settings_about_sub
import mediahub.shared.ui.generated.resources.settings_location_privacy
import mediahub.shared.ui.generated.resources.settings_location_privacy_sub
import mediahub.shared.ui.generated.resources.settings_notifications
import mediahub.shared.ui.generated.resources.settings_notifications_sub
import mediahub.shared.ui.generated.resources.settings_profile_kind
import mediahub.shared.ui.generated.resources.settings_profile_name
import mediahub.shared.ui.generated.resources.settings_security
import mediahub.shared.ui.generated.resources.settings_security_sub
import mediahub.shared.ui.generated.resources.settings_storage
import mediahub.shared.ui.generated.resources.settings_storage_sub
import mediahub.shared.ui.generated.resources.settings_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Settings (mockup: bottom row, 4th phone). Static rows for now: the settings themselves
// (Multiplatform Settings, PIN, biometrics) arrive on Days 8–10.
// "Security" opens the lock screen so you can see it; real locking comes on Day 9.

private const val SAMPLE_DEVICE_CAPACITY = "64 GB" // the device's total storage, not known yet

@Composable
fun SettingsScreen(
    storageUsed: String,
    onOpenSecurity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // Larger title than other screens, as in the mockup.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            ActionIcon(Res.drawable.ic_search, stringResource(Res.string.action_search), onClick = {})
        }
        ProfileRow()
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        SettingsRow(Res.drawable.ic_lock, stringResource(Res.string.settings_security), stringResource(Res.string.settings_security_sub), onOpenSecurity)
        SettingsRow(Res.drawable.ic_folder, stringResource(Res.string.settings_storage), stringResource(Res.string.settings_storage_sub, storageUsed, SAMPLE_DEVICE_CAPACITY), onClick = {})
        SettingsRow(Res.drawable.ic_notifications, stringResource(Res.string.settings_notifications), stringResource(Res.string.settings_notifications_sub), onClick = {})
        SettingsRow(Res.drawable.ic_location_on, stringResource(Res.string.settings_location_privacy), stringResource(Res.string.settings_location_privacy_sub), onClick = {})
        SettingsRow(Res.drawable.ic_info, stringResource(Res.string.settings_about), stringResource(Res.string.settings_about_sub), onClick = {})
    }
}

/** Avatar circle + name + "Local Account". The name is a placeholder until accounts exist (Day 9). */
@Composable
private fun ProfileRow() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.size(52.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(Res.drawable.ic_person), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Column {
            Text(stringResource(Res.string.settings_profile_name), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(Res.string.settings_profile_kind), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Icon · title/subtitle · chevron. The whole row is one click target. */
@Composable
private fun SettingsRow(
    icon: DrawableResource,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(painterResource(Res.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun SettingsPreview() {
    MediaHubTheme { Surface { SettingsScreen(storageUsed = "4.8 GB", onOpenSecurity = {}) } }
}
