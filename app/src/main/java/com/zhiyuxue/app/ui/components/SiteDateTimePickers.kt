package com.zhiyuxue.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhiyuxue.app.ui.theme.SiteCardShape
import com.zhiyuxue.app.ui.theme.SiteColors
import com.zhiyuxue.app.ui.theme.SiteControlShape
import java.util.Calendar
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun SiteDatePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (year: Int, month: Int, day: Int) -> Unit
) {
    val initial = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = initialMillis }
    }
    var year by remember { mutableIntStateOf(initial.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(initial.get(Calendar.MONTH)) } // 0-based
    var day by remember { mutableIntStateOf(initial.get(Calendar.DAY_OF_MONTH)) }

    val cells = remember(year, month) { monthCells(year, month) }
    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SiteCardShape,
        containerColor = SiteColors.surface,
        title = {
            Text("选择日期", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = SiteColors.ink)
        },
        text = {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.ChevronLeft,
                        "上月",
                        tint = SiteColors.ink,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                if (month == 0) {
                                    month = 11
                                    year -= 1
                                } else month -= 1
                                day = day.coerceAtMost(daysInMonth(year, month))
                            }
                    )
                    Text(
                        "${year}年${month + 1}月",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SiteColors.ink
                    )
                    Icon(
                        Icons.Outlined.ChevronRight,
                        "下月",
                        tint = SiteColors.ink,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                if (month == 11) {
                                    month = 0
                                    year += 1
                                } else month += 1
                                day = day.coerceAtMost(daysInMonth(year, month))
                            }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    weekLabels.forEach { w ->
                        Text(
                            w,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            color = SiteColors.muted
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Column(Modifier.height(36.dp * 6)) {
                    cells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth().height(36.dp)) {
                            week.forEach { cell ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .height(36.dp)
                                        .padding(2.dp)
                                        .then(
                                            if (cell != null) {
                                                val selected = cell == day
                                                Modifier
                                                    .clip(SiteControlShape)
                                                    .background(if (selected) SiteColors.accent else SiteColors.surface)
                                                    .clickable(
                                                        indication = null,
                                                        interactionSource = remember { MutableInteractionSource() }
                                                    ) { day = cell }
                                            } else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (cell != null) {
                                        Text(
                                            "$cell",
                                            fontSize = 13.sp,
                                            color = if (cell == day) androidx.compose.ui.graphics.Color.White else SiteColors.ink
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(year, month, day) }) {
                Text("确定", color = SiteColors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = SiteColors.muted) }
        }
    )
}

@Composable
fun SiteTimePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val initial = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = initialMillis }
    }
    var hour by remember { mutableIntStateOf(initial.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(initial.get(Calendar.MINUTE)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SiteCardShape,
        containerColor = SiteColors.surface,
        title = {
            Text("选择时间", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = SiteColors.ink)
        },
        text = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UnifiedTimeColumn(
                    value = hour,
                    range = 0..23,
                    label = "时",
                    onValueChange = { hour = it }
                )
                Text(
                    ":",
                    fontSize = 28.sp,
                    color = SiteColors.ink,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                UnifiedTimeColumn(
                    value = minute,
                    range = 0..59,
                    label = "分",
                    onValueChange = { minute = it }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(hour, minute) }) {
                Text("确定", color = SiteColors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = SiteColors.muted) }
        }
    )
}

/**
 * 滚动 / ▲▼ / 键盘互斥：默认滚轮；点中间数字进入键盘；▲▼ 或滚轮时退出键盘。
 * 选中态用上下细线，不用色块框。
 */
