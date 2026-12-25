package com.zhiyuxue.app.data.repo

import com.zhiyuxue.app.data.remote.AdminApi
import com.zhiyuxue.app.data.remote.AdminDocDto
import com.zhiyuxue.app.data.remote.BlogApi
import com.zhiyuxue.app.data.remote.DocDetailDto
import com.zhiyuxue.app.data.remote.DocUpdateRequest
import com.zhiyuxue.app.data.remote.HomeResponse
import com.zhiyuxue.app.data.remote.KbPageResponse
import com.zhiyuxue.app.data.remote.SearchHitDto
import com.zhiyuxue.app.data.remote.TreeDocDto

data class DocPage(
    val document: DocDetailDto?,
    val authorName: String,
    val accountSlug: String,
    val kbTitle: String
)

class HomeRepository(
    private val api: BlogApi,
    private val adminApi: AdminApi
) {
    suspend fun loadHome(loggedIn: Boolean): Result<HomeResponse> = runCatching {
        if (!loggedIn) return@runCatching api.home()
        val items = adminApi.knowledgeBases().items.sortedWith(kbComparator)
        HomeResponse(
            displayName = null,
            knowledgeBases = items,
            recentDocuments = emptyList()
        )
    }

    /** Match site admin list: public first, then private; each group by sortOrder ASC, updatedAt DESC. */
    private val kbComparator = compareBy<com.zhiyuxue.app.data.remote.KbDto> {
        if (it.visibility.equals("private", ignoreCase = true)) 1 else 0
    }.thenBy { it.sortOrder ?: Int.MAX_VALUE }
        .thenByDescending { it.updatedAt.orEmpty() }

    suspend fun search(q: String, loggedIn: Boolean): Result<List<SearchHitDto>> = runCatching {
        if (q.isBlank()) emptyList()
        else if (loggedIn) adminApi.search(q.trim()).items
        else api.search(q.trim()).items
    }

    suspend fun loadKb(slug: String, loggedIn: Boolean): Result<KbPageResponse> = runCatching {
        // Logged-in: prefer admin document list (same order/set as website admin tree).
        if (loggedIn) {
            val kb = adminApi.knowledgeBases().items.firstOrNull { it.kbSlug == slug }
            if (kb != null) {
                val kbId = kb.id ?: throw IllegalStateException("知识库缺少 id")
                val docs = adminApi.documents(kbId).items.map { it.toTreeDoc() }
                return@runCatching KbPageResponse(knowledgeBase = kb, documents = docs)
            }
        }
        api.kb(slug)
    }

    suspend fun loadDocPage(kb: String, doc: String, loggedIn: Boolean): Result<DocPage> = runCatching {
        val pub = runCatching { api.doc(kb, doc) }
        if (pub.isSuccess) {
            val page = pub.getOrThrow()
            return@runCatching DocPage(
                document = page.document,
                authorName = page.displayName.orEmpty().ifBlank { "志于学" },
                accountSlug = page.accountSlug.orEmpty(),
                kbTitle = page.knowledgeBase?.title.orEmpty()
            )
        }
        if (!loggedIn) throw pub.exceptionOrNull() ?: IllegalStateException("文档不存在")
        val kbDto = adminApi.knowledgeBases().items.firstOrNull { it.kbSlug == kb }
            ?: throw IllegalStateException("知识库不存在")
        val kbId = kbDto.id ?: throw IllegalStateException("知识库缺少 id")
        val adminDoc = adminApi.documents(kbId).items.firstOrNull { it.docSlug == doc }
            ?: throw IllegalStateException("文档不存在")
        val me = runCatching { adminApi.me() }.getOrNull()
        DocPage(
            document = DocDetailDto(
                id = adminDoc.id,
                title = adminDoc.title,
                contentHtml = adminDoc.contentHtml,
                updatedAt = adminDoc.updatedAt,
                docSlug = adminDoc.docSlug,
                publishedAt = null
            ),
            authorName = me?.displayName.orEmpty().ifBlank { me?.username.orEmpty().ifBlank { "志于学" } },
            accountSlug = me?.accountSlug.orEmpty(),
            kbTitle = kbDto.title.orEmpty()
        )
    }

    suspend fun updateDoc(
        id: Long,
        title: String,
        contentHtml: String,
        status: String = "published"
    ): Result<AdminDocDto?> = runCatching {
        adminApi.updateDocument(
            id,
            DocUpdateRequest(title = title, contentHtml = contentHtml, status = status)
        ).item
    }

    suspend fun findAdminDocId(kbId: Long, docSlug: String): Result<Long?> = runCatching {
        adminApi.documents(kbId).items.firstOrNull { it.docSlug == docSlug }?.id
    }

    suspend fun findKbId(slug: String): Long? =
        runCatching { adminApi.knowledgeBases().items.firstOrNull { it.kbSlug == slug }?.id }.getOrNull()

    private fun AdminDocDto.toTreeDoc() = TreeDocDto(
        id = id,
        docSlug = docSlug,
        title = title,
        parentId = parentId,
        kind = kind,
        sortOrder = sortOrder,
        updatedAt = updatedAt
    )
}
