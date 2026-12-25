package com.zhiyuxue.app.data.repo

import android.content.Context
import com.zhiyuxue.app.data.local.TimerSessionDao
import com.zhiyuxue.app.data.local.TimerSessionEntity
import com.zhiyuxue.app.data.remote.AdminApi
import com.zhiyuxue.app.data.remote.FocusSessionCreateRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class ChartPoint(
    val label: String,
    val seconds: Long
)

@OptIn(ExperimentalCoroutinesApi::class)
class TimerRepository(
    context: Context,
    private val dao: TimerSessionDao,
    private val adminApi: AdminApi,
    private val authRepo: AuthRepository
) {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val flags = context.applicationContext.getSharedPreferences("zhiyuxue_tenant_flags", Context.MODE_PRIVATE)
    private val syncMutex = Mutex()

    private val ownerKeyFlow: Flow<String> = combine(authRepo.loggedIn, authRepo.username) { loggedIn, user ->
        ScheduleRepository.ownerKey(loggedIn, user)
    }.distinctUntilChanged()

    fun observeRecent(): Flow<List<TimerSessionEntity>> =
        ownerKeyFlow.flatMapLatest { dao.observeByOwner(it) }

    suspend fun saveSession(label: String, durationSec: Int, startedAt: Long? = null): Long {
        if (durationSec <= 0) return -1
        val owner = currentOwner()
        val endedAt = System.currentTimeMillis()
        val localId = dao.insert(
            TimerSessionEntity(
                label = label,
                durationSec = durationSec,
                endedAt = endedAt,
                startedAt = startedAt,
                ownerKey = owner
            )
        )
        if (canSync(owner)) {
            syncMutex.withLock {
                val saved = dao.listByOwner(owner).firstOrNull { it.id == localId }
                if (saved != null && saved.remoteId == null) runCatching { pushOne(saved, owner) }
            }
        }
        return localId
    }

    suspend fun syncFromServer(): Result<Unit> = runCatching {
        syncMutex.withLock {
            claimLegacyRowsIfNeeded()
            if (!authRepo.isLoggedInNow()) return@runCatching
            val owner = currentOwner()
            if (owner == "guest") return@runCatching
            pullRemote(owner)
            pushUnsynced(owner)
        }
    }

    private suspend fun pullRemote(owner: String) {
        val remote = adminApi.focusSessions()
        val existing = dao.listByOwner(owner)
        val byRemote = existing.filter { it.remoteId != null }.associateBy { it.remoteId }.toMutableMap()
        val byFingerprint = existing.associateBy { fingerprint(it.label, it.durationSec, it.endedAt) }.toMutableMap()
        for (item in remote.items) {
            val rid = item.id ?: continue
            val sec = item.durationSec ?: continue
            val ended = parseEnded(item.endedAt) ?: continue
            val started = parseEnded(item.startedAt)
            val uploaded = parseEnded(item.uploadedAt)
            val label = item.label.orEmpty().ifBlank { "专注" }
            if (byRemote[rid] != null) continue
            val localDup = byFingerprint[fingerprint(label, sec, ended)]
            if (localDup != null) {
                if (localDup.remoteId == null) {
                    val bound = localDup.copy(
                        remoteId = rid,
                        ownerKey = owner,
                        startedAt = localDup.startedAt ?: started,
                        uploadedAt = localDup.uploadedAt ?: uploaded
                    )
                    dao.update(bound)
                    byRemote[rid] = bound
                    byFingerprint[fingerprint(label, sec, ended)] = bound
                }
                continue
            }
            val inserted = TimerSessionEntity(
                label = label,
                durationSec = sec,
                endedAt = ended,
                startedAt = started,
                uploadedAt = uploaded,
                remoteId = rid,
                ownerKey = owner
            )
            dao.insert(inserted)
            byRemote[rid] = inserted
            byFingerprint[fingerprint(label, sec, ended)] = inserted
        }
    }

    /** Daily totals for a calendar month (YearMonth). */
    suspend fun monthSeries(yearMonth: YearMonth): List<ChartPoint> {
        val owner = currentOwner()
        val days = yearMonth.lengthOfMonth()
        val out = ArrayList<ChartPoint>(days)
        for (d in 1..days) {
            val day = yearMonth.atDay(d)
            val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val sec = dao.sumBetween(owner, from, to)
            out += ChartPoint(label = "%02d".format(d), seconds = sec)
        }
        return out
    }

    /** Monthly totals for a calendar year. */
    suspend fun yearSeries(year: Int): List<ChartPoint> {
        val owner = currentOwner()
        val out = ArrayList<ChartPoint>(12)
        for (m in 1..12) {
            val ym = YearMonth.of(year, m)
            val from = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val to = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val sec = dao.sumBetween(owner, from, to)
            out += ChartPoint(label = "${m}月", seconds = sec)
        }
        return out
    }

    suspend fun clear() = dao.clearOwner(currentOwner())

    private suspend fun claimLegacyRowsIfNeeded() {
        if (flags.getBoolean(KEY_TIMER_OWNER_CLAIMED, false)) return
        val owner = currentOwner()
        if (owner == "guest") return
        dao.reassignGuestTo(owner)
        flags.edit().putBoolean(KEY_TIMER_OWNER_CLAIMED, true).apply()
    }

    private suspend fun pushUnsynced(owner: String) {
        for (item in dao.listByOwner(owner)) {
            if (item.remoteId != null) continue
            val fresh = dao.listByOwner(owner).firstOrNull { it.id == item.id } ?: continue
            if (fresh.remoteId != null) continue
            runCatching { pushOne(fresh, owner) }
        }
    }

    private suspend fun pushOne(item: TimerSessionEntity, owner: String) {
        if (item.remoteId != null) return
        val res = adminApi.createFocusSession(
            FocusSessionCreateRequest(
                label = item.label,
                durationSec = item.durationSec,
                endedAt = Instant.ofEpochMilli(item.endedAt).toString(),
                startedAt = item.startedAt?.let { Instant.ofEpochMilli(it).toString() }
            )
        )
        val remoteId = res.item?.id ?: return
        val uploadedAt = parseEnded(res.item.uploadedAt) ?: System.currentTimeMillis()
        dao.update(
            item.copy(
                remoteId = remoteId,
                ownerKey = owner,
                startedAt = item.startedAt ?: parseEnded(res.item.startedAt),
                uploadedAt = uploadedAt
            )
        )
    }

    private fun currentOwner(): String = authRepo.ownerKeyNow()

    private fun canSync(owner: String): Boolean =
        owner != "guest" && authRepo.isLoggedInNow()

    private fun fingerprint(label: String, durationSec: Int, endedAt: Long): String {
        // Second precision: Instant round-trip can shift millis slightly.
        return "${label.ifBlank { "专注" }}|$durationSec|${endedAt / 1000}"
    }

    private fun parseEnded(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDate.parse(raw.take(10)).atStartOfDay(zone).toInstant().toEpochMilli()
            }.getOrNull()
    }

    companion object {
        private const val KEY_TIMER_OWNER_CLAIMED = "timer_owner_claimed_v1"
    }
}
