package uwu.realness.gitveu.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryHistoryTrackerTest {

    @Test
    fun recordsLevelChangesAndCalculatesDelta() {
        val tracker = BatteryHistoryTracker(maxSamples = 10, minIntervalMs = 60_000L, mergeWindowMs = 5_000L)
        tracker.record("AA:BB", 100, 95, 60, nowMs = 0L)
        // Same values within minIntervalMs should be deduplicated
        tracker.record("AA:BB", 100, 95, 60, nowMs = 15_000L)
        assertEquals(1, tracker.snapshot().size)

        // Level change after mergeWindowMs should record a new point immediately
        tracker.record("AA:BB", 95, 90, 60, nowMs = 30_000L)
        assertEquals(2, tracker.snapshot().size)
        assertEquals(-5, tracker.deltaFor { it.left })
        assertEquals(-5, tracker.deltaFor { it.right })
        assertEquals(0, tracker.deltaFor { it.caseLevel })
    }

    @Test
    fun openingAndClosingCaseDoesNotSpamPointsOrBreakHistory() {
        val tracker = BatteryHistoryTracker(maxSamples = 10, minIntervalMs = 60_000L, mergeWindowMs = 5_000L)
        // Initial state: buds out of case, case closed (-1)
        tracker.record("AA:BB", 100, 100, -1, nowMs = 0L)
        assertEquals(1, tracker.snapshot().size)

        // User opens case 2s later -> merges into initial point with case=65%
        tracker.record("AA:BB", 100, 100, 65, nowMs = 2_000L)
        assertEquals(1, tracker.snapshot().size)
        assertEquals(65, tracker.snapshot().last().caseLevel)

        // User closes case 10s later -> case goes -1; must NOT create a bogus point
        tracker.record("AA:BB", 100, 100, -1, nowMs = 12_000L)
        assertEquals(1, tracker.snapshot().size)

        // User opens case again 20s later with the SAME 65% -> still must NOT spam a new point
        tracker.record("AA:BB", 100, 100, 65, nowMs = 32_000L)
        assertEquals(1, tracker.snapshot().size)

        // User puts left bud in case (left=-1) 5s later -> still must NOT spam a drop point
        tracker.record("AA:BB", -1, 100, 65, nowMs = 37_000L)
        assertEquals(1, tracker.snapshot().size)

        // After minIntervalMs passes, a clean periodic point is added
        tracker.record("AA:BB", 100, 100, -1, nowMs = 65_000L)
        assertEquals(2, tracker.snapshot().size)
        assertNull(tracker.snapshot().last().caseLevel)

        // Real case discharge (65 -> 60) records a new point immediately
        tracker.record("AA:BB", 100, 100, 60, nowMs = 80_000L)
        assertEquals(3, tracker.snapshot().size)
        assertEquals(-5, tracker.deltaFor { it.caseLevel })
    }

    @Test
    fun serializesAndRestoresSamplesWithPrunedOldEntries() {
        val now = 100_000_000L
        val oldTs = now - (25L * 60L * 60L * 1000L) // 25h ago -> pruned
        val samples = listOf(
            BatterySample(oldTs, 100, 100, 80),
            BatterySample(now - 600_000L, 95, 90, 65),
            BatterySample(now, 90, 85, null)
        )
        val encoded = BatteryHistoryTracker.serialize(samples)
        val restored = BatteryHistoryTracker.deserialize(encoded, nowMs = now, maxAgeMs = 24L * 60L * 60L * 1000L)
        assertEquals(2, restored.size)
        assertEquals(95, restored[0].left)
        assertEquals(65, restored[0].caseLevel)
        assertEquals(90, restored[1].left)
        assertNull(restored[1].caseLevel)

        val tracker = BatteryHistoryTracker()
        tracker.restore("AA:BB", restored)
        assertEquals(2, tracker.snapshot().size)
        assertEquals(-5, tracker.deltaFor { it.left })
        assertTrue(tracker.snapshot().last().caseLevel == null)
    }

    @Test
    fun resetsOnDeviceSwitchAndRespectsCap() {
        val tracker = BatteryHistoryTracker(maxSamples = 3, minIntervalMs = 10_000L, mergeWindowMs = 1_000L)
        tracker.record("AA:BB", 90, 90, -1, nowMs = 0L)
        tracker.record("AA:BB", 85, 85, -1, nowMs = 12_000L)
        tracker.record("AA:BB", 80, 80, -1, nowMs = 24_000L)
        tracker.record("AA:BB", 75, 75, -1, nowMs = 36_000L)
        assertEquals(3, tracker.snapshot().size)
        assertEquals(85, tracker.snapshot().first().left)

        tracker.record("CC:DD", 100, 100, 80, nowMs = 48_000L)
        assertEquals(1, tracker.snapshot().size)
        assertNull(tracker.deltaFor { it.left })
    }
}
