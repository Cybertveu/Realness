package uwu.realness.gitveu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import uwu.realness.gitveu.R
import uwu.realness.gitveu.viewmodel.BatterySample
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class HistoryChannel { LEFT, RIGHT, CASE }

@Composable
fun UseTimeCard(
    leftMinutes: Int?,
    rightMinutes: Int?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.use_time_total),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leftMinutes != null) {
                    UseTimeSideItem(
                        badge = "L",
                        minutes = leftMinutes,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rightMinutes != null) {
                    UseTimeSideItem(
                        badge = "R",
                        minutes = rightMinutes,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun UseTimeSideItem(
    badge: String,
    minutes: Int,
    modifier: Modifier = Modifier
) {
    val hours = minutes / 60
    val mins = minutes % 60
    val formatted = if (hours > 0) {
        stringResource(R.string.use_time_format_hm, hours, mins)
    } else {
        stringResource(R.string.use_time_format_m, mins)
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Text(
            text = formatted,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

/**
 * Interactive Material 3 Expressive battery drain chart (L / R / Case, last 24h):
 * - Y-axis ticks (100% / 50% / 0%) with subtle dashed grid
 * - Smooth clamped cubic curves + soft gradient area fill
 * - Tap/drag scrubbing to inspect exact timestamp & percentages
 * - Clickable channel filter chips to focus Left / Right / Case
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BatteryHistoryCard(
    samples: List<BatterySample>,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (samples.isEmpty()) return

    val leftColor = MaterialTheme.colorScheme.primary
    val rightColor = MaterialTheme.colorScheme.tertiary
    val caseColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val cursorColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainer

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var focusedChannel by remember { mutableStateOf<HistoryChannel?>(null) }
    var inspectedIndex by remember(samples.size) { mutableStateOf<Int?>(null) }

    val inspectedSample = inspectedIndex?.let { idx -> samples.getOrNull(idx) }

    fun formatChannelSummary(selector: (BatterySample) -> Int?): String? {
        if (inspectedSample != null) {
            val v = selector(inspectedSample) ?: return null
            return "$v%"
        }
        val vals = samples.mapNotNull(selector)
        if (vals.isEmpty()) return null
        val latest = vals.last()
        if (vals.size < 2) return "$latest%"
        val diff = latest - vals.first()
        return when {
            diff == 0 -> "$latest%"
            diff > 0 -> "$latest% (+$diff%)"
            else -> "$latest% ($diff%)"
        }
    }

    val leftSummary = formatChannelSummary { it.left }
    val rightSummary = formatChannelSummary { it.right }
    val caseSummary = formatChannelSummary { it.caseLevel }

    val spanMs = (samples.last().timestampMs - samples.first().timestampMs).coerceAtLeast(0L)
    val spanMinutes = (spanMs / 60_000L).toInt()
    val subtitleText = when {
        inspectedSample != null -> timeFmt.format(Date(inspectedSample.timestampMs))
        samples.size < 2 -> stringResource(R.string.battery_history_collecting)
        spanMinutes >= 60 -> stringResource(R.string.use_time_format_hm, spanMinutes / 60, spanMinutes % 60)
        spanMinutes >= 1 -> stringResource(R.string.use_time_format_m, spanMinutes)
        else -> "${timeFmt.format(Date(samples.first().timestampMs))} – ${timeFmt.format(Date(samples.last().timestampMs))}"
    }

    // Pick which channel gets the soft gradient area fill (focused one, or the one with the largest change)
    val areaChannel: HistoryChannel? = focusedChannel ?: run {
        val deltas = listOf(
            HistoryChannel.LEFT to samples.mapNotNull { it.left },
            HistoryChannel.RIGHT to samples.mapNotNull { it.right },
            HistoryChannel.CASE to samples.mapNotNull { it.caseLevel }
        ).filter { it.second.size >= 2 }
        deltas.maxByOrNull { abs(it.second.last() - it.second.first()) }?.first
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = surfaceColor,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.battery_history_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = if (inspectedSample != null) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (inspectedSample != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                TextButton(onClick = {
                    inspectedIndex = null
                    focusedChannel = null
                    onClear()
                }) {
                    Text(
                        text = stringResource(R.string.battery_history_clear),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (samples.size >= 2) {
                val tStart = samples.first().timestampMs
                val tEnd = samples.last().timestampMs
                val tSpan = (tEnd - tStart).coerceAtLeast(1L).toFloat()

                fun nearestSampleIndex(xPx: Float, widthPx: Float, padX: Float): Int {
                    val drawW = (widthPx - padX * 2f).coerceAtLeast(1f)
                    val frac = ((xPx - padX) / drawW).coerceIn(0f, 1f)
                    val targetTs = tStart + (frac * tSpan).toLong()
                    var bestIdx = 0
                    var bestDist = Long.MAX_VALUE
                    for (i in samples.indices) {
                        val d = abs(samples[i].timestampMs - targetTs)
                        if (d < bestDist) {
                            bestDist = d
                            bestIdx = i
                        }
                    }
                    return bestIdx
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Y-axis percentage scale
                    Column(
                        modifier = Modifier
                            .width(34.dp)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        listOf("100%", "50%", "0%").forEach { tick ->
                            Text(
                                text = tick,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = 8.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(samples) {
                                    detectTapGestures { offset ->
                                        val padX = 6.dp.toPx()
                                        val idx = nearestSampleIndex(offset.x, size.width.toFloat(), padX)
                                        inspectedIndex = if (inspectedIndex == idx) null else idx
                                    }
                                }
                                .pointerInput(samples) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            val padX = 6.dp.toPx()
                                            inspectedIndex = nearestSampleIndex(offset.x, size.width.toFloat(), padX)
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            val padX = 6.dp.toPx()
                                            inspectedIndex = nearestSampleIndex(change.position.x, size.width.toFloat(), padX)
                                        }
                                    )
                                }
                        ) {
                            val padX = 6.dp.toPx()
                            val padY = 8.dp.toPx()
                            val drawW = (size.width - padX * 2f).coerceAtLeast(1f)
                            val drawH = (size.height - padY * 2f).coerceAtLeast(1f)
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                            // Subtle horizontal reference grid lines (100%, 50%, 0%)
                            listOf(0f, 0.5f, 1f).forEachIndexed { i, frac ->
                                val y = padY + frac * drawH
                                drawLine(
                                    color = gridColor,
                                    start = Offset(padX, y),
                                    end = Offset(padX + drawW, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = if (i == 2) null else dashEffect
                                )
                            }

                            fun xFor(ts: Long): Float = padX + ((ts - tStart) / tSpan) * drawW
                            fun yFor(pct: Int): Float = padY + (1f - (pct.coerceIn(0, 100) / 100f)) * drawH

                            fun drawSeries(
                                channel: HistoryChannel,
                                baseColor: Color,
                                selector: (BatterySample) -> Int?
                            ) {
                                val pts = samples.mapNotNull { s ->
                                    val v = selector(s) ?: return@mapNotNull null
                                    Offset(xFor(s.timestampMs), yFor(v))
                                }
                                if (pts.isEmpty()) return

                                val isDimmed = focusedChannel != null && focusedChannel != channel
                                val lineAlpha = if (isDimmed) 0.18f else 1f
                                val strokeColor = baseColor.copy(alpha = lineAlpha)
                                val strokeWidth = if (focusedChannel == channel) 2.75.dp.toPx() else 2.2.dp.toPx()

                                if (pts.size == 1) {
                                    drawCircle(color = strokeColor, radius = 3.5.dp.toPx(), center = pts.first())
                                    return
                                }

                                // Smooth horizontal-tangent cubic curve (prevents vertical overshoot)
                                val linePath = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 0 until pts.lastIndex) {
                                        val p0 = pts[i]
                                        val p1 = pts[i + 1]
                                        val midX = (p0.x + p1.x) * 0.5f
                                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                    }
                                }

                                if (!isDimmed && areaChannel == channel) {
                                    val fillPath = Path().apply {
                                        addPath(linePath)
                                        lineTo(pts.last().x, padY + drawH)
                                        lineTo(pts.first().x, padY + drawH)
                                        close()
                                    }
                                    drawPath(
                                        path = fillPath,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                baseColor.copy(alpha = 0.22f),
                                                baseColor.copy(alpha = 0.0f)
                                            ),
                                            startY = padY,
                                            endY = padY + drawH
                                        )
                                    )
                                }

                                drawPath(
                                    path = linePath,
                                    color = strokeColor,
                                    style = Stroke(
                                        width = strokeWidth,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )

                                // End dot with subtle surface halo
                                val lastPt = pts.last()
                                drawCircle(color = surfaceColor, radius = 4.dp.toPx(), center = lastPt)
                                drawCircle(color = strokeColor, radius = 2.8.dp.toPx(), center = lastPt)
                            }

                            // Draw case first, then unfocused buds, then focused channel on top
                            val ordered = listOf(
                                Triple(HistoryChannel.CASE, caseColor) { s: BatterySample -> s.caseLevel },
                                Triple(HistoryChannel.RIGHT, rightColor) { s: BatterySample -> s.right },
                                Triple(HistoryChannel.LEFT, leftColor) { s: BatterySample -> s.left }
                            ).sortedBy { if (it.first == focusedChannel) 1 else 0 }

                            ordered.forEach { (ch, col, sel) -> drawSeries(ch, col, sel) }

                            // Active inspection cursor + highlighted sample points
                            if (inspectedSample != null) {
                                val cx = xFor(inspectedSample.timestampMs)
                                drawLine(
                                    color = cursorColor,
                                    start = Offset(cx, padY),
                                    end = Offset(cx, padY + drawH),
                                    strokeWidth = 1.25.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                                ordered.forEach { (ch, col, sel) ->
                                    if (focusedChannel != null && focusedChannel != ch) return@forEach
                                    val v = sel(inspectedSample) ?: return@forEach
                                    val pt = Offset(cx, yFor(v))
                                    drawCircle(color = surfaceColor, radius = 5.5.dp.toPx(), center = pt)
                                    drawCircle(color = col, radius = 3.8.dp.toPx(), center = pt)
                                }
                            }
                        }
                    }
                }

                // X-axis time labels (start · middle · end), aligned with plot area
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 42.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val tMid = tStart + (tEnd - tStart) / 2L
                    listOf(tStart, tMid, tEnd).forEach { ts ->
                        Text(
                            text = timeFmt.format(Date(ts)),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            // Interactive channel filter chips (tap to focus a single line, tap again to show all)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (leftSummary != null) {
                    HistoryLegendChip(
                        color = leftColor,
                        label = stringResource(R.string.battery_history_left, leftSummary),
                        selected = focusedChannel == HistoryChannel.LEFT,
                        dimmed = focusedChannel != null && focusedChannel != HistoryChannel.LEFT,
                        onClick = {
                            focusedChannel = if (focusedChannel == HistoryChannel.LEFT) null else HistoryChannel.LEFT
                        }
                    )
                }
                if (rightSummary != null) {
                    HistoryLegendChip(
                        color = rightColor,
                        label = stringResource(R.string.battery_history_right, rightSummary),
                        selected = focusedChannel == HistoryChannel.RIGHT,
                        dimmed = focusedChannel != null && focusedChannel != HistoryChannel.RIGHT,
                        onClick = {
                            focusedChannel = if (focusedChannel == HistoryChannel.RIGHT) null else HistoryChannel.RIGHT
                        }
                    )
                }
                if (caseSummary != null) {
                    HistoryLegendChip(
                        color = caseColor,
                        label = stringResource(R.string.battery_history_case, caseSummary),
                        selected = focusedChannel == HistoryChannel.CASE,
                        dimmed = focusedChannel != null && focusedChannel != HistoryChannel.CASE,
                        onClick = {
                            focusedChannel = if (focusedChannel == HistoryChannel.CASE) null else HistoryChannel.CASE
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryLegendChip(
    color: Color,
    label: String,
    selected: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit
) {
    val bg = when {
        selected -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        selected -> MaterialTheme.colorScheme.onSecondaryContainer
        dimmed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        color = bg,
        shape = CircleShape,
        border = if (selected) BorderStroke(1.dp, color.copy(alpha = 0.6f)) else null,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (dimmed) color.copy(alpha = 0.4f) else color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = fg
            )
        }
    }
}
