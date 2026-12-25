package com.zhiyuxue.app.ui.mail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.remote.MailBriefDto
import com.zhiyuxue.app.data.remote.MailDetailDto
import com.zhiyuxue.app.data.remote.MailFolderDto
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.MailRepository
import com.zhiyuxue.app.notify.AppNotifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MailUiState(
    val loggedIn: Boolean = false,
    val loading: Boolean = false,
    val folders: List<MailFolderDto> = emptyList(),
    val folder: String = "INBOX",
    val items: List<MailBriefDto> = emptyList(),
    val detail: MailDetailDto? = null,
    val composing: Boolean = false,
    val draftTo: String = "",
    val draftCc: String = "",
    val draftSubject: String = "",
    val draftBody: String = "",
    val sending: Boolean = false,
    val error: String? = null,
    val hint: String? = null
)

class MailViewModel(
    app: Application,
    private val mailRepo: MailRepository,
    private val authRepo: AuthRepository
) : AndroidViewModel(app) {
    private val internal = MutableStateFlow(MailUiState())

    val state: StateFlow<MailUiState> = combine(authRepo.loggedIn, internal) { loggedIn, ui ->
        ui.copy(loggedIn = loggedIn)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        MailUiState(loggedIn = authRepo.isLoggedInNow())
    )

    init {
        viewModelScope.launch {
            authRepo.loggedIn.collect { ok ->
                if (ok) bootstrap() else internal.value = MailUiState(loggedIn = false)
            }
        }
    }

    private fun bootstrap() {
        viewModelScope.launch {
            internal.update { it.copy(loading = true, error = null) }
            mailRepo.folders()
                .onSuccess { raw ->
                    val folders = orderFolders(raw)
                    val folder = folders.firstOrNull { it.name.equals("INBOX", true) }?.name
                        ?: folders.firstOrNull { (it.label ?: "").contains("收件箱") }?.name
                        ?: folders.firstOrNull()?.name
                        ?: "INBOX"
                    internal.update { it.copy(folders = folders, folder = folder) }
                    loadMessages(folder)
                    mailRepo.unread().onSuccess { n ->
                        AppNotifier.mailUnread(getApplication(), n)
                    }
                }
                .onFailure { e ->
                    internal.update { it.copy(loading = false, error = e.message ?: "文件夹加载失败") }
                }
        }
    }

    fun selectFolder(name: String) {
        if (name == internal.value.folder) return
        internal.update { it.copy(folder = name, detail = null, composing = false) }
        loadMessages(name)
    }

    fun refresh() = loadMessages(internal.value.folder)

    private fun loadMessages(folder: String) {
        viewModelScope.launch {
            internal.update { it.copy(loading = true, error = null, detail = null) }
            mailRepo.list(folder)
                .onSuccess { res ->
                    internal.update {
                        it.copy(loading = false, items = res.items, error = null)
                    }
                }
                .onFailure { e ->
                    internal.update { it.copy(loading = false, error = e.message ?: "加载失败") }
                }
        }
    }

    fun open(uid: Long) {
        viewModelScope.launch {
            val folder = internal.value.folder
            internal.update { it.copy(loading = true, error = null) }
            mailRepo.read(uid, folder)
                .onSuccess { detail ->
                    internal.update {
                        it.copy(
                            loading = false,
                            detail = detail,
                            composing = false,
                            items = it.items.map { m -> if (m.uid == uid) m.copy(seen = true) else m }
                        )
                    }
                }
                .onFailure { e ->
                    internal.update { it.copy(loading = false, error = e.message ?: "打开失败") }
                }
        }
    }

    fun closeDetail() = internal.update { it.copy(detail = null) }

    fun startCompose(prefillTo: String = "", prefillSubject: String = "", prefillBody: String = "") {
        internal.update {
            it.copy(
                composing = true,
                detail = null,
                draftTo = prefillTo,
                draftCc = "",
                draftSubject = prefillSubject,
                draftBody = prefillBody,
                hint = null,
                error = null
            )
        }
    }

    fun reply() {
        val cur = internal.value.detail ?: return
        val from = cur.from.orEmpty()
        val email = Regex("<([^>]+)>").find(from)?.groupValues?.getOrNull(1) ?: from
        val subject = cur.subject.orEmpty()
        val re = if (subject.startsWith("Re:", true)) subject else "Re: $subject"
        startCompose(email, re, "\n\n---- 原文 ----\n${cur.text.orEmpty()}")
    }

    fun cancelCompose() = internal.update { it.copy(composing = false) }

    fun onDraftTo(v: String) = internal.update { it.copy(draftTo = v) }
    fun onDraftCc(v: String) = internal.update { it.copy(draftCc = v) }
    fun onDraftSubject(v: String) = internal.update { it.copy(draftSubject = v) }
    fun onDraftBody(v: String) = internal.update { it.copy(draftBody = v) }

    fun send() {
        val s = internal.value
        if (s.draftTo.isBlank() || s.draftSubject.isBlank()) {
            internal.update { it.copy(error = "请填写收件人与主题") }
            return
        }
        viewModelScope.launch {
            internal.update { it.copy(sending = true, error = null, hint = null) }
            mailRepo.send(s.draftTo, s.draftSubject, s.draftBody, s.draftCc)
                .onSuccess {
                    internal.update {
                        it.copy(sending = false, composing = false, hint = "已发送")
                    }
                    loadMessages(internal.value.folder)
                }
                .onFailure { e ->
                    internal.update {
                        it.copy(sending = false, error = e.message ?: "发送失败")
                    }
                }
        }
    }

    companion object {
        fun factory(app: Application, mailRepo: MailRepository, authRepo: AuthRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MailViewModel(app, mailRepo, authRepo) as T
            }

        /** Align with web Mail.vue: 收件箱 → 已发送 → 草稿箱 → 已删除 → 垃圾邮件. */
        fun orderFolders(folders: List<MailFolderDto>): List<MailFolderDto> {
            fun rank(f: MailFolderDto): Int {
                val n = f.name.orEmpty().lowercase()
                val label = f.label.orEmpty()
                return when {
                    n == "inbox" || label == "收件箱" -> 0
                    n.contains("sent") || label.contains("已发送") -> 1
                    n.contains("draft") || label.contains("草稿") -> 2
                    n.contains("trash") || n.contains("deleted") ||
                        label.contains("已删除") || label.contains("回收") -> 3
                    n.contains("junk") || n.contains("spam") || label.contains("垃圾") -> 4
                    else -> 5
                }
            }
            return folders.sortedWith(
                compareBy<MailFolderDto> { rank(it) }
                    .thenBy { it.label ?: it.name.orEmpty() }
            )
        }
    }
}
