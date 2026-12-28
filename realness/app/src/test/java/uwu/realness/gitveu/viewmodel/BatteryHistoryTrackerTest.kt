package uwu.realness.gitveu.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryHistoryTrackerTest {

    @Test
    fun recordsLevelChangesAndCalculatesDelta() {
        val tracker = BatteryHistoryTracker(maxSamples = 5, minIntervalMs = 60_000L)
        tracker.record("AA:BB", 100, 95, 60, nowMs = 0L)
        // Same values within minIntervalMs should be deduplicated
        tracker.record("AA:BB", 100, 95, 60, nowMs = 15_000L)
        assertEquals(1, tracker.snapshot().size)

        // Level change should record immediately
        tracker.record("AA:BB", 95, 90, 60, nowMs = 30_000L)
        assertEquals(2, tracker.snapshot().size)
        assertEquals(-5, tracker.deltaFor { it.left })
        assertEquals(-5, tracker.deltaFor { it.right })
        assertEquals(0, tracker.deltaFor { it.caseLevel })
    }

    @Test
    fun resetsOnDeviceSwitchAndRespectsCap() {
        val tracker = BatteryHistoryTracker(maxSamples = 3, minIntervalMs = 1_000L)
        tracker.record("AA:BB", 90, 90, -1, nowMs = 0L)
        tracker.record("AA:BB", 85, 85, -1, nowMs = 2_000L)
        tracker.record("AA:BB", 80, 80, -1, nowMs = 4_000L)
        tracker.record("AA:BB", 75, 75, -1, nowMs = 6_000L)
        assertEquals(3, tracker.snapshot().size)
        assertEquals(85, tracker.snapshot().first().left)

        tracker.record("CC:DD", 100, 100, 80, nowMs = 8_000L)
        assertEquals(1, tracker.snapshot().size)
        assertNull(tracker.deltaFor { it.left })
    }
}
