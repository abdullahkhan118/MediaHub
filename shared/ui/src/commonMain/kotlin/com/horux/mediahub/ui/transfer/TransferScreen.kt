package com.horux.mediahub.ui.transfer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.horux.mediahub.presentation.format.formatByteSize
import com.horux.mediahub.ui.components.ScreenTopBar
import com.horux.mediahub.ui.theme.MediaHubTheme
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.ic_android
import mediahub.shared.ui.generated.resources.ic_phone_iphone
import mediahub.shared.ui.generated.resources.transfer_cancel
import mediahub.shared.ui.generated.resources.transfer_percent
import mediahub.shared.ui.generated.resources.transfer_remaining
import mediahub.shared.ui.generated.resources.transfer_size
import mediahub.shared.ui.generated.resources.transfer_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Transfer Progress (mockup: bottom row, 3rd phone). SAMPLE DATA: the Wi-Fi/BLE transfer
// engine is Phase 4. The UI model is what a TransferViewModel would expose later.

/** What the screen draws. [progress] is 0f..1f. */
data class TransferUi(
    val fileName: String,
    val sizeBytes: Long,
    val progress: Float,
    val timeLeft: String,
    val speed: String,
)

val SampleTransfer = TransferUi("Vacation.mp4", 641_728_512, 0.72f, "1 min", "4.8 MB/s")

// Android green for the sending side, matching the mockup's circle. The iPhone side uses the
// theme teal. Apple's logo isn't a Material icon (and is a trademark), so a phone glyph stands in.
private val AndroidGreen = Color(0xFF3DDC84)

@Composable
fun TransferScreen(
    transfer: TransferUi,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(Res.string.transfer_title), onBack = onBack)
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Devices()
            Text(transfer.fileName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(Res.string.transfer_size, formatByteSize(transfer.sizeBytes)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LinearProgressIndicator(
                    progress = { transfer.progress },
                    modifier = Modifier.weight(1f).height(8.dp),
                    strokeCap = StrokeCap.Round,
                )
                Text(
                    stringResource(Res.string.transfer_percent, (transfer.progress * 100).toInt()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                stringResource(Res.string.transfer_remaining, transfer.timeLeft, transfer.speed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(stringResource(Res.string.transfer_cancel))
            }
        }
    }
}

/** Android circle · · · · iPhone circle. */
@Composable
private fun Devices() {
    Row(
        modifier = Modifier.padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DeviceCircle(Res.drawable.ic_android, tint = AndroidGreen)
        repeat(4) {
            Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        }
        DeviceCircle(Res.drawable.ic_phone_iphone, tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun DeviceCircle(icon: DrawableResource, tint: Color) {
    Box(
        modifier = Modifier
            .size(84.dp)
            .background(tint.copy(alpha = 0.1f), CircleShape)
            .border(2.dp, tint.copy(alpha = 0.4f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(40.dp))
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun TransferPreview() {
    MediaHubTheme { Surface { TransferScreen(transfer = SampleTransfer, onBack = {}) } }
}
