package com.example.lessonschedule.model

import java.time.LocalTime

data class BellSlot(
    val lessonNumber: Int,
    val startTime: String,
    val endTime: String,
    val label: String = ""
) {
    fun displayLabel(): String = label.ifBlank { lessonNumber.toString() }
    fun fullTitle(): String = if (label.isNotBlank() && label != lessonNumber.toString()) label else "$lessonNumber урок"
}

data class LessonEntry(val lessonNumber: Int, val subject: String, val room: String = "")

data class ScheduleData(
    val weekBells: Map<Int, List<BellSlot>>,
    val weekLessons: Map<Int, List<LessonEntry>>,
    val weekArrivalTimes: Map<Int, String> = emptyMap()
) {
    fun bellsForDay(day: Int) = weekBells[day].orEmpty().sortedBy { it.lessonNumber }
    fun lessonsForDay(day: Int) = weekLessons[day].orEmpty().sortedBy { it.lessonNumber }
    fun arrivalTimeForDay(day: Int) = weekArrivalTimes[day].orEmpty().trim()
}

data class DisplayLesson(
    val lessonNumber: Int,
    val label: String,
    val subject: String,
    val room: String,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val isCurrent: Boolean,
    val isNext: Boolean,
    val isPast: Boolean
)

enum class StatusType { ACTIVE, BREAK, ARRIVAL, TOMORROW }

data class WidgetScheduleState(
    val dayHeader: String,
    val arrivalBadgeText: String,
    val statusText: String,
    val statusType: StatusType,
    val lessons: List<DisplayLesson>,
    val scrollTargetIndex: Int
)