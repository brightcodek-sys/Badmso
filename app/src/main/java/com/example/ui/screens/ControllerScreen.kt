package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ControllerPreset
import com.example.model.PadButton
import com.example.model.PadUiState
import com.example.model.PlayerSlot
import com.example.ui.components.AnalogThumbstick
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.FootballActionPad
import com.example.ui.components.PlayerSlotSelector
import com.example.ui.theme.ActionPass
import com.example.ui.theme.ActionShoot
import com.example.ui.theme.ActionSkill
import com.example.ui.theme.ActionSprint
import com.example.ui.theme.ActionSwitch
import com.example.ui.theme.ActionThrough
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.ChalkSubtle
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.FloodlightWhite
import com.example.ui.theme.PitchBorder
import com.example.ui.theme.PitchCard
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.TurboCyan
import kotlin.math.min

/**
 * Landscape-locked PitchPad BT controller screen featuring:
 * - Stadium pitch Canvas backdrop with subtle chalk geometry
 * - Slim top chrome bar (brand, status pill, P1/P2 selector, preset cycle, haptics, diagnostics)
 * - Multi-touch left virtual analog thumbstick with deadzone ring
 * - Central telemetry HUD strip (transport mode, live Hz, 6-byte hex preview, button LEDs)
 * - Multi-touch right football action button pad
 */
