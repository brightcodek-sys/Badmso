package com.example.transport

import com.example.model.PairedDeviceInfo
import com.example.model.TransportMode
import com.example.model.TransportSnapshot
import kotlinx.coroutines.flow.StateFlow

/**
 * Abstraction over Bluetooth controller output transports (HID Device, RFCOMM Classic Bridge,
 * and Local Loopback test mode).
 */
interface BluetoothControllerTransport {
    val mode: TransportMode
    val snapshot: StateFlow<TransportSnapshot>

    /**
     * Queries paired devices accessible under the current Bluetooth permissions.
     */
    fun getPairedDevices(): List<PairedDeviceInfo>

    /**
     * Starts connection to [targetAddress] (if applicable) or prepares the transport profile.
     */
    fun connect(targetAddress: String? = null)

    /**
     * Disconnects any active session and cancels pending attempts.
     */
    fun disconnect()

    /**
     * Sends a 6-byte PitchPad binary frame. Returns true if dispatched successfully.
     */
    fun send(frame: ByteArray): Boolean

    /**
     * Releases any system proxies, sockets, or executors owned by this transport.
     */
    fun release()
}
