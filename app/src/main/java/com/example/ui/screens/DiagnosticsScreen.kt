package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ConnectionStatus
import com.example.model.ControllerPreset
import com.example.model.PadButton
import com.example.model.PadUiState
import com.example.model.PairedDeviceInfo
import com.example.model.RfcommRole
import com.example.model.TransportMode
import com.example.protocol.PadPacketEncoder
import com.example.transport.RfcommBridgeTransport
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.theme.ActionShoot
import com.example.ui.theme.ActionThrough
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.ChalkSubtle
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.FloodlightWhite
import com.example.ui.theme.PitchBorder
import com.example.ui.theme.PitchCard
import com.example.ui.theme.PitchCardElevated
import com.example.ui.theme.PitchObsidian
import com.example.ui.theme.PitchSurface
import com.example.ui.theme.TurboCyan
import kotlin.math.roundToInt

/**
 * Landscape-optimized diagnostics and transport control console.
 * Includes live packet rate (Hz) sparkline, 6-byte binary frame inspector,
 * TX log, loopback test mode toggle, HID/RFCOMM transport selector, paired
 * device picker, and FL27 preset/deadzone/rate tuning.
 */
@Composable
fun DiagnosticsScreen(
    uiState: PadUiState,
    onBack: () -> Unit,
    onToggleLoopback: (Boolean) -> Unit,
    onSelectTransport: (TransportMode) -> Unit,
    onSetRfcommRole: (RfcommRole) -> Unit,
    onStartRfcommServer: () -> Unit,
    onConnectSelected: () -> Unit,
    onConnectDevice: (String) -> Unit,
    onDisconnect: () -> Unit,
    onRefreshDevices: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestPermissions: () -> Unit,
    onSelectPreset: (ControllerPreset) -> Unit,
    onDeadzoneChanged: (Float) -> Unit,
    onTargetHzChanged: (Int) -> Unit,
    onToggleHaptics: () -> Unit,
    onClearTxLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PitchObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(PitchSurface)
                .border(1.dp, PitchBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("diag_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_to_controller),
                        tint = FloodlightWhite
                    )
                }
                Text(
                    text = "DIAGNOSTICS & TRANSPORT",
                    style = MaterialTheme.typography.titleMedium,
                    color = FloodlightWhite
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                ConnectionStatusPill(
                    status = uiState.transport.status,
                    loopbackActive = uiState.loopbackEnabled,
                    onClick = {
                        if (uiState.transport.status == ConnectionStatus.CONNECTED) onDisconnect() else onConnectSelected()
                    }
                )
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricLime,
                        contentColor = PitchObsidian
                    ),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("diag_return_controller_button")
                ) {
                    Text(
                        text = stringResource(R.string.label_controller),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Two-column scrollable diagnostic workspace
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT COLUMN: Live Packet Rate, 6-Byte Frame Inspector, TX Log
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PacketRateCard(uiState = uiState)
                FrameInspectorCard(uiState = uiState)
                TxLogCard(uiState = uiState, onClearLog = onClearTxLog)
            }

            // RIGHT COLUMN: Loopback Switch, Transport Selector, Paired Devices, Presets
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LoopbackModeCard(
                    enabled = uiState.loopbackEnabled,
                    onToggle = onToggleLoopback
                )
                TransportSelectorCard(
                    uiState = uiState,
                    onSelectTransport = onSelectTransport,
                    onSetRfcommRole = onSetRfcommRole,
                    onStartRfcommServer = onStartRfcommServer,
                    onConnect = onConnectSelected,
                    onDisconnect = onDisconnect
                )
                PairedDevicesCard(
                    devices = uiState.pairedDevices,
                    selectedAddress = uiState.selectedDeviceAddress,
                    connectedAddress = uiState.transport.connectedDeviceAddress,
                    hasPermissions = uiState.permissions.hasBluetoothPermissions,
                    onRefresh = onRefreshDevices,
                    onConnectDevice = onConnectDevice,
                    onOpenBluetoothSettings = onOpenBluetoothSettings,
                    onRequestPermissions = onRequestPermissions
                )
                PresetAndTuningCard(
                    uiState = uiState,
                    onSelectPreset = onSelectPreset,
                    onDeadzoneChanged = onDeadzoneChanged,
                    onTargetHzChanged = onTargetHzChanged,
                    onToggleHaptics = onToggleHaptics
                )
            }
        }
    }
}

@Composable
private fun DiagCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PitchCard)
            .border(1.dp, PitchBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = ChalkMuted
            )
            if (trailing != null) {
                trailing()
            }
        }
        content()
    }
}

