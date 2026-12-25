package com.zhiyuxue.app.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface BlogApi {
    @GET("api/public/home")
    suspend fun home(): HomeResponse

    @GET("api/public/search")
    suspend fun search(
        @Query("q") q: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): SearchResponse

    @GET("api/public/kb/{kb}")
    suspend fun kb(@Path("kb") kb: String): KbPageResponse

    @GET("api/public/kb/{kb}/{doc}")
    suspend fun doc(
        @Path("kb") kb: String,
        @Path("doc") doc: String
    ): DocDetailResponse
}

interface AdminApi {
    @POST("api/admin/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @GET("api/admin/me")
    suspend fun me(): MeResponse

    @GET("api/admin/stats")
    suspend fun stats(): StatsResponse

    @GET("api/admin/knowledge-bases")
    suspend fun knowledgeBases(): KbListResponse

    @GET("api/admin/knowledge-bases/{kbId}/documents")
    suspend fun documents(@Path("kbId") kbId: Long): AdminDocListResponse

    @PUT("api/admin/documents/{id}")
    suspend fun updateDocument(@Path("id") id: Long, @Body body: DocUpdateRequest): AdminDocUpdateResponse

    @GET("api/admin/mail/folders")
    suspend fun mailFolders(): MailFoldersResponse

    @GET("api/admin/mail/messages")
    suspend fun mailMessages(
        @Query("folder") folder: String = "INBOX",
        @Query("limit") limit: Int = 40
    ): MailListResponse

    @GET("api/admin/mail/messages/{uid}")
    suspend fun mailRead(
        @Path("uid") uid: Long,
        @Query("folder") folder: String = "INBOX"
    ): MailDetailDto

    @POST("api/admin/mail/send")
    suspend fun mailSend(@Body body: MailSendRequest): OkResponse

    @GET("api/admin/mail/unread")
    suspend fun mailUnread(): MailUnreadResponse

    @GET("api/admin/search")
    suspend fun search(
        @Query("q") q: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): SearchResponse

    @GET("api/admin/focus-sessions")
    suspend fun focusSessions(): FocusSessionListResponse

    @POST("api/admin/focus-sessions")
    suspend fun createFocusSession(@Body body: FocusSessionCreateRequest): FocusSessionCreateResponse

    @GET("api/admin/todos")
    suspend fun todos(): ScheduleItemListResponse

    @POST("api/admin/todos")
    suspend fun createTodo(@Body body: ScheduleItemRequest): ScheduleItemMutationResponse

    @PUT("api/admin/todos/{id}")
    suspend fun updateTodo(@Path("id") id: Long, @Body body: ScheduleItemRequest): ScheduleItemMutationResponse

    @DELETE("api/admin/todos/{id}")
    suspend fun deleteTodo(@Path("id") id: Long): OkResponse

    @GET("api/admin/course-schedule")
    suspend fun courseSchedule(): CourseScheduleResponse

    @PUT("api/admin/course-schedule")
    suspend fun putCourseSchedule(@Body body: CourseScheduleRequest): OkResponse
}

@JsonClass(generateAdapter = true)
data class OkResponse(val ok: Boolean? = null)

@JsonClass(generateAdapter = true)
data class KbListResponse(val items: List<KbDto> = emptyList())

@JsonClass(generateAdapter = true)
data class AdminDocListResponse(val items: List<AdminDocDto> = emptyList())

@JsonClass(generateAdapter = true)
data class AdminDocDto(
    val id: Long? = null,
    val kbId: Long? = null,
    val docSlug: String? = null,
    val title: String? = null,
    val contentHtml: String? = null,
    val status: String? = null,
    val kind: String? = null,
    val parentId: Long? = null,
    val sortOrder: Int? = null,
    val updatedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class DocUpdateRequest(
    val title: String? = null,
    val contentHtml: String? = null,
    val status: String? = null,
    val parentId: Long? = null,
    val sortOrder: Int? = null,
    val tags: List<String>? = null,
    val kind: String? = null
)

@JsonClass(generateAdapter = true)
data class AdminDocUpdateResponse(
    val ok: Boolean? = null,
    val item: AdminDocDto? = null
)

@JsonClass(generateAdapter = true)
data class MailFoldersResponse(val items: List<MailFolderDto> = emptyList())

@JsonClass(generateAdapter = true)
data class MailFolderDto(
    val name: String? = null,
    val label: String? = null
)

@JsonClass(generateAdapter = true)
data class MailSendRequest(
    val to: String,
    val cc: String? = null,
    val subject: String,
    val body: String? = null,
    val inReplyTo: String? = null
)

@JsonClass(generateAdapter = true)
data class MailUnreadResponse(val unread: Int = 0)

@JsonClass(generateAdapter = true)
data class FocusSessionCreateRequest(
    val label: String,
    val durationSec: Int,
    val endedAt: String? = null,
    val startedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class FocusSessionCreateResponse(
    val ok: Boolean? = null,
    val item: FocusSessionDto? = null
)

@JsonClass(generateAdapter = true)
data class FocusSessionListResponse(
    val items: List<FocusSessionDto> = emptyList(),
    val totalCount: Int = 0,
    val totalSec: Long = 0,
    val todayCount: Int = 0,
    val todaySec: Long = 0
)

@JsonClass(generateAdapter = true)
data class FocusSessionDto(
    val id: Long? = null,
    val label: String? = null,
    val durationSec: Int? = null,
    val endedAt: String? = null,
    val startedAt: String? = null,
    val uploadedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class ScheduleItemRequest(
    val title: String,
    val note: String? = null,
    val dueAt: Long,
    val done: Boolean? = null,
    val archived: Boolean? = null,
    val createdAt: Long? = null
)

@JsonClass(generateAdapter = true)
data class ScheduleItemDto(
    val id: Long? = null,
    val title: String? = null,
    val note: String? = null,
    val dueAt: Long? = null,
    val done: Boolean? = null,
    val archived: Boolean? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

@JsonClass(generateAdapter = true)
data class ScheduleItemListResponse(
    val items: List<ScheduleItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ScheduleItemMutationResponse(
    val ok: Boolean? = null,
    val item: ScheduleItemDto? = null
)

@JsonClass(generateAdapter = true)
data class CourseScheduleRequest(
    val payloadJson: String
)

@JsonClass(generateAdapter = true)
data class CourseScheduleResponse(
    val payloadJson: String? = null,
    val updatedAt: String? = null
)
