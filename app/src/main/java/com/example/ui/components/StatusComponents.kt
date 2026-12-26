package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ConnectionStatus
import com.example.model.PlayerSlot
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.FloodlightWhite
import com.example.ui.theme.PitchBorder
import com.example.ui.theme.PitchCard
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.StatusConnectedGreen
import com.example.ui.theme.StatusConnectingAmber
import com.example.ui.theme.StatusDisconnectedSlate
import com.example.ui.theme.StatusScanningCyan
import com.example.ui.theme.StatusUnsupportedCoral
import com.example.ui.theme.TurboCyan

/**
 * Animated pill displaying current Bluetooth transport status:
 * Disconnected, Scanning, Connecting, Connected, or Unsupported.
 */
@Composable
fun ConnectionStatusPill(
    status: ConnectionStatus,
    loopbackActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor by animateColorAsState(
        targetValue = when (status) {
            ConnectionStatus.CONNECTED -> StatusConnectedGreen
            ConnectionStatus.SCANNING -> StatusScanningCyan
            ConnectionStatus.CONNECTING -> StatusConnectingAmber
            ConnectionStatus.DISCONNECTED -> StatusDisconnectedSlate
            ConnectionStatus.UNSUPPORTED -> StatusUnsupportedCoral
        },
        label = "status_dot_color"
    )

    val shouldPulse = status == ConnectionStatus.SCANNING || status == ConnectionStatus.CONNECTING
    val infiniteTransition = rememberInfiniteTransition(label = "status_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "status_pulse_alpha"
    )

    val label = if (loopbackActive && status == ConnectionStatus.CONNECTED) {
        "Loopback"
    } else {
        status.label
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(dotColor.copy(alpha = 0.14f))
            .border(1.dp, dotColor.copy(alpha = 0.55f), RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("connection_status_pill")
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(if (shouldPulse) pulseAlpha else 1f)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (status == ConnectionStatus.DISCONNECTED) FloodlightWhite else dotColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact segmented P1 / P2 player slot selector with >= 48dp touch targets.
 */
@Composable
fun PlayerSlotSelector(
    selectedSlot: PlayerSlot,
    onSelectSlot: (PlayerSlot) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(PitchCard)
            .border(1.dp, PitchBorder, RoundedCornerShape(50))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SlotPill(
            slot = PlayerSlot.P1,
            selected = selectedSlot == PlayerSlot.P1,
            accent = ElectricLime,
            onClick = { onSelectSlot(PlayerSlot.P1) }
        )
        Spacer(modifier = Modifier.width(2.dp))
        SlotPill(
            slot = PlayerSlot.P2,
            selected = selectedSlot == PlayerSlot.P2,
            accent = TurboCyan,
            onClick = { onSelectSlot(PlayerSlot.P2) }
        )
    }
}

@Composable
private fun SlotPill(
    slot: PlayerSlot,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accent else Color.Transparent,
        label = "slot_bg_${slot.name}"
    )
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag("slot_${slot.label.lowercase()}")
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = slot.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) PitchObsidian else ChalkMuted,
            maxLines = 1
        )
    }
}
