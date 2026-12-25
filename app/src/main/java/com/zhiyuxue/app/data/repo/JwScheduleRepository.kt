package com.zhiyuxue.app.data.repo

import android.content.Context
import com.squareup.moshi.Moshi
import com.zhiyuxue.app.data.jw.JwApiResponse
import com.zhiyuxue.app.data.jw.JwAuthExpiredException
import com.zhiyuxue.app.data.jw.JwScheduleMapper
import com.zhiyuxue.app.data.jw.SchedulePayload
import com.zhiyuxue.app.data.prefs.AppPreferences
import com.zhiyuxue.app.data.remote.AdminApi
import com.zhiyuxue.app.data.remote.CourseScheduleRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class JwScheduleRepository(
    private val context: Context,
    private val prefs: AppPreferences,
    private val moshi: Moshi,
    private val adminApi: AdminApi,
    private val authRepo: AuthRepository
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val payloadAdapter = moshi.adapter(SchedulePayload::class.java)

    private fun owner(): String = authRepo.ownerKeyNow()

    private fun cacheFile(owner: String = owner()): File =
        File(context.filesDir, "jw_schedule_cache_${AppPreferences.sanitizeOwner(owner)}.json")

    suspend fun loadLocal(): SchedulePayload = withContext(Dispatchers.IO) {
        val owner = owner()
        prefs.migrateLegacyJwIfNeeded(owner)
        migrateLegacyCacheIfNeeded(owner)
        val local = readCache(owner)
        if (authRepo.isLoggedInNow()) {
            val remote = pullServerIfLoggedIn(owner)
            if (remote != null) return@withContext remote
        }
        local ?: SchedulePayload(term = prefs.jwTermBlocking(owner))
    }

    suspend fun refresh(): Result<SchedulePayload> = withContext(Dispatchers.IO) {
        runCatching {
            val owner = owner()
            prefs.migrateLegacyJwIfNeeded(owner)
            val base = prefs.jwBaseUrlBlocking(owner)
            val cookie = prefs.jwCookieBlocking(owner)
            if (base.isBlank() || cookie.isBlank()) {
                throw JwAuthExpiredException("尚未登录教务，请先登录获取鉴权")
            }
            val term = prefs.jwTermBlocking(owner)
            val url = buildScheduleUrl(base)
            val body = FormBody.Builder()
                .add("XNXQDM", term)
                .add("XQDM", "00")
                .build()
            val req = Request.Builder()
                .url(url)
                .post(body)
                .header("Cookie", cookie)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", buildReferer(base))
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (isAuthExpired(resp.code, text, resp.header("Location"))) {
                    prefs.clearJwSession(owner)
                    throw JwAuthExpiredException()
                }
                if (!resp.isSuccessful) {
                    if (resp.code == 404 || resp.code == 403) {
                        prefs.clearJwSession(owner)
                    }
                    error("课表请求失败 HTTP ${resp.code}")
                }
                val api = apiAdapter.fromJson(text)
                    ?: error("课表响应无法解析")
                if (api.code != null && api.code != "0") {
                    if (looksLikeLogin(api.msg, text)) {
                        prefs.clearJwSession(owner)
                        throw JwAuthExpiredException(api.msg ?: "教务登录已失效")
                    }
                    error(api.msg ?: "课表接口返回错误 code=${api.code}")
                }
                val detail = api.datas?.getMyScheduleDetail
                    ?: error("课表数据为空")
                val payload = JwScheduleMapper.fromApi(term, detail)
                writeCacheAndMaybePush(owner, payload)
                payload
            }
        }
    }

    suspend fun saveSession(baseUrl: String, cookie: String) = withContext(Dispatchers.IO) {
        val owner = owner()
        prefs.migrateLegacyJwIfNeeded(owner)
        prefs.saveJwSession(owner, normalizeJwBase(baseUrl), cookie)
    }

    fun hasSession(): Boolean {
        val owner = owner()
        return prefs.jwBaseUrlBlocking(owner).isNotBlank() && prefs.jwCookieBlocking(owner).isNotBlank()
    }

    private val apiAdapter = moshi.adapter(JwApiResponse::class.java)

    private fun readCache(owner: String): SchedulePayload? {
        val f = cacheFile(owner)
        if (!f.exists()) return null
        return runCatching { payloadAdapter.fromJson(f.readText()) }.getOrNull()
    }

    /** Pre-tenant cache: only attach to a logged-in owner, never to guest. */
    private fun migrateLegacyCacheIfNeeded(owner: String) {
        val flag = File(context.filesDir, "jw_schedule_legacy_migrated")
        if (flag.exists()) return
        val legacy = File(context.filesDir, "jw_schedule_cache.json")
        if (owner == "guest") {
            if (!legacy.exists()) runCatching { flag.writeText("1") }
            return
        }
        if (legacy.exists() && !cacheFile(owner).exists()) {
            runCatching { legacy.copyTo(cacheFile(owner), overwrite = false) }
        }
        if (legacy.exists()) legacy.delete()
        runCatching { flag.writeText("1") }
    }

    private suspend fun writeCacheAndMaybePush(owner: String, payload: SchedulePayload) {
        val json = payloadAdapter.toJson(payload)
        cacheFile(owner).writeText(json)
        if (authRepo.isLoggedInNow() && owner != "guest") {
            runCatching { adminApi.putCourseSchedule(CourseScheduleRequest(payloadJson = json)) }
        }
    }

    private suspend fun pullServerIfLoggedIn(owner: String): SchedulePayload? {
        if (!authRepo.isLoggedInNow() || owner == "guest") return null
        return runCatching {
            val remote = adminApi.courseSchedule()
            val raw = remote.payloadJson?.takeIf { it.isNotBlank() } ?: return null
            val payload = payloadAdapter.fromJson(raw) ?: return null
            cacheFile(owner).writeText(raw)
            payload
        }.getOrNull()
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        private const val API_PATH = "/jwapp/sys/kbapp/api/wdkbcx/getMyScheduleDetail.do"
        private const val REFERER_PATH = "/jwapp/sys/kbapp/*default/index.do"

        fun normalizeJwBase(raw: String): String {
            var u = raw.trim()
            if (u.isBlank()) return ""
            val idx = u.indexOf("/jwapp", ignoreCase = true)
            if (idx > 0) u = u.substring(0, idx)
            while (u.endsWith("/")) u = u.dropLast(1)
            return u
        }

        fun buildScheduleUrl(base: String): String =
            normalizeJwBase(base) + API_PATH

        fun buildReferer(base: String): String =
            normalizeJwBase(base) + REFERER_PATH

        fun isAuthExpired(code: Int, body: String, location: String?): Boolean {
            if (code == 401 || code == 403) return true
            if (code in 300..399) {
                val loc = location.orEmpty().lowercase()
                if (loc.contains("login") || loc.contains("cas") || loc.contains("authserver")) return true
            }
            return looksLikeLogin(null, body)
        }

        fun looksLikeLogin(msg: String?, body: String): Boolean {
            val blob = ((msg ?: "") + "\n" + body).lowercase()
            return blob.contains("未登录") ||
                blob.contains("请登录") ||
                blob.contains("login") && (blob.contains("<html") || blob.contains("authserver")) ||
                blob.contains("cas/login") ||
                blob.contains("session") && blob.contains("expire")
        }
    }
}
