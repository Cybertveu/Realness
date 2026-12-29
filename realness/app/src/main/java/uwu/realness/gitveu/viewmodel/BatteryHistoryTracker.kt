package uwu.realness.gitveu.viewmodel

/**
 * Pure JVM tracker for battery drain history (L / R / Case).
 *
 * Key invariants:
 * - Opening/closing the case (case transitioning between 0..100 and -1/null) or putting a single
 *   earbud into the case does NOT count as a battery change and never spams bogus samples.
 * - Initial partial packets arriving within [mergeWindowMs] (e.g. L/R first, then Case 1s later)
 *   are merged into the latest sample instead of duplicating points.
 * - Samples older than [maxAgeMs] are pruned automatically.
 */
data class BatterySample(
    val timestampMs: Long,
    val left: Int?,
    val right: Int?,
    val caseLevel: Int?
)

class BatteryHistoryTracker(
    private val maxSamples: Int = 96,
    private val minIntervalMs: Long = 3 * 60_000L,
    private val mergeWindowMs: Long = 5_000L,
    private val maxAgeMs: Long = 24L * 60L * 60L * 1000L
) {
    private var activeDeviceKey: String? = null
    private val samples = ArrayDeque<BatterySample>()
    private var lastKnownLeft: Int? = null
    private var lastKnownRight: Int? = null
    private var lastKnownCase: Int? = null

    @Synchronized
    fun restore(deviceKey: String?, restored: List<BatterySample>) {
        samples.clear()
        activeDeviceKey = deviceKey
        lastKnownLeft = null
        lastKnownRight = null
        lastKnownCase = null
        for (s in restored.takeLast(maxSamples)) {
            samples.addLast(s)
            if (s.left != null) lastKnownLeft = s.left
            if (s.right != null) lastKnownRight = s.right
            if (s.caseLevel != null) lastKnownCase = s.caseLevel
        }
    }

    @Synchronized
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
            lastKnownLeft = null
            lastKnownRight = null
            lastKnownCase = null
        }
        if (deviceKey != null) {
            activeDeviceKey = deviceKey
        }

        // Prune stale samples (> 24h)
        while (samples.isNotEmpty() && (nowMs - samples.first().timestampMs) > maxAgeMs) {
            samples.removeFirst()
        }

        val last = samples.lastOrNull()
        if (last == null) {
            val first = BatterySample(nowMs, l, r, c)
            samples.addLast(first)
            if (l != null) lastKnownLeft = l
            if (r != null) lastKnownRight = r
            if (c != null) lastKnownCase = c
            return snapshot()
        }

        // Merge late-arriving channels within mergeWindowMs (e.g. case opened right after connect)
        if ((nowMs - last.timestampMs) < mergeWindowMs) {
            val merged = BatterySample(
                timestampMs = last.timestampMs,
                left = l ?: last.left,
                right = r ?: last.right,
                caseLevel = c ?: last.caseLevel
            )
            if (merged != last) {
                samples.removeLast()
                samples.addLast(merged)
                if (l != null) lastKnownLeft = l
                if (r != null) lastKnownRight = r
                if (c != null) lastKnownCase = c
            }
            return snapshot()
        }

        // Detect ONLY real numeric changes against the last known valid level of each channel
        // (ignoring transient null <-> same value when opening/closing the case or docking a bud)
        val leftChanged = l != null && lastKnownLeft != null && l != lastKnownLeft
        val rightChanged = r != null && lastKnownRight != null && r != lastKnownRight
        val caseChanged = c != null && lastKnownCase != null && c != lastKnownCase
        val realLevelChanged = leftChanged || rightChanged || caseChanged

        // First-time discovery of a previously unseen channel (e.g. first time case is opened):
        // backfill into the latest sample if recent, or record if interval elapsed, without
        // creating an artificial 2-second spike.
        val firstCaseSeen = c != null && lastKnownCase == null
        val firstLeftSeen = l != null && lastKnownLeft == null
        val firstRightSeen = r != null && lastKnownRight == null

        val effectiveIntervalMs = if (samples.size < 2) minOf(minIntervalMs, 60_000L) else minIntervalMs
        val intervalElapsed = (nowMs - last.timestampMs) >= effectiveIntervalMs

        if (realLevelChanged || intervalElapsed) {
            val sample = BatterySample(nowMs, l, r, c)
            samples.addLast(sample)
            while (samples.size > maxSamples) {
                samples.removeFirst()
            }
        } else if (firstCaseSeen || firstLeftSeen || firstRightSeen) {
            val updated = BatterySample(
                timestampMs = last.timestampMs,
                left = last.left ?: l,
                right = last.right ?: r,
                caseLevel = last.caseLevel ?: c
            )
            if (updated != last) {
                samples.removeLast()
                samples.addLast(updated)
            }
        }

        if (l != null) lastKnownLeft = l
        if (r != null) lastKnownRight = r
        if (c != null) lastKnownCase = c

        return snapshot()
    }

    @Synchronized
    fun clear() {
        samples.clear()
        activeDeviceKey = null
        lastKnownLeft = null
        lastKnownRight = null
        lastKnownCase = null
    }

    @Synchronized
    fun snapshot(): List<BatterySample> = samples.toList()

    /**
     * Returns delta (last - first) for a channel over the recorded history, or null if < 2 points.
     */
    @Synchronized
    fun deltaFor(selector: (BatterySample) -> Int?): Int? {
        val values = samples.mapNotNull(selector)
        if (values.size < 2) return null
        return values.last() - values.first()
    }

    companion object {
        fun serialize(samples: List<BatterySample>): String =
            samples.joinToString(";") { s ->
                "${s.timestampMs},${s.left ?: -1},${s.right ?: -1},${s.caseLevel ?: -1}"
            }

        fun deserialize(
            raw: String?,
            nowMs: Long = System.currentTimeMillis(),
            maxAgeMs: Long = 24L * 60L * 60L * 1000L
        ): List<BatterySample> {
            if (raw.isNullOrBlank()) return emptyList()
            val out = ArrayList<BatterySample>()
            for (token in raw.split(';')) {
                val parts = token.split(',')
                if (parts.size != 4) continue
                val ts = parts[0].toLongOrNull() ?: continue
                if (nowMs - ts > maxAgeMs) continue
                val l = parts[1].toIntOrNull()?.takeIf { it in 0..100 }
                val r = parts[2].toIntOrNull()?.takeIf { it in 0..100 }
                val c = parts[3].toIntOrNull()?.takeIf { it in 0..100 }
                if (l != null || r != null || c != null) {
                    out.add(BatterySample(ts, l, r, c))
                }
            }
            return out
        }
    }
}
