package com.zhiyuxue.app.ui.timer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhiyuxue.app.data.local.TimerSessionEntity
import com.zhiyuxue.app.ui.theme.SiteColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.max

enum class FocusPeriod(val label: String) {
    Day("日"),
    Week("周"),
    Month("月"),
    Custom("自定义")
}

data class FocusSlice(
    val label: String,
    val seconds: Long,
    val color: Color,
    val percent: Float
)

data class FocusAggResult(
    val slices: List<FocusSlice>,
    val totalSec: Long,
    val daySpan: Int,
    val rangeLabel: String
)

private val PIE_COLORS = listOf(
    Color(0xFF5B8FF9),
    Color(0xFF61DDAA),
    Color(0xFFF6BD16),
    Color(0xFF7262FD),
    Color(0xFF78D3F8),
    Color(0xFFFF9D4D),
    Color(0xFF9661BC),
    Color(0xFF008685),
    Color(0xFFE8684A),
    Color(0xFF6DC8EC)
)

private val OTHER_SLICE_COLOR = Color(0xFF90A4AE)

/** Keep top slices; merge the rest into「其他」so dense pies stay readable. */
fun collapseFocusSlices(slices: List<FocusSlice>, keepTop: Int): List<FocusSlice> {
    if (keepTop <= 0 || slices.size <= keepTop) return slices
    val head = slices.take(keepTop)
    val restSec = slices.drop(keepTop).sumOf { it.seconds }
    if (restSec <= 0L) return head
    val total = slices.sumOf { it.seconds }.coerceAtLeast(1L)
    return head + FocusSlice(
        label = "其他",
        seconds = restSec,
        color = OTHER_SLICE_COLOR,
        percent = restSec * 100f / total
    )
}

private val ZONE: ZoneId = ZoneId.of("Asia/Shanghai")
private val RANGE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

fun formatFocusDuration(sec: Long): String {
    val s = sec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    return when {
        h > 0 && m > 0 -> "${h}小时${m}分"
        h > 0 -> "${h}小时"
        m > 0 -> "${m}分钟"
        s > 0 -> "${s}秒"
        else -> "0分"
    }
}

fun focusWindow(
    period: FocusPeriod,
    anchor: LocalDate,
    customFrom: LocalDate = anchor,
    customTo: LocalDate = anchor
): Pair<LocalDate, LocalDate> {
    return when (period) {
        FocusPeriod.Day -> anchor to anchor
        FocusPeriod.Week -> {
            val start = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            start to start.plusDays(6)
        }
        FocusPeriod.Month -> {
            val start = anchor.withDayOfMonth(1)
            start to start.with(TemporalAdjusters.lastDayOfMonth())
        }
        FocusPeriod.Custom -> {
            val a = minOf(customFrom, customTo)
            val b = maxOf(customFrom, customTo)
            a to b
        }
    }
}

fun shiftFocusAnchor(period: FocusPeriod, anchor: LocalDate, delta: Int): LocalDate {
    return when (period) {
        FocusPeriod.Day -> anchor.plusDays(delta.toLong())
        FocusPeriod.Week -> anchor.plusWeeks(delta.toLong())
        FocusPeriod.Month -> anchor.plusMonths(delta.toLong())
        FocusPeriod.Custom -> anchor
    }
}

fun aggregateFocus(
    sessions: List<TimerSessionEntity>,
    period: FocusPeriod,
    anchor: LocalDate = LocalDate.now(ZONE),
    customFrom: LocalDate = anchor.withDayOfMonth(1),
    customTo: LocalDate = anchor
): FocusAggResult {
    val (from, to) = focusWindow(period, anchor, customFrom, customTo)
    val fromMs = from.atStartOfDay(ZONE).toInstant().toEpochMilli()
    val toMs = to.plusDays(1).atStartOfDay(ZONE).toInstant().toEpochMilli()
    val filtered = sessions.filter { it.endedAt >= fromMs && it.endedAt < toMs }
    val total = filtered.sumOf { it.durationSec.toLong() }
    val grouped = filtered
        .groupBy { it.label.ifBlank { "专注" } }
        .mapValues { (_, list) -> list.sumOf { it.durationSec.toLong() } }
        .entries
        .sortedByDescending { it.value }
    val slices = grouped.mapIndexed { index, (label, sec) ->
        val pct = if (total > 0) (sec * 100f / total) else 0f
        FocusSlice(
            label = label,
            seconds = sec,
            color = PIE_COLORS[index % PIE_COLORS.size],
            percent = pct
        )
    }
    val daySpan = max(1, (to.toEpochDay() - from.toEpochDay() + 1).toInt())
    val rangeLabel = when (period) {
        FocusPeriod.Day -> from.format(RANGE_FMT)
        else -> "${from.format(RANGE_FMT)} ~ ${to.format(RANGE_FMT)}"
    }
    return FocusAggResult(
        slices = slices,
        totalSec = total,
        daySpan = daySpan,
        rangeLabel = rangeLabel
    )
}

@Composable
fun FocusPieChart(
    slices: List<FocusSlice>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 0.dp
) {
    Canvas(modifier) {
        val dim = size.minDimension
        val topLeft = Offset(
            (size.width - dim) / 2f,
            (size.height - dim) / 2f
        )
        val arcSize = Size(dim, dim)
        val donut = strokeWidth > 0.dp
        if (slices.isEmpty() || slices.all { it.seconds <= 0 }) {
            if (donut) {
                drawArc(
                    color = SiteColors.line,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth.toPx()),
                    size = arcSize,
                    topLeft = topLeft
                )
            } else {
                drawCircle(color = SiteColors.line, radius = dim / 2f)
            }
            return@Canvas
        }
        var start = -90f
        slices.forEach { slice ->
            val sweep = (slice.percent / 100f) * 360f
            if (sweep <= 0f) return@forEach
            if (donut) {
                drawArc(
                    color = slice.color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = strokeWidth.toPx()),
                    size = arcSize,
                    topLeft = topLeft
                )
            } else {
                drawArc(
                    color = slice.color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = true,
                    size = arcSize,
                    topLeft = topLeft
                )
            }
            start += sweep
        }
    }
}

@Composable
fun FocusSliceLegend(
    slices: List<FocusSlice>,
    modifier: Modifier = Modifier,
    maxItems: Int = Int.MAX_VALUE
) {
    val shown = slices.take(maxItems)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.chunked(2).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { slice ->
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(slice.color)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                slice.label,
                                fontSize = 12.sp,
                                color = SiteColors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${formatFocusDuration(slice.seconds)}  ${"%.1f".format(slice.percent)}%",
                                fontSize = 11.sp,
                                color = SiteColors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun FocusSummaryTotals(totalSec: Long, daySpan: Int, modifier: Modifier = Modifier) {
    val avg = if (daySpan > 0) totalSec / daySpan else totalSec
    Text(
        "总计: ${formatFocusDuration(totalSec)}  日均: ${formatFocusDuration(avg)}",
        fontSize = 12.sp,
        color = SiteColors.muted,
        modifier = modifier,
        fontWeight = FontWeight.Medium
    )
}
