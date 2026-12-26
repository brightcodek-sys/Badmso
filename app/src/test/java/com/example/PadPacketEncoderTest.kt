package com.example

import com.example.model.PadButton
import com.example.model.PadState
import com.example.model.PlayerSlot
import com.example.protocol.PadPacketEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PadPacketEncoderTest {

    @Test
    fun encodeNeutralP1_producesExpectedSixByteFrame() {
        val state = PadState(stickX = 0f, stickY = 0f, buttonsMask = 0, playerSlot = PlayerSlot.P1)
        val frame = PadPacketEncoder.encode(state)

        assertEquals(6, frame.size)
        assertEquals(0xA5.toByte(), frame[0])
        assertEquals(0x80.toByte(), frame[1])
        assertEquals(0x80.toByte(), frame[2])
        assertEquals(0x00.toByte(), frame[3])
        assertEquals(0x00.toByte(), frame[4])
        assertEquals(0x01.toByte(), frame[5])
        assertEquals("A5 80 80 00 00 01", PadPacketEncoder.toHexString(frame))
    }

    @Test
    fun encodeRoundTrip_preservesExtremesButtonsAndSlotP2() {
        val mask = PadButton.PASS.bitMask or
            PadButton.SHOOT_CROSS.bitMask or
            PadButton.SPRINT.bitMask or
            PadButton.SKILL.bitMask or
            (1 shl 12) // High byte bit test

        val state = PadState(
            stickX = -1f,
            stickY = 1f,
            buttonsMask = mask,
            playerSlot = PlayerSlot.P2
        )

        val frame = PadPacketEncoder.encode(state)
        assertEquals(0xA5.toByte(), frame[0])
        assertEquals(0x00.toByte(), frame[1])
        assertEquals(0xFF.toByte(), frame[2])
        assertEquals(0x02.toByte(), frame[5])

        val decoded = PadPacketEncoder.decode(frame)
        assertNotNull(decoded)
        decoded!!
        assertEquals(-1f, decoded.stickX, 0.01f)
        assertEquals(1f, decoded.stickY, 0.01f)
        assertEquals(mask, decoded.buttonsMask)
        assertEquals(PlayerSlot.P2, decoded.playerSlot)
    }

    @Test
    fun decode_rejectsBadSyncHeaderOrWrongLength() {
        assertNull(PadPacketEncoder.decode(byteArrayOf(0x00, 0x80.toByte(), 0x80.toByte(), 0, 0, 1)))
        assertNull(PadPacketEncoder.decode(byteArrayOf(0xA5.toByte(), 0x80.toByte(), 0x80.toByte())))
    }

    @Test
    fun applyRadialDeadzone_zerosInsideThresholdAndRescalesOutside() {
        val (zx, zy) = PadPacketEncoder.applyRadialDeadzone(0.05f, 0.05f, 0.12f)
        assertEquals(0f, zx, 0.0001f)
        assertEquals(0f, zy, 0.0001f)

        val (ox, oy) = PadPacketEncoder.applyRadialDeadzone(1f, 0f, 0.12f)
        assertEquals(1f, ox, 0.001f)
        assertEquals(0f, oy, 0.001f)

        val (mx, _) = PadPacketEncoder.applyRadialDeadzone(0.56f, 0f, 0.12f)
        assertTrue(mx > 0.49f && mx < 0.51f)
    }
}
