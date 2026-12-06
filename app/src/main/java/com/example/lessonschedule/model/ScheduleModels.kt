package com.example.lessonschedule.model

import java.time.LocalTime

data class BellSlot(
    val lessonNumber: Int,
    val startTime: String, // "HH:mm"
    val endTime: String    // "HH:mm"
)

data class LessonEntry(
    val lessonNumber: Int,
    val subject: String,
    val room: String = ""
)

data class ScheduleData(
    val bellSlots: List<BellSlot>,
    // Ключ: 1 (Пн) .. 6 (Сб)
    val weekLessons: Map<Int, List<LessonEntry>>
)

data class DisplayLesson(
    val lessonNumber: Int,
    val subject: String,
    val room: String,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val isCurrent: Boolean,
    val isNext: Boolean
)

enum class StatusType {
    ACTIVE,
    BREAK,
    TOMORROW
}

data class WidgetScheduleState(
    val dayHeader: String,
    val statusText: String,
    val statusType: StatusType,
    val lessons: List<DisplayLesson>,
    val scrollTargetIndex: Int
)