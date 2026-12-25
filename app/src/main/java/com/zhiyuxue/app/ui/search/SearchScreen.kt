package com.zhiyuxue.app.ui.search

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhiyuxue.app.data.remote.SearchHitDto
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteCard
import com.zhiyuxue.app.ui.components.SiteTextField
import com.zhiyuxue.app.ui.components.SiteTopBar
import com.zhiyuxue.app.ui.theme.SiteColors

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenDoc: (kbSlug: String, docSlug: String) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(Modifier.fillMaxSize()) {
        SiteTopBar(
            title = "搜索",
            leading = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = SiteColors.muted)
                }
            }
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            SiteTextField(
                value = state.query,
                onValueChange = viewModel::onQuery,
                placeholder = "搜索标题或正文",
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        }
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = SiteColors.accent, strokeWidth = 2.dp)
                }
            }
            state.error != null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(state.error!!, color = SiteColors.danger, fontSize = 13.sp)
                }
            }
            !state.searched -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Muted(if (state.loggedIn) "输入关键词搜索文档（含私密）" else "输入关键词搜索公开文档")
                }
            }
            state.items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Muted("无结果")
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.items, key = { "${it.kbSlug}/${it.docSlug}" }) { hit ->
                        SearchRow(hit) {
                            val kb = hit.kbSlug ?: return@SearchRow
                            val doc = hit.docSlug ?: return@SearchRow
                            onOpenDoc(kb, doc)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchRow(hit: SearchHitDto, onClick: () -> Unit) {
    SiteCard(onClick = onClick) {
        Text(
            hit.title ?: hit.docSlug.orEmpty(),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Muted(hit.kbTitle ?: hit.kbSlug.orEmpty())
            Muted(hit.updatedAt?.take(10).orEmpty())
        }
        if (!hit.excerpt.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                hit.excerpt,
                fontSize = 12.sp,
                color = SiteColors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
