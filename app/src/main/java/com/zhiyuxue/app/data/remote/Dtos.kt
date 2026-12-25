package com.zhiyuxue.app.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HomeResponse(
    val displayName: String? = null,
    val accountSlug: String? = null,
    val knowledgeBases: List<KbDto> = emptyList(),
    val recentDocuments: List<DocDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class KbDto(
    val id: Long? = null,
    val kbSlug: String? = null,
    val title: String? = null,
    val description: String? = null,
    val visibility: String? = null,
    val sortOrder: Int? = null,
    val updatedAt: String? = null,
    val recentDocuments: List<DocDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DocDto(
    val id: Long? = null,
    val docSlug: String? = null,
    val title: String? = null,
    val updatedAt: String? = null,
    val kbSlug: String? = null,
    val kbTitle: String? = null,
    val path: String? = null
)

@JsonClass(generateAdapter = true)
data class KbPageResponse(
    val knowledgeBase: KbDto? = null,
    val documents: List<TreeDocDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TreeDocDto(
    val id: Long? = null,
    val docSlug: String? = null,
    val title: String? = null,
    val parentId: Long? = null,
    val kind: String? = null,
    val sortOrder: Int? = null,
    val updatedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class DocDetailResponse(
    val document: DocDetailDto? = null,
    val displayName: String? = null,
    val accountSlug: String? = null,
    val knowledgeBase: KbDto? = null
)

@JsonClass(generateAdapter = true)
data class DocDetailDto(
    val id: Long? = null,
    val title: String? = null,
    val contentHtml: String? = null,
    val updatedAt: String? = null,
    val docSlug: String? = null,
    val publishedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class SearchResponse(
    val items: List<SearchHitDto> = emptyList(),
    val total: Long = 0,
    val page: Int = 0,
    val size: Int = 20
)

@JsonClass(generateAdapter = true)
data class SearchHitDto(
    val title: String? = null,
    val docSlug: String? = null,
    val kbSlug: String? = null,
    val kbTitle: String? = null,
    val excerpt: String? = null,
    val updatedAt: String? = null,
    val path: String? = null
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val username: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class LoginResponse(
    val ok: Boolean? = null,
    val token: String? = null,
    val user: LoginUserDto? = null
)

@JsonClass(generateAdapter = true)
data class LoginUserDto(
    val id: Long? = null,
    val username: String? = null,
    val accountSlug: String? = null,
    val displayName: String? = null
)

@JsonClass(generateAdapter = true)
data class MeResponse(
    val id: Long? = null,
    val username: String? = null,
    val accountSlug: String? = null,
    val displayName: String? = null
)

@JsonClass(generateAdapter = true)
data class StatsResponse(
    val knowledgeBaseCount: Int = 0,
    val documentCount: Int = 0,
    val charCount: Long = 0,
    val items: List<KbStatDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class KbStatDto(
    val id: Long? = null,
    val kbSlug: String? = null,
    val title: String? = null,
    val visibility: String? = null,
    val docCount: Int = 0,
    val charCount: Long = 0
)

@JsonClass(generateAdapter = true)
data class MailListResponse(
    val items: List<MailBriefDto> = emptyList(),
    val folder: String? = null,
    val total: Int = 0
)

@JsonClass(generateAdapter = true)
data class MailBriefDto(
    val uid: Long = 0,
    val subject: String? = null,
    val from: String? = null,
    val to: String? = null,
    val seen: Boolean = true,
    val sentAt: String? = null
)

@JsonClass(generateAdapter = true)
data class MailDetailDto(
    val uid: Long = 0,
    val subject: String? = null,
    val from: String? = null,
    val to: String? = null,
    val seen: Boolean = true,
    val sentAt: String? = null,
    val text: String? = null,
    val html: String? = null
)
