package uwu.realness.gitveu.viewmodel

/**
 * Pure JVM tracker for session battery drain history (L / R / Case).
 * Records a point whenever at least one valid battery level changes or after [minIntervalMs].
 */
data class BatterySample(
    val timestampMs: Long,
    val left: Int?,
    val right: Int?,
    val caseLevel: Int?
)

class BatteryHistoryTracker(
    private val maxSamples: Int = 60,
    private val minIntervalMs: Long = 60_000L
) {
    private var activeDeviceKey: String? = null
    private val samples = ArrayDeque<BatterySample>()

    fun record(
        deviceKey: String?,
        leftLevel: Int,
        rightLevel: Int,
        caseLevel: Int,
        nowMs: Long
    ): List<BatterySample> {
        val l = leftLevel.takeIf { it in 0..100 }
        val r = rightLevel.takeIf { it in 0..100 }
        val c = caseLevel.takeIf { it in 0..100 }
        if (l == null && r == null && c == null) return snapshot()

        if (deviceKey != null && activeDeviceKey != null && !deviceKey.equals(activeDeviceKey, ignoreCase = true)) {
            samples.clear()
        }
        if (deviceKey != null) {
            activeDeviceKey = deviceKey
        }

        val last = samples.lastOrNull()
        val levelChanged = last == null || last.left != l || last.right != r || last.caseLevel != c
        val intervalElapsed = last == null || (nowMs - last.timestampMs) >= minIntervalMs

        if (levelChanged || intervalElapsed) {
            val sample = BatterySample(nowMs, l, r, c)
            samples.addLast(sample)
            while (samples.size > maxSamples) {
                samples.removeFirst()
            }
        }
        return snapshot()
    }

    fun clear() {
        samples.clear()
        activeDeviceKey = null
    }

    fun snapshot(): List<BatterySample> = samples.toList()

    /**
     * Returns delta (last - first) for a channel over the recorded session, or null if < 2 points.
     */
    fun deltaFor(selector: (BatterySample) -> Int?): Int? {
        val values = samples.mapNotNull(selector)
        if (values.size < 2) return null
        return values.last() - values.first()
    }
}
