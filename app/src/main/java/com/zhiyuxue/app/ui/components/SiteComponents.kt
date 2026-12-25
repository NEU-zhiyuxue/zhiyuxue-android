package com.zhiyuxue.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhiyuxue.app.ui.theme.SiteCardShape
import com.zhiyuxue.app.ui.theme.SiteColors
import com.zhiyuxue.app.ui.theme.SiteControlShape

/** Immediate press tint + haptic; no Material ripple / press delay. */
fun Modifier.siteClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    // Key onClick so gesture detector is recreated after each handler change / pager recomposition
    this
        .background(if (pressed && enabled) SiteColors.accentSoft else Color.Transparent)
        .pointerInput(enabled, onClick) {
            detectTapGestures(
                onPress = {
                    if (!enabled) return@detectTapGestures
                    pressed = true
                    try {
                        tryAwaitRelease()
                    } finally {
                        pressed = false
                    }
                },
                onTap = {
                    if (!enabled) return@detectTapGestures
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
        }
}

@Composable
fun SiteTopBar(
    title: String,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(SiteColors.surface)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) leading()
        Text(
            title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = SiteColors.ink,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            maxLines = 1
        )
        trailing?.invoke()
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SiteColors.line)
    )
}

@Composable
fun SiteCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val interactive = onClick != null || onLongClick != null
    val bg = if (pressed && interactive) SiteColors.accentSoft else SiteColors.surface
    Column(
        modifier
            .fillMaxWidth()
            .clip(SiteCardShape)
            .background(bg)
            .border(1.dp, SiteColors.line, SiteCardShape)
            .then(
                if (interactive) {
                    Modifier.pointerInput(onClick, onLongClick) {
                        detectTapGestures(
                            onPress = {
                                pressed = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    pressed = false
                                }
                            },
                            onLongPress = {
                                if (onLongClick != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongClick()
                                }
                            },
                            onTap = {
                                if (onClick != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onClick()
                                }
                            }
                        )
                    }
                } else Modifier
            )
            .padding(12.dp),
        content = { content() }
    )
}

@Composable
fun SiteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ghost: Boolean = false
) {
    var pressed by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val bg = when {
        !enabled -> SiteColors.accent.copy(alpha = 0.45f)
        ghost && pressed -> SiteColors.accentSoft
        ghost -> SiteColors.surface
        pressed -> SiteColors.accent.copy(alpha = 0.88f)
        else -> SiteColors.accent
    }
    val fg = when {
        ghost -> SiteColors.ink
        else -> Color.White
    }
    Box(
        modifier
            .height(32.dp)
            .clip(SiteControlShape)
            .background(bg)
            .then(
                if (ghost) Modifier.border(1.dp, SiteColors.line, SiteControlShape) else Modifier
            )
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressed = false
                        }
                    },
                    onTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                )
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontSize = 13.sp)
    }
}

@Composable
fun SiteTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    password: Boolean = false,
    singleLine: Boolean = true,
    enabled: Boolean = true
) {
    Box(
        modifier
            .then(if (singleLine) Modifier.height(32.dp) else Modifier)
            .clip(SiteControlShape)
            .background(SiteColors.surface)
            .border(1.dp, SiteColors.line, SiteControlShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        if (value.isEmpty() && placeholder.isNotEmpty()) {
            Text(placeholder, color = SiteColors.muted, fontSize = 13.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            textStyle = TextStyle(
                color = if (enabled) SiteColors.ink else SiteColors.muted,
                fontSize = 13.sp,
                lineHeight = 18.sp
            ),
            cursorBrush = SolidColor(SiteColors.accent),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun SiteSegment(
    options: List<String>,
    selected: Int,
    /** Page index + scroll offset for smooth underline while pager is dragging. */
    selectedFraction: Float = selected.toFloat(),
    onSelect: (Int) -> Unit
) {
    Column(Modifier.fillMaxWidth().background(SiteColors.surface)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            val tabCount = options.size.coerceAtLeast(1)
            val tabW = maxWidth / tabCount
            val indicatorW = tabW * 0.45f
            val clamped = selectedFraction.coerceIn(0f, (tabCount - 1).toFloat())
            val indicatorX = tabW * clamped + (tabW - indicatorW) / 2

            // No spacedBy: indicator X assumes equal-width tabs (maxWidth / tabCount).
            Row(Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, label ->
                    val dist = kotlin.math.abs(clamped - index)
                    val activeWeight = (1f - dist).coerceIn(0f, 1f)
                    val color = androidx.compose.ui.graphics.lerp(SiteColors.muted, SiteColors.accent, activeWeight)
                    Column(
                        Modifier
                            .weight(1f)
                            .siteClickable { onSelect(index) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            label,
                            color = color,
                            // Fixed weight avoids layout jump when underline slides across tabs.
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = indicatorX)
                    .width(indicatorW)
                    .height(2.dp)
                    .background(SiteColors.accent)
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SiteColors.line))
    }
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = SiteColors.muted, fontSize = 12.sp)
}
