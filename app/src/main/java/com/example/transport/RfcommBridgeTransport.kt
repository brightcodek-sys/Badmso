package com.example.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import com.example.model.ConnectionStatus
import com.example.model.PairedDeviceInfo
import com.example.model.RfcommRole
import com.example.model.TransportMode
import com.example.model.TransportSnapshot
import com.example.permissions.BluetoothPermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

/**
 * Fallback Bluetooth Classic RFCOMM bridge transport using a dedicated custom UUID.
 * Supports both Client mode (connect to paired companion receiver) and Server mode
 * (listen for incoming companion socket) for testing or OEMs lacking HID_DEVICE support.
 */
class RfcommBridgeTransport(
    private val context: Context
) : BluetoothControllerTransport {

    override val mode: TransportMode = TransportMode.RFCOMM_BRIDGE

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    @Volatile
    private var clientSocket: BluetoothSocket? = null

    @Volatile
    private var serverSocket: BluetoothServerSocket? = null

    @Volatile
    private var outputStream: OutputStream? = null

    private var currentRole: RfcommRole = RfcommRole.CLIENT

    private val _snapshot = MutableStateFlow(
        TransportSnapshot(
            status = if (adapter != null) ConnectionStatus.DISCONNECTED else ConnectionStatus.UNSUPPORTED,
            mode = TransportMode.RFCOMM_BRIDGE,
            statusMessage = if (adapter != null) {
                "RFCOMM bridge ready (UUID ...54434850)"
            } else {
                "Bluetooth radio unavailable — use Loopback"
            },
            hidSupported = false,
            rfcommRole = RfcommRole.CLIENT
        )
    )
    override val snapshot: StateFlow<TransportSnapshot> = _snapshot.asStateFlow()

    fun setRole(role: RfcommRole) {
        if (currentRole == role) return
        disconnect()
        currentRole = role
        _snapshot.value = _snapshot.value.copy(
            rfcommRole = role,
            statusMessage = if (role == RfcommRole.SERVER) {
                "RFCOMM Server ready to listen"
            } else {
                "RFCOMM Client ready to connect"
            }
        )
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

    override fun connect(targetAddress: String?) {
        if (currentRole == RfcommRole.SERVER) {
            startServerListen()
        } else {
            connectClient(targetAddress)
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectClient(targetAddress: String?) {
        val btAdapter = adapter
        if (btAdapter == null) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.UNSUPPORTED,
                statusMessage = "Bluetooth adapter unavailable"
            )
            return
        }
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "Bluetooth permission required"
            )
            return
        }
        if (!btAdapter.isEnabled) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "Bluetooth is turned off"
            )
            return
        }
        if (targetAddress.isNullOrBlank()) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.SCANNING,
                statusMessage = "Select a paired receiver to connect"
            )
            return
        }

        disconnectInternal()
        _snapshot.value = _snapshot.value.copy(
            status = ConnectionStatus.CONNECTING,
            statusMessage = "Opening RFCOMM socket to $targetAddress...",
            lastError = null
        )

        activeJob = ioScope.launch {
            try {
                if (BluetoothPermissionHelper.hasScanPermission(context)) {
                    btAdapter.cancelDiscovery()
                }
                val device = btAdapter.getRemoteDevice(targetAddress)
                val safeName = try {
                    device.name?.takeIf { it.isNotBlank() } ?: targetAddress
                } catch (_: SecurityException) {
                    targetAddress
                }
                val socket = device.createRfcommSocketToServiceRecord(PITCHPAD_RFCOMM_UUID)
                clientSocket = socket
                socket.connect()
                outputStream = socket.outputStream
                _snapshot.value = _snapshot.value.copy(
                    status = ConnectionStatus.CONNECTED,
                    statusMessage = "RFCOMM connected to $safeName",
                    connectedDeviceName = safeName,
                    connectedDeviceAddress = targetAddress,
                    lastError = null
                )
            } catch (ex: SecurityException) {
                disconnectInternal()
                _snapshot.value = _snapshot.value.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    statusMessage = "Permission denied opening RFCOMM socket",
                    lastError = ex.message
                )
            } catch (ex: IOException) {
                disconnectInternal()
                _snapshot.value = _snapshot.value.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    statusMessage = "RFCOMM connect failed — check receiver app",
                    lastError = ex.message ?: "Socket connection refused"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startServerListen() {
        val btAdapter = adapter
        if (btAdapter == null) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.UNSUPPORTED,
                statusMessage = "Bluetooth adapter unavailable"
            )
            return
        }
        if (!BluetoothPermissionHelper.hasConnectPermission(context)) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "Bluetooth permission required"
            )
            return
        }
        if (!btAdapter.isEnabled) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "Bluetooth is turned off"
            )
            return
        }

        disconnectInternal()
        currentRole = RfcommRole.SERVER
        _snapshot.value = _snapshot.value.copy(
            status = ConnectionStatus.SCANNING,
            rfcommRole = RfcommRole.SERVER,
            statusMessage = "Listening on RFCOMM service PitchPadBT...",
            lastError = null
        )

        activeJob = ioScope.launch {
            try {
                val srv = btAdapter.listenUsingRfcommWithServiceRecord(
                    SERVICE_NAME,
                    PITCHPAD_RFCOMM_UUID
                )
                serverSocket = srv
                val accepted = srv.accept()
                serverSocket?.close()
                serverSocket = null

                clientSocket = accepted
                outputStream = accepted.outputStream
                val remoteName = try {
                    accepted.remoteDevice?.name?.takeIf { it.isNotBlank() } ?: "Companion Host"
                } catch (_: SecurityException) {
                    "Companion Host"
                }
                _snapshot.value = _snapshot.value.copy(
                    status = ConnectionStatus.CONNECTED,
                    statusMessage = "RFCOMM peer accepted: $remoteName",
                    connectedDeviceName = remoteName,
                    connectedDeviceAddress = accepted.remoteDevice?.address,
                    lastError = null
                )
            } catch (ex: SecurityException) {
                disconnectInternal()
                _snapshot.value = _snapshot.value.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    statusMessage = "Permission denied starting RFCOMM server",
                    lastError = ex.message
                )
            } catch (ex: IOException) {
                disconnectInternal()
                _snapshot.value = _snapshot.value.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    statusMessage = "RFCOMM listener stopped",
                    lastError = ex.message
                )
            }
        }
    }

    private fun disconnectInternal() {
        activeJob?.cancel()
        activeJob = null
        try {
            outputStream?.close()
        } catch (_: IOException) {
        }
        outputStream = null
        try {
            clientSocket?.close()
        } catch (_: IOException) {
        }
        clientSocket = null
        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }
        serverSocket = null
    }

    override fun disconnect() {
        disconnectInternal()
        if (_snapshot.value.status != ConnectionStatus.UNSUPPORTED) {
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "RFCOMM disconnected",
                connectedDeviceName = null,
                connectedDeviceAddress = null
            )
        }
    }

    override fun send(frame: ByteArray): Boolean {
        val stream = outputStream ?: return false
        if (_snapshot.value.status != ConnectionStatus.CONNECTED) return false
        return try {
            synchronized(stream) {
                stream.write(frame)
                stream.flush()
            }
            true
        } catch (ex: IOException) {
            disconnectInternal()
            _snapshot.value = _snapshot.value.copy(
                status = ConnectionStatus.DISCONNECTED,
                statusMessage = "RFCOMM link dropped",
                connectedDeviceName = null,
                connectedDeviceAddress = null,
                lastError = ex.message
            )
            false
        }
    }

    override fun release() {
        disconnectInternal()
        ioScope.cancel()
    }

    companion object {
        const val SERVICE_NAME = "PitchPadBT"
        val PITCHPAD_RFCOMM_UUID: UUID = UUID.fromString("d9c4b2f0-5e7a-4b11-9a22-504954434850")
    }
}
