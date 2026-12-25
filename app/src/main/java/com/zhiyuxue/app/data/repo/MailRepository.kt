package com.zhiyuxue.app.data.repo

import com.zhiyuxue.app.data.remote.AdminApi
import com.zhiyuxue.app.data.remote.MailDetailDto
import com.zhiyuxue.app.data.remote.MailFolderDto
import com.zhiyuxue.app.data.remote.MailListResponse
import com.zhiyuxue.app.data.remote.MailSendRequest

class MailRepository(private val api: AdminApi) {
    suspend fun folders(): Result<List<MailFolderDto>> = runCatching {
        api.mailFolders().items.ifEmpty {
            listOf(
                MailFolderDto("INBOX", "收件箱"),
                MailFolderDto("Sent", "已发送"),
                MailFolderDto("Drafts", "草稿箱"),
                MailFolderDto("Trash", "已删除")
            )
        }
    }

    suspend fun list(folder: String = "INBOX"): Result<MailListResponse> =
        runCatching { api.mailMessages(folder = folder) }

    suspend fun read(uid: Long, folder: String = "INBOX"): Result<MailDetailDto> =
        runCatching { api.mailRead(uid = uid, folder = folder) }

    suspend fun send(
        to: String,
        subject: String,
        body: String,
        cc: String = "",
        inReplyTo: String = ""
    ): Result<Unit> = runCatching {
        api.mailSend(
            MailSendRequest(
                to = to.trim(),
                cc = cc.trim().ifBlank { null },
                subject = subject.trim(),
                body = body,
                inReplyTo = inReplyTo.ifBlank { null }
            )
        )
        Unit
    }

    suspend fun unread(): Result<Int> = runCatching { api.mailUnread().unread }
}
