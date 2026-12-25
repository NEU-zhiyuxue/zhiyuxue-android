package com.zhiyuxue.app.data.repo

import android.content.Context
import com.zhiyuxue.app.data.local.ScheduleDao
import com.zhiyuxue.app.data.local.ScheduleEntity
import com.zhiyuxue.app.data.remote.AdminApi
import com.zhiyuxue.app.data.remote.ScheduleItemRequest
import com.zhiyuxue.app.notify.ScheduleReminder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleRepository(
    private val context: Context,
    private val dao: ScheduleDao,
    private val adminApi: AdminApi,
    private val authRepo: AuthRepository
) {
    private val ownerKeyFlow: Flow<String> = combine(authRepo.loggedIn, authRepo.username) { loggedIn, user ->
        ownerKey(loggedIn, user)
    }.distinctUntilChanged()

    fun observeActive(): Flow<List<ScheduleEntity>> =
        ownerKeyFlow.flatMapLatest { dao.observeActive(it) }

    fun observeArchived(): Flow<List<ScheduleEntity>> =
        ownerKeyFlow.flatMapLatest { dao.observeArchived(it) }

    fun observeArchivedCount(): Flow<Int> =
        ownerKeyFlow.flatMapLatest { dao.observeArchivedCount(it) }

    suspend fun add(title: String, note: String, dueAt: Long): Long {
        val owner = currentOwner()
        val createdAt = System.currentTimeMillis()
        val localId = dao.upsert(
            ScheduleEntity(
                title = title.trim(),
                note = note.trim(),
                dueAt = dueAt,
                createdAt = createdAt,
                ownerKey = owner
            )
        )
        var saved = ScheduleEntity(
            id = localId,
            title = title.trim(),
            note = note.trim(),
            dueAt = dueAt,
            createdAt = createdAt,
            ownerKey = owner
        )
        ScheduleReminder.sync(context, saved)
        if (canSync(owner)) {
            runCatching {
                val res = adminApi.createTodo(
                    ScheduleItemRequest(
                        title = saved.title,
                        note = saved.note,
                        dueAt = saved.dueAt,
                        done = false,
                        archived = false,
                        createdAt = saved.createdAt
                    )
                )
                val rid = res.item?.id
                if (rid != null) {
                    saved = saved.copy(remoteId = rid)
                    dao.update(saved)
                }
            }
        }
        return localId
    }

    suspend fun update(item: ScheduleEntity, title: String, note: String, dueAt: Long) {
        val next = item.copy(
            title = title.trim(),
            note = note.trim(),
            dueAt = dueAt,
            archived = false,
            done = false
        )
        dao.update(next)
        ScheduleReminder.sync(context, next)
        pushUpdate(next)
    }

    suspend fun archive(item: ScheduleEntity) {
        ScheduleReminder.cancel(context, item.id)
        val next = item.copy(done = true, archived = true)
        dao.update(next)
        pushUpdate(next)
    }

    suspend fun restore(item: ScheduleEntity) {
        val next = item.copy(done = false, archived = false)
        dao.update(next)
        ScheduleReminder.sync(context, next)
        pushUpdate(next)
    }

    suspend fun migrateDoneToArchive(): Int {
        val owner = currentOwner()
        val done = dao.listDoneNotArchived(owner)
        for (item in done) {
            ScheduleReminder.cancel(context, item.id)
            val next = item.copy(done = true, archived = true)
            dao.update(next)
            pushUpdate(next)
        }
        return done.size
    }

    suspend fun archiveExpired(nowMs: Long = System.currentTimeMillis()): Int {
        val owner = currentOwner()
        val expired = dao.listExpired(owner, nowMs)
        for (item in expired) {
            ScheduleReminder.cancel(context, item.id)
            val next = item.copy(done = true, archived = true)
            dao.update(next)
            pushUpdate(next)
        }
        return expired.size
    }

    suspend fun delete(item: ScheduleEntity) {
        ScheduleReminder.cancel(context, item.id)
        dao.delete(item)
        val rid = item.remoteId
        if (rid != null && canSync(item.ownerKey)) {
            runCatching { adminApi.deleteTodo(rid) }
        }
    }

    /** Pull server todos into the logged-in tenant; no-op for guests. */
    suspend fun syncFromServer(): Result<Unit> = runCatching {
        if (!authRepo.isLoggedInNow()) return@runCatching
        val owner = currentOwner()
        if (owner == "guest") return@runCatching
        for (local in dao.listByOwner(owner)) {
            if (local.remoteId == null) pushUpdate(local)
        }
        val remote = adminApi.todos()
        val existing = dao.listByOwner(owner)
        val byRemote = existing.filter { it.remoteId != null }.associateBy { it.remoteId }
        for (item in remote.items) {
            val rid = item.id ?: continue
            val title = item.title?.takeIf { it.isNotBlank() } ?: continue
            val dueAt = item.dueAt ?: continue
            val local = byRemote[rid]
            val mapped = ScheduleEntity(
                id = local?.id ?: 0,
                title = title,
                note = item.note.orEmpty(),
                dueAt = dueAt,
                done = item.done == true,
                archived = item.archived == true,
                createdAt = item.createdAt ?: local?.createdAt ?: System.currentTimeMillis(),
                ownerKey = owner,
                remoteId = rid
            )
            if (local == null) {
                val id = dao.upsert(mapped.copy(id = 0))
                ScheduleReminder.sync(context, mapped.copy(id = id))
            } else {
                dao.update(mapped)
                if (!mapped.archived) ScheduleReminder.sync(context, mapped)
                else ScheduleReminder.cancel(context, mapped.id)
            }
        }
    }

    private suspend fun pushUpdate(item: ScheduleEntity) {
        if (!canSync(item.ownerKey)) return
        runCatching {
            val body = ScheduleItemRequest(
                title = item.title,
                note = item.note,
                dueAt = item.dueAt,
                done = item.done,
                archived = item.archived,
                createdAt = item.createdAt
            )
            if (item.remoteId != null) {
                adminApi.updateTodo(item.remoteId, body)
            } else {
                val res = adminApi.createTodo(body)
                val rid = res.item?.id
                if (rid != null) dao.update(item.copy(remoteId = rid))
            }
        }
    }

    private fun currentOwner(): String =
        ownerKey(authRepo.isLoggedInNow(), authRepo.usernameNow())

    private fun canSync(owner: String): Boolean =
        owner != "guest" && authRepo.isLoggedInNow()

    companion object {
        fun ownerKey(loggedIn: Boolean, username: String): String =
            if (loggedIn && username.isNotBlank()) username.trim().lowercase() else "guest"
    }
}
