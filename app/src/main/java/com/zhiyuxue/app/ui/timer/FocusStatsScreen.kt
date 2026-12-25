package com.zhiyuxue.app.ui.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteCard
import com.zhiyuxue.app.ui.components.SiteDatePickerDialog
import com.zhiyuxue.app.ui.components.SiteSegment
import com.zhiyuxue.app.ui.components.SiteTopBar
import com.zhiyuxue.app.ui.components.siteClickable
import com.zhiyuxue.app.ui.theme.SiteColors
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val ZONE: ZoneId = ZoneId.of("Asia/Shanghai")
private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

@Composable
fun FocusStatsScreen(
    viewModel: FocusStatsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val periods = FocusPeriod.entries
    val pagerState = rememberPagerState(
        initialPage = periods.indexOf(state.period).coerceAtLeast(0),
        pageCount = { periods.size }
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.settledPage) {
        periods.getOrNull(pagerState.settledPage)?.let(viewModel::setPeriod)
    }

    Column(Modifier.fillMaxSize()) {
        SiteTopBar(
            title = "专注时长分布",
            leading = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = SiteColors.muted
                    )
                }
            }
        )

        SiteSegment(
            options = periods.map { it.label },
            selected = pagerState.currentPage,
            selectedFraction = pagerState.currentPage + pagerState.currentPageOffsetFraction
        ) { index ->
            scope.launch { pagerState.animateScrollToPage(index) }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            verticalAlignment = Alignment.Top
        ) { page ->
            val period = periods[page]
            val agg = remember(
                state.sessions,
                period,
                state.anchor,
                state.customFrom,
                state.customTo
            ) {
                aggregateFocus(
                    sessions = state.sessions,
                    period = period,
                    anchor = state.anchor,
                    customFrom = state.customFrom,
                    customTo = state.customTo
                )
            }
            FocusPeriodPage(
                period = period,
                agg = agg,
                customFrom = state.customFrom,
                customTo = state.customTo,
                onShift = viewModel::shift,
                onCustomFrom = viewModel::setCustomFrom,
                onCustomTo = viewModel::setCustomTo
            )
        }
    }
}

@Composable
private fun FocusPeriodPage(
    period: FocusPeriod,
    agg: FocusAggResult,
    customFrom: LocalDate,
    customTo: LocalDate,
    onShift: (Int) -> Unit,
    onCustomFrom: (Int, Int, Int) -> Unit,
    onCustomTo: (Int, Int, Int) -> Unit
) {
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SiteCard {
                Column(Modifier.fillMaxWidth()) {
                    if (period == FocusPeriod.Custom) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DateChip(
                                label = "起",
                                value = customFrom.format(DATE_FMT),
                                modifier = Modifier.weight(1f),
                                onClick = { pickStart = true }
                            )
                            Text("至", fontSize = 12.sp, color = SiteColors.muted)
                            DateChip(
                                label = "止",
                                value = customTo.format(DATE_FMT),
                                modifier = Modifier.weight(1f),
                                onClick = { pickEnd = true }
                            )
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                agg.rangeLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SiteColors.ink,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onShift(-1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.ChevronLeft,
                                        contentDescription = "上一段",
                                        tint = SiteColors.muted
                                    )
                                }
                                IconButton(
                                    onClick = { onShift(1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.ChevronRight,
                                        contentDescription = "下一段",
                                        tint = SiteColors.muted
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val pieSlices = remember(agg.slices) {
                        collapseFocusSlices(agg.slices, keepTop = 7)
                    }
                    FocusPieChart(
                        slices = pieSlices,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .align(Alignment.CenterHorizontally)
                    )
                    Spacer(Modifier.height(10.dp))
                    FocusSummaryTotals(
                        totalSec = agg.totalSec,
                        daySpan = agg.daySpan,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }
        }

        item {
            SiteCard {
                if (agg.slices.isEmpty()) {
                    Muted("该时段暂无专注记录")
                } else {
                    // Full breakdown below; pie itself uses collapsed「其他」.
                    FocusSliceLegend(slices = agg.slices)
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (pickStart) {
        SiteDatePickerDialog(
            initialMillis = customFrom.atStartOfDay(ZONE).toInstant().toEpochMilli(),
            onDismiss = { pickStart = false },
            onConfirm = { y, m, d ->
                onCustomFrom(y, m + 1, d)
                pickStart = false
            }
        )
    }
    if (pickEnd) {
        SiteDatePickerDialog(
            initialMillis = customTo.atStartOfDay(ZONE).toInstant().toEpochMilli(),
            onDismiss = { pickEnd = false },
            onConfirm = { y, m, d ->
                onCustomTo(y, m + 1, d)
                pickEnd = false
            }
        )
    }
}

@Composable
private fun DateChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier
            .siteClickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Text(label, fontSize = 11.sp, color = SiteColors.muted)
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = SiteColors.accent
        )
    }
}
