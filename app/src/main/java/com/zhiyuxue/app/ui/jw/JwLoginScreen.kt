package com.zhiyuxue.app.ui.jw

import android.widget.Toast
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zhiyuxue.app.data.repo.JwScheduleRepository
import com.zhiyuxue.app.ui.components.Muted
import com.zhiyuxue.app.ui.components.SiteButton
import com.zhiyuxue.app.ui.components.SiteTopBar
import com.zhiyuxue.app.ui.components.siteClickable
import com.zhiyuxue.app.ui.theme.SiteColors

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun JwLoginScreen(
    onBack: () -> Unit,
    onSessionCaptured: (baseUrl: String, cookie: String) -> Unit
) {
    val context = LocalContext.current
    var progress by remember { mutableFloatStateOf(0f) }
    var currentUrl by remember { mutableStateOf(START_URL) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var hint by remember {
        mutableStateOf("请在此登录 WebVPN，再打开「我的课表」页面，然后点右上角「完成」保存鉴权")
    }
    var status by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }

    fun captureNow(): Boolean {
        if (saving) return false
        val url = webViewRef?.url ?: currentUrl
        val captured = captureSession(url) ?: run {
            hint = "请先进入教务课表页（地址含 /jwapp/），再点完成"
            Toast.makeText(context, "未检测到教务会话，请打开「我的课表」后再试", Toast.LENGTH_SHORT).show()
            return false
        }
        saving = true
        status = "鉴权已保存，正在同步课表…"
        hint = "鉴权抓取成功"
        Toast.makeText(context, "鉴权已保存，正在同步课表", Toast.LENGTH_SHORT).show()
        onSessionCaptured(captured.first, captured.second)
        return true
    }

    Column(Modifier.fillMaxSize()) {
        SiteTopBar(
            title = "教务浏览器",
            leading = {
                Box(
                    Modifier
                        .padding(4.dp)
                        .siteClickable(onClick = {
                            val wv = webViewRef
                            if (wv != null && wv.canGoBack()) wv.goBack() else onBack()
                        })
                        .padding(8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = SiteColors.muted)
                }
            },
            trailing = {
                SiteButton(
                    if (saving) "保存中" else "完成",
                    onClick = { captureNow() },
                    enabled = !saving
                )
            }
        )
        if (progress in 0f..0.99f) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = SiteColors.accent,
                trackColor = SiteColors.line
            )
        }
        Text(
            hint,
            color = if (status.startsWith("鉴权")) SiteColors.ok else SiteColors.muted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
        if (status.isNotBlank()) {
            Text(status, color = SiteColors.ok, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp))
        }
        Muted(currentUrl, Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewRef = this
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    configureJwWebView(this)
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress / 100f
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean = false

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            currentUrl = url.orEmpty()
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            val u = url.orEmpty()
                            currentUrl = u
                            view?.evaluateJavascript(
                                "(function(){try{window.dispatchEvent(new Event('resize'));}catch(e){}})();",
                                null
                            )
                            when {
                                u.contains("kbapp", ignoreCase = true) ||
                                    u.contains("wdkb", ignoreCase = true) -> {
                                    hint = "已打开课表相关页，可点右上角「完成」保存鉴权"
                                    status = "检测到课表页"
                                }
                                u.contains("/jwapp/", ignoreCase = true) -> {
                                    hint = "已进入教务。请打开「我的课表」后点右上角「完成」"
                                    status = "检测到 jwapp"
                                }
                                u.contains("login", ignoreCase = true) ||
                                    u.contains("authserver", ignoreCase = true) -> {
                                    hint = "请完成统一身份认证登录"
                                }
                            }
                        }
                    }
                    loadUrl(START_URL)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureJwWebView(web: WebView) {
    CookieManager.getInstance().apply {
        setAcceptCookie(true)
        setAcceptThirdPartyCookies(web, true)
    }
    web.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        setSupportZoom(true)
        javaScriptCanOpenWindowsAutomatically = true
        setSupportMultipleWindows(false)
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        cacheMode = WebSettings.LOAD_DEFAULT
        mediaPlaybackRequiresUserGesture = false
        userAgentString = CHROME_MOBILE_UA
        allowFileAccess = false
        allowContentAccess = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            safeBrowsingEnabled = true
        }
    }
    web.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
}

private fun captureSession(pageUrl: String): Pair<String, String>? {
    val cookieManager = CookieManager.getInstance()
    cookieManager.flush()
    if (!pageUrl.contains("/jwapp", ignoreCase = true)) return null
    val base = JwScheduleRepository.normalizeJwBase(pageUrl)
    if (base.isBlank()) return null
    val hosts = linkedSetOf(
        pageUrl,
        base,
        "https://webvpn.neu.edu.cn/",
        START_URL
    )
    val parts = linkedSetOf<String>()
    hosts.forEach { h ->
        cookieManager.getCookie(h)?.split(';')?.map { it.trim() }?.filter { it.isNotEmpty() }
            ?.forEach { parts.add(it) }
    }
    if (parts.isEmpty()) return null
    return base to parts.joinToString("; ")
}

private const val START_URL = "https://webvpn.neu.edu.cn/"
private const val CHROME_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/120.0.0.0 Mobile Safari/537.36"
