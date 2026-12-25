package com.zhiyuxue.app.data.repo

import com.zhiyuxue.app.data.remote.AdminApi
import com.zhiyuxue.app.data.remote.AdminDocDto
import com.zhiyuxue.app.data.remote.KbStatDto
import com.zhiyuxue.app.data.remote.StatsResponse

class StatsRepository(private val api: AdminApi) {
    suspend fun load(): Result<StatsResponse> {
        val primary = runCatching { api.stats() }
        if (primary.isSuccess) return primary
        return runCatching { loadFallback() }
    }

    private suspend fun loadFallback(): StatsResponse {
        val kbs = api.knowledgeBases().items
        var docTotal = 0
        var charTotal = 0L
        val items = kbs.map { kb ->
            val kbId = kb.id ?: 0L
            val docs = if (kbId > 0) {
                api.documents(kbId).items.filter { it.kind == null || it.kind != "group" }
            } else {
                emptyList()
            }
            val chars = docs.sumOf { plainLen(it).toLong() }
            docTotal += docs.size
            charTotal += chars
            KbStatDto(
                id = kb.id,
                kbSlug = kb.kbSlug,
                title = kb.title,
                visibility = kb.visibility,
                docCount = docs.size,
                charCount = chars
            )
        }
        return StatsResponse(
            knowledgeBaseCount = kbs.size,
            documentCount = docTotal,
            charCount = charTotal,
            items = items
        )
    }

    private fun plainLen(doc: AdminDocDto): Int {
        val html = doc.contentHtml.orEmpty()
        if (html.isBlank()) return 0
        return html
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("&nbsp;|&#160;"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .length
    }
}
