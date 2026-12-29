package uwu.realness.gitveu.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import uwu.realness.gitveu.R
import uwu.realness.gitveu.viewmodel.BatterySample
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
 * Compact Material 3 Expressive persistent battery drain history chart (L / R / Case, last 24h).
 */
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
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    fun formatChannelSummary(selector: (BatterySample) -> Int?): String? {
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

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (samples.size < 2) {
                            stringResource(R.string.battery_history_collecting)
                        } else {
                            stringResource(R.string.battery_history_samples, samples.size)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                }
                TextButton(onClick = onClear) {
                    Text(
                        text = stringResource(R.string.battery_history_clear),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (samples.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                ) {
                    val padX = 4.dp.toPx()
                    val padY = 5.dp.toPx()
                    val drawW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val drawH = (size.height - padY * 2f).coerceAtLeast(1f)
                    val tStart = samples.first().timestampMs
                    val tSpan = (samples.last().timestampMs - tStart).coerceAtLeast(1L).toFloat()

                    // Horizontal reference grid lines (100%, 50%, 0%)
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = padY + frac * drawH
                        drawLine(
                            color = gridColor,
                            start = Offset(padX, y),
                            end = Offset(padX + drawW, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    fun drawSeries(color: Color, selector: (BatterySample) -> Int?) {
                        val pts = samples.mapNotNull { s ->
                            val v = selector(s) ?: return@mapNotNull null
                            val x = padX + ((s.timestampMs - tStart) / tSpan) * drawW
                            val y = padY + (1f - (v.coerceIn(0, 100) / 100f)) * drawH
                            Offset(x, y)
                        }
                        if (pts.isEmpty()) return
                        if (pts.size == 1) {
                            drawCircle(color = color, radius = 3.dp.toPx(), center = pts.first())
                            return
                        }
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 1 until pts.size) {
                                lineTo(pts[i].x, pts[i].y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        drawCircle(color = color, radius = 2.5.dp.toPx(), center = pts.last())
                    }

                    drawSeries(caseColor) { it.caseLevel }
                    drawSeries(rightColor) { it.right }
                    drawSeries(leftColor) { it.left }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = timeFmt.format(Date(samples.first().timestampMs)),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                    Text(
                        text = timeFmt.format(Date(samples.last().timestampMs)),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leftSummary != null) {
                    HistoryLegendChip(
                        color = leftColor,
                        label = stringResource(R.string.battery_history_left, leftSummary)
                    )
                }
                if (rightSummary != null) {
                    HistoryLegendChip(
                        color = rightColor,
                        label = stringResource(R.string.battery_history_right, rightSummary)
                    )
                }
                if (caseSummary != null) {
                    HistoryLegendChip(
                        color = caseColor,
                        label = stringResource(R.string.battery_history_case, caseSummary)
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryLegendChip(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
