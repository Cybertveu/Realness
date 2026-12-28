package uwu.realness.gitveu.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XiaomiProtocolTest {

    @Test
    fun parseConfigRecords_supportsNormalAndExtendedRecords() {
        // Normal: len=3, key=0x002F, val=[0x01]
        // Extended: 0xFF, key=0x0037, extLen=0x0002, val=[0xAA, 0xBB]
        val payload = byteArrayOf(
            0x03, 0x00, 0x2F, 0x01,
            0xFF.toByte(), 0x00, 0x37, 0x00, 0x02, 0xAA.toByte(), 0xBB.toByte()
        )
        val recs = XiaomiProtocol.parseConfigRecords(payload)
        assertEquals(2, recs.size)
        assertArrayEquals(byteArrayOf(0x01), recs[0x002F])
        assertArrayEquals(byteArrayOf(0xAA.toByte(), 0xBB.toByte()), recs[0x0037])
    }

    @Test
    fun parseCustomEqValue_decodesSignMagnitudeGains() {
        // [version=1, ..., nameLen=0 at idx 5, count=3, (62Hz, +5), (1000Hz, -4 -> 132), (8000Hz, 0)]
        val v = byteArrayOf(
            0x01, 0x0A, 0x01, 0x01, 0x01, 0x00,
            0x03,
            0x00, 62, 5,
            0x03, 0xE8.toByte(), (128 + 4).toByte(),
            0x1F, 0x40, 0
        )
        val parsed = XiaomiProtocol.parseCustomEqValue(v)
        assertNotNull(parsed)
        assertEquals(listOf(62, 1000, 8000), parsed!!.first)
        assertEquals(listOf(5, -4, 0), parsed.second)
    }

    @Test
    fun buildLowLatencySet_producesValidFrame() {
        val frame = XiaomiProtocol.buildLowLatencySet(true)
        assertEquals(0xFE.toByte(), frame[0])
        assertEquals(0xDC.toByte(), frame[1])
        assertEquals(0xBA.toByte(), frame[2])
        assertEquals(0xEF.toByte(), frame.last())
        assertTrue(frame.contains(XiaomiProtocol.CFG_LOW_LATENCY.toByte()))
    }
}