@Composable
private fun UnifiedTimeColumn(
    value: Int,
    range: IntRange,
    label: String,
    onValueChange: (Int) -> Unit
) {
    val items = remember(range) { range.toList() }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (value - range.first).coerceIn(0, items.lastIndex)
    )
    val scope = rememberCoroutineScope()
    val itemH = 40.dp
    var suppressSnap by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("%02d".format(value)) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    fun scrollToValue(v: Int, animate: Boolean = true) {
        val idx = (v - range.first).coerceIn(0, items.lastIndex)
        scope.launch {
            suppressSnap = true
            if (animate) listState.animateScrollToItem(idx) else listState.scrollToItem(idx)
            suppressSnap = false
        }
    }

    fun commitDraft() {
        val parsed = draft.filter { it.isDigit() }.toIntOrNull()?.coerceIn(range.first, range.last)
        if (parsed != null) {
            onValueChange(parsed)
            scrollToValue(parsed, animate = false)
        }
        editing = false
        keyboard?.hide()
    }

    fun step(delta: Int) {
        if (editing) commitDraft()
        val span = range.last - range.first + 1
        val next = range.first + ((value - range.first + delta) % span + span) % span
        onValueChange(next)
        scrollToValue(next)
    }

    LaunchedEffect(value, editing) {
        if (editing) return@LaunchedEffect
        val idx = (value - range.first).coerceIn(0, items.lastIndex)
        if (listState.firstVisibleItemIndex != idx) {
            suppressSnap = true
            listState.scrollToItem(idx)
            suppressSnap = false
        }
    }
    LaunchedEffect(listState, editing) {
        if (editing) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (!scrolling && !suppressSnap) {
                    val idx = listState.firstVisibleItemIndex.coerceIn(0, items.lastIndex)
                    val picked = items[idx]
                    if (picked != value) onValueChange(picked)
                    if (listState.firstVisibleItemIndex != idx || listState.firstVisibleItemScrollOffset != 0) {
                        suppressSnap = true
                        listState.animateScrollToItem(idx)
                        suppressSnap = false
                    }
                }
            }
    }
    LaunchedEffect(editing) {
        if (editing) {
            draft = "%02d".format(value)
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "▲",
            fontSize = 14.sp,
            color = SiteColors.accent,
            modifier = Modifier
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { step(1) }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Box(
            Modifier
                .width(76.dp)
                .height(itemH * 3)
                .clip(SiteControlShape)
                .border(1.dp, SiteColors.line, SiteControlShape)
                .background(SiteColors.surface)
        ) {
            if (editing) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { raw ->
                            draft = raw.filter { it.isDigit() }.take(2)
                            draft.toIntOrNull()?.coerceIn(range.first, range.last)?.let { onValueChange(it) }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { commitDraft() }),
                        textStyle = TextStyle(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SiteColors.ink,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(SiteColors.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .focusRequester(focusRequester)
                    )
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                    item { Spacer(Modifier.height(itemH)) }
                    items(items.size, key = { items[it] }) { i ->
                        val n = items[i]
                        val selected = n == value
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(itemH)
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() }
                                ) {
                                    if (selected) {
                                        editing = true
                                    } else {
                                        onValueChange(n)
                                        scrollToValue(n)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "%02d".format(n),
                                fontSize = if (selected) 22.sp else 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) SiteColors.ink else SiteColors.muted.copy(alpha = 0.55f)
                            )
                        }
                    }
                    item { Spacer(Modifier.height(itemH)) }
                }
                // 选中带：仅上下细线
                Column(
                    Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .height(itemH),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(SiteColors.line))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(SiteColors.line))
                }
            }
        }
        Text(
            "▼",
            fontSize = 14.sp,
            color = SiteColors.accent,
            modifier = Modifier
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { step(-1) }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Muted(label)
    }
}

private fun daysInMonth(year: Int, month0: Int): Int {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month0)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

/** Monday-first calendar cells; always 6 weeks (42 cells) to keep dialog height stable. */
private fun monthCells(year: Int, month0: Int): List<Int?> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month0)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val firstDow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1
    val offset = (firstDow + 5) % 7
    val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val cells = MutableList(offset) { null as Int? }
    for (d in 1..days) cells += d
    while (cells.size < 42) cells += null
    return cells.take(42)
}
