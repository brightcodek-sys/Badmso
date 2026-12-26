package com.example.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.haptics.HapticEngine
import com.example.model.AppScreen
import com.example.model.ConnectionStatus
import com.example.model.ControllerPreset
import com.example.model.PadButton
import com.example.model.PadState
import com.example.model.PadUiState
import com.example.model.PermissionUiState
import com.example.model.PlayerSlot
import com.example.model.RfcommRole
import com.example.model.TransportMode
import com.example.model.TxLogEntry
import com.example.permissions.BluetoothPermissionHelper
import com.example.protocol.PadPacketEncoder
import com.example.transport.BluetoothControllerTransport
import com.example.transport.BluetoothHidDeviceTransport
import com.example.transport.LoopbackTransport
import com.example.transport.RfcommBridgeTransport
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Coordinates PitchPad BT controller inputs, 6-byte binary packet encoding,
 * Bluetooth transport lifecycle (HID Device / RFCOMM Bridge / Loopback),
 * live packet-rate (Hz) telemetry, haptic ticks, and permission UI state.
 */
class PitchPadViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val haptics = HapticEngine(appContext)

    private val hidTransport = BluetoothHidDeviceTransport(appContext)
    private val rfcommTransport = RfcommBridgeTransport(appContext)
    private val loopbackTransport = LoopbackTransport(
        onLoopbackDecoded = { decoded ->
            _uiState.update { current ->
                current.copy(decodedPreview = decoded)
            }
        }
    )

    private var activeTransport: BluetoothControllerTransport = hidTransport
    private var transportObserverJob: Job? = null
    private var transmitJob: Job? = null

    private val _uiState = MutableStateFlow(PadUiState())
    val uiState: StateFlow<PadUiState> = _uiState.asStateFlow()

    // Rolling packet timestamps (monotonic millis) for accurate live Hz calculation
    private val sentTimestampsMs = ArrayDeque<Long>(160)
    private var txSequence = 0L
    private var lastReportedHzTick = 0L
    private var lastLoggedFrameHex = ""
    private var lastLogTimeMs = 0L

    init {
        refreshPermissionStatus(showRationaleIfMissing = false)
        observeTransport(activeTransport)
        startTransmitLoop()
    }

    private fun observeTransport(transport: BluetoothControllerTransport) {
        transportObserverJob?.cancel()
        transportObserverJob = viewModelScope.launch {
            transport.snapshot.collect { snapshot ->
                _uiState.update { it.copy(transport = snapshot) }
            }
        }
    }

    private fun startTransmitLoop() {
        transmitJob?.cancel()
        transmitJob = viewModelScope.launch {
            while (isActive) {
                val state = _uiState.value
                val hz = state.targetHz.coerceIn(15, 120)
                val intervalMs = (1000L / hz).coerceAtLeast(8L)
                val now = SystemClock.elapsedRealtime()

                val frame = PadPacketEncoder.encode(state.padState)
                val hex = PadPacketEncoder.toHexString(frame)
                val decoded = PadPacketEncoder.decode(frame) ?: state.padState

                val shouldDispatchOverTransport =
                    state.transport.status == ConnectionStatus.CONNECTED
                val dispatched = if (shouldDispatchOverTransport) {
                    activeTransport.send(frame)
                } else {
                    false
                }

                // Count packet rate for live transmissions OR local loopback ticks
                if (dispatched || state.loopbackEnabled) {
                    sentTimestampsMs.addLast(now)
                }
                while (sentTimestampsMs.isNotEmpty() && now - sentTimestampsMs.first() > 1000L) {
                    sentTimestampsMs.removeFirst()
                }

                val shouldUpdateTelemetryUi = (now - lastReportedHzTick) >= 120L || hex != lastLoggedFrameHex
                if (shouldUpdateTelemetryUi) {
                    val liveHz = sentTimestampsMs.size.toFloat()
                    val shouldPushHistory = (now - lastReportedHzTick) >= 180L
                    val nextHistory = if (shouldPushHistory) {
                        lastReportedHzTick = now
                        (state.packetRateHistory.drop(1) + liveHz)
                    } else {
                        state.packetRateHistory
                    }

                    val isNewLog = (hex != lastLoggedFrameHex) ||
                        (dispatched && now - lastLogTimeMs >= 900L)
                    var nextLog = state.txLog
                    var nextTotal = state.totalPacketsSent

                    if (dispatched) {
                        nextTotal += 1
                    }
                    if (isNewLog) {
                        lastLoggedFrameHex = hex
                        lastLogTimeMs = now
                        txSequence += 1
                        val entry = TxLogEntry(
                            sequence = txSequence,
                            timestampMs = System.currentTimeMillis(),
                            hexFrame = hex,
                            transportLabel = state.transport.mode.label,
                            stickX = state.padState.stickX,
                            stickY = state.padState.stickY,
                            buttonsMask = state.padState.buttonsMask,
                            slot = state.padState.playerSlot,
                            loopbackVerified = state.loopbackEnabled && decoded.buttonsMask == state.padState.buttonsMask
                        )
                        nextLog = (listOf(entry) + state.txLog).take(MAX_TX_LOG)
                    }

                    _uiState.update { current ->
                        current.copy(
                            lastFrameBytes = frame,
                            lastFrameHex = hex,
                            decodedPreview = if (state.loopbackEnabled) current.decodedPreview else decoded,
                            actualPacketRateHz = liveHz,
                            packetRateHistory = nextHistory,
                            totalPacketsSent = nextTotal,
                            txLog = nextLog
                        )
                    }
                }

                delay(intervalMs)
            }
        }
    }

    // ---- Navigation ----

    fun openDiagnostics() {
        refreshPairedDevices()
        _uiState.update { it.copy(currentScreen = AppScreen.DIAGNOSTICS) }
    }

    fun closeDiagnostics() {
        _uiState.update { it.copy(currentScreen = AppScreen.CONTROLLER) }
    }

    // ---- Inputs ----

    fun onThumbstickChanged(rawX: Float, rawY: Float) {
        val deadzone = _uiState.value.deadzone
        val (normX, normY) = PadPacketEncoder.applyRadialDeadzone(rawX, rawY, deadzone)
        _uiState.update { current ->
            val nextPad = current.padState.copy(stickX = normX, stickY = normY)
            val frame = PadPacketEncoder.encode(nextPad)
            current.copy(
                rawStickX = rawX.coerceIn(-1f, 1f),
                rawStickY = rawY.coerceIn(-1f, 1f),
                padState = nextPad,
                lastFrameBytes = frame,
                lastFrameHex = PadPacketEncoder.toHexString(frame)
            )
        }
    }

    fun onButtonChanged(button: PadButton, pressed: Boolean) {
        val current = _uiState.value
        val isSprintToggle = button == PadButton.SPRINT && current.preset.sprintToggleMode

        if (isSprintToggle) {
            if (pressed) {
                val nextLatched = !current.sprintLatched
                if (current.hapticsEnabled) {
                    if (nextLatched) haptics.onPress() else haptics.onRelease()
                }
                _uiState.update { state ->
                    val nextPad = state.padState.withButton(PadButton.SPRINT, nextLatched)
                    val frame = PadPacketEncoder.encode(nextPad)
                    state.copy(
                        sprintLatched = nextLatched,
                        padState = nextPad,
                        lastFrameBytes = frame,
                        lastFrameHex = PadPacketEncoder.toHexString(frame)
                    )
                }
            }
            return
        }

        val alreadyPressed = current.padState.isPressed(button)
        if (alreadyPressed == pressed) return

        if (current.hapticsEnabled) {
            if (pressed) haptics.onPress() else haptics.onRelease()
        }

        _uiState.update { state ->
            val nextPad = state.padState.withButton(button, pressed)
            val frame = PadPacketEncoder.encode(nextPad)
            state.copy(
                padState = nextPad,
                lastFrameBytes = frame,
                lastFrameHex = PadPacketEncoder.toHexString(frame)
            )
        }
    }

    fun selectPlayerSlot(slot: PlayerSlot) {
        if (_uiState.value.padState.playerSlot == slot) return
        if (_uiState.value.hapticsEnabled) {
            haptics.onSlotSwitch()
        }
        _uiState.update { state ->
            val nextPad = state.padState.copy(playerSlot = slot)
            val frame = PadPacketEncoder.encode(nextPad)
            state.copy(
                padState = nextPad,
                lastFrameBytes = frame,
                lastFrameHex = PadPacketEncoder.toHexString(frame)
            )
        }
    }

    // ---- Presets & Tuning ----

    fun applyPreset(preset: ControllerPreset) {
        if (_uiState.value.hapticsEnabled) haptics.onSlotSwitch()
        _uiState.update { current ->
            val clearedSprintPad = if (!preset.sprintToggleMode && current.sprintLatched) {
                current.padState.withButton(PadButton.SPRINT, false)
            } else {
                current.padState
            }
            val (nx, ny) = PadPacketEncoder.applyRadialDeadzone(
                current.rawStickX,
                current.rawStickY,
                preset.defaultDeadzone
            )
            val nextPad = clearedSprintPad.copy(stickX = nx, stickY = ny)
            val frame = PadPacketEncoder.encode(nextPad)
            current.copy(
                preset = preset,
                deadzone = preset.defaultDeadzone,
                targetHz = preset.targetHz,
                sprintLatched = if (preset.sprintToggleMode) current.sprintLatched else false,
                padState = nextPad,
                lastFrameBytes = frame,
                lastFrameHex = PadPacketEncoder.toHexString(frame)
            )
        }
    }

    fun setDeadzone(deadzone: Float) {
        val clamped = deadzone.coerceIn(0f, 0.30f)
        _uiState.update { current ->
            val (nx, ny) = PadPacketEncoder.applyRadialDeadzone(
                current.rawStickX,
                current.rawStickY,
                clamped
            )
            val nextPad = current.padState.copy(stickX = nx, stickY = ny)
            current.copy(deadzone = clamped, padState = nextPad)
        }
    }

    fun setTargetHz(hz: Int) {
        _uiState.update { it.copy(targetHz = hz.coerceIn(30, 100)) }
    }

    fun toggleHaptics() {
        val next = !_uiState.value.hapticsEnabled
        _uiState.update { it.copy(hapticsEnabled = next) }
        if (next) haptics.onPress()
    }

    // ---- Transport & Loopback ----

    fun setLoopbackMode(enabled: Boolean) {
        if (_uiState.value.loopbackEnabled == enabled) return
        sentTimestampsMs.clear()
        if (enabled) {
            switchTransportInternal(TransportMode.LOOPBACK)
            loopbackTransport.connect()
            _uiState.update {
                it.copy(
                    loopbackEnabled = true,
                    permissions = it.permissions.copy(
                        showRationaleDialog = false,
                        showDeniedSettingsDialog = false
                    )
                )
            }
        } else {
            loopbackTransport.disconnect()
            switchTransportInternal(TransportMode.HID_DEVICE)
            _uiState.update { it.copy(loopbackEnabled = false) }
        }
    }

    fun selectTransportMode(mode: TransportMode) {
        sentTimestampsMs.clear()
        switchTransportInternal(mode)
        if (mode == TransportMode.LOOPBACK) {
            loopbackTransport.connect()
            _uiState.update { it.copy(loopbackEnabled = true) }
        } else {
            _uiState.update { it.copy(loopbackEnabled = false) }
            refreshPairedDevices()
        }
    }

    private fun switchTransportInternal(mode: TransportMode) {
        val nextTransport: BluetoothControllerTransport = when (mode) {
            TransportMode.HID_DEVICE -> hidTransport
            TransportMode.RFCOMM_BRIDGE -> rfcommTransport
            TransportMode.LOOPBACK -> loopbackTransport
        }
        if (activeTransport !== nextTransport) {
            activeTransport.disconnect()
            activeTransport = nextTransport
            observeTransport(nextTransport)
        }
    }

    fun setRfcommRole(role: RfcommRole) {
        rfcommTransport.setRole(role)
    }

    fun startRfcommServer() {
        if (!_uiState.value.permissions.hasBluetoothPermissions) {
            requestRationaleDialog()
            return
        }
        selectTransportMode(TransportMode.RFCOMM_BRIDGE)
        rfcommTransport.startServerListen()
    }

    fun selectDevice(address: String) {
        _uiState.update { it.copy(selectedDeviceAddress = address) }
    }

    fun connectSelectedDevice() {
        val state = _uiState.value
        if (state.loopbackEnabled || state.transport.mode == TransportMode.LOOPBACK) {
            loopbackTransport.connect()
            return
        }
        if (!state.permissions.hasBluetoothPermissions) {
            requestRationaleDialog()
            return
        }
        activeTransport.connect(state.selectedDeviceAddress)
    }

    fun connectToDevice(address: String) {
        selectDevice(address)
        val state = _uiState.value
        if (!state.permissions.hasBluetoothPermissions && state.transport.mode != TransportMode.LOOPBACK) {
            requestRationaleDialog()
            return
        }
        if (state.transport.mode == TransportMode.LOOPBACK) {
            loopbackTransport.connect()
        } else {
            activeTransport.connect(address)
        }
    }

    fun disconnectTransport() {
        activeTransport.disconnect()
        if (_uiState.value.loopbackEnabled) {
            _uiState.update { it.copy(loopbackEnabled = false) }
        }
    }

    fun refreshPairedDevices() {
        val devices = if (activeTransport.mode == TransportMode.LOOPBACK) {
            hidTransport.getPairedDevices()
        } else {
            activeTransport.getPairedDevices()
        }
        _uiState.update { current ->
            val keepSelected = current.selectedDeviceAddress?.takeIf { sel ->
                devices.any { it.address == sel }
            } ?: devices.firstOrNull()?.address
            current.copy(
                pairedDevices = devices,
                selectedDeviceAddress = keepSelected
            )
        }
    }

    fun clearTxLog() {
        _uiState.update { it.copy(txLog = emptyList(), totalPacketsSent = 0L) }
    }

    // ---- Permissions ----

    fun refreshPermissionStatus(showRationaleIfMissing: Boolean = false) {
        val missing = BluetoothPermissionHelper.missingPermissions(appContext)
        val hasAll = missing.isEmpty()
        _uiState.update { current ->
            current.copy(
                permissions = current.permissions.copy(
                    hasBluetoothPermissions = hasAll,
                    missingPermissions = missing,
                    showRationaleDialog = if (hasAll) false else showRationaleIfMissing || current.permissions.showRationaleDialog,
                    showDeniedSettingsDialog = if (hasAll) false else current.permissions.showDeniedSettingsDialog
                )
            )
        }
        if (hasAll) {
            refreshPairedDevices()
        }
    }

    fun requestRationaleDialog() {
        val missing = BluetoothPermissionHelper.missingPermissions(appContext)
        if (missing.isEmpty()) {
            refreshPermissionStatus(showRationaleIfMissing = false)
            return
        }
        _uiState.update { current ->
            current.copy(
                permissions = current.permissions.copy(
                    hasBluetoothPermissions = false,
                    missingPermissions = missing,
                    showRationaleDialog = true
                )
            )
        }
    }

    fun dismissRationaleDialog() {
        _uiState.update { current ->
            current.copy(permissions = current.permissions.copy(showRationaleDialog = false))
        }
    }

    fun onPermissionResults(results: Map<String, Boolean>, shouldShowAnyRationale: Boolean) {
        val missing = BluetoothPermissionHelper.missingPermissions(appContext)
        val allGranted = missing.isEmpty() && results.values.all { it }
        if (allGranted) {
            _uiState.update { current ->
                current.copy(
                    permissions = PermissionUiState(
                        hasBluetoothPermissions = true,
                        showRationaleDialog = false,
                        showDeniedSettingsDialog = false,
                        permanentlyDenied = false,
                        missingPermissions = emptyList()
                    )
                )
            }
            refreshPairedDevices()
        } else {
            _uiState.update { current ->
                current.copy(
                    permissions = PermissionUiState(
                        hasBluetoothPermissions = false,
                        showRationaleDialog = false,
                        showDeniedSettingsDialog = true,
                        permanentlyDenied = !shouldShowAnyRationale,
                        missingPermissions = missing
                    )
                )
            }
        }
    }

    fun dismissDeniedDialog() {
        _uiState.update { current ->
            current.copy(permissions = current.permissions.copy(showDeniedSettingsDialog = false))
        }
    }

    override fun onCleared() {
        super.onCleared()
        transmitJob?.cancel()
        transportObserverJob?.cancel()
        hidTransport.release()
        rfcommTransport.release()
        loopbackTransport.release()
    }

    companion object {
        private const val MAX_TX_LOG = 24
    }
}