@Composable
private fun PacketRateCard(uiState: PadUiState) {
    val accent = if (uiState.loopbackEnabled) TurboCyan else ElectricLime
    DiagCard(
        title = stringResource(R.string.diag_packet_rate),
        trailing = {
            Text(
                text = "TX TOTAL ${uiState.totalPacketsSent}",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkMuted
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "%.0f".format(uiState.actualPacketRateHz),
                        style = MaterialTheme.typography.displaySmall,
                        color = accent,
                        modifier = Modifier.testTag("diag_hz_value")
                    )
                    Text(
                        text = "Hz",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChalkMuted,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Text(
                    text = "Target ${uiState.targetHz} Hz",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkSubtle
                )
            }

            // Live sparkline graph
            PacketRateSparkline(
                samples = uiState.packetRateHistory,
                targetHz = uiState.targetHz.toFloat(),
                accent = accent,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PitchObsidian)
                    .border(1.dp, PitchBorder, RoundedCornerShape(10.dp))
                    .padding(6.dp)
            )
        }
    }
}

@Composable
private fun PacketRateSparkline(
    samples: List<Float>,
    targetHz: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (samples.isEmpty()) return@Canvas
        val maxVal = (targetHz * 1.15f).coerceAtLeast(samples.maxOrNull() ?: 60f).coerceAtLeast(30f)
        val w = size.width
        val h = size.height
        val step = if (samples.size > 1) w / (samples.size - 1) else w

        // Target reference line
        val targetY = h - (targetHz / maxVal) * h
        drawLine(
            color = Color.White.copy(alpha = 0.12f),
            start = Offset(0f, targetY),
            end = Offset(w, targetY),
            strokeWidth = 1.dp.toPx()
        )

        val linePath = Path()
        val fillPath = Path()
        samples.forEachIndexed { idx, value ->
            val x = idx * step
            val y = h - (value.coerceIn(0f, maxVal) / maxVal) * h
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((samples.size - 1) * step, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FrameInspectorCard(uiState: PadUiState) {
    val bytes = uiState.lastFrameBytes
    val byteLabels = listOf("SYNC", "AXIS X", "AXIS Y", "BTN HI", "BTN LO", "SLOT")
    val decoded = uiState.decodedPreview
    val activeBtns = PadButton.activeButtonsFromMask(decoded.buttonsMask)

    DiagCard(
        title = stringResource(R.string.diag_last_frame),
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = ElectricLime,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "6 BYTES",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricLime
                )
            }
        }
    ) {
        // Prominent monolithic hex string
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(PitchObsidian)
                .border(1.dp, ElectricLime.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = uiState.lastFrameHex,
                style = MaterialTheme.typography.titleLarge,
                color = ElectricLime,
                modifier = Modifier.testTag("diag_last_hex_frame")
            )
        }

        // Byte-by-byte labeled pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            byteLabels.forEachIndexed { idx, label ->
                val hex = if (idx < bytes.size) PadPacketEncoder.formatByteHex(bytes[idx]) else "00"
                val highlight = idx == 0 || ((idx == 3 || idx == 4) && hex != "00")
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (highlight) PitchCardElevated else PitchObsidian)
                        .border(
                            1.dp,
                            if (idx == 0) ActionThrough.copy(alpha = 0.55f) else PitchBorder,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = hex,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (idx == 0) ActionThrough else FloodlightWhite
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkSubtle,
                        maxLines = 1
                    )
                }
            }
        }

        // Decoded round-trip state summary
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MiniValueTag("X ${"%+.2f".format(decoded.stickX)}", ElectricLime)
            MiniValueTag("Y ${"%+.2f".format(decoded.stickY)}", TurboCyan)
            MiniValueTag("SLOT ${decoded.playerSlot.label}", FloodlightWhite)
            if (activeBtns.isEmpty()) {
                MiniValueTag("BTNS NONE", ChalkSubtle)
            } else {
                activeBtns.forEach { btn ->
                    MiniValueTag(btn.shortLabel, ActionThrough)
                }
            }
        }
    }
}

