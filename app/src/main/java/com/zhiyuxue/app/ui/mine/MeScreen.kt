package com.zhiyuxue.app.ui.mine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhiyuxue.app.BuildConfig
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteButton
import com.zhiyuxue.app.ui.components.SiteCard
import com.zhiyuxue.app.ui.components.SiteTextField
import com.zhiyuxue.app.ui.components.SiteTopBar
import com.zhiyuxue.app.ui.theme.SiteColors
import com.zhiyuxue.app.ui.util.visibilityLabel
import java.text.NumberFormat
import java.util.Locale

@Composable
fun MeScreen(viewModel: MeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nf = NumberFormat.getIntegerInstance(Locale.CHINA)

    Column(Modifier.fillMaxSize()) {
        SiteTopBar(title = "我")
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.loggedIn) {
                SiteCard {
                    Text("登录", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Muted("用户名")
                    Spacer(Modifier.height(4.dp))
                    SiteTextField(
                        value = state.loginUser,
                        onValueChange = viewModel::onUserChange,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Muted("密码")
                    Spacer(Modifier.height(4.dp))
                    SiteTextField(
                        value = state.loginPass,
                        onValueChange = viewModel::onPassChange,
                        password = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.loginError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(state.loginError!!, color = SiteColors.danger, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    SiteButton(
                        text = if (state.loggingIn) "登录中…" else "登录",
                        onClick = viewModel::login,
                        enabled = !state.loggingIn,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                SiteCard {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                state.displayName.ifBlank { state.username },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Muted("@${state.username}")
                        }
                        SiteButton("退出登录", onClick = viewModel::logout, ghost = true)
                    }
                }

                SiteCard {
                    Text("知识库统计", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SiteColors.muted)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth()) {
                        StatCell("知识库", nf.format(state.kbCount), Modifier.weight(1f))
                        StatCell("篇幅", nf.format(state.docCount), Modifier.weight(1f))
                        StatCell("字数", nf.format(state.charCount), Modifier.weight(1f))
                    }
                    if (state.loadingStats) {
                        Spacer(Modifier.height(8.dp))
                        Muted("统计加载中…")
                    }
                    if (state.statsError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(state.statsError!!, color = SiteColors.danger, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        SiteButton("重新加载", onClick = viewModel::loadStats, ghost = true)
                    }
                }

                state.items.forEach { kb ->
                    SiteCard {
                        Text(kb.title ?: kb.kbSlug.orEmpty(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(Modifier.height(6.dp))
                        Muted("${visibilityLabel(kb.visibility)} · ${kb.docCount} 篇 · ${nf.format(kb.charCount)} 字")
                    }
                }
            }

            Muted("版本 ${BuildConfig.VERSION_NAME}")
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value,
            modifier = Modifier.fillMaxWidth(),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = SiteColors.ink,
            textAlign = TextAlign.Center
        )
        Text(
            label,
            modifier = Modifier.fillMaxWidth(),
            fontSize = 12.sp,
            color = SiteColors.muted,
            textAlign = TextAlign.Center
        )
    }
}
