package com.zhiyuxue.app.data.jw

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object TeachingWeek {
    private val mdFmt = DateTimeFormatter.ofPattern("M/d")

    /**
     * Parse week strings like `1-8周`, `10-12周(双)`, `9周,12周`, `6-8周(双),10-14周,16周`.
     */
    fun parseWeekSet(weeks: String): Set<Int> {
        if (weeks.isBlank()) return emptySet()
        val out = linkedSetOf<Int>()
        val segments = weeks.replace("周", "").split(',')
        for (raw in segments) {
            val seg = raw.trim()
            if (seg.isEmpty()) continue
            val odd = seg.contains("(单)")
            val even = seg.contains("(双)")
            val core = seg.replace("(单)", "").replace("(双)", "").trim()
            val range = Regex("""(\d+)\s*-\s*(\d+)""").find(core)
            val nums = if (range != null) {
                val a = range.groupValues[1].toInt()
                val b = range.groupValues[2].toInt()
                (minOf(a, b)..maxOf(a, b)).toList()
            } else {
                Regex("""\d+""").find(core)?.value?.toIntOrNull()?.let { listOf(it) }.orEmpty()
            }
            nums.forEach { n ->
                when {
                    odd && n % 2 == 0 -> Unit
                    even && n % 2 != 0 -> Unit
                    else -> out.add(n)
                }
            }
        }
        return out
    }

    fun maxWeek(courses: List<CourseItem>): Int =
        courses.flatMap { it.coveredWeeks() }.maxOrNull()?.coerceAtLeast(1) ?: 18

    fun currentWeek(term: String, today: LocalDate = LocalDate.now(), max: Int = 22): Int {
        val start = termStart(term)
        val days = ChronoUnit.DAYS.between(start, today).toInt()
        if (days < 0) return 1
        return (days / 7 + 1).coerceIn(1, max.coerceAtLeast(1))
    }

    /**
     * Teaching week = Sunday → Saturday.
     * Autumn ≈ first Sunday on/before Sept 1; spring ≈ first Sunday on/before Mar 1.
     */
    fun termStart(term: String): LocalDate {
        val parts = term.split('-')
        val startYear = parts.getOrNull(0)?.toIntOrNull() ?: LocalDate.now().year
        val endYear = parts.getOrNull(1)?.toIntOrNull() ?: (startYear + 1)
        val season = parts.getOrNull(2)?.toIntOrNull() ?: 1
        val anchor = if (season == 2) LocalDate.of(endYear, 3, 1) else LocalDate.of(startYear, 9, 1)
        return anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    }

    /** Inclusive Sunday..Saturday for the given teaching week. */
    fun weekRange(term: String, week: Int): Pair<LocalDate, LocalDate> {
        val start = termStart(term.ifBlank { "2026-2027-1" }).plusWeeks((week - 1).coerceAtLeast(0).toLong())
        return start to start.plusDays(6)
    }

    fun weekRangeLabel(term: String, week: Int): String {
        val (a, b) = weekRange(term, week)
        return "${a.format(mdFmt)} – ${b.format(mdFmt)}"
    }

    /** Column order for UI: Sun..Sat mapped from API dayOfWeek (1=Mon…7=Sun). */
    val displayDayOrder: List<Int> = listOf(7, 1, 2, 3, 4, 5, 6)
    val displayDayLabels: List<String> = listOf("日", "一", "二", "三", "四", "五", "六")
}
