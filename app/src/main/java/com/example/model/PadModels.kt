package com.example.model

/**
 * Football action buttons mapped to distinct bits inside the 16-bit button bitmask
 * of the 6-byte PitchPad BT binary frame.
 */
enum class PadButton(
    val bitIndex: Int,
    val label: String,
    val shortLabel: String,
    val bitMask: Int = 1 shl bitIndex
) {
    PASS(bitIndex = 0, label = "Pass", shortLabel = "PASS"),
    SHOOT_CROSS(bitIndex = 1, label = "Shoot / Cross", shortLabel = "SHOT"),
    THROUGH_BALL(bitIndex = 2, label = "Through Ball", shortLabel = "THRU"),
    SPRINT(bitIndex = 3, label = "Sprint", shortLabel = "SPRT"),
    SWITCH_PLAYER(bitIndex = 4, label = "Switch Player", shortLabel = "SWCH"),
    SKILL(bitIndex = 5, label = "Skill", shortLabel = "SKIL");

    companion object {
        fun activeButtonsFromMask(mask: Int): List<PadButton> {
            return entries.filter { (mask and it.bitMask) != 0 }
        }
    }
}

/**
 * Player slot encoded into byte 5 of the binary packet.
 */
enum class PlayerSlot(val slotByte: Byte, val label: String) {
    P1(slotByte = 0x01, label = "P1"),
    P2(slotByte = 0x02, label = "P2");

    companion object {
        fun fromByte(value: Byte): PlayerSlot {
            return if (value.toInt() == 2) P2 else P1
        }
    }
}

/**
 * Logical input snapshot encoded into a compact 6-byte binary frame.
 * [stickX] and [stickY] are normalized in [-1f, 1f] after deadzone filtering.
 */
data class PadState(
    val stickX: Float = 0f,
    val stickY: Float = 0f,
    val buttonsMask: Int = 0,
    val playerSlot: PlayerSlot = PlayerSlot.P1
) {
    fun isPressed(button: PadButton): Boolean = (buttonsMask and button.bitMask) != 0

    fun withButton(button: PadButton, pressed: Boolean): PadState {
        val nextMask = if (pressed) {
            buttonsMask or button.bitMask
        } else {
            buttonsMask and button.bitMask.inv()
        }
        return copy(buttonsMask = nextMask)
    }
}

/**
 * High-level transport connection state surfaced by the status pill.
 */
enum class ConnectionStatus(val label: String) {
    DISCONNECTED("Disconnected"),
    SCANNING("Scanning"),
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    UNSUPPORTED("Unsupported")
}

enum class TransportMode(val label: String, val subtitle: String) {
    HID_DEVICE("HID Device", "Android 9+ Bluetooth Gamepad Profile"),
    RFCOMM_BRIDGE("RFCOMM Bridge", "Classic SPP-style UUID Companion Link"),
    LOOPBACK("Loopback", "Local in-memory echo test mode")
}

enum class RfcommRole(val label: String) {
    CLIENT("Client"),
    SERVER("Server Listen")
}

data class PairedDeviceInfo(
    val name: String,
    val address: String,
    val bondStateLabel: String
)

/**
 * Football League 2027 local-play control presets adjusting layout emphasis,
 * deadzone sensitivity, sprint latch behavior, and target packet rate.
 */
enum class ControllerPreset(
    val id: String,
    val title: String,
    val shortTitle: String,
    val description: String,
    val defaultDeadzone: Float,
    val targetHz: Int,
    val sprintToggleMode: Boolean,
    val alternateShootPassLayout: Boolean
) {
    FL27_CLASSIC(
        id = "fl27_classic",
        title = "FL27 Classic",
        shortTitle = "FL27 Classic",
        description = "Standard local play mapping. Low-latency 60 Hz with hold-to-sprint.",
        defaultDeadzone = 0.12f,
        targetHz = 60,
        sprintToggleMode = false,
        alternateShootPassLayout = false
    ),
    FL27_ALTERNATE(
        id = "fl27_alternate",
        title = "FL27 Alternate",
        shortTitle = "FL27 Alt",
        description = "Swaps Shoot/Cross and Through positions for thumb-arc comfort.",
        defaultDeadzone = 0.10f,
        targetHz = 60,
        sprintToggleMode = false,
        alternateShootPassLayout = true
    ),
    FL27_PRECISION(
        id = "fl27_precision",
        title = "FL27 Pro 100Hz",
        shortTitle = "FL27 Pro",
        description = "Tight 8% deadzone, 100 Hz polling, and latched Sprint toggle.",
        defaultDeadzone = 0.08f,
        targetHz = 100,
        sprintToggleMode = true,
        alternateShootPassLayout = false
    )
}

