package com.example.lessonschedule.data

import com.example.lessonschedule.model.BellSlot
import com.example.lessonschedule.model.DisplayLesson
import com.example.lessonschedule.model.ScheduleData
import com.example.lessonschedule.model.StatusType
import com.example.lessonschedule.model.WidgetScheduleState
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object ScheduleCalculator {

    val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val DAY_NAMES = arrayOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")

    fun computeWidgetState(data: ScheduleData): WidgetScheduleState {
        val now = LocalDateTime.now()
        val todayDow = now.dayOfWeek.value // 1=Mon .. 7=Sun
        val currentDay = if (todayDow in 1..6) todayDow else 1 // Вс -> Пн
        val currentTime = now.toLocalTime()

        val dayLessons = data.weekLessons[currentDay].orEmpty()
        val bells = data.bellSlots.sortedBy { it.lessonNumber }

        // Построение списка DisplayLesson для текущего дня
        val displayLessons = mutableListOf<DisplayLesson>()
        var currentIndex = -1
        var nextIndex = -1
        var foundCurrent = false
        var foundNext = false

        for (slot in bells) {
            val lessonEntry = dayLessons.find { it.lessonNumber == slot.lessonNumber }
            val subject = lessonEntry?.subject ?: ""
            val room = lessonEntry?.room ?: ""

            val startTime = LocalTime.parse(slot.startTime, TIME_FORMAT)
            val endTime = LocalTime.parse(slot.endTime, TIME_FORMAT)

            val isCurrent = !foundCurrent && currentTime >= startTime && currentTime < endTime
            val isNext = !foundNext && currentTime < startTime

            if (isCurrent) {
                currentIndex = displayLessons.size
                foundCurrent = true
            } else if (isNext && nextIndex == -1) {
                nextIndex = displayLessons.size
                foundNext = true
            }

            displayLessons.add(DisplayLesson(
                lessonNumber = slot.lessonNumber,
                subject = subject,
                room = room,
                startTime = startTime,
                endTime = endTime,
                isCurrent = isCurrent,
                isNext = isNext
            ))
        }

        // Определение статуса и текста обратного отсчёта
        val (statusText, statusType) = when {
            currentIndex != -1 -> {
                val currentLesson = displayLessons[currentIndex]
                val remaining = Duration.between(currentTime, currentLesson.endTime).toMinutes()
                "До конца урока: $remaining мин" to StatusType.ACTIVE
            }
            nextIndex != -1 -> {
                val nextLesson = displayLessons[nextIndex]
                val remaining = Duration.between(currentTime, nextLesson.startTime).toMinutes()
                "До звонка: $remaining мин" to StatusType.BREAK
            }
            else -> {
                // Уроки закончились или их нет — показываем до завтра/понедельника
                val tomorrowDay = if (currentDay == 6) 1 else currentDay + 1
                val firstBellTomorrow = bells.firstOrNull()?.startTime
                    ?.let { LocalTime.parse(it, TIME_FORMAT) }
                    ?: LocalTime.of(8, 30)
                val tomorrowStart = LocalDateTime.of(LocalDate.now().plusDays(1), firstBellTomorrow)
                val minutesUntil = Duration.between(now, tomorrowStart).toMinutes()
                val hours = minutesUntil / 60
                val mins = minutesUntil % 60
                val timeStr = if (hours > 0) "$hours ч $mins мин" else "$mins мин"
                "До завтра: $timeStr" to StatusType.TOMORROW
            }
        }

        val dayHeader = DAY_NAMES[currentDay - 1]
        val scrollTarget = if (currentIndex != -1) currentIndex else if (nextIndex != -1) nextIndex else 0

        return WidgetScheduleState(
            dayHeader = dayHeader,
            statusText = statusText,
            statusType = statusType,
            lessons = displayLessons,
            scrollTargetIndex = scrollTarget
        )
    }
}