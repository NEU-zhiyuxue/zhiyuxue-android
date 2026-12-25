package com.zhiyuxue.app.ui.kb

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhiyuxue.app.data.remote.TreeDocDto
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteTopBar
import com.zhiyuxue.app.ui.components.siteClickable
import com.zhiyuxue.app.ui.theme.SiteCardShape
import com.zhiyuxue.app.ui.theme.SiteColors
import com.zhiyuxue.app.ui.util.orderedDocTree

@Composable
fun KbScreen(
    viewModel: KbViewModel,
    onBack: () -> Unit,
    onOpenDoc: (docSlug: String, title: String) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val title = state.kb?.title ?: "知识库"
    val ordered = remember(state.documents) { orderedDocTree(state.documents) }

    Column(Modifier.fillMaxSize()) {
        SiteTopBar(
            title = title,
            leading = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = SiteColors.muted)
                }
            },
            trailing = {
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "刷新", tint = SiteColors.muted)
                }
            }
        )
        when {
            state.loading && state.documents.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SiteColors.accent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            }
            state.error != null && state.documents.isEmpty() -> {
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
                        modifier = Modifier.siteClickable(onClick = viewModel::refresh)
                    )
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!state.kb?.description.isNullOrBlank()) {
                        item { Muted(state.kb?.description.orEmpty()) }
                    }
                    if (ordered.isEmpty()) {
                        item { Muted("暂无文档") }
                    }
                    items(
                        ordered,
                        key = { (doc, depth) -> "${doc.id ?: doc.docSlug}-$depth" },
                        contentType = { (doc, _) -> doc.kind ?: "doc" }
                    ) { (doc, depth) ->
                        DocRow(doc, depth) {
                            if (doc.kind == "group") return@DocRow
                            val slug = doc.docSlug ?: return@DocRow
                            onOpenDoc(slug, doc.title.orEmpty())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocRow(doc: TreeDocDto, depth: Int, onClick: () -> Unit) {
    val isGroup = doc.kind == "group"
    val indent = (depth * 18).dp
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = indent),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (depth > 0) {
            Box(
                Modifier
                    .padding(end = 8.dp)
                    .width(2.dp)
                    .height(36.dp)
                    .background(SiteColors.line)
            )
        }
        Column(
            Modifier
                .weight(1f)
                .clip(SiteCardShape)
                .background(if (isGroup) SiteColors.accentSoft else SiteColors.surface)
                .border(1.dp, SiteColors.line, SiteCardShape)
                .then(
                    if (isGroup) Modifier
                    else Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onClick
                    )
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    if (isGroup) Icons.Outlined.Folder else Icons.AutoMirrored.Outlined.Article,
                    contentDescription = null,
                    tint = if (isGroup) SiteColors.muted else SiteColors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    doc.title ?: doc.docSlug.orEmpty(),
                    fontSize = if (isGroup) 14.sp else 13.sp,
                    fontWeight = if (isGroup) FontWeight.SemiBold else FontWeight.Normal,
                    color = SiteColors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
