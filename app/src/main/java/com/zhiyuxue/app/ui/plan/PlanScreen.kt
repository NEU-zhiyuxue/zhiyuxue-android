package com.zhiyuxue.app.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhiyuxue.app.data.local.ScheduleEntity
import com.zhiyuxue.app.data.repo.ChartPoint
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteButton
import com.zhiyuxue.app.ui.components.SiteCard
import com.zhiyuxue.app.ui.components.SiteDatePickerDialog
import com.zhiyuxue.app.ui.components.SiteSegment
import com.zhiyuxue.app.ui.components.SiteTextField
import com.zhiyuxue.app.ui.components.SiteTimePickerDialog
import com.zhiyuxue.app.ui.components.SiteTopBar
import com.zhiyuxue.app.ui.components.siteClickable
import com.zhiyuxue.app.ui.jw.CourseSchedulePane
import com.zhiyuxue.app.timer.TimerForegroundService
import androidx.compose.ui.platform.LocalContext
import com.zhiyuxue.app.ui.jw.JwScheduleViewModel
import com.zhiyuxue.app.ui.schedule.ScheduleViewModel
import com.zhiyuxue.app.ui.theme.SiteCardShape
import com.zhiyuxue.app.ui.theme.SiteColors
import com.zhiyuxue.app.ui.timer.FocusPeriod
import com.zhiyuxue.app.ui.timer.FocusPieChart
import com.zhiyuxue.app.ui.timer.FocusSliceLegend
import com.zhiyuxue.app.ui.timer.FocusSummaryTotals
import com.zhiyuxue.app.ui.timer.TimerViewModel
import com.zhiyuxue.app.ui.timer.aggregateFocus
import com.zhiyuxue.app.ui.timer.collapseFocusSlices
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch

@Composable
fun PlanScreen(
    scheduleVm: ScheduleViewModel,
    timerVm: TimerViewModel,
    jwVm: JwScheduleViewModel,
    onNeedJwLogin: () -> Unit,
    onOpenFocusStats: () -> Unit = {}
) {
    val tabs = remember { listOf("待办", "课表", "计时") }
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        SiteTopBar(title = "日程")
        SiteSegment(
            options = tabs,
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
            when (tabs.getOrNull(page)) {
                "待办" -> TodoPane(scheduleVm)
                "课表" -> CourseSchedulePane(jwVm, onNeedJwLogin)
                else -> TimerPane(timerVm, onOpenFocusStats)
            }
        }
    }
}

@Composable
private fun TodoPane(viewModel: ScheduleViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var showArchive by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ScheduleEntity?>(null) }
    val timeFmt = remember { SimpleDateFormat("M月d日 HH:mm", Locale.CHINA) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SiteButton(
                text = if (state.archivedCount > 0) "归档 (${state.archivedCount})" else "归档",
                onClick = { showArchive = true },
                ghost = true
            )
            SiteButton("添加", onClick = { showAdd = true })
        }
        if (state.items.isEmpty()) {
            BoxEmpty("暂无备忘，点右上角添加；勾选或到期后进入归档")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.items, key = { it.id }) { item ->
                    SiteCard(onLongClick = { editing = item }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = false,
                                onCheckedChange = { checked ->
                                    if (checked) viewModel.archive(item)
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = SiteColors.accent,
                                    uncheckedColor = SiteColors.line
                                )
                            )
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontSize = 14.sp, color = SiteColors.ink)
                                Muted(timeFmt.format(Date(item.dueAt)))
                                Text(
                                    countdownLabel(item.dueAt, state.nowMs),
                                    fontSize = 12.sp,
                                    color = if (item.dueAt <= state.nowMs) SiteColors.danger else SiteColors.accent
                                )
                                if (item.note.isNotBlank()) {
                                    Text(item.note, fontSize = 12.sp, color = SiteColors.muted)
                                }
                            }
                            IconButton(onClick = { viewModel.delete(item) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = SiteColors.muted)
                            }
                        }
                    }
                }
                item {
                    Muted("长按可编辑", Modifier.padding(vertical = 8.dp))
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (showAdd) {
        TodoEditorDialog(
            titleText = "新备忘",
            confirmLabel = "添加",
            initialTitle = "",
            initialNote = "",
            initialDueAt = ScheduleViewModel.defaultDueAt(),
            onDismiss = { showAdd = false },
            onConfirm = { title, note, dueAt ->
                viewModel.add(title, note, dueAt)
                showAdd = false
            }
        )
    }
    editing?.let { item ->
        TodoEditorDialog(
            titleText = "编辑备忘",
            confirmLabel = "保存",
            initialTitle = item.title,
            initialNote = item.note,
            initialDueAt = item.dueAt,
            onDismiss = { editing = null },
            onConfirm = { title, note, dueAt ->
                viewModel.update(item, title, note, dueAt)
                editing = null
            }
        )
    }
    if (showArchive) {
        ArchiveDialog(
            items = state.archived,
            timeFmt = timeFmt,
            onDismiss = { showArchive = false },
            onRestore = viewModel::restore,
            onDelete = viewModel::delete
        )
    }
}

