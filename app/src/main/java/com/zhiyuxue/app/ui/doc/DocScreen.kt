package com.zhiyuxue.app.ui.doc

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhiyuxue.app.BuildConfig
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteButton
import com.zhiyuxue.app.ui.components.SiteTextField
import com.zhiyuxue.app.ui.components.SiteTopBar
import com.zhiyuxue.app.ui.theme.SiteColors

@Composable
fun DocScreen(
    viewModel: DocViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val baseUrl = remember { BuildConfig.DEFAULT_BASE_URL.trimEnd('/') + "/" }

    Column(Modifier.fillMaxSize()) {
        SiteTopBar(
            title = if (state.editing) "编辑" else state.title.ifBlank { "文档" },
            leading = {
                IconButton(onClick = {
                    if (state.editing) viewModel.cancelEdit() else onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = SiteColors.muted)
                }
            },
            trailing = {
                when {
                    state.editing -> SiteButton(
                        if (state.saving) "保存中" else "保存",
                        onClick = viewModel::save,
                        enabled = !state.saving
                    )
                    state.loggedIn -> SiteButton("编辑", onClick = viewModel::startEdit, ghost = true)
                }
            }
        )

        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = SiteColors.accent, strokeWidth = 2.dp)
                }
            }
            state.error != null && state.html.isBlank() && !state.editing -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(state.error.orEmpty(), color = SiteColors.danger, fontSize = 13.sp)
                }
            }
            state.editing -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    Muted("标题")
                    Spacer(Modifier.height(4.dp))
                    SiteTextField(
                        value = state.editTitle,
                        onValueChange = viewModel::onEditTitle,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Muted("正文（纯文本，保存后按段落发布；公式请在网页端编辑）")
                    Spacer(Modifier.height(4.dp))
                    SiteTextField(
                        value = state.editBody,
                        onValueChange = viewModel::onEditBody,
                        singleLine = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                    )
                    if (state.error != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(state.error!!, color = SiteColors.danger, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    SiteButton("取消", onClick = viewModel::cancelEdit, ghost = true)
                }
            }
            else -> {
                if (state.saveHint != null) {
                    Text(
                        state.saveHint!!,
                        color = SiteColors.ok,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                var lastLoaded by remember { mutableStateOf<String?>(null) }
                val pageHtml = remember(
                    state.title, state.authorName, state.publishedAt, state.updatedAt, state.kbTitle, state.html, baseUrl
                ) {
                    wrapHtml(
                        body = state.html,
                        title = state.title,
                        author = state.authorName,
                        publishedAt = state.publishedAt,
                        updatedAt = state.updatedAt,
                        kbTitle = state.kbTitle,
                        siteOrigin = baseUrl.trimEnd('/')
                    )
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    view?.evaluateJavascript("window.__paintMath && window.__paintMath();", null)
                                }
                            }
                            @SuppressLint("SetJavaScriptEnabled")
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.builtInZoomControls = false
                            settings.displayZoomControls = false
                            settings.setSupportZoom(false)
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.loadsImagesAutomatically = true
                            settings.blockNetworkImage = false
                            setBackgroundColor(0xFFFFFFFF.toInt())
                        }
                    },
                    update = { web ->
                        if (pageHtml != lastLoaded) {
                            lastLoaded = pageHtml
                            // about:blank base avoids sending site Referer to hotlink-protected CDNs (e.g. nlark/yuque)
                            web.loadDataWithBaseURL("about:blank", pageHtml, "text/html", "utf-8", null)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

internal fun wrapHtml(
    body: String,
    title: String,
    author: String,
    publishedAt: String,
    updatedAt: String,
    kbTitle: String,
    siteOrigin: String = BuildConfig.DEFAULT_BASE_URL.trimEnd('/')
): String {
    val cleaned = prepareArticleHtml(body, siteOrigin)
    val metaBits = buildList {
        if (author.isNotBlank()) add("作者 $author")
        if (publishedAt.isNotBlank()) add("发布 $publishedAt")
        if (updatedAt.isNotBlank()) add("更新 $updatedAt")
        if (kbTitle.isNotBlank()) add(kbTitle)
    }.joinToString(" · ")
    val safeTitle = escapeHtml(title.ifBlank { "文档" })
    val safeMeta = escapeHtml(metaBits)
    return """
<!DOCTYPE html>
<html><head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no"/>
<meta name="referrer" content="no-referrer"/>
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.css"/>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.js"></script>
<style>
:root{--ink:#1a2332;--muted:#5c6b7a;--line:#e3ebf1;--accent:#1a73a8;--accent-soft:#eef5fa;--surface:#fff;}
*{box-sizing:border-box;}
html,body{background:#fff;margin:0;overflow-x:hidden;max-width:100%;}
body{font-family:"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif;
padding:16px 16px 32px;line-height:1.75;color:var(--ink);font-size:15px;
-webkit-text-size-adjust:100%;word-wrap:break-word;overflow-wrap:anywhere;}
.doc-head{margin:0 0 18px;padding-bottom:14px;border-bottom:1px solid var(--line);}
.doc-title{font-size:24px;font-weight:700;line-height:1.35;margin:0 0 10px;color:var(--ink);}
.doc-meta{font-size:12px;color:var(--muted);line-height:1.5;}
.prose{max-width:100%;overflow-x:hidden;}
h1,h2,h3,h4,h5{line-height:1.35;margin:1.1em 0 0.45em;}
h1{font-size:22px;} h2{font-size:19px;} h3{font-size:17px;}
p{margin:0.75em 0;}
img,video{max-width:100%;height:auto;display:block;margin:12px auto;}
img[data-align="center"],video[data-align="center"]{margin-left:auto;margin-right:auto;}
a{color:var(--accent);text-decoration:none;word-break:break-all;}
pre,code{font-family:Consolas,"Courier New",monospace;}
:not(pre)>code{background:#f7f9fb;border:1px solid var(--line);border-radius:3px;padding:1px 4px;font-size:0.92em;
white-space:pre-wrap;word-break:break-all;overflow-wrap:anywhere;max-width:100%;}
pre{background:#f7f9fb;border:1px solid var(--line);border-radius:4px;padding:12px;overflow-x:auto;max-width:100%;
-webkit-overflow-scrolling:touch;white-space:pre;}
blockquote{margin:12px 0;padding:4px 12px;border-left:3px solid var(--accent);color:var(--muted);background:#fafbfc;}
ul,ol{padding-left:1.4em;}
.math-block{display:block;overflow-x:auto;margin:12px 0;text-align:center;max-width:100%;}
.math-inline{display:inline;vertical-align:middle;max-width:100%;}
.tableWrapper,div[data-type="table"],.table-wrap{overflow-x:auto;-webkit-overflow-scrolling:touch;margin:12px 0;max-width:100%;}
table{border-collapse:collapse;border-spacing:0;width:max-content;min-width:100%;
table-layout:auto!important;display:table!important;background:#fff;writing-mode:horizontal-tb;}
th,td{display:table-cell;border:1px solid var(--line);padding:8px 10px;vertical-align:top;
text-align:left;writing-mode:horizontal-tb!important;word-break:break-word;
white-space:normal;min-width:4.5em;max-width:18em;font-size:13px;line-height:1.5;}
th{background:var(--accent-soft);font-weight:600;}
col,colgroup{width:auto!important;}
.katex{font-size:1.05em;}
.katex-display{overflow-x:auto;overflow-y:hidden;max-width:100%;}
</style></head><body>
<header class="doc-head">
  <h1 class="doc-title">$safeTitle</h1>
  <div class="doc-meta">$safeMeta</div>
</header>
<div class="prose" id="content">$cleaned</div>
<script>
window.__paintMath = function() {
  if (typeof katex === 'undefined') return;
  document.querySelectorAll('[data-latex]').forEach(function(el) {
    if (el.getAttribute('data-painted') === '1') return;
    var display = el.getAttribute('data-type') === 'mathBlock';
    var latex = el.getAttribute('data-latex') || '';
    try {
      el.innerHTML = katex.renderToString(latex, { throwOnError: false, displayMode: display });
      el.setAttribute('data-painted', '1');
    } catch (e) {}
  });
};
function ready() {
  if (typeof katex !== 'undefined') { window.__paintMath(); return; }
  setTimeout(ready, 40);
}
ready();
document.addEventListener('DOMContentLoaded', ready);
</script>
</body></html>
""".trimIndent()
}

internal fun prepareArticleHtml(html: String, siteOrigin: String = BuildConfig.DEFAULT_BASE_URL.trimEnd('/')): String {
    if (html.isBlank()) return ""
    val origin = siteOrigin.trimEnd('/')
    var out = html
        .replace(Regex("""\scolwidth="[^"]*"""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\sdata-colwidth="[^"]*"""", RegexOption.IGNORE_CASE), "")
        // Yuque paste often uses decimal widths that leave huge empty boxes when the image is blocked
        .replace(Regex("""\swidth="[\d.]+"""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\sheight="[\d.]+"""", RegexOption.IGNORE_CASE), "")
        .replace(
            Regex("""\sstyle="([^"]*)"""", RegexOption.IGNORE_CASE)
        ) { m ->
            val style = m.groupValues[1]
                .split(';')
                .map { it.trim() }
                .filter {
                    it.isNotEmpty() &&
                        !it.startsWith("width", true) &&
                        !it.startsWith("min-width", true) &&
                        !it.startsWith("height", true)
                }
                .joinToString(";")
            if (style.isBlank()) "" else """ style="$style""""
        }
    // Absolute-ize site-relative media so about:blank base still resolves /uploads/...
    out = out.replace(
        Regex("""(?i)(\s(?:src|href)=["'])(/uploads/[^"']+)(["'])""")
    ) { m -> "${m.groupValues[1]}$origin${m.groupValues[2]}${m.groupValues[3]}" }
    out = out.replace(
        Regex("""(?i)(\s(?:src|href)=["'])(uploads/[^"']+)(["'])""")
    ) { m -> "${m.groupValues[1]}$origin/${m.groupValues[2]}${m.groupValues[3]}" }
    // Hotlink-safe: strip Referer for third-party CDNs (nlark / yuque / etc.)
    out = ensureMediaReferrerPolicy(out)
    return out
}

/** Ensure <img>/<video> request without Referer (Yuque CDN ACL). */
internal fun ensureMediaReferrerPolicy(html: String): String {
    return html.replace(Regex("""(?i)<(img|video)\b([^>]*)>""")) { m ->
        val tag = m.groupValues[1]
        var attrs = m.groupValues[2]
        if (!attrs.contains("referrerpolicy", ignoreCase = true)) {
            attrs += """ referrerpolicy="no-referrer""""
        }
        if (tag.equals("img", true) && !attrs.contains("loading=", ignoreCase = true)) {
            attrs += """ loading="lazy""""
        }
        "<$tag$attrs>"
    }
}

private fun escapeHtml(s: String): String =
    s.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
