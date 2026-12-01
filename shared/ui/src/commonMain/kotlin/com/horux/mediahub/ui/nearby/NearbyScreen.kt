package com.horux.mediahub.ui.nearby

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.horux.mediahub.ui.components.ActionIcon
import com.horux.mediahub.ui.components.ScreenTopBar
import com.horux.mediahub.ui.components.SectionTitle
import com.horux.mediahub.ui.components.StatusPill
import com.horux.mediahub.ui.theme.MediaHubTheme
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.ic_bluetooth
import mediahub.shared.ui.generated.resources.ic_refresh
import mediahub.shared.ui.generated.resources.ic_smartphone
import mediahub.shared.ui.generated.resources.ic_wifi
import mediahub.shared.ui.generated.resources.nearby_ble
import mediahub.shared.ui.generated.resources.nearby_online
import mediahub.shared.ui.generated.resources.nearby_optional
import mediahub.shared.ui.generated.resources.nearby_ready
import mediahub.shared.ui.generated.resources.nearby_ready_hint
import mediahub.shared.ui.generated.resources.nearby_refresh
import mediahub.shared.ui.generated.resources.nearby_show_qr
import mediahub.shared.ui.generated.resources.nearby_title
import mediahub.shared.ui.generated.resources.nearby_transports
import mediahub.shared.ui.generated.resources.nearby_wifi
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Nearby Devices (mockup: bottom row, 2nd phone). Static UI: discovery (mDNS / BLE) and QR
// pairing are Phase 4. Tapping the Wi-Fi LAN row opens the Transfer screen as a demo of the flow.

private val OnlineGreen = Color(0xFF2E7D32)
private val OnlineGreenContainer = Color(0xFFDDF3DE)
private val OptionalAmber = Color(0xFF9A6700)
private val OptionalAmberContainer = Color(0xFFFFF0CC)

@Composable
fun NearbyScreen(
    onBack: () -> Unit,
    onStartTransfer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(Res.string.nearby_title), onBack = onBack) {
            ActionIcon(Res.drawable.ic_refresh, stringResource(Res.string.nearby_refresh), onClick = {})
        }
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Radar(modifier = Modifier.padding(vertical = 8.dp))
            Text(stringResource(Res.string.nearby_ready), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(Res.string.nearby_ready_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = {}, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(stringResource(Res.string.nearby_show_qr))
            }
            SectionTitle(stringResource(Res.string.nearby_transports), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            TransportRow(Res.drawable.ic_wifi, stringResource(Res.string.nearby_wifi), onClick = onStartTransfer) {
                StatusPill(stringResource(Res.string.nearby_online), OnlineGreenContainer, OnlineGreen)
            }
            TransportRow(Res.drawable.ic_bluetooth, stringResource(Res.string.nearby_ble), onClick = {}) {
                StatusPill(stringResource(Res.string.nearby_optional), OptionalAmberContainer, OptionalAmber)
            }
        }
    }
}

/**
 * Three concentric, faint teal circles with a phone in the middle: the "searching" look.
 * Nested Boxes, each centered in the previous one; no Canvas needed.
 */
@Composable
private fun Radar(modifier: Modifier = Modifier) {
    val teal = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier.size(200.dp).background(teal.copy(alpha = 0.05f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(140.dp).background(teal.copy(alpha = 0.08f), CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(84.dp).background(teal.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(Res.drawable.ic_smartphone), contentDescription = null, tint = teal, modifier = Modifier.size(40.dp))
            }
        }
    }
}

@Composable
private fun TransportRow(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
    status: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        status()
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun NearbyPreview() {
    MediaHubTheme { Surface { NearbyScreen(onBack = {}, onStartTransfer = {}) } }
}