enum class AppScreen {
    CONTROLLER,
    DIAGNOSTICS
}

data class TxLogEntry(
    val sequence: Long,
    val timestampMs: Long,
    val hexFrame: String,
    val transportLabel: String,
    val stickX: Float,
    val stickY: Float,
    val buttonsMask: Int,
    val slot: PlayerSlot,
    val loopbackVerified: Boolean
)

data class TransportSnapshot(
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val mode: TransportMode = TransportMode.HID_DEVICE,
    val statusMessage: String = "Ready to connect",
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val hidSupported: Boolean? = null,
    val rfcommRole: RfcommRole = RfcommRole.CLIENT,
    val lastError: String? = null
)

data class PermissionUiState(
    val hasBluetoothPermissions: Boolean = false,
    val showRationaleDialog: Boolean = false,
    val showDeniedSettingsDialog: Boolean = false,
    val permanentlyDenied: Boolean = false,
    val missingPermissions: List<String> = emptyList()
)

data class PadUiState(
    val currentScreen: AppScreen = AppScreen.CONTROLLER,
    val padState: PadState = PadState(),
    val rawStickX: Float = 0f,
    val rawStickY: Float = 0f,
    val preset: ControllerPreset = ControllerPreset.FL27_CLASSIC,
    val deadzone: Float = 0.12f,
    val hapticsEnabled: Boolean = true,
    val targetHz: Int = 60,
    val loopbackEnabled: Boolean = false,
    val sprintLatched: Boolean = false,
    val transport: TransportSnapshot = TransportSnapshot(),
    val pairedDevices: List<PairedDeviceInfo> = emptyList(),
    val selectedDeviceAddress: String? = null,
    val actualPacketRateHz: Float = 0f,
    val packetRateHistory: List<Float> = List(32) { 0f },
    val lastFrameBytes: ByteArray = byteArrayOf(0xA5.toByte(), 0x80.toByte(), 0x80.toByte(), 0x00, 0x00, 0x01),
    val lastFrameHex: String = "A5 80 80 00 00 01",
    val decodedPreview: PadState = PadState(),
    val totalPacketsSent: Long = 0L,
    val txLog: List<TxLogEntry> = emptyList(),
    val permissions: PermissionUiState = PermissionUiState()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PadUiState) return false
        return currentScreen == other.currentScreen &&
            padState == other.padState &&
            rawStickX == other.rawStickX &&
            rawStickY == other.rawStickY &&
            preset == other.preset &&
            deadzone == other.deadzone &&
            hapticsEnabled == other.hapticsEnabled &&
            targetHz == other.targetHz &&
            loopbackEnabled == other.loopbackEnabled &&
            sprintLatched == other.sprintLatched &&
            transport == other.transport &&
            pairedDevices == other.pairedDevices &&
            selectedDeviceAddress == other.selectedDeviceAddress &&
            actualPacketRateHz == other.actualPacketRateHz &&
            packetRateHistory == other.packetRateHistory &&
            lastFrameBytes.contentEquals(other.lastFrameBytes) &&
            lastFrameHex == other.lastFrameHex &&
            decodedPreview == other.decodedPreview &&
            totalPacketsSent == other.totalPacketsSent &&
            txLog == other.txLog &&
            permissions == other.permissions
    }

    override fun hashCode(): Int {
        var result = currentScreen.hashCode()
        result = 31 * result + padState.hashCode()
        result = 31 * result + rawStickX.hashCode()
        result = 31 * result + rawStickY.hashCode()
        result = 31 * result + preset.hashCode()
        result = 31 * result + deadzone.hashCode()
        result = 31 * result + hapticsEnabled.hashCode()
        result = 31 * result + targetHz
        result = 31 * result + loopbackEnabled.hashCode()
        result = 31 * result + sprintLatched.hashCode()
        result = 31 * result + transport.hashCode()
        result = 31 * result + pairedDevices.hashCode()
        result = 31 * result + (selectedDeviceAddress?.hashCode() ?: 0)
        result = 31 * result + actualPacketRateHz.hashCode()
        result = 31 * result + packetRateHistory.hashCode()
        result = 31 * result + lastFrameBytes.contentHashCode()
        result = 31 * result + lastFrameHex.hashCode()
        result = 31 * result + decodedPreview.hashCode()
        result = 31 * result + totalPacketsSent.hashCode()
        result = 31 * result + txLog.hashCode()
        result = 31 * result + permissions.hashCode()
        return result
    }
}
