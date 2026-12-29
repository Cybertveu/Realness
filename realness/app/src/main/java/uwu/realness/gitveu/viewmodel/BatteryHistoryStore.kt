package uwu.realness.gitveu.viewmodel

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide persistent battery history store backed by SharedPreferences (per device MAC).
 * Survives MainActivity recreation, app restarts, and reconnects, and prunes samples older than 24h.
 */
class BatteryHistoryStore(context: Context) {

    companion object {
        private const val PREFS_NAME = "realness_battery_history"
        private const val KEY_PREFIX = "hist_"
        private const val KEY_ACTIVE_MAC = "active_mac"
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val tracker = BatteryHistoryTracker(
        maxSamples = 96,
        minIntervalMs = 3 * 60_000L,
        mergeWindowMs = 5_000L
    )

    private var currentMac: String? = prefs.getString(KEY_ACTIVE_MAC, null)
    private val _history = MutableStateFlow<List<BatterySample>>(emptyList())
    val history: StateFlow<List<BatterySample>> = _history.asStateFlow()

    init {
        currentMac?.let { loadForDevice(it) }
    }

    @Synchronized
    fun loadForDevice(mac: String?) {
        if (mac.isNullOrBlank()) {
            currentMac = null
            tracker.clear()
            _history.value = emptyList()
            return
        }
        if (mac.equals(currentMac, ignoreCase = true) && tracker.snapshot().isNotEmpty()) {
            return
        }
        currentMac = mac
        val raw = prefs.getString(KEY_PREFIX + mac.uppercase(), null)
        val restored = BatteryHistoryTracker.deserialize(raw)
        tracker.restore(mac, restored)
        _history.value = tracker.snapshot()
        prefs.edit().putString(KEY_ACTIVE_MAC, mac).apply()
    }

    @Synchronized
    fun record(
        mac: String?,
        leftLevel: Int,
        rightLevel: Int,
        caseLevel: Int,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (mac.isNullOrBlank()) return
        if (!mac.equals(currentMac, ignoreCase = true)) {
            loadForDevice(mac)
        }
        val prev = tracker.snapshot()
        val updated = tracker.record(mac, leftLevel, rightLevel, caseLevel, nowMs)
        if (updated != prev) {
            _history.value = updated
            prefs.edit()
                .putString(KEY_ACTIVE_MAC, mac)
                .putString(KEY_PREFIX + mac.uppercase(), BatteryHistoryTracker.serialize(updated))
                .apply()
        }
    }

    @Synchronized
    fun clear(mac: String? = currentMac) {
        val target = mac ?: currentMac
        tracker.clear()
        _history.value = emptyList()
        if (!target.isNullOrBlank()) {
            prefs.edit().remove(KEY_PREFIX + target.uppercase()).apply()
        }
    }
}
