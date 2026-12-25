package com.zhiyuxue.app.data.jw

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SchedulePayload(
    val term: String = "",
    val termName: String? = null,
    val source: String? = null,
    val count: Int = 0,
    val courses: List<CourseItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CourseSegment(
    val weeks: String = "",
    val teachers: List<String> = emptyList(),
    val campus: String? = null,
    val place: String? = null,
    val raw: String = ""
)

@JsonClass(generateAdapter = true)
data class CourseItem(
    val weekday: Int = 1,
    val weekdayName: String = "",
    val startSection: Int = 1,
    val endSection: Int = 1,
    val startTime: String = "",
    val endTime: String = "",
    val courseName: String = "",
    val teachClassCode: String = "",
    val classNo: String = "",
    val weekTeacherRaw: String = "",
    val weeks: String = "",
    val teachers: List<String> = emptyList(),
    val place: String? = null,
    val campus: String = "",
    val target: String? = null,
    val credit: Double = 0.0,
    val color: String = "#E8F0F7",
    val segments: List<CourseSegment> = emptyList(),
    val displayLines: List<String> = emptyList()
) {
    /** All weeks covered by main weeks string + every segment. */
    fun coveredWeeks(): Set<Int> {
        val out = linkedSetOf<Int>()
        out += TeachingWeek.parseWeekSet(weeks)
        segments.forEach { out += TeachingWeek.parseWeekSet(it.weeks) }
        return out
    }

    /** Segment that matches the teaching week (for place/teacher). */
    fun segmentForWeek(week: Int): CourseSegment? =
        segments.firstOrNull { week in TeachingWeek.parseWeekSet(it.weeks) }
}

@JsonClass(generateAdapter = true)
data class JwApiResponse(
    val code: String? = null,
    val datas: JwApiDatas? = null,
    val msg: String? = null
)

@JsonClass(generateAdapter = true)
data class JwApiDatas(
    val getMyScheduleDetail: JwScheduleDetail? = null
)

@JsonClass(generateAdapter = true)
data class JwScheduleDetail(
    val termName: String? = null,
    val arrangedList: List<JwArrangedItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class JwArrangedItem(
    val dayOfWeek: Int? = null,
    val beginSection: Int? = null,
    val endSection: Int? = null,
    val beginTime: String? = null,
    val endTime: String? = null,
    val courseName: String? = null,
    val courseCode: String? = null,
    val teachClassId: String? = null,
    val teachingTarget: String? = null,
    val weeksAndTeachers: String? = null,
    val placeName: String? = null,
    val campusName: String? = null,
    val credit: String? = null,
    val color: String? = null,
    val cellDetail: List<JwTextLine>? = null,
    val titleDetail: List<JwTextLine>? = null,
    val cellWeekTeacherClassroomDetail: List<JwTextLine>? = null,
    val titleWeekTeacherClassroomDetail: List<JwTextLine>? = null
)

@JsonClass(generateAdapter = false)
data class JwTextLine(
    val color: String? = null,
    val text: String? = null
) {
    fun lineText(): String = text?.takeIf { it.isNotBlank() }.orEmpty()
}

class JwAuthExpiredException(message: String = "教务登录已失效，请重新登录") : Exception(message)

object JwScheduleMapper {
    private val weekdayNames = arrayOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")
    private val weekPrefix = Regex(
        """^((?:\d+(?:\s*-\s*\d+)?周(?:\((?:单|双)\))?(?:[,，]\s*)?)+)"""
    )
    private val campusRe = Regex("""南湖校区|浑南校区|秦皇岛校区""")

    fun fromApi(term: String, detail: JwScheduleDetail): SchedulePayload {
        val courses = detail.arrangedList.mapNotNull { it.toCourseItem() }
        return SchedulePayload(
            term = term,
            termName = detail.termName,
            source = "getMyScheduleDetail.do",
            count = courses.size,
            courses = courses
        )
    }

    private fun JwArrangedItem.toCourseItem(): CourseItem? {
        val weekday = dayOfWeek ?: return null
        val start = beginSection ?: 1
        val end = endSection ?: start
        val raw = weeksAndTeachers.orEmpty()
        var (weeks, teachers) = parseWeeksAndTeachers(raw)
        val lines = cellDetail
            ?.map { it.lineText() }
            ?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }
            ?: titleDetail?.map { it.lineText() }?.filter { it.isNotBlank() }.orEmpty()

        // Lab courses often put teachers in cellDetail when weeksAndTeachers ends with /
        if (teachers.isEmpty()) {
            teachers = extractTeachersFromLines(lines)
        }

        val segments = parseSegments(
            cellWeekTeacherClassroomDetail,
            titleWeekTeacherClassroomDetail,
            fallbackWeeks = weeks,
            fallbackTeachers = teachers,
            fallbackCampus = campusName,
            fallbackPlace = placeName
        )

        // Prefer union of segment weeks when richer than main string
        val weekUnion = segments.flatMap { TeachingWeek.parseWeekSet(it.weeks) }.toSortedSet()
        if (weekUnion.isNotEmpty() && TeachingWeek.parseWeekSet(weeks).isEmpty()) {
            weeks = weekUnion.joinToString(",") { "${it}周" }
        }

        val primary = segments.firstOrNull()
        return CourseItem(
            weekday = weekday,
            weekdayName = weekdayNames.getOrElse(weekday) { "周$weekday" },
            startSection = start,
            endSection = end,
            startTime = beginTime.orEmpty(),
            endTime = endTime.orEmpty(),
            courseName = courseName.orEmpty(),
            teachClassCode = courseCode.orEmpty(),
            classNo = teachClassId.orEmpty(),
            weekTeacherRaw = raw,
            weeks = weeks.ifBlank { primary?.weeks.orEmpty() },
            teachers = teachers.ifEmpty { primary?.teachers.orEmpty() },
            place = placeName ?: primary?.place,
            campus = campusName?.takeIf { it.isNotBlank() } ?: primary?.campus.orEmpty(),
            target = teachingTarget,
            credit = credit?.toDoubleOrNull() ?: 0.0,
            color = color?.takeIf { it.isNotBlank() } ?: "#E8F0F7",
            segments = segments,
            displayLines = lines
        )
    }

    fun parseWeeksAndTeachers(raw: String): Pair<String, List<String>> {
        if (raw.isBlank()) return "" to emptyList()
        val parts = raw.split('/', limit = 2)
        val weekPart = parts.getOrNull(0).orEmpty()
            .replace(Regex("""\[(理论|实践|主讲)]"""), "")
            .trim()
        val teacherPart = parts.getOrNull(1).orEmpty()
            .replace("[主讲]", "")
            .trim()
        val teachers = if (teacherPart.isBlank()) emptyList()
        else teacherPart.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }
        return weekPart to teachers
    }

    private fun parseSegments(
        cellSegs: List<JwTextLine>?,
        titleSegs: List<JwTextLine>?,
        fallbackWeeks: String,
        fallbackTeachers: List<String>,
        fallbackCampus: String?,
        fallbackPlace: String?
    ): List<CourseSegment> {
        val raws = (cellSegs ?: emptyList())
            .map { it.lineText() }
            .filter { it.isNotBlank() }
            .ifEmpty {
                (titleSegs ?: emptyList()).map { it.lineText() }.filter { it.isNotBlank() }
            }
            .distinct()
        if (raws.isEmpty()) {
            if (fallbackWeeks.isBlank() && fallbackPlace.isNullOrBlank()) return emptyList()
            return listOf(
                CourseSegment(
                    weeks = fallbackWeeks,
                    teachers = fallbackTeachers,
                    campus = fallbackCampus,
                    place = fallbackPlace,
                    raw = listOf(fallbackWeeks, fallbackTeachers.joinToString(","), fallbackCampus, fallbackPlace)
                        .filter { !it.isNullOrBlank() }
                        .joinToString(" ")
                )
            )
        }
        return raws.map { parseSegmentRaw(it) }
    }

    fun parseSegmentRaw(raw: String): CourseSegment {
        val trimmed = raw.trim()
        val weekMatch = weekPrefix.find(trimmed)
        val weeks = weekMatch?.groupValues?.getOrNull(1)
            ?.trimEnd(',', '，', ' ')
            .orEmpty()
        val rest = if (weekMatch != null) trimmed.removePrefix(weekMatch.value).trim() else trimmed
        val campusMatch = campusRe.find(rest)
        val campus = campusMatch?.value
        val before = if (campusMatch != null) rest.substring(0, campusMatch.range.first).trim() else rest
        val after = if (campusMatch != null) rest.substring(campusMatch.range.last + 1).trim() else ""
        val teachers = before
            .split(Regex("""[,，\s]+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.contains('周') }
        val place = after.ifBlank { null }
        return CourseSegment(
            weeks = weeks.ifBlank {
                // e.g. text without explicit 周 prefix — leave empty
                ""
            },
            teachers = teachers,
            campus = campus,
            place = place,
            raw = trimmed
        )
    }

    private fun extractTeachersFromLines(lines: List<String>): List<String> {
        // Heuristic: line like "13-15周金硕巍  南湖校区 …"
        for (line in lines) {
            val seg = parseSegmentRaw(line)
            if (seg.teachers.isNotEmpty()) return seg.teachers
        }
        return emptyList()
    }
}
