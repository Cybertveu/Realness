package uwu.realness.gitveu.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import uwu.realness.gitveu.R
import uwu.realness.gitveu.RealnessApp
import uwu.realness.gitveu.protocol.BudsProtocol
import uwu.realness.gitveu.ui.MainActivity

class RealnessCompactWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_CYCLE_ANC = "uwu.realness.gitveu.widget.ACTION_CYCLE_ANC"
        const val ACTION_COMPACT_REFRESH = "uwu.realness.gitveu.widget.ACTION_COMPACT_REFRESH"

        private const val MEDIUM_MIN_WIDTH_DP = 205
        private const val WIDE_MIN_WIDTH_DP = 285

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, RealnessCompactWidgetProvider::class.java))
            if (ids.isEmpty()) return
            for (id in ids) {
                mgr.updateAppWidget(id, buildViewsForWidget(context, mgr, id))
            }
        }

        fun buildViewsForWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int): RemoteViews {
            val snap = WidgetStateStore.loadSnapshot(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                return buildResponsiveViewsApi31(context, snap)
            }
            val minWidthDp = mgr.getAppWidgetOptions(appWidgetId)
                ?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                ?.takeIf { it > 0 }
                ?: 250
            return buildViewsForWidth(context, snap, minWidthDp)
        }

        fun buildViews(context: Context): RemoteViews {
            val snap = WidgetStateStore.loadSnapshot(context)
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                buildResponsiveViewsApi31(context, snap)
            } else {
                buildViewsForWidth(context, snap, 290)
            }
        }

        @RequiresApi(Build.VERSION_CODES.S)
        private fun buildResponsiveViewsApi31(
            context: Context,
            snap: WidgetStateStore.WidgetSnapshot
        ): RemoteViews {
            val narrow = buildSingleLayoutViews(
                context = context,
                snap = snap,
                layoutRes = R.layout.widget_realness_compact_narrow,
                ringDp = 26f,
                singleRingDp = 30f,
                ancIconDp = 18f,
                showCaseTime = false
            )
            val medium = buildSingleLayoutViews(
                context = context,
                snap = snap,
                layoutRes = R.layout.widget_realness_compact_medium,
                ringDp = 28f,
                singleRingDp = 32f,
                ancIconDp = 19f,
                showCaseTime = true
            )
            val wide = buildSingleLayoutViews(
                context = context,
                snap = snap,
                layoutRes = R.layout.widget_realness_compact,
                ringDp = 28f,
                singleRingDp = 34f,
                ancIconDp = 20f,
                showCaseTime = true
            )
            return RemoteViews(
                mapOf(
                    SizeF(60f, 32f) to narrow,
                    SizeF(MEDIUM_MIN_WIDTH_DP.toFloat(), 32f) to medium,
                    SizeF(WIDE_MIN_WIDTH_DP.toFloat(), 32f) to wide
                )
            )
        }

        private fun buildViewsForWidth(
            context: Context,
            snap: WidgetStateStore.WidgetSnapshot,
            minWidthDp: Int
        ): RemoteViews = when {
            minWidthDp < MEDIUM_MIN_WIDTH_DP -> buildSingleLayoutViews(
                context = context,
                snap = snap,
                layoutRes = R.layout.widget_realness_compact_narrow,
                ringDp = 26f,
                singleRingDp = 30f,
                ancIconDp = 18f,
                showCaseTime = false
            )
            minWidthDp < WIDE_MIN_WIDTH_DP -> buildSingleLayoutViews(
                context = context,
                snap = snap,
                layoutRes = R.layout.widget_realness_compact_medium,
                ringDp = 28f,
                singleRingDp = 32f,
                ancIconDp = 19f,
                showCaseTime = true
            )
            else -> buildSingleLayoutViews(
                context = context,
                snap = snap,
                layoutRes = R.layout.widget_realness_compact,
                ringDp = 28f,
                singleRingDp = 34f,
                ancIconDp = 20f,
                showCaseTime = true
            )
        }

        private fun buildSingleLayoutViews(
            context: Context,
            snap: WidgetStateStore.WidgetSnapshot,
            @LayoutRes layoutRes: Int,
            ringDp: Float,
            singleRingDp: Float,
            ancIconDp: Float,
            showCaseTime: Boolean
        ): RemoteViews {
            val rv = RemoteViews(context.packageName, layoutRes)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context, 200, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.widget_compact_root, openPi)

            val refreshIntent = Intent(context, RealnessCompactWidgetProvider::class.java).apply {
                action = ACTION_COMPACT_REFRESH
            }
            val refreshPi = PendingIntent.getBroadcast(
                context, 202, refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.widget_compact_case_card, refreshPi)

            if (snap.isSingleBattery) {
                rv.setViewVisibility(R.id.widget_compact_tws_group, View.GONE)
                rv.setViewVisibility(R.id.widget_compact_single_group, View.VISIBLE)
                val title = snap.deviceName?.takeIf { it.isNotBlank() } ?: context.getString(R.string.app_name)
                rv.setTextViewText(R.id.widget_compact_single_name, title)
                rv.setTextViewText(
                    R.id.widget_compact_single_val,
                    if (snap.leftLevel in 0..100) "${snap.leftLevel}%" else "—"
                )
                rv.setImageViewBitmap(
                    R.id.widget_compact_single_ring,
                    WidgetRingRenderer.renderBatteryRing(
                        context = context,
                        level = snap.leftLevel,
                        charging = snap.leftCharging,
                        dimmed = !snap.connected,
                        glyphRes = R.drawable.ic_widget_headset,
                        sizeDp = singleRingDp
                    )
                )
            } else {
                rv.setViewVisibility(R.id.widget_compact_tws_group, View.VISIBLE)
                rv.setViewVisibility(R.id.widget_compact_single_group, View.GONE)

                rv.setImageViewBitmap(
                    R.id.widget_compact_left_ring,
                    WidgetRingRenderer.renderBatteryRing(
                        context = context,
                        level = snap.leftLevel,
                        charging = snap.leftCharging,
                        dimmed = !snap.connected,
                        glyphRes = R.drawable.ic_widget_bud_left,
                        sizeDp = ringDp
                    )
                )
                rv.setTextViewText(
                    R.id.widget_compact_left_val,
                    if (snap.leftLevel in 0..100) "${snap.leftLevel}%" else "—"
                )

                rv.setImageViewBitmap(
                    R.id.widget_compact_right_ring,
                    WidgetRingRenderer.renderBatteryRing(
                        context = context,
                        level = snap.rightLevel,
                        charging = snap.rightCharging,
                        dimmed = !snap.connected,
                        glyphRes = R.drawable.ic_widget_bud_right,
                        sizeDp = ringDp
                    )
                )
                rv.setTextViewText(
                    R.id.widget_compact_right_val,
                    if (snap.rightLevel in 0..100) "${snap.rightLevel}%" else "—"
                )

                val liveCase = snap.caseLevel in 0..100
                val displayCaseLvl = when {
                    liveCase -> snap.caseLevel
                    snap.lastCaseLevel != null -> snap.lastCaseLevel
                    else -> -1
                }
                rv.setImageViewBitmap(
                    R.id.widget_compact_case_ring,
                    WidgetRingRenderer.renderBatteryRing(
                        context = context,
                        level = displayCaseLvl,
                        charging = liveCase && snap.caseCharging,
                        dimmed = !liveCase,
                        glyphRes = R.drawable.ic_widget_case,
                        sizeDp = ringDp
                    )
                )
                if (liveCase) {
                    rv.setTextViewText(R.id.widget_compact_case_val, "${snap.caseLevel}%")
                    rv.setViewVisibility(R.id.widget_compact_case_time, View.GONE)
                } else if (snap.lastCaseLevel != null && snap.lastCaseTimeMs != null) {
                    rv.setTextViewText(R.id.widget_compact_case_val, "${snap.lastCaseLevel}%")
                    if (showCaseTime) {
                        rv.setTextViewText(
                            R.id.widget_compact_case_time,
                            WidgetStateStore.formatShortRelativeTime(context, snap.lastCaseTimeMs)
                        )
                        rv.setViewVisibility(R.id.widget_compact_case_time, View.VISIBLE)
                    } else {
                        rv.setViewVisibility(R.id.widget_compact_case_time, View.GONE)
                    }
                } else {
                    rv.setTextViewText(R.id.widget_compact_case_val, "—")
                    rv.setViewVisibility(R.id.widget_compact_case_time, View.GONE)
                }
            }

            if (snap.supportsAnc) {
                rv.setViewVisibility(R.id.widget_compact_anc_btn, View.VISIBLE)
                val isActive = snap.ancMode == BudsProtocol.AncMode.NOISE_REDUCTION ||
                    snap.ancMode == BudsProtocol.AncMode.ADAPTIVE ||
                    snap.ancMode == BudsProtocol.AncMode.TRANSPARENCY
                val fg = ContextCompat.getColor(
                    context,
                    if (isActive) R.color.widget_on_primary_container else R.color.widget_on_surface_variant
                )
                rv.setInt(
                    R.id.widget_compact_anc_btn,
                    "setBackgroundResource",
                    if (isActive) R.drawable.widget_pill_selected else R.drawable.widget_pill_normal
                )
                rv.setImageViewBitmap(
                    R.id.widget_compact_anc_icon,
                    WidgetRingRenderer.renderTintedIcon(context, WidgetRingRenderer.ancIconRes(snap.ancMode), fg, ancIconDp)
                )
                val cycleIntent = Intent(context, RealnessCompactWidgetProvider::class.java).apply {
                    action = ACTION_CYCLE_ANC
                }
                val cyclePi = PendingIntent.getBroadcast(
                    context, 201, cycleIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                rv.setOnClickPendingIntent(R.id.widget_compact_anc_btn, cyclePi)
            } else {
                rv.setViewVisibility(R.id.widget_compact_anc_btn, View.GONE)
            }

            return rv
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViewsForWidget(context, appWidgetManager, id))
        }
        val app = RealnessApp.from(context)
        app.runBroadcastSync(goAsync()) {
            app.syncWidgetFromActiveDevice()
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        appWidgetManager.updateAppWidget(appWidgetId, buildViewsForWidget(context, appWidgetManager, appWidgetId))
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val app = RealnessApp.from(context)
        if (!app.hasAnyWidgets()) app.cancelPeriodicWidgetSync()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val cycleAnc = when (intent.action) {
            ACTION_CYCLE_ANC -> true
            ACTION_COMPACT_REFRESH -> false
            else -> return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                RealnessApp.from(context).executeWidgetAction(targetAnc = null, cycleAnc = cycleAnc)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
