package uwu.realness.gitveu.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogitechCenturionProtocolTest {

    @Test
    fun sppRoundTrip_validatesCrcAndExtractsMessage() {
        val frame = LogitechCenturionProtocol.buildSppCommand(
            featureIndex = 5,
            functionId = 0x3,
            swId = 0xA,
            payload = byteArrayOf(0x01, 0x02, 0x03)
        )
        // Prepend noise byte and append incomplete trailing header
        val noisy = byteArrayOf(0x00, 0xFF.toByte()) + frame + byteArrayOf(0x13, 0xA0.toByte())
        val (msgs, rem) = LogitechCenturionProtocol.parsePacketsFromStreamBuffer(noisy)
        assertEquals(1, msgs.size)
        assertEquals(2, rem.size)
        assertEquals(5, msgs[0].featureIndex)
        assertEquals(0x3, msgs[0].functionId)
        assertEquals(0xA, msgs[0].swId)
        assertArrayEquals(byteArrayOf(0x01, 0x02, 0x03), msgs[0].payload)
    }

    @Test
    fun parseBatteryStatus_chargingStates() {
        val slow = LogitechCenturionProtocol.parseBatteryStatus(byteArrayOf(70, 72, 1))
        assertNotNull(slow)
        assertEquals(72, slow!!.first)
        assertTrue(slow.second)

        val fast = LogitechCenturionProtocol.parseBatteryStatus(byteArrayOf(40, 42, 2))
        assertEquals(42, fast!!.first)
        assertTrue(fast.second)

        val full = LogitechCenturionProtocol.parseBatteryStatus(byteArrayOf(100, 100, 3))
        assertEquals(100, full!!.first)
        assertFalse(full.second)
    }

    @Test
    fun eqPresets_matchDecompiledInt8Scale() {
        assertArrayEquals(
            byteArrayOf(0x00, 0, 0, 0, 0, 0),
            LogitechCenturionProtocol.buildEqPresetPayload(BudsProtocol.EqPreset.ORIGINAL_SOUND)
        )
        assertArrayEquals(
            byteArrayOf(0x01, 127, 127, 127, 127, 127),
            LogitechCenturionProtocol.buildEqPresetPayload(BudsProtocol.EqPreset.PURE_BASS)
        )
        assertArrayEquals(
            byteArrayOf(0x02, 0, 25, 102, 127, 76),
            LogitechCenturionProtocol.buildEqPresetPayload(BudsProtocol.EqPreset.SERENADE)
        )
        assertArrayEquals(
            byteArrayOf(0x03, 127, 76, 25, 25, 25),
            LogitechCenturionProtocol.buildEqPresetPayload(BudsProtocol.EqPreset.DEEP_BASS)
        )
    }

    @Test
    fun customEq_roundTripsMinMaxDb() {
        val input = listOf(-6, -3, 0, 3, 6)
        val encoded = LogitechCenturionProtocol.buildCustomEqPayload(input)
        assertEquals(0x04, encoded[0].toInt() and 0xFF)
        val (preset, decoded) = LogitechCenturionProtocol.parseEqPreset(encoded)
        assertNull(preset)
        assertEquals(input, decoded)
    }

    @Test
    fun sidetoneAndAnc_encodeAndParse() {
        val off = LogitechCenturionProtocol.buildSidetonePayload(enabled = false)
        assertEquals(0xFF.toByte(), off[0])
        assertEquals(false, LogitechCenturionProtocol.parseSidetoneEnabled(off))

        val on = LogitechCenturionProtocol.buildSidetonePayload(enabled = true, level1to10 = 7)
        assertEquals(7.toByte(), on[0])
        assertEquals(true, LogitechCenturionProtocol.parseSidetoneEnabled(on))

        assertEquals(BudsProtocol.AncMode.ADAPTIVE, LogitechCenturionProtocol.parseAncMode(byteArrayOf(4)))
        assertEquals(BudsProtocol.AncMode.TRANSPARENCY, LogitechCenturionProtocol.parseAncMode(byteArrayOf(2)))
        assertEquals(BudsProtocol.AncMode.NOISE_REDUCTION, LogitechCenturionProtocol.parseAncMode(byteArrayOf(1)))
        assertEquals(BudsProtocol.AncMode.OFF, LogitechCenturionProtocol.parseAncMode(byteArrayOf(0)))
    }
}
