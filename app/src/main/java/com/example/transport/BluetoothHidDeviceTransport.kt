package com.example.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.example.model.ConnectionStatus
import com.example.model.PairedDeviceInfo
import com.example.model.TransportMode
import com.example.model.TransportSnapshot
import com.example.permissions.BluetoothPermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

/**
 * Bluetooth HID Device profile transport (Android 9+ / API 28+).
 *
 * Attempts to obtain the [BluetoothProfile.HID_DEVICE] proxy and register PitchPad BT
 * as a Bluetooth gamepad peripheral. On older API levels or OEM devices that omit the
 * HID Device peripheral service, transitions gracefully to [ConnectionStatus.UNSUPPORTED]
 * so the UI can direct users to the RFCOMM Bridge fallback or Loopback mode.
 */
class BluetoothHidDeviceTransport(
    private val context: Context
) : BluetoothControllerTransport {

    override val mode: TransportMode = TransportMode.HID_DEVICE

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val executor = Executors.newSingleThreadExecutor()

    private val _snapshot = MutableStateFlow(
        TransportSnapshot(
            status = initialStatus(),
            mode = TransportMode.HID_DEVICE,
            statusMessage = initialMessage(),
            hidSupported = isPlatformCapable()
        )
    )
    override val snapshot: StateFlow<TransportSnapshot> = _snapshot.asStateFlow()

    private var hidProxy: BluetoothHidDevice? = null
    private var hostDevice: BluetoothDevice? = null
    private var pendingTargetAddress: String? = null
    private var appRegistered: Boolean = false

    private fun isPlatformCapable(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && adapter != null
    }

    private fun initialStatus(): ConnectionStatus {
        return if (isPlatformCapable()) ConnectionStatus.DISCONNECTED else ConnectionStatus.UNSUPPORTED
    }

    private fun initialMessage(): String {
        return when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.P ->
                "HID Device requires Android 9+ — use RFCOMM Bridge"
            adapter == null ->
                "Bluetooth radio unavailable — use Loopback mode"
            else ->
                "HID Gamepad ready (pair target host first)"
        }
    }

    @SuppressLint("MissingPermission")
    override fun getPairedDevices(): List<PairedDeviceInfo> {
        val btAdapter = adapter ?: return emptyList()
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) return emptyList()
        return try {
            btAdapter.bondedDevices.orEmpty().map { device ->
                val safeName = try {
                    device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device"
                } catch (_: SecurityException) {
                    "Bluetooth Device"
                }
                PairedDeviceInfo(
                    name = safeName,
                    address = device.address,
                    bondStateLabel = "Paired"
                )
            }.sortedBy { it.name.lowercase() }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    override fun connect(targetAddress: String?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            markUnsupported("HID Device profile requires Android 9 (API 28) or newer.")
            return
        }
        val btAdapter = adapter
        if (btAdapter == null) {
            markUnsupported("No Bluetooth adapter found on this device.")
            return
        }
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "Bluetooth permission required",
                lastError = "Grant Nearby Devices permission to register HID profile."
            )
            return
        }
        if (!btAdapter.isEnabled) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "Bluetooth is turned off",
                lastError = "Enable Bluetooth in system settings."
            )
            return
        }

        pendingTargetAddress = targetAddress
        _snapshot.value = _snapshot.value.copy(
            status = ConnectionStatus.CONNECTING,
            statusMessage = "Initializing HID Device profile...",
            lastError = null
        )

        connectHidApi28(btAdapter)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun connectHidApi28(btAdapter: BluetoothAdapter) {
        val existingProxy = hidProxy
        if (existingProxy != null && appRegistered) {
            attemptHostConnect(existingProxy, pendingTargetAddress)
            return
        }

        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
                if (profile != BluetoothProfile.HID_DEVICE) return
                val hid = proxy as? BluetoothHidDevice
                if (hid == null) {
                    markUnsupported("OEM firmware omitted Bluetooth HID Device service.")
                    return
                }
                hidProxy = hid
                registerHidApp(hid)
            }

            override fun onServiceDisconnected(profile: Int) {
                if (profile == BluetoothProfile.HID_DEVICE) {
                    hidProxy = null
                    hostDevice = null
                    appRegistered = false
                    _snapshot.value = _snapshot.value.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        statusMessage = "HID service disconnected",
                        connectedDeviceName = null,
                        connectedDeviceAddress = null
                    )
                }
            }
        }

        val proxyRequested = try {
            btAdapter.getProfileProxy(context, listener, BluetoothProfile.HID_DEVICE)
        } catch (_: SecurityException) {
            markUnsupported("Permission denied while opening HID Device proxy.")
            return
        } catch (_: UnsupportedOperationException) {
            markUnsupported("OEM build does not support Bluetooth HID Device role.")
            return
        } catch (_: Throwable) {
            markUnsupported("HID Device proxy unavailable on this firmware.")
            return
        }

        if (!proxyRequested) {
            markUnsupported("HID Device profile unsupported by this device — switch to RFCOMM Bridge.")
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun registerHidApp(hid: BluetoothHidDevice) {
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "PitchPad BT",
            "Local Football Game Controller",
            "PitchPad",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            PITCHPAD_HID_DESCRIPTOR
        )

        val callback = object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                appRegistered = registered
                if (registered) {
                    _snapshot.value = _snapshot.value.copy(
                        hidSupported = true,
                        status = ConnectionStatus.CONNECTING,
                        statusMessage = if (pendingTargetAddress != null) {
                            "HID registered — connecting to host..."
                        } else {
                            "HID registered — waiting for host"
                        }
                    )
                    attemptHostConnect(hid, pendingTargetAddress)
                } else {
                    hostDevice = null
                    _snapshot.value = _snapshot.value.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        statusMessage = "HID profile unregistered",
                        connectedDeviceName = null,
                        connectedDeviceAddress = null
                    )
                }
            }

            override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
                val safeName = try {
                    device?.name?.takeIf { it.isNotBlank() } ?: "HID Host"
                } catch (_: SecurityException) {
                    "HID Host"
                }
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        hostDevice = device
                        _snapshot.value = _snapshot.value.copy(
                            status = ConnectionStatus.CONNECTED,
                            statusMessage = "HID connected to $safeName",
                            connectedDeviceName = safeName,
                            connectedDeviceAddress = device?.address,
                            lastError = null
                        )
                    }
                    BluetoothProfile.STATE_CONNECTING -> {
                        _snapshot.value = _snapshot.value.copy(
                            status = ConnectionStatus.CONNECTING,
                            statusMessage = "Connecting to $safeName..."
                        )
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        if (hostDevice?.address == device?.address) {
                            hostDevice = null
                        }
                        _snapshot.value = _snapshot.value.copy(
                            status = ConnectionStatus.DISCONNECTED,
                            statusMessage = "HID disconnected",
                            connectedDeviceName = null,
                            connectedDeviceAddress = null
                        )
                    }
                }
            }
        }

        val ok = try {
            hid.registerApp(sdp, null, null, executor, callback)
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }

        if (!ok) {
            markUnsupported("Failed to register HID Device SDP — try RFCOMM Bridge.")
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun attemptHostConnect(hid: BluetoothHidDevice, address: String?) {
        if (address.isNullOrBlank()) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.SCANNING,
                statusMessage = "Select a paired device to connect"
            )
            return
        }
        val target = try {
            adapter?.bondedDevices?.firstOrNull { it.address == address }
        } catch (_: SecurityException) {
            null
        }
        if (target == null) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "Selected host is no longer paired",
                lastError = "Re-pair device in Bluetooth Settings."
            )
            return
        }
        try {
            val started = hid.connect(target)
            if (!started) {
                _snapshot.value = _snapshot.value.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    statusMessage = "Host refused HID connect",
                    lastError = "Try initiating from host or use RFCOMM Bridge."
                )
            }
        } catch (_: SecurityException) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "Missing BLUETOOTH_CONNECT permission"
            )
        }
    }

    @SuppressLint("MissingPermission")
    override fun disconnect() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val hid = hidProxy
            val host = hostDevice
            if (hid != null && host != null && BluetoothPermissionHelper.hasConnectPermission(context)) {
                try {
                    hid.disconnect(host)
                } catch (_: Throwable) {
                    // Best-effort cleanup
                }
            }
            hostDevice = null
        }
        if (_snapshot.value.status != ConnectionStatus.UNSUPPORTED) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "HID disconnected",
                connectedDeviceName = null,
                connectedDeviceAddress = null
            )
        }
    }

    @SuppressLint("MissingPermission")
    override fun send(frame: ByteArray): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val hid = hidProxy ?: return false
        val host = hostDevice ?: return false
        if (_snapshot.value.status != ConnectionStatus.CONNECTED) return false
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) return false
        return try {
            hid.sendReport(host, REPORT_ID_PITCHPAD, frame)
        } catch (_: Throwable) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    override fun release() {
        disconnect()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val hid = hidProxy
            if (hid != null) {
                try {
                    if (appRegistered && BluetoothPermissionHelper.hasConnectPermission(context)) {
                        hid.unregisterApp()
                    }
                    adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
                } catch (_: Throwable) {
                    // Ignore teardown errors
                }
            }
            hidProxy = null
            appRegistered = false
        }
        executor.shutdownNow()
    }

    private fun markUnsupported(reason: String) {
        _snapshot.value = _snapshot.value.copy(
            status = ConnectionStatus.UNSUPPORTED,
            hidSupported = false,
            statusMessage = reason,
            lastError = reason,
            connectedDeviceName = null,
            connectedDeviceAddress = null
        )
    }

    companion object {
        const val REPORT_ID_PITCHPAD: Int = 1

        /**
         * Custom 6-byte HID Gamepad report descriptor aligned with PitchPad's binary frame:
         * Byte 0: Vendor sync header (0xA5)
         * Byte 1: X axis (0..255)
         * Byte 2: Y axis (0..255)
         * Byte 3..4: 16 button bits
         * Byte 5: Vendor player slot byte (1 or 2)
         */
        val PITCHPAD_HID_DESCRIPTOR: ByteArray = byteArrayOf(
            0x05, 0x01,       // Usage Page (Generic Desktop)
            0x09, 0x05,       // Usage (Gamepad)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x85.toByte(), 0x01, // Report ID (1)
            // Byte 0: Sync byte (vendor-defined usage)
            0x06, 0x00, 0xFF.toByte(), // Usage Page (Vendor Defined 0xFF00)
            0x09, 0x01,       // Usage (0x01 - Sync)
            0x15, 0x00,       // Logical Minimum (0)
            0x26, 0xFF.toByte(), 0x00, // Logical Maximum (255)
            0x75, 0x08,       // Report Size (8)
            0x95.toByte(), 0x01, // Report Count (1)
            0x81.toByte(), 0x02, // Input (Data, Var, Abs)
            // Bytes 1..2: X and Y analog stick axes
            0x05, 0x01,       // Usage Page (Generic Desktop)
            0x09, 0x30,       // Usage (X)
            0x09, 0x31,       // Usage (Y)
            0x15, 0x00,       // Logical Minimum (0)
            0x26, 0xFF.toByte(), 0x00, // Logical Maximum (255)
            0x75, 0x08,       // Report Size (8)
            0x95.toByte(), 0x02, // Report Count (2)
            0x81.toByte(), 0x02, // Input (Data, Var, Abs)
            // Bytes 3..4: 16 buttons bitmask
            0x05, 0x09,       // Usage Page (Button)
            0x19, 0x01,       // Usage Minimum (Button 1)
            0x29, 0x10,       // Usage Maximum (Button 16)
            0x15, 0x00,       // Logical Minimum (0)
            0x25, 0x01,       // Logical Maximum (1)
            0x75, 0x01,       // Report Size (1)
            0x95.toByte(), 0x10, // Report Count (16)
            0x81.toByte(), 0x02, // Input (Data, Var, Abs)
            // Byte 5: Player slot byte (vendor-defined)
            0x06, 0x00, 0xFF.toByte(), // Usage Page (Vendor Defined 0xFF00)
            0x09, 0x02,       // Usage (0x02 - Player Slot)
            0x15, 0x00,       // Logical Minimum (0)
            0x26, 0xFF.toByte(), 0x00, // Logical Maximum (255)
            0x75, 0x08,       // Report Size (8)
            0x95.toByte(), 0x01, // Report Count (1)
            0x81.toByte(), 0x02, // Input (Data, Var, Abs)
            0xC0.toByte()     // End Collection
        )
    }
}
