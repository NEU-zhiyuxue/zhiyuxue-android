package com.zhiyuxue.app.ui.jw

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhiyuxue.app.data.jw.CourseItem
import com.zhiyuxue.app.data.jw.TeachingWeek
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteButton
import com.zhiyuxue.app.ui.components.siteClickable
import com.zhiyuxue.app.ui.theme.SiteColors
import kotlinx.coroutines.launch

private const val Sections = 12
private val SectionHeight = 48.dp
private val TimeColWidth = 28.dp

@Composable
fun CourseSchedulePane(
    viewModel: JwScheduleViewModel,
    onNeedJwLogin: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val vScroll = rememberScrollState()
    val weekListState = rememberLazyListState()
    val weekRange = remember(state.payload.term, state.selectedWeek) {
        TeachingWeek.weekRangeLabel(state.payload.term, state.selectedWeek)
    }

    // Initial position only — do not re-center on every week tap (that flashes the row)
    LaunchedEffect(state.maxWeek) {
        if (state.maxWeek <= 0) return@LaunchedEffect
        val index = (state.selectedWeek - 1).coerceIn(0, state.maxWeek - 1)
        weekListState.scrollToItem(index)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    state.payload.termName?.takeIf { it.isNotBlank() }
                        ?: state.payload.term.ifBlank { "课表" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SiteColors.ink
                )
                Muted("第 ${state.selectedWeek} 周 · $weekRange · ${state.weekCourses.size} 门课")
            }
            Box(
                Modifier
                    .size(36.dp)
                    .siteClickable(enabled = !state.refreshing) { viewModel.refresh() },
                contentAlignment = Alignment.Center
            ) {
                if (state.refreshing) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = SiteColors.accent, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Refresh, "刷新", tint = SiteColors.muted, modifier = Modifier.size(20.dp))
                }
            }
        }

        WeekPicker(
            selected = state.selectedWeek,
            maxWeek = state.maxWeek,
            listState = weekListState,
            onSelect = viewModel::selectWeek
        )

        if (state.needLogin || state.error != null) {
            ErrorOrAuthBanner(
                text = state.error ?: state.hint ?: "教务鉴权失效，请重新登录",
                showRetry = state.error != null,
                onRetry = { viewModel.refresh() },
                onLogin = onNeedJwLogin
            )
        } else if (state.hint != null) {
            Text(
                state.hint!!,
                color = SiteColors.ok,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        when {
            state.loading && state.payload.courses.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = SiteColors.accent, strokeWidth = 2.dp)
                }
            }
            state.weekCourses.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Muted(if (state.payload.courses.isEmpty()) "暂无课表" else "本周暂无课程")
                        if (state.needLogin) {
                            Spacer(Modifier.height(12.dp))
                            SiteButton("打开教务浏览器", onClick = onNeedJwLogin)
                        }
                    }
                }
            }
            else -> {
                val dayOrder = TeachingWeek.displayDayOrder
                val dayLabels = TeachingWeek.displayDayLabels
                val selectedWeek = state.selectedWeek
                val byDay = remember(state.weekCourses) {
                    dayOrder.associateWith { d ->
                        state.weekCourses.filter { it.weekday == d }
                            .sortedWith(compareBy({ it.startSection }, { it.endSection }))
                    }
                }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val dayW = ((maxWidth - TimeColWidth) / 7f)
                    Row(Modifier.fillMaxSize()) {
                        Column(
                            Modifier
                                .width(TimeColWidth)
                                .verticalScroll(vScroll)
                                .background(SiteColors.surface)
                        ) {
                            Box(Modifier.height(28.dp).fillMaxWidth())
                            repeat(Sections) { i ->
                                Box(
                                    Modifier
                                        .height(SectionHeight)
                                        .fillMaxWidth()
                                        .border(0.5.dp, SiteColors.line),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Text(
                                        "${i + 1}",
                                        fontSize = 10.sp,
                                        color = SiteColors.muted,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                        Column(Modifier.weight(1f).verticalScroll(vScroll)) {
                            Row {
                                dayLabels.forEach { label ->
                                    Box(
                                        Modifier
                                            .width(dayW)
                                            .height(28.dp)
                                            .border(0.5.dp, SiteColors.line)
                                            .background(SiteColors.accentSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SiteColors.accent
                                        )
                                    }
                                }
                            }
                            Box(Modifier.height(SectionHeight * Sections).fillMaxWidth()) {
                                Row {
                                    dayOrder.forEach { day ->
                                        DayColumn(byDay[day].orEmpty(), dayW, selectedWeek)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekPicker(
    selected: Int,
    maxWeek: Int,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSelect: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    fun selectAndReveal(week: Int) {
        onSelect(week)
        scope.launch {
            val index = (week - 1).coerceIn(0, (maxWeek - 1).coerceAtLeast(0))
            val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == index }
            // Only nudge into view when off-screen (chevrons); never re-center on chip tap
            if (!visible) listState.scrollToItem(index)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clickable(
                    enabled = selected > 1,
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { selectAndReveal(selected - 1) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.ChevronLeft,
                "上一周",
                tint = if (selected > 1) SiteColors.ink else SiteColors.line,
                modifier = Modifier.size(22.dp)
            )
        }
        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items((1..maxWeek).toList(), key = { it }) { w ->
                val active = w == selected
                Box(
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) SiteColors.accent else SiteColors.surface)
                        .border(1.dp, if (active) SiteColors.accent else SiteColors.line, RoundedCornerShape(4.dp))
                        .clickable(
                            indication = null,
                            interactionSource = remember(w) { MutableInteractionSource() }
                        ) { onSelect(w) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        "第${w}周",
                        fontSize = 12.sp,
                        color = if (active) Color.White else SiteColors.ink,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
        Box(
            Modifier
                .size(36.dp)
                .clickable(
                    enabled = selected < maxWeek,
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { selectAndReveal(selected + 1) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.ChevronRight,
                "下一周",
                tint = if (selected < maxWeek) SiteColors.ink else SiteColors.line,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ErrorOrAuthBanner(
    text: String,
    showRetry: Boolean,
    onRetry: () -> Unit,
    onLogin: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .background(SiteColors.accentSoft)
            .border(1.dp, SiteColors.line)
            .padding(10.dp)
    ) {
        Text(text, fontSize = 12.sp, color = SiteColors.ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showRetry) {
                SiteButton("重试", onClick = onRetry, ghost = true)
            }
            SiteButton("打开教务浏览器", onClick = onLogin)
        }
    }
}

@Composable
private fun DayColumn(courses: List<CourseItem>, dayW: Dp, selectedWeek: Int) {
    val groups = remember(courses) { groupOverlapping(courses) }
    Box(
        Modifier
            .width(dayW)
            .height(SectionHeight * Sections)
            .border(0.5.dp, SiteColors.line)
    ) {
        repeat(Sections) { i ->
            Box(
                Modifier
                    .offset(y = SectionHeight * i)
                    .fillMaxWidth()
                    .height(SectionHeight)
                    .border(0.5.dp, SiteColors.line.copy(alpha = 0.35f))
            )
        }
        groups.forEach { group ->
            val n = group.size.coerceAtLeast(1)
            group.forEachIndexed { idx, course ->
                val top = SectionHeight * (course.startSection - 1)
                val h = SectionHeight * (course.endSection - course.startSection + 1)
                val colW = dayW / n
                CourseBlock(
                    course = course,
                    week = selectedWeek,
                    modifier = Modifier
                        .offset(x = colW * idx, y = top)
                        .width(colW)
                        .height(h)
                        .padding(1.dp)
                )
            }
        }
    }
}

@Composable
private fun CourseBlock(course: CourseItem, week: Int, modifier: Modifier = Modifier) {
    val bg = remember(course.color) { parseHexColor(course.color) }
    val seg = remember(course, week) { course.segmentForWeek(week) }
    val place = seg?.place?.takeIf { it.isNotBlank() }
        ?: course.place?.takeIf { it.isNotBlank() }
        ?: seg?.campus
        ?: course.campus.takeIf { it.isNotBlank() }
    val teachers = seg?.teachers?.takeIf { it.isNotEmpty() } ?: course.teachers
    Column(
        modifier
            .background(bg)
            .border(0.5.dp, SiteColors.line.copy(alpha = 0.6f))
            .padding(2.dp)
    ) {
        val lines = listOfNotNull(
            course.courseName.takeIf { it.isNotBlank() },
            place,
            teachers.joinToString(",").takeIf { it.isNotBlank() }
        )
        lines.take(3).forEach { line ->
            Text(
                line,
                fontSize = 9.sp,
                color = SiteColors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 11.sp
            )
        }
    }
}

private fun groupOverlapping(courses: List<CourseItem>): List<List<CourseItem>> {
    if (courses.isEmpty()) return emptyList()
    val sorted = courses.sortedBy { it.startSection }
    val used = BooleanArray(sorted.size)
    val groups = mutableListOf<List<CourseItem>>()
    for (i in sorted.indices) {
        if (used[i]) continue
        val group = mutableListOf(sorted[i])
        used[i] = true
        var end = sorted[i].endSection
        for (j in i + 1 until sorted.size) {
            if (used[j]) continue
            if (sorted[j].startSection <= end) {
                group.add(sorted[j])
                used[j] = true
                end = maxOf(end, sorted[j].endSection)
            }
        }
        groups.add(group)
    }
    return groups
}

private fun parseHexColor(hex: String): Color {
    val h = hex.trim().removePrefix("#")
    return try {
        when (h.length) {
            6, 8 -> Color(android.graphics.Color.parseColor("#$h"))
            else -> Color(0xFFE8F0F7)
        }
    } catch (_: Exception) {
        Color(0xFFE8F0F7)
    }
}