@Composable
private fun MiniValueTag(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun TxLogCard(uiState: PadUiState, onClearLog: () -> Unit) {
    DiagCard(
        title = stringResource(R.string.diag_tx_log),
        trailing = {
            if (uiState.txLog.isNotEmpty()) {
                IconButton(
                    onClick = onClearLog,
                    modifier = Modifier.testTag("diag_clear_log_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Clear TX log",
                        tint = ChalkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    ) {
        if (uiState.txLog.isEmpty()) {
            Text(
                text = "Move the stick or press any action button to capture live 6-byte frames.",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkSubtle
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PitchObsidian)
                    .border(1.dp, PitchBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                uiState.txLog.take(8).forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "#${entry.sequence.toString().padStart(3, '0')}  ${entry.hexFrame}",
                            style = MaterialTheme.typography.labelMedium,
                            color = FloodlightWhite
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = entry.slot.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.slot.slotByte.toInt() == 1) ElectricLime else TurboCyan
                            )
                            if (entry.loopbackVerified) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Loopback verified",
                                    tint = ElectricLime,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoopbackModeCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) TurboCyan.copy(alpha = 0.12f) else PitchCard)
            .border(
                1.dp,
                if (enabled) TurboCyan.copy(alpha = 0.65f) else PitchBorder,
                RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (enabled) TurboCyan else PitchObsidian)
                    .border(1.dp, if (enabled) TurboCyan else PitchBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Loop,
                    contentDescription = null,
                    tint = if (enabled) PitchObsidian else TurboCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.diag_loopback_mode),
                    style = MaterialTheme.typography.titleSmall,
                    color = FloodlightWhite
                )
                Text(
                    text = stringResource(R.string.diag_loopback_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkMuted
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PitchObsidian,
                checkedTrackColor = TurboCyan
            ),
            modifier = Modifier.testTag("diag_loopback_switch")
        )
    }
}

@Composable
private fun TransportSelectorCard(
    uiState: PadUiState,
    onSelectTransport: (TransportMode) -> Unit,
    onSetRfcommRole: (RfcommRole) -> Unit,
    onStartRfcommServer: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    val active = uiState.transport
    DiagCard(title = stringResource(R.string.diag_transport)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TransportMode.entries.forEach { mode ->
                val selected = active.mode == mode
                val color = if (mode == TransportMode.LOOPBACK) TurboCyan else ElectricLime
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) color.copy(alpha = 0.16f) else PitchObsidian)
                        .border(
                            1.dp,
                            if (selected) color else PitchBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable(role = Role.RadioButton) { onSelectTransport(mode) }
                        .testTag("transport_mode_${mode.name.lowercase()}")
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) color else ChalkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Status note + OEM unsupported fallback helper
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(PitchObsidian)
                .border(1.dp, PitchBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (active.status == ConnectionStatus.UNSUPPORTED) {
                    Icons.Rounded.WarningAmber
                } else {
                    Icons.Rounded.Bluetooth
                },
                contentDescription = null,
                tint = when (active.status) {
                    ConnectionStatus.CONNECTED -> ElectricLime
                    ConnectionStatus.UNSUPPORTED -> ActionShoot
                    else -> ChalkMuted
                },
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = active.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = FloodlightWhite
                )
                if (active.mode == TransportMode.RFCOMM_BRIDGE) {
                    Text(
                        text = "UUID ${RfcommBridgeTransport.PITCHPAD_RFCOMM_UUID}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // If HID is unsupported, offer 1-tap jump to RFCOMM fallback
        if (active.mode == TransportMode.HID_DEVICE && active.status == ConnectionStatus.UNSUPPORTED) {
            OutlinedButton(
                onClick = { onSelectTransport(TransportMode.RFCOMM_BRIDGE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fallback_rfcomm_button")
            ) {
                Text(
                    text = "Switch to RFCOMM Bridge Fallback",
                    style = MaterialTheme.typography.labelLarge,
                    color = TurboCyan
                )
            }
        }

        // RFCOMM Client / Server role selector
        if (active.mode == TransportMode.RFCOMM_BRIDGE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RfcommRole.entries.forEach { role ->
                    val sel = active.rfcommRole == role
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) TurboCyan.copy(alpha = 0.16f) else PitchObsidian)
                            .border(1.dp, if (sel) TurboCyan else PitchBorder, RoundedCornerShape(8.dp))
                            .clickable(role = Role.RadioButton) { onSetRfcommRole(role) }
                            .testTag("rfcomm_role_${role.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = role.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (sel) TurboCyan else ChalkMuted
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (active.status == ConnectionStatus.CONNECTED) {
                Button(
                    onClick = onDisconnect,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ActionShoot,
                        contentColor = FloodlightWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("transport_disconnect_button")
                ) {
                    Text(stringResource(R.string.diag_disconnect), style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Button(
                    onClick = {
                        if (active.mode == TransportMode.RFCOMM_BRIDGE && active.rfcommRole == RfcommRole.SERVER) {
                            onStartRfcommServer()
                        } else {
                            onConnect()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricLime,
                        contentColor = PitchObsidian
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("transport_connect_button")
                ) {
                    val label = if (active.mode == TransportMode.RFCOMM_BRIDGE && active.rfcommRole == RfcommRole.SERVER) {
                        stringResource(R.string.diag_listen_server)
                    } else {
                        stringResource(R.string.diag_connect)
                    }
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun PairedDevicesCard(
    devices: List<PairedDeviceInfo>,
    selectedAddress: String?,
    connectedAddress: String?,
    hasPermissions: Boolean,
    onRefresh: () -> Unit,
    onConnectDevice: (String) -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    DiagCard(
        title = stringResource(R.string.diag_paired_devices),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("diag_refresh_devices_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.diag_refresh_devices),
                        tint = ElectricLime,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onOpenBluetoothSettings,
                    modifier = Modifier.testTag("diag_bt_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.diag_open_bt_settings),
                        tint = ChalkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    ) {
        if (!hasPermissions) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Grant Bluetooth permissions to list paired football hosts and receivers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkMuted
                )
                OutlinedButton(
                    onClick = onRequestPermissions,
                    modifier = Modifier.testTag("diag_grant_bt_button")
                ) {
                    Text(
                        text = stringResource(R.string.perm_dialog_allow),
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricLime
                    )
                }
            }
        } else if (devices.isEmpty()) {
            Text(
                text = stringResource(R.string.diag_no_paired_devices),
                style = MaterialTheme.typography.bodySmall,
                color = ChalkMuted
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                devices.forEach { device ->
                    val isConnected = device.address == connectedAddress
                    val isSelected = device.address == selectedAddress
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isConnected) ElectricLime.copy(alpha = 0.14f) else PitchObsidian)
                            .border(
                                1.dp,
                                when {
                                    isConnected -> ElectricLime
                                    isSelected -> TurboCyan
                                    else -> PitchBorder
                                },
                                RoundedCornerShape(10.dp)
                            )
                            .clickable(role = Role.Button) { onConnectDevice(device.address) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isConnected) {
                                    Icons.Rounded.BluetoothConnected
                                } else {
                                    Icons.Rounded.Bluetooth
                                },
                                contentDescription = null,
                                tint = if (isConnected) ElectricLime else ChalkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = FloodlightWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = device.address,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChalkSubtle
                                )
                            }
                        }
                        TextButton(onClick = { onConnectDevice(device.address) }) {
                            Text(
                                text = if (isConnected) "Active" else "Connect",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isConnected) ElectricLime else TurboCyan
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetAndTuningCard(
    uiState: PadUiState,
    onSelectPreset: (ControllerPreset) -> Unit,
    onDeadzoneChanged: (Float) -> Unit,
    onTargetHzChanged: (Int) -> Unit,
    onToggleHaptics: () -> Unit
) {
    DiagCard(title = stringResource(R.string.diag_preset_title)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ControllerPreset.entries.forEach { preset ->
                    val selected = uiState.preset == preset
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) ElectricLime.copy(alpha = 0.16f) else PitchObsidian)
                            .border(1.dp, if (selected) ElectricLime else PitchBorder, RoundedCornerShape(10.dp))
                            .clickable(role = Role.RadioButton) { onSelectPreset(preset) }
                            .testTag("diag_preset_${preset.id}")
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.shortTitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) ElectricLime else ChalkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Text(
                text = uiState.preset.description,
                style = MaterialTheme.typography.bodySmall,
                color = ChalkMuted
            )
        }

        // Deadzone slider
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.diag_deadzone),
                    style = MaterialTheme.typography.labelLarge,
                    color = FloodlightWhite
                )
                Text(
                    text = "${(uiState.deadzone * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricLime
                )
            }
            Slider(
                value = uiState.deadzone,
                onValueChange = onDeadzoneChanged,
                valueRange = 0f..0.30f,
                colors = SliderDefaults.colors(
                    thumbColor = ElectricLime,
                    activeTrackColor = ElectricLime,
                    inactiveTrackColor = PitchBorder
                ),
                modifier = Modifier.testTag("diag_deadzone_slider")
            )
        }

        // Target TX rate chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.diag_tx_rate),
                style = MaterialTheme.typography.labelLarge,
                color = FloodlightWhite
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(30, 60, 100).forEach { hz ->
                    val sel = uiState.targetHz == hz
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) ElectricLime else PitchObsidian)
                            .border(1.dp, if (sel) ElectricLime else PitchBorder, RoundedCornerShape(8.dp))
                            .clickable(role = Role.RadioButton) { onTargetHzChanged(hz) }
                            .testTag("diag_hz_$hz")
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${hz}Hz",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (sel) PitchObsidian else ChalkMuted
                        )
                    }
                }
            }
        }

        // Haptics switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.label_haptics),
                style = MaterialTheme.typography.labelLarge,
                color = FloodlightWhite
            )
            Switch(
                checked = uiState.hapticsEnabled,
                onCheckedChange = { onToggleHaptics() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PitchObsidian,
                    checkedTrackColor = ElectricLime
                ),
                modifier = Modifier.testTag("diag_haptics_switch")
            )
        }
    }
}
