package com.zhiyuxue.app.ui.doc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.HomeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DocUiState(
    val loading: Boolean = true,
    val title: String = "",
    val html: String = "",
    val authorName: String = "",
    val publishedAt: String = "",
    val updatedAt: String = "",
    val kbTitle: String = "",
    val docId: Long? = null,
    val loggedIn: Boolean = false,
    val editing: Boolean = false,
    val editTitle: String = "",
    val editBody: String = "",
    val saving: Boolean = false,
    val error: String? = null,
    val saveHint: String? = null
)

class DocViewModel(
    private val kbSlug: String,
    private val docSlug: String,
    private val repo: HomeRepository,
    private val authRepo: AuthRepository
) : ViewModel() {
    private val internal = MutableStateFlow(DocUiState())

    val state: StateFlow<DocUiState> = combine(authRepo.loggedIn, internal) { loggedIn, ui ->
        ui.copy(loggedIn = loggedIn)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DocUiState())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            internal.update { it.copy(loading = true, error = null, saveHint = null, editing = false) }
            val loggedIn = authRepo.loggedIn.first()
            repo.loadDocPage(kbSlug, docSlug, loggedIn)
                .onSuccess { page ->
                    val doc = page.document
                    val title = doc?.title.orEmpty()
                    val html = doc?.contentHtml.orEmpty()
                    internal.update {
                        it.copy(
                            loading = false,
                            title = title.ifBlank { docSlug },
                            html = html,
                            authorName = page.authorName.ifBlank { "志于学" },
                            publishedAt = formatTime(doc?.publishedAt),
                            updatedAt = formatTime(doc?.updatedAt),
                            kbTitle = page.kbTitle,
                            docId = doc?.id,
                            editTitle = title,
                            editBody = htmlToEditable(html),
                            error = null
                        )
                    }
                    if (doc?.id == null && loggedIn) resolveDocId()
                }
                .onFailure { e ->
                    internal.update { it.copy(loading = false, error = e.message ?: "加载失败") }
                }
        }
    }

    private suspend fun resolveDocId() {
        val kbId = repo.findKbId(kbSlug) ?: return
        repo.findAdminDocId(kbId, docSlug).onSuccess { id ->
            if (id != null) internal.update { it.copy(docId = id) }
        }
    }

    fun startEdit() {
        val cur = internal.value
        internal.update {
            it.copy(
                editing = true,
                editTitle = cur.title,
                editBody = htmlToEditable(cur.html),
                saveHint = null,
                error = null
            )
        }
        viewModelScope.launch {
            if (internal.value.docId == null) resolveDocId()
        }
    }

    fun cancelEdit() {
        internal.update { it.copy(editing = false, saveHint = null) }
    }

    fun onEditTitle(v: String) = internal.update { it.copy(editTitle = v) }
    fun onEditBody(v: String) = internal.update { it.copy(editBody = v) }

    fun save() {
        val id = internal.value.docId
        if (id == null) {
            internal.update { it.copy(error = "无法定位文档，请确认已登录且有权限") }
            return
        }
        viewModelScope.launch {
            internal.update { it.copy(saving = true, error = null, saveHint = null) }
            val html = editableToHtml(internal.value.editBody)
            repo.updateDoc(id, internal.value.editTitle.trim(), html)
                .onSuccess {
                    internal.update {
                        it.copy(
                            saving = false,
                            editing = false,
                            title = it.editTitle.trim().ifBlank { it.title },
                            html = html,
                            saveHint = "已保存"
                        )
                    }
                }
                .onFailure { e ->
                    internal.update {
                        it.copy(saving = false, error = e.message ?: "保存失败")
                    }
                }
        }
    }

    companion object {
        fun factory(
            kbSlug: String,
            docSlug: String,
            repo: HomeRepository,
            authRepo: AuthRepository
        ) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                DocViewModel(kbSlug, docSlug, repo, authRepo) as T
        }

        fun htmlToEditable(html: String): String {
            if (html.isBlank()) return ""
            return html
                .replace(Regex("(?i)<br\\s*/?>"), "\n")
                .replace(Regex("(?i)</p\\s*>"), "\n\n")
                .replace(Regex("(?i)<p[^>]*>"), "")
                .replace(Regex("<[^>]+>"), "")
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
        }

        fun editableToHtml(text: String): String {
            val parts = text.replace("\r\n", "\n").split(Regex("\n\\s*\n"))
            return parts.joinToString("") { p ->
                val line = p.trim().replace("\n", "<br/>")
                if (line.isEmpty()) "" else "<p>$line</p>"
            }.ifBlank { "<p></p>" }
        }

        fun formatTime(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            // ISO-8601 → yyyy-MM-dd HH:mm
            val t = raw.replace('T', ' ').removeSuffix("Z")
            return t.take(16)
        }
    }
}