@Composable
private fun ArchiveDialog(
    items: List<ScheduleEntity>,
    timeFmt: SimpleDateFormat,
    onDismiss: () -> Unit,
    onRestore: (ScheduleEntity) -> Unit,
    onDelete: (ScheduleEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SiteCardShape,
        containerColor = SiteColors.surface,
        title = {
            Text("已归档", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = SiteColors.ink)
        },
        text = {
            if (items.isEmpty()) {
                Muted("暂无归档项")
            } else {
                LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        SiteCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.title,
                                        fontSize = 14.sp,
                                        textDecoration = TextDecoration.LineThrough,
                                        color = SiteColors.muted
                                    )
                                    Muted(timeFmt.format(Date(item.dueAt)))
                                    if (item.note.isNotBlank()) {
                                        Text(item.note, fontSize = 12.sp, color = SiteColors.muted)
                                    }
                                }
                                SiteButton("恢复", onClick = { onRestore(item) }, ghost = true)
                                IconButton(onClick = { onDelete(item) }) {
                                    Icon(Icons.Outlined.Delete, "删除", tint = SiteColors.muted)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭", color = SiteColors.accent) }
        }
    )
}

@Composable
private fun TodoEditorDialog(
    titleText: String,
    confirmLabel: String,
    initialTitle: String,
    initialNote: String,
    initialDueAt: Long,
    onDismiss: () -> Unit,
    onConfirm: (title: String, note: String, dueAt: Long) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var note by remember { mutableStateOf(initialNote) }
    var dueAt by remember { mutableLongStateOf(initialDueAt) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SiteCardShape,
        title = { Text(titleText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SiteTextField(title, { title = it }, placeholder = "标题", modifier = Modifier.fillMaxWidth())
                SiteTextField(note, { note = it }, placeholder = "备注（可选）", modifier = Modifier.fillMaxWidth())
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SiteButton("日期", onClick = { showDate = true }, ghost = true)
                    SiteButton("时间", onClick = { showTime = true }, ghost = true)
                    Text(fmt.format(Date(dueAt)), fontSize = 13.sp, color = SiteColors.ink)
                }
                Muted("前一晚 20:00 与到期前 30 分钟各提醒一次；勾选或到期后归档并取消提醒")
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title, note, dueAt) },
                enabled = title.isNotBlank()
            ) { Text(confirmLabel, color = SiteColors.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = SiteColors.muted) }
        },
        containerColor = SiteColors.surface
    )

    if (showDate) {
        SiteDatePickerDialog(
            initialMillis = dueAt,
            onDismiss = { showDate = false },
            onConfirm = { y, m, d ->
                val next = Calendar.getInstance().apply {
                    timeInMillis = dueAt
                    set(Calendar.YEAR, y)
                    set(Calendar.MONTH, m)
                    set(Calendar.DAY_OF_MONTH, d)
                }
                dueAt = next.timeInMillis
                showDate = false
            }
        )
    }
    if (showTime) {
        SiteTimePickerDialog(
            initialMillis = dueAt,
            onDismiss = { showTime = false },
            onConfirm = { h, min ->
                val next = Calendar.getInstance().apply {
                    timeInMillis = dueAt
                    set(Calendar.HOUR_OF_DAY, h)
                    set(Calendar.MINUTE, min)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                dueAt = next.timeInMillis
                showTime = false
            }
        )
    }
}

