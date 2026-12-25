package com.zhiyuxue.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.zhiyuxue.app.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

class AppPreferences(context: Context) {
    private val keyToken = stringPreferencesKey("auth_token")
    private val keyUsername = stringPreferencesKey("auth_username")
    private val keyDisplayName = stringPreferencesKey("auth_display_name")
    private val keyJwBaseUrl = stringPreferencesKey("jw_base_url")
    private val keyJwCookie = stringPreferencesKey("jw_cookie")
    private val keyJwTerm = stringPreferencesKey("jw_term")
    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("zhiyuxue_prefs_${BuildConfig.FLAVOR}") }
    )

    val baseUrl: String = normalizeUrl(BuildConfig.DEFAULT_BASE_URL)

    val token: Flow<String> = dataStore.data.map { it[keyToken].orEmpty() }
    val username: Flow<String> = dataStore.data.map { it[keyUsername].orEmpty() }
    val displayName: Flow<String> = dataStore.data.map { it[keyDisplayName].orEmpty() }
    val loggedIn: Flow<Boolean> = token.map { it.isNotBlank() }
    val jwBaseUrl: Flow<String> = dataStore.data.map { it[keyJwBaseUrl].orEmpty() }
    val jwCookie: Flow<String> = dataStore.data.map { it[keyJwCookie].orEmpty() }
    val jwTerm: Flow<String> = dataStore.data.map { it[keyJwTerm].orEmpty().ifBlank { DEFAULT_JW_TERM } }

    fun tokenBlocking(): String = runBlocking { token.first() }
    fun usernameBlocking(): String = runBlocking { username.first() }
    fun jwBaseUrlBlocking(owner: String): String = runBlocking { jwValue(owner, "base") }
    fun jwCookieBlocking(owner: String): String = runBlocking { jwValue(owner, "cookie") }
    fun jwTermBlocking(owner: String): String = runBlocking {
        jwValue(owner, "term").ifBlank { DEFAULT_JW_TERM }
    }

    suspend fun saveSession(token: String, username: String, displayName: String) {
        dataStore.edit {
            it[keyToken] = token
            it[keyUsername] = username
            it[keyDisplayName] = displayName
        }
    }

    suspend fun clearSession() {
        dataStore.edit {
            it.remove(keyToken)
            it.remove(keyUsername)
            it.remove(keyDisplayName)
        }
    }

    suspend fun saveJwSession(owner: String, baseUrl: String, cookie: String) {
        val o = sanitizeOwner(owner)
        dataStore.edit {
            it[stringPreferencesKey("jw_base_url_$o")] = baseUrl.trim().trimEnd('/')
            it[stringPreferencesKey("jw_cookie_$o")] = cookie.trim()
        }
    }

    suspend fun clearJwSession(owner: String) {
        val o = sanitizeOwner(owner)
        dataStore.edit {
            it.remove(stringPreferencesKey("jw_base_url_$o"))
            it.remove(stringPreferencesKey("jw_cookie_$o"))
        }
    }

    suspend fun saveJwTerm(owner: String, term: String) {
        val o = sanitizeOwner(owner)
        dataStore.edit {
            it[stringPreferencesKey("jw_term_$o")] = term.trim().ifBlank { DEFAULT_JW_TERM }
        }
    }

    /**
     * One-shot: move pre-tenant JW keys onto the logged-in owner only.
     * Guest must not inherit another person's 教务 cookie.
     */
    suspend fun migrateLegacyJwIfNeeded(owner: String) {
        val o = sanitizeOwner(owner)
        dataStore.edit { prefs ->
            val migratedKey = stringPreferencesKey("jw_legacy_migrated")
            if (prefs[migratedKey] == "1") return@edit
            // Keep legacy keys until a logged-in owner can claim them; guest never inherits.
            if (o == "guest") return@edit
            val legacyBase = prefs[keyJwBaseUrl].orEmpty()
            val legacyCookie = prefs[keyJwCookie].orEmpty()
            val legacyTerm = prefs[keyJwTerm].orEmpty()
            if (legacyBase.isNotBlank() || legacyCookie.isNotBlank()) {
                val baseKey = stringPreferencesKey("jw_base_url_$o")
                val cookieKey = stringPreferencesKey("jw_cookie_$o")
                if (prefs[baseKey].isNullOrBlank() && legacyBase.isNotBlank()) {
                    prefs[baseKey] = legacyBase
                }
                if (prefs[cookieKey].isNullOrBlank() && legacyCookie.isNotBlank()) {
                    prefs[cookieKey] = legacyCookie
                }
                if (legacyTerm.isNotBlank()) {
                    val termKey = stringPreferencesKey("jw_term_$o")
                    if (prefs[termKey].isNullOrBlank()) prefs[termKey] = legacyTerm
                }
            }
            prefs.remove(keyJwBaseUrl)
            prefs.remove(keyJwCookie)
            prefs.remove(keyJwTerm)
            prefs[migratedKey] = "1"
        }
    }

    private suspend fun jwValue(owner: String, kind: String): String {
        val o = sanitizeOwner(owner)
        val prefs = dataStore.data.first()
        return when (kind) {
            "base" -> prefs[stringPreferencesKey("jw_base_url_$o")].orEmpty()
            "cookie" -> prefs[stringPreferencesKey("jw_cookie_$o")].orEmpty()
            else -> prefs[stringPreferencesKey("jw_term_$o")].orEmpty()
        }
    }

    companion object {
        const val DEFAULT_JW_TERM = "2026-2027-1"

        fun sanitizeOwner(owner: String): String {
            val raw = owner.trim().lowercase().ifBlank { "guest" }
            return raw.replace(Regex("[^a-z0-9._-]"), "_")
        }

        fun normalizeUrl(raw: String): String {
            var u = raw.trim()
            if (u.isEmpty()) return BuildConfig.DEFAULT_BASE_URL
            if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://$u"
            while (u.endsWith("/")) u = u.dropLast(1)
            return u
        }
    }
}
