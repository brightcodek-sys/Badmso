package com.example.transport

import com.example.model.ConnectionStatus
import com.example.model.PadState
import com.example.model.PairedDeviceInfo
import com.example.model.TransportMode
import com.example.model.TransportSnapshot
import com.example.protocol.PadPacketEncoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hardware-free local loopback transport that echoes every 6-byte binary frame back through
 * [PadPacketEncoder.decode] so input handling, packet rates, and hex framing can be verified
 * without Bluetooth peripherals.
 */
class LoopbackTransport(
    private val onLoopbackDecoded: (PadState) -> Unit
) : BluetoothControllerTransport {

    override val mode: TransportMode = TransportMode.LOOPBACK

    private val _snapshot = MutableStateFlow(
        TransportSnapshot(
            status = ConnectionStatus.DISCONNECTED,
            mode = TransportMode.LOOPBACK,
            statusMessage = "Loopback idle",
            hidSupported = true
        )
    )
    override val snapshot: StateFlow<TransportSnapshot> = _snapshot.asStateFlow()

    override fun getPairedDevices(): List<PairedDeviceInfo> = emptyList()

    override fun connect(targetAddress: String?) {
        _snapshot.value = TransportSnapshot(
            status = ConnectionStatus.CONNECTED,
            mode = TransportMode.LOOPBACK,
            statusMessage = "Local loopback echo active",
            connectedDeviceName = "PitchPad Loopback",
            connectedDeviceAddress = "00:00:00:00:00:00",
            hidSupported = true
        )
    }

    override fun disconnect() {
        _snapshot.value = _snapshot.value.copy(
            status = ConnectionStatus.DISCONNECTED,
            statusMessage = "Loopback paused",
            connectedDeviceName = null,
            connectedDeviceAddress = null
        )
    }

    override fun send(frame: ByteArray): Boolean {
        if (_snapshot.value.status != ConnectionStatus.CONNECTED) return false
        val decoded = PadPacketEncoder.decode(frame) ?: return false
        onLoopbackDecoded(decoded)
        return true
    }

    override fun release() {
        disconnect()
    }
}
