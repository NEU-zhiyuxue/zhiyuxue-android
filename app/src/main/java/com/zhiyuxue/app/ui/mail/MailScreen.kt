package com.zhiyuxue.app.ui.mail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteButton
import com.zhiyuxue.app.ui.components.SiteCard
import com.zhiyuxue.app.ui.components.SiteSegment
import com.zhiyuxue.app.ui.components.SiteTextField
import com.zhiyuxue.app.ui.components.SiteTopBar
import com.zhiyuxue.app.ui.components.siteClickable
import com.zhiyuxue.app.ui.theme.SiteColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun MailScreen(
    viewModel: MailViewModel,
    onNeedLogin: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        when {
            state.composing -> {
                SiteTopBar(
                    title = "写邮件",
                    leading = {
                        TopIcon(Icons.AutoMirrored.Filled.ArrowBack, "返回", onClick = viewModel::cancelCompose)
                    },
                    trailing = {
                        SiteButton(
                            if (state.sending) "发送中" else "发送",
                            onClick = viewModel::send,
                            enabled = !state.sending
                        )
                    }
                )
                ComposePane(state, viewModel)
            }
            state.detail != null -> {
                SiteTopBar(
                    title = "邮件",
                    leading = {
                        TopIcon(Icons.AutoMirrored.Filled.ArrowBack, "返回", onClick = viewModel::closeDetail)
                    },
                    trailing = {
                        SiteButton("回复", onClick = viewModel::reply, ghost = true)
                    }
                )
                DetailPane(state)
            }
            else -> {
                SiteTopBar(
                    title = "邮箱",
                    trailing = {
                        if (state.loggedIn) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TopIcon(Icons.Outlined.Refresh, "刷新", onClick = viewModel::refresh)
                                TopIcon(Icons.Outlined.Edit, "写邮件", tint = SiteColors.accent) {
                                    viewModel.startCompose()
                                }
                            }
                        }
                    }
                )
                ListPane(state, viewModel, onNeedLogin)
            }
        }
    }
}

@Composable
private fun TopIcon(
    image: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color = SiteColors.muted,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(40.dp)
            .siteClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(image, contentDescription, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ListPane(
    state: MailUiState,
    viewModel: MailViewModel,
    onNeedLogin: () -> Unit
) {
    if (!state.loggedIn) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.Email, null, tint = SiteColors.muted, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(12.dp))
            Muted("登录后可收发邮件")
            Spacer(Modifier.height(16.dp))
            SiteButton("去登录", onClick = onNeedLogin)
        }
        return
    }

    val folders = state.folders
    val labels = remember(folders) {
        folders.map { it.label?.takeIf { l -> l.isNotBlank() } ?: it.name.orEmpty() }
    }
    val pagerState = rememberPagerState(
        initialPage = folders.indexOfFirst { it.name == state.folder }.coerceAtLeast(0),
        pageCount = { folders.size.coerceAtLeast(1) }
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(folders, state.folder) {
        val idx = folders.indexOfFirst { it.name == state.folder }
        if (idx >= 0 && pagerState.currentPage != idx && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(idx)
        }
    }
    LaunchedEffect(pagerState, folders) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val name = folders.getOrNull(page)?.name ?: return@collect
                viewModel.selectFolder(name)
            }
    }

    Column(Modifier.fillMaxSize()) {
        if (labels.isNotEmpty()) {
            SiteSegment(
                options = labels,
                selected = pagerState.currentPage.coerceIn(0, labels.lastIndex),
                selectedFraction = pagerState.currentPage + pagerState.currentPageOffsetFraction
            ) { index ->
                scope.launch { pagerState.animateScrollToPage(index) }
            }
        }
        if (state.hint != null) {
            Text(state.hint!!, color = SiteColors.ok, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp))
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 0,
            userScrollEnabled = folders.isNotEmpty(),
            verticalAlignment = Alignment.Top
        ) { page ->
            val folderName = folders.getOrNull(page)?.name
            val active = folderName != null && folderName == state.folder
            when {
                !active -> Box(Modifier.fillMaxSize())
                state.loading && state.items.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = SiteColors.accent, strokeWidth = 2.dp)
                    }
                }
                state.error != null && state.items.isEmpty() -> {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(state.error.orEmpty(), color = SiteColors.danger, fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        SiteButton("重试", onClick = viewModel::refresh, ghost = true)
                    }
                }
                else -> {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.items.isEmpty()) item { Muted("暂无邮件") }
                        items(state.items, key = { it.uid }) { m ->
                            SiteCard(onClick = { viewModel.open(m.uid) }) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            m.subject ?: "(无主题)",
                                            fontSize = 14.sp,
                                            fontWeight = if (m.seen) FontWeight.Medium else FontWeight.SemiBold,
                                            color = if (m.seen) SiteColors.muted else SiteColors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Muted(m.from.orEmpty())
                                    }
                                    Text(m.sentAt?.take(10).orEmpty(), fontSize = 12.sp, color = SiteColors.muted)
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
private fun DetailPane(state: MailUiState) {
    val mail = state.detail ?: return
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        SiteCard {
            Text(mail.subject ?: "(无主题)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(mail.from.orEmpty(), fontSize = 13.sp)
            Muted("发给 ${mail.to ?: "我"} · ${mail.sentAt?.take(16).orEmpty()}")
            Spacer(Modifier.height(12.dp))
            Text(
                mail.text?.ifBlank { null }
                    ?: mail.html?.replace(Regex("<[^>]+>"), " ")?.trim().orEmpty().ifBlank { "（无正文）" },
                fontSize = 14.sp,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
private fun ComposePane(state: MailUiState, viewModel: MailViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SiteTextField(state.draftTo, viewModel::onDraftTo, placeholder = "收件人", modifier = Modifier.fillMaxWidth())
        SiteTextField(state.draftCc, viewModel::onDraftCc, placeholder = "抄送（可选）", modifier = Modifier.fillMaxWidth())
        SiteTextField(state.draftSubject, viewModel::onDraftSubject, placeholder = "主题", modifier = Modifier.fillMaxWidth())
        SiteTextField(
            state.draftBody,
            viewModel::onDraftBody,
            placeholder = "正文",
            singleLine = false,
            modifier = Modifier.fillMaxWidth().height(220.dp)
        )
        if (state.error != null) {
            Text(state.error!!, color = SiteColors.danger, fontSize = 13.sp)
        }
    }
}