@Composable
fun ControllerScreen(
    uiState: PadUiState,
    onStickChanged: (Float, Float) -> Unit,
    onButtonChanged: (PadButton, Boolean) -> Unit,
    onSelectSlot: (PlayerSlot) -> Unit,
    onCyclePreset: () -> Unit,
    onToggleHaptics: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onRequestPermissions: () -> Unit,
    onEnableLoopback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val slotAccent = if (uiState.padState.playerSlot == PlayerSlot.P1) ElectricLime else TurboCyan

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PitchObsidian)
    ) {
        // Subtle stadium pitch lines & floodlight vignette behind the gamepad
        StadiumPitchBackdrop(accentColor = slotAccent)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Top bar
            ControllerTopBar(
                uiState = uiState,
                slotAccent = slotAccent,
                onSelectSlot = onSelectSlot,
                onCyclePreset = onCyclePreset,
                onToggleHaptics = onToggleHaptics,
                onOpenDiagnostics = onOpenDiagnostics
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Main 3-zone landscape gamepad deck
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // LEFT: Virtual analog thumbstick
                AnalogThumbstick(
                    normalizedX = uiState.padState.stickX,
                    normalizedY = uiState.padState.stickY,
                    deadzone = uiState.deadzone,
                    accentColor = slotAccent,
                    onStickChanged = onStickChanged,
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                )

                // CENTER: Compact live telemetry & recovery bridge
                CenterTelemetryHud(
                    uiState = uiState,
                    slotAccent = slotAccent,
                    onOpenDiagnostics = onOpenDiagnostics,
                    onRequestPermissions = onRequestPermissions,
                    onEnableLoopback = onEnableLoopback,
                    modifier = Modifier
                        .weight(0.24f)
                        .padding(horizontal = 4.dp)
                )

                // RIGHT: Football action button pad
                FootballActionPad(
                    padState = uiState.padState,
                    preset = uiState.preset,
                    sprintLatched = uiState.sprintLatched,
                    onButtonChanged = onButtonChanged,
                    modifier = Modifier
                        .weight(0.40f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun ControllerTopBar(
    uiState: PadUiState,
    slotAccent: Color,
    onSelectSlot: (PlayerSlot) -> Unit,
    onCyclePreset: () -> Unit,
    onToggleHaptics: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xCC0D1612))
            .border(1.dp, PitchBorder.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand identity + connection status pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = slotAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "PITCHPAD",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = FloodlightWhite,
                    maxLines = 1
                )
                Text(
                    text = "BT",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = PitchObsidian,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(slotAccent)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }

            ConnectionStatusPill(
                status = uiState.transport.status,
                loopbackActive = uiState.loopbackEnabled,
                onClick = onOpenDiagnostics
            )
        }

        // Right controls: P1/P2, Preset switcher, Haptics toggle, Diagnostics
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PlayerSlotSelector(
                selectedSlot = uiState.padState.playerSlot,
                onSelectSlot = onSelectSlot
            )

            // Quick preset pill (FL27 Classic / Alt / Pro)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(PitchCard)
                    .border(1.dp, PitchBorder, RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClick = onCyclePreset)
                    .testTag("preset_cycle_button")
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiState.preset.shortTitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = FloodlightWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleHaptics,
                modifier = Modifier.testTag("toggle_haptics_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Vibration,
                    contentDescription = stringResource(R.string.cd_toggle_haptics),
                    tint = if (uiState.hapticsEnabled) ElectricLime else ChalkSubtle,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onOpenDiagnostics,
                modifier = Modifier.testTag("open_diagnostics_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.cd_open_diagnostics),
                    tint = FloodlightWhite,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun CenterTelemetryHud(
    uiState: PadUiState,
    slotAccent: Color,
    onOpenDiagnostics: () -> Unit,
    onRequestPermissions: () -> Unit,
    onEnableLoopback: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        // Transport & live Hz mini card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xB80E1814))
                .border(1.dp, PitchBorder, RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onOpenDiagnostics)
                .testTag("center_telemetry_card")
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = slotAccent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "%.0f Hz".format(uiState.actualPacketRateHz),
                    style = MaterialTheme.typography.titleMedium,
                    color = FloodlightWhite
                )
            }

            // Live 6-byte hex readout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(PitchObsidian)
                    .border(1.dp, PitchBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiState.lastFrameHex,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = slotAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }

            // Mini 6-LED button bitmask strip
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PadButton.entries.forEach { btn ->
                    val on = uiState.padState.isPressed(btn)
                    val ledColor = when (btn) {
                        PadButton.PASS -> ActionPass
                        PadButton.SHOOT_CROSS -> ActionShoot
                        PadButton.THROUGH_BALL -> ActionThrough
                        PadButton.SPRINT -> ActionSprint
                        PadButton.SWITCH_PLAYER -> ActionSwitch
                        PadButton.SKILL -> ActionSkill
                    }
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (on) ledColor else Color(0xFF20332A))
                            .border(
                                width = 1.dp,
                                color = if (on) Color.White.copy(alpha = 0.8f) else ledColor.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                    )
                }
            }

            Text(
                text = if (uiState.loopbackEnabled) {
                    "LOOPBACK TEST"
                } else {
                    uiState.transport.mode.label.uppercase()
                },
                style = MaterialTheme.typography.labelSmall,
                color = ChalkMuted,
                maxLines = 1
            )
        }

        // Quick recovery chips if Bluetooth permissions aren't granted yet and loopback is off
        AnimatedVisibility(
            visible = !uiState.permissions.hasBluetoothPermissions && !uiState.loopbackEnabled,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(ElectricLime.copy(alpha = 0.16f))
                        .border(1.dp, ElectricLime.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onRequestPermissions)
                        .testTag("banner_enable_bt")
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bluetooth,
                            contentDescription = null,
                            tint = ElectricLime,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.perm_banner_action),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElectricLime
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(TurboCyan.copy(alpha = 0.16f))
                        .border(1.dp, TurboCyan.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onEnableLoopback)
                        .testTag("banner_enable_loopback")
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TEST",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TurboCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun StadiumPitchBackdrop(accentColor: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Subtle overhead stadium floodlight radial wash
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.08f),
                    Color(0xFF0A1410),
                    PitchObsidian
                ),
                center = Offset(cx, cy * 0.4f),
                radius = w * 0.68f
            )
        )

        val lineColor = Color(0xFF1F382D).copy(alpha = 0.65f)
        val stroke = Stroke(width = 1.5.dp.toPx())

        // Outer pitch boundary rectangle
        val marginX = 20.dp.toPx()
        val marginY = 14.dp.toPx()
        drawRect(
            color = lineColor,
            topLeft = Offset(marginX, marginY),
            size = Size(w - marginX * 2f, h - marginY * 2f),
            style = stroke
        )

        // Halfway line
        drawLine(
            color = lineColor,
            start = Offset(cx, marginY),
            end = Offset(cx, h - marginY),
            strokeWidth = 1.5.dp.toPx()
        )

        // Center circle & spot
        val centerCircleR = min(w, h) * 0.24f
        drawCircle(
            color = lineColor,
            radius = centerCircleR,
            center = Offset(cx, cy),
            style = stroke
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.28f),
            radius = 3.5.dp.toPx(),
            center = Offset(cx, cy)
        )

        // Left & right penalty boxes
        val boxW = w * 0.13f
        val boxH = h * 0.56f
        drawRect(
            color = lineColor.copy(alpha = 0.45f),
            topLeft = Offset(marginX, cy - boxH / 2f),
            size = Size(boxW, boxH),
            style = stroke
        )
        drawRect(
            color = lineColor.copy(alpha = 0.45f),
            topLeft = Offset(w - marginX - boxW, cy - boxH / 2f),
            size = Size(boxW, boxH),
            style = stroke
        )
    }
}