@Composable
private fun TimerPane(viewModel: TimerViewModel, onOpenFocusStats: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showCustom by remember { mutableStateOf(false) }
    var customDraft by remember { mutableStateOf((state.totalSec / 60).coerceAtLeast(1).toString()) }
    val focusAgg = remember(state.history) {
        aggregateFocus(state.history, FocusPeriod.Custom)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SiteCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatClock(state.remainingSec),
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Light,
                        color = SiteColors.accent
                    )
                    SiteTextField(
                        value = state.label,
                        onValueChange = viewModel::setLabel,
                        placeholder = "专注",
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        enabled = !state.running
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 15, 25).forEach { m ->
                            SiteButton(
                                text = "${m}分",
                                onClick = { viewModel.setPreset(m) },
                                enabled = !state.running,
                                ghost = true
                            )
                        }
                        SiteButton(
                            text = "自定义",
                            onClick = {
                                customDraft = (state.totalSec / 60).coerceAtLeast(1).toString()
                                showCustom = true
                            },
                            enabled = !state.running,
                            ghost = true
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SiteButton(if (state.running) "暂停" else "开始", onClick = viewModel::toggle)
                        SiteButton("重置", onClick = viewModel::reset, ghost = true)
                    }
                    val ctx = LocalContext.current
                    val canPromote = remember(state.running) {
                        TimerForegroundService.canPromote(ctx)
                    }
                    if (!canPromote) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "系统未允许实时通知/胶囊，点此开启",
                            fontSize = 12.sp,
                            color = SiteColors.accent,
                            modifier = Modifier.siteClickable {
                                TimerForegroundService.openPromotionSettings(ctx)
                            }
                        )
                    }
                    val canOverlay = android.provider.Settings.canDrawOverlays(ctx)
                    if (!canOverlay) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "横屏悬浮计时需开启悬浮窗，点此授权",
                            fontSize = 12.sp,
                            color = SiteColors.accent,
                            modifier = Modifier.siteClickable {
                                com.zhiyuxue.app.timer.TimerOverlay.openOverlaySettings(ctx)
                            }
                        )
                    }
                }
            }
        }

        item {
            Text("专注记录", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = SiteColors.muted)
        }

        item {
            SiteCard {
                if (state.history.isEmpty()) {
                    Muted("暂无专注数据，点击上方\"开始\"来专注计时吧")
                } else {
                    val pieSlices = remember(focusAgg.slices) {
                        collapseFocusSlices(focusAgg.slices, keepTop = 4)
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .siteClickable { onOpenFocusStats() }
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            FocusSummaryTotals(
                                totalSec = focusAgg.totalSec,
                                daySpan = focusAgg.daySpan,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Outlined.ChevronRight,
                                contentDescription = "详情",
                                tint = SiteColors.muted
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        FocusPieChart(
                            slices = pieSlices,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .align(Alignment.CenterHorizontally)
                        )
                        Spacer(Modifier.height(10.dp))
                        FocusSliceLegend(slices = pieSlices)
                    }
                }
            }
        }

        item {
            ChartCard(
                title = "月度专注统计 ${state.month.year}年${state.month.monthValue}月",
                points = state.monthSeries,
                onPrev = { viewModel.shiftMonth(-1) },
                onNext = { viewModel.shiftMonth(1) },
                monthMode = true
            )
        }

        item {
            ChartCard(
                title = "年度专注统计 ${state.year}年",
                points = state.yearSeries,
                onPrev = { viewModel.shiftYear(-1) },
                onNext = { viewModel.shiftYear(1) },
                monthMode = false
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCustom) {
        AlertDialog(
            onDismissRequest = { showCustom = false },
            shape = SiteCardShape,
            containerColor = SiteColors.surface,
            title = {
                Text("自定义时长", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = SiteColors.ink)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Muted("单位：分钟（1–999）")
                    SiteTextField(
                        value = customDraft,
                        onValueChange = { customDraft = it.filter { c -> c.isDigit() }.take(3) },
                        placeholder = "分钟",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val m = customDraft.toIntOrNull()?.coerceIn(1, 999) ?: return@TextButton
                        viewModel.setPreset(m)
                        showCustom = false
                    },
                    enabled = customDraft.toIntOrNull()?.let { it in 1..999 } == true
                ) { Text("确定", color = SiteColors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showCustom = false }) { Text("取消", color = SiteColors.muted) }
            }
        )
    }
}

@Composable
private fun ChartCard(
    title: String,
    points: List<ChartPoint>,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    monthMode: Boolean
) {
    SiteCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = SiteColors.ink, modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.ChevronLeft,
                    contentDescription = "上一段",
                    tint = SiteColors.muted,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { onPrev() }
                )
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = "下一段",
                    tint = SiteColors.muted,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { onNext() }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (points.none { it.seconds > 0 }) {
            Muted("暂无专注数据，点上方\"开始\"完成一次计时后会出现曲线")
            Spacer(Modifier.height(8.dp))
        }
        FocusAreaChart(
            points = points,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            monthMode = monthMode
        )
    }
}

