package com.zhiyuxue.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhiyuxue.app.data.remote.KbDto
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteSegment
import com.zhiyuxue.app.ui.components.SiteTopBar
import com.zhiyuxue.app.ui.components.siteClickable
import com.zhiyuxue.app.ui.theme.SiteCardShape
import com.zhiyuxue.app.ui.theme.SiteColors
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenKb: (kbSlug: String) -> Unit,
    onOpenSearch: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tabs = remember { listOf("公开", "私密") }
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        SiteTopBar(
            title = "志于学",
            trailing = {
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Outlined.Search, contentDescription = "搜索", tint = SiteColors.muted)
                }
            }
        )
        SiteSegment(
            options = tabs,
            selected = pagerState.currentPage,
            selectedFraction = pagerState.currentPage + pagerState.currentPageOffsetFraction
        ) { index ->
            scope.launch { pagerState.animateScrollToPage(index) }
        }
        when {
            state.loading && state.knowledgeBases.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SiteColors.accent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            }
            state.error != null && state.knowledgeBases.isEmpty() -> {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(state.error.orEmpty(), color = SiteColors.danger, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "重试",
                        color = SiteColors.accent,
                        modifier = Modifier.siteClickable { viewModel.refresh() }
                    )
                }
            }
            else -> {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                    verticalAlignment = Alignment.Top
                ) { page ->
                    val privateTab = page == 1
                    val filtered = state.knowledgeBases.filter { kb ->
                        val private = kb.visibility.equals("private", ignoreCase = true)
                        if (privateTab) private else !private
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (filtered.isEmpty()) {
                            item {
                                Muted(if (privateTab) "暂无私密知识库" else "暂无公开知识库")
                            }
                        } else {
                            items(
                                filtered,
                                key = { it.id ?: it.kbSlug.hashCode() },
                                contentType = { "kb" }
                            ) { kb ->
                                CompactKbRow(kb) {
                                    val slug = kb.kbSlug ?: return@CompactKbRow
                                    onOpenKb(slug)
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
private fun CompactKbRow(kb: KbDto, onClick: () -> Unit) {
    val private = kb.visibility.equals("private", ignoreCase = true)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SiteCardShape)
            .background(SiteColors.surface)
            .border(1.dp, SiteColors.line, SiteCardShape)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                if (private) Icons.Outlined.Lock else Icons.AutoMirrored.Outlined.MenuBook,
                contentDescription = null,
                tint = if (private) SiteColors.muted else SiteColors.accent,
                modifier = Modifier.size(18.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    kb.title ?: kb.kbSlug.orEmpty(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    kb.description?.takeIf { it.isNotBlank() } ?: "暂无简介",
                    fontSize = 12.sp,
                    color = SiteColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
