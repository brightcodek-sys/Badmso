package com.example.protocol

import com.example.model.PadState
import com.example.model.PlayerSlot
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Encodes and decodes [PadState] into a compact 6-byte binary frame:
 *
 * Byte 0: Sync header (0xA5)
 * Byte 1: Quantized X axis unsigned byte (0x00 = -1.0, 0x80 = 0.0, 0xFF = +1.0)
 * Byte 2: Quantized Y axis unsigned byte (0x00 = -1.0, 0x80 = 0.0, 0xFF = +1.0)
 * Byte 3: 16-bit button bitmask HIGH byte (bits 8..15)
 * Byte 4: 16-bit button bitmask LOW byte (bits 0..7)
 * Byte 5: Player slot byte (0x01 = P1, 0x02 = P2)
 */
object PadPacketEncoder {
    const val SYNC_HEADER: Byte = 0xA5.toByte()
    const val FRAME_SIZE: Int = 6

    private const val CENTER_BYTE = 128

    /**
     * Applies a radial deadzone to raw normalized thumbstick input (-1f..1f)
     * and smoothly rescales the remaining active radius back to [0f..1f].
     */
    fun applyRadialDeadzone(rawX: Float, rawY: Float, deadzone: Float): Pair<Float, Float> {
        val dz = deadzone.coerceIn(0f, 0.45f)
        val clampedX = rawX.coerceIn(-1f, 1f)
        val clampedY = rawY.coerceIn(-1f, 1f)
        val magnitude = hypot(clampedX, clampedY)

        if (magnitude <= dz || magnitude == 0f) {
            return 0f to 0f
        }

        val cappedMag = magnitude.coerceAtMost(1f)
        val normalizedScale = ((cappedMag - dz) / (1f - dz)).coerceIn(0f, 1f)
        val dirX = clampedX / magnitude
        val dirY = clampedY / magnitude
        return (dirX * normalizedScale).coerceIn(-1f, 1f) to
            (dirY * normalizedScale).coerceIn(-1f, 1f)
    }

    /**
     * Quantizes a normalized float axis in [-1f, 1f] to an unsigned byte [0, 255]
     * with exact center mapping: -1f -> 0x00, 0f -> 0x80 (128), +1f -> 0xFF (255).
     */
    fun quantizeAxis(value: Float): Byte {
        val clamped = value.coerceIn(-1f, 1f)
        val quantized = when {
            clamped == 0f -> CENTER_BYTE
            clamped < 0f -> (CENTER_BYTE + clamped * CENTER_BYTE).roundToInt().coerceIn(0, CENTER_BYTE)
            else -> (CENTER_BYTE + clamped * (255 - CENTER_BYTE)).roundToInt().coerceIn(CENTER_BYTE, 255)
        }
        return quantized.toByte()
    }

    /**
     * Dequantizes an unsigned axis byte [0, 255] back to normalized float [-1f, 1f].
     */
    fun dequantizeAxis(byte: Byte): Float {
        val u = byte.toInt() and 0xFF
        return when {
            u == CENTER_BYTE -> 0f
            u < CENTER_BYTE -> ((u - CENTER_BYTE) / CENTER_BYTE.toFloat()).coerceIn(-1f, 0f)
            else -> ((u - CENTER_BYTE) / (255 - CENTER_BYTE).toFloat()).coerceIn(0f, 1f)
        }
    }

    /**
     * Encodes [state] into a 6-byte binary array with sync header 0xA5.
     */
    fun encode(state: PadState): ByteArray {
        val xByte = quantizeAxis(state.stickX)
        val yByte = quantizeAxis(state.stickY)
        val mask = state.buttonsMask and 0xFFFF
        val maskHigh = ((mask ushr 8) and 0xFF).toByte()
        val maskLow = (mask and 0xFF).toByte()
        val slotByte = state.playerSlot.slotByte

        return byteArrayOf(
            SYNC_HEADER,
            xByte,
            yByte,
            maskHigh,
            maskLow,
            slotByte
        )
    }

    /**
     * Decodes a 6-byte frame back into [PadState], or returns null if length or sync header is invalid.
     */
    fun decode(frame: ByteArray): PadState? {
        if (frame.size != FRAME_SIZE || frame[0] != SYNC_HEADER) {
            return null
        }
        val stickX = dequantizeAxis(frame[1])
        val stickY = dequantizeAxis(frame[2])
        val maskHigh = frame[3].toInt() and 0xFF
        val maskLow = frame[4].toInt() and 0xFF
        val buttonsMask = (maskHigh shl 8) or maskLow
        val playerSlot = PlayerSlot.fromByte(frame[5])
        return PadState(
            stickX = stickX,
            stickY = stickY,
            buttonsMask = buttonsMask,
            playerSlot = playerSlot
        )
    }

    /**
     * Formats bytes as uppercase space-separated hex (e.g., "A5 80 80 00 00 01").
     */
    fun toHexString(frame: ByteArray): String {
        return frame.joinToString(separator = " ") { byte ->
            "%02X".format(byte.toInt() and 0xFF)
        }
    }

    /**
     * Builds a 5-byte HID payload (excluding the 0xA5 sync header if needed, or keeping the full
     * 6-byte report for custom receivers; here we preserve all 6 bytes inside the vendor-friendly
     * gamepad HID report descriptor or standard X/Y/buttons mapping).
     */
    fun formatByteHex(byte: Byte): String = "%02X".format(byte.toInt() and 0xFF)
}