@Composable
private fun FocusAreaChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    monthMode: Boolean
) {
    val lineColor = SiteColors.accent
    val fillTop = SiteColors.accent.copy(alpha = 0.35f)
    val fillBottom = SiteColors.accent.copy(alpha = 0.02f)
    val gridColor = SiteColors.line
    val labelColor = SiteColors.muted
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier) {
        if (points.isEmpty()) return@Canvas
        val padL = 36.dp.toPx()
        val padR = 8.dp.toPx()
        val padT = 28.dp.toPx()
        val padB = 22.dp.toPx()
        val chartW = size.width - padL - padR
        val chartH = size.height - padT - padB
        if (chartW <= 0f || chartH <= 0f) return@Canvas

        val maxSec = points.maxOf { it.seconds }.coerceAtLeast(60L)
        val n = points.size
        fun xAt(i: Int): Float =
            if (n == 1) padL + chartW / 2f else padL + chartW * i / (n - 1).toFloat()

        fun yAt(sec: Long): Float {
            val t = sec.toFloat() / maxSec.toFloat()
            return padT + chartH * (1f - t)
        }

        for (g in 0..3) {
            val y = padT + chartH * g / 3f
            drawLine(gridColor, Offset(padL, y), Offset(padL + chartW, y), strokeWidth = 1f)
            val sec = (maxSec * (3 - g) / 3f).toLong()
            val label = formatMinutesAxis(sec)
            val layout = textMeasurer.measure(label, style = TextStyle(fontSize = 10.sp, color = labelColor))
            drawText(layout, topLeft = Offset(4f, y - layout.size.height / 2f))
        }

        val coords = points.mapIndexed { i, p -> Offset(xAt(i), yAt(p.seconds)) }

        val line = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val prev = coords[i - 1]
                val cur = coords[i]
                val midX = (prev.x + cur.x) / 2f
                cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
            }
        }
        val area = Path().apply {
            moveTo(coords.first().x, padT + chartH)
            lineTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val prev = coords[i - 1]
                val cur = coords[i]
                val midX = (prev.x + cur.x) / 2f
                cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
            }
            lineTo(coords.last().x, padT + chartH)
            close()
        }
        drawPath(
            area,
            brush = Brush.verticalGradient(listOf(fillTop, fillBottom), startY = padT, endY = padT + chartH)
        )
        drawPath(line, color = lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))

        // Month: only mark days with data (and first/last); year: all months
        points.forEachIndexed { i, p ->
            val showDot = if (monthMode) p.seconds > 0 || i == 0 || i == n - 1 else true
            if (!showDot) return@forEachIndexed
            val c = coords[i]
            val r = if (p.seconds > 0) 3.5.dp.toPx() else 2.dp.toPx()
            drawCircle(Color.White, radius = r + 1.dp.toPx(), center = c)
            drawCircle(lineColor, radius = r, center = c)
            if (p.seconds > 0) {
                val v = formatDurationShort(p.seconds)
                val layout = textMeasurer.measure(
                    v,
                    style = TextStyle(fontSize = 9.sp, color = lineColor, fontWeight = FontWeight.Medium)
                )
                val tx = (c.x - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(tx, c.y - layout.size.height - 4.dp.toPx()))
            }
        }

        // Sparse X labels: ~5 ticks for month, all for year
        val labelIndexes: List<Int> = if (!monthMode) {
            points.indices.toList()
        } else {
            val last = n - 1
            listOf(0, last / 4, last / 2, last * 3 / 4, last).distinct().sorted()
        }
        labelIndexes.forEach { i ->
            val layout = textMeasurer.measure(
                points[i].label,
                style = TextStyle(fontSize = 9.sp, color = labelColor)
            )
            val tx = (coords[i].x - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(tx, size.height - layout.size.height - 2f))
        }
    }
}

@Composable
private fun BoxEmpty(text: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) { Muted(text) }
}

private fun countdownLabel(dueAt: Long, nowMs: Long): String {
    val diff = dueAt - nowMs
    if (diff <= 0) return "已到期，即将归档"
    val days = TimeUnit.MILLISECONDS.toDays(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff) % 24
    val mins = TimeUnit.MILLISECONDS.toMinutes(diff) % 60
    return when {
        days > 0 -> "倒计时 ${days}天${hours}小时"
        hours > 0 -> "倒计时 ${hours}小时${mins}分"
        else -> "倒计时 ${mins.coerceAtLeast(1)}分"
    }
}

private fun formatClock(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

private fun formatDurationShort(sec: Long): String {
    val s = sec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    return when {
        h > 0 -> "${h}小时${m}分"
        m > 0 -> "${m}分钟"
        else -> "${s}秒"
    }
}

private fun formatMinutesAxis(sec: Long): String {
    val m = sec / 60
    return if (m >= 60) "${m / 60}时" else "${m}分"
}
