package uwu.realness.gitveu.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uwu.realness.gitveu.protocol.BudsProtocol.ComponentRole

class BudsProtocolTest {

    @Test
    fun parseBatteryPayload_normalAndCharging() {
        // [status=0, count=3, L=95% charging, R=88%, Case=60%]
        val payload = byteArrayOf(0x00, 0x03, 0x01, (0x80 or 95).toByte(), 0x02, 88, 0x03, 60)
        val result = BudsProtocol.parseBatteryPayload(payload)
        assertEquals(3, result.size)
        assertEquals(ComponentRole.LEFT_EAR, result[0].role)
        assertEquals(95, result[0].level)
        assertTrue(result[0].isCharging)
        assertEquals(ComponentRole.RIGHT_EAR, result[1].role)
        assertEquals(88, result[1].level)
        assertFalse(result[1].isCharging)
        assertEquals(ComponentRole.CASE, result[2].role)
        assertEquals(60, result[2].level)
    }

    @Test
    fun parseBatteryPayload_closedCaseNormalizedToUnknown() {
        // [status=0, count=2, R=100%, Case=0x00 offline]
        val payload = byteArrayOf(0x00, 0x02, 0x02, 100, 0x03, 0x00)
        val result = BudsProtocol.parseBatteryPayload(payload)
        assertEquals(2, result.size)
        assertEquals(ComponentRole.RIGHT_EAR, result[0].role)
        assertEquals(100, result[0].level)
        assertEquals(ComponentRole.CASE, result[1].role)
        assertEquals(-1, result[1].level)
    }

    @Test
    fun parseBatteryPayload_nonZeroStatusReturnsEmpty() {
        val payload = byteArrayOf(0x01, 0x01, 0x01, 50)
        assertTrue(BudsProtocol.parseBatteryPayload(payload).isEmpty())
    }

    @Test
    fun parseFramesFromStreamBuffer_oppoWrapperWithFsn() {
        // Inner TL frame: cmd=0x8106, addr=0x00, len=4, payload=[00,01,02,64]
        val tl = byteArrayOf(0x06, 0x81.toByte(), 0x00, 0x04, 0x00, 0x00, 0x01, 0x02, 100)
        // Outer OPPO wrapper with hasFsn (flags=0x01 -> 3 header bytes: flags, reserved, fsn)
        val linkLen = 3 + tl.size
        val frame = byteArrayOf(0xAA.toByte(), linkLen.toByte(), 0x01, 0x00, 0x07) + tl
        val (frames, remaining) = BudsProtocol.parseFramesFromStreamBuffer(frame)
        assertEquals(1, frames.size)
        assertEquals(0, remaining.size)
        assertEquals(0x8106, frames[0].command)
        val bats = BudsProtocol.parseBatteryPayload(frames[0].payload)
        assertEquals(1, bats.size)
        assertEquals(ComponentRole.RIGHT_EAR, bats[0].role)
        assertEquals(100, bats[0].level)
    }

    @Test
    fun parseAncStatePayload_decodesModes() {
        assertEquals(
            BudsProtocol.AncMode.NOISE_REDUCTION,
            BudsProtocol.parseAncStatePayload(byteArrayOf(0x00, 0x01, 0x01, 0x08))
        )
        assertEquals(
            BudsProtocol.AncMode.OFF,
            BudsProtocol.parseAncStatePayload(byteArrayOf(0x00, 0x01, 0x01, 0x01))
        )
        assertEquals(
            BudsProtocol.AncMode.TRANSPARENCY,
            BudsProtocol.parseAncStatePayload(byteArrayOf(0x00, 0x01, 0x01, 0x02))
        )
        assertNull(BudsProtocol.parseAncStatePayload(byteArrayOf(0x01, 0x01, 0x01, 0x08)))
    }

    @Test
    fun parseUseTimePayload_decodesLittleEndianMinutes() {
        // [status=0, count=2, L=125 (0x7D), R=300 (0x012C)]
        val payload = byteArrayOf(
            0x00, 0x02,
            0x01, 0x7D, 0x00, 0x00, 0x00,
            0x02, 0x2C, 0x01, 0x00, 0x00
        )
        val parsed = BudsProtocol.parseUseTimePayload(payload)
        assertNotNull(parsed)
        assertEquals(125, parsed!![ComponentRole.LEFT_EAR])
        assertEquals(300, parsed[ComponentRole.RIGHT_EAR])
    }
}
