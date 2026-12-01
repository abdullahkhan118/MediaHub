package com.horux.mediahub.ui.auth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.horux.mediahub.ui.components.ActionIcon
import com.horux.mediahub.ui.theme.MediaHubTheme
import mediahub.shared.ui.generated.resources.Res
import mediahub.shared.ui.generated.resources.ic_backspace
import mediahub.shared.ui.generated.resources.ic_play_arrow
import mediahub.shared.ui.generated.resources.lock_app_name
import mediahub.shared.ui.generated.resources.lock_delete_digit
import mediahub.shared.ui.generated.resources.lock_fingerprint
import mediahub.shared.ui.generated.resources.lock_or_enter_pin
import mediahub.shared.ui.generated.resources.lock_tagline
import mediahub.shared.ui.generated.resources.lock_unlock_title
import mediahub.shared.ui.generated.resources.lock_use_fingerprint
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Authentication (mockup: the two teal phones, bottom right).
//
// ⚠️ UI ONLY, NOT SECURITY. Any 4 digits, or a tap on the fingerprint, "unlocks". Real
// locking is Days 9–10: a PIN hash checked against a key held in the Keystore/Keychain, and
// BiometricPrompt / LocalAuthentication releasing that key. A screen that just compares
// strings in the UI can be bypassed by anyone with the device, which is exactly the trap
// README §6.7 warns about. Until then, this is reachable only from Settings → Security,
// to look at.

private const val PIN_LENGTH = 4
private val LockTop = Color(0xFF0E6F7B)
private val LockBottom = Color(0xFF07434B)

private enum class LockMode { BIOMETRIC, PIN }

@Composable
fun LockScreen(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by rememberSaveable { mutableStateOf(LockMode.BIOMETRIC) }
    // The digits typed so far. rememberSaveable: rotation mid-entry keeps them.
    // (A real PIN must never be saved to a Bundle. Day 9 changes this.)
    var pin by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LockTop, LockBottom)))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(if (mode == LockMode.BIOMETRIC) 48.dp else 8.dp))
        AppLogo(size = if (mode == LockMode.BIOMETRIC) 72.dp else 52.dp)
        Text(
            stringResource(Res.string.lock_app_name),
            style = if (mode == LockMode.BIOMETRIC) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(stringResource(Res.string.lock_tagline), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
        Spacer(Modifier.height(24.dp))

        // The white card. Biometric mode: fingerprint + dots. PIN mode: title + dots + keypad.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (mode == LockMode.PIN) {
                Text(stringResource(Res.string.lock_unlock_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Fingerprint(
                size = if (mode == LockMode.BIOMETRIC) 64.dp else 44.dp,
                onClick = onUnlock,
            )
            Text(
                text = stringResource(Res.string.lock_use_fingerprint) + "\n" + stringResource(Res.string.lock_or_enter_pin),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                // In biometric mode, tapping "or enter PIN" switches to the keypad.
                modifier = Modifier.clickable(enabled = mode == LockMode.BIOMETRIC, role = Role.Button) { mode = LockMode.PIN },
            )
            PinDots(filled = pin.length)
            if (mode == LockMode.PIN) {
                Keypad(
                    onDigit = { digit ->
                        if (pin.length < PIN_LENGTH) pin += digit
                        if (pin.length == PIN_LENGTH) {
                            pin = ""
                            onUnlock() // UI demo: any PIN works. See the warning at the top.
                        }
                    },
                    onDelete = { pin = pin.dropLast(1) },
                )
            }
        }
    }
}

/** The app mark: a white play triangle on a translucent rounded square. */
@Composable
private fun AppLogo(size: Dp) {
    Box(
        modifier = Modifier.size(size).background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(size / 4)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(Res.drawable.ic_play_arrow), contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}

/**
 * A fingerprint drawn with Canvas: five concentric arcs with round caps. Material's fingerprint
 * icon path is long, and drawing it shows how Canvas works:
 * `drawArc(topLeft, size)` draws inside a rectangle, so each ring insets that rectangle a bit more.
 */
@Composable
private fun Fingerprint(size: Dp, onClick: () -> Unit) {
    val teal = MaterialTheme.colorScheme.primary
    val description = stringResource(Res.string.lock_fingerprint)
    Canvas(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
    ) {
        val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        val rings = 5
        repeat(rings) { ring ->
            val inset = ring * this.size.minDimension / (rings * 2)
            drawArc(
                color = teal,
                startAngle = 200f - ring * 6,          // inner rings start a little later...
                sweepAngle = 140f + ring * 12,         // ...and sweep further, like ridges
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - 2 * inset, this.size.height - 2 * inset),
                style = stroke,
            )
        }
    }
}

/** Four circles; the first [filled] are teal. */
@Composable
private fun PinDots(filled: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        repeat(PIN_LENGTH) { index ->
            val teal = MaterialTheme.colorScheme.primary
            Box(
                Modifier
                    .size(14.dp)
                    .border(1.5.dp, teal, CircleShape)
                    .background(if (index < filled) teal else Color.Transparent, CircleShape),
            )
        }
    }
}

/** 1–9, then [empty] 0 [⌫]. Each key is a rounded box, so there's no Button ripple shape to fight. */
@Composable
private fun Keypad(onDigit: (Char) -> Unit, onDelete: () -> Unit) {
    val rows = listOf("123", "456", "789")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { digit -> Key(digit.toString()) { onDigit(digit) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.size(width = 72.dp, height = 44.dp))
            Key("0") { onDigit('0') }
            Box(Modifier.size(width = 72.dp, height = 44.dp), contentAlignment = Alignment.Center) {
                ActionIcon(Res.drawable.ic_backspace, stringResource(Res.string.lock_delete_digit), onDelete)
            }
        }
    }
}

@Composable
private fun Key(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 72.dp, height = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun LockPreview() {
    MediaHubTheme { LockScreen(onUnlock = {}) }
}
