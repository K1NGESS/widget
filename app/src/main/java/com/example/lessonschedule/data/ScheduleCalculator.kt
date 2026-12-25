package com.example.lessonschedule.data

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
    val DAY_NAMES = arrayOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")

    private data class Slot(val num: Int, val label: String, val subj: String, val room: String, val start: LocalTime, val end: LocalTime)

    fun computeWidgetState(data: ScheduleData, now: LocalDateTime = LocalDateTime.now()): WidgetScheduleState {
        val today = now.toLocalDate()
        val dow = today.dayOfWeek.value
        val time = now.toLocalTime()

        val todaySlots = if (dow in 1..6) filledSlots(data, dow) else emptyList()
        if (todaySlots.isNotEmpty() && time < todaySlots.maxOf { it.end }) {
            return buildToday(data, dow, todaySlots, time)
        }

        for (offset in 1..7) {
            val targetDate = today.plusDays(offset.toLong())
            val d = targetDate.dayOfWeek.value
            if (d !in 1..6) continue
            val slots = filledSlots(data, d)
            if (slots.isNotEmpty()) return buildFuture(data, d, targetDate, offset, slots, now)
        }

        val fallback = if (dow in 1..6) dow else 1
        return WidgetScheduleState(DAY_NAMES[fallback - 1], "", "Нет уроков", StatusType.TOMORROW, emptyList(), 0)
    }

    private fun buildToday(data: ScheduleData, day: Int, slots: List<Slot>, now: LocalTime): WidgetScheduleState {
        var curIdx = -1
        var nextIdx = -1
        val items = slots.mapIndexed { idx, s ->
            val isCur = curIdx == -1 && !now.isBefore(s.start) && now.isBefore(s.end)
            val isNext = curIdx == -1 && nextIdx == -1 && now.isBefore(s.start)
            val isPast = !now.isBefore(s.end)
            if (isCur) curIdx = idx else if (isNext) nextIdx = idx
            DisplayLesson(s.num, s.label, s.subj, s.room, s.start, s.end, isCur, isNext, isPast)
        }
        val arrStr = data.arrivalTimeForDay(day)
        val arrTime = parseTimeOrNull(arrStr)
        val arrBadge = if (arrTime != null && now.isBefore(slots.first().start)) "Прийти к $arrStr" else ""

        val (status, type) = when {
            curIdx != -1 -> "До конца: ${fmtShort(ceilMin(now, items[curIdx].endTime))}" to StatusType.ACTIVE
            arrTime != null && now.isBefore(arrTime) -> "К $arrStr • ${fmtShort(ceilMin(now, arrTime))}" to StatusType.ARRIVAL
            nextIdx != -1 -> "${if (nextIdx == 0) "До звонка" else "Перемена"}: ${fmtShort(ceilMin(now, items[nextIdx].startTime))}" to StatusType.BREAK
            else -> "Уроки завершены" to StatusType.TOMORROW
        }
        return WidgetScheduleState(DAY_NAMES[day - 1], arrBadge, status, type, items, if (curIdx != -1) curIdx else if (nextIdx != -1) nextIdx else 0)
    }

    private fun buildFuture(data: ScheduleData, day: Int, date: LocalDate, daysAhead: Int, slots: List<Slot>, now: LocalDateTime): WidgetScheduleState {
        val items = slots.map { DisplayLesson(it.num, it.label, it.subj, it.room, it.start, it.end, false, false, false) }
        val arrStr = data.arrivalTimeForDay(day)
        val arrTime = parseTimeOrNull(arrStr)
        val mins = ceilMin(now, LocalDateTime.of(date, arrTime ?: slots.first().start))
        val header = if (daysAhead == 1) "Завтра • ${DAY_NAMES[day - 1]}" else DAY_NAMES[day - 1]
        val arrBadge = if (arrTime != null) "Прийти к $arrStr" else ""
        val status = when {
            daysAhead == 1 && arrTime != null -> "К $arrStr • ${fmtLong(mins)}"
            daysAhead == 1 -> "Завтра • ${fmtLong(mins)}"
            else -> "Через ${fmtLong(mins)}"
        }
        val type = if (arrTime != null && daysAhead == 1) StatusType.ARRIVAL else StatusType.TOMORROW
        return WidgetScheduleState(header, arrBadge, status, type, items, 0)
    }

    private fun filledSlots(data: ScheduleData, day: Int): List<Slot> {
        val lessons = data.lessonsForDay(day).associateBy { it.lessonNumber }
        return data.bellsForDay(day).mapNotNull { b ->
            val l = lessons[b.lessonNumber]?.takeIf { it.subject.isNotBlank() } ?: return@mapNotNull null
            val st = parseTimeOrNull(b.startTime) ?: return@mapNotNull null
            val en = parseTimeOrNull(b.endTime) ?: return@mapNotNull null
            if (!en.isAfter(st)) return@mapNotNull null
            Slot(b.lessonNumber, b.displayLabel(), l.subject.trim(), l.room.trim(), st, en)
        }.sortedBy { it.start }
    }

    fun parseTimeOrNull(raw: String): LocalTime? =
        if (raw.isBlank()) null else runCatching { LocalTime.parse(raw.trim(), TIME_FORMAT) }.getOrNull()

    private fun ceilMin(a: LocalTime, b: LocalTime) = (Duration.between(a, b).seconds.coerceAtLeast(0L) + 59L) / 60L
    private fun ceilMin(a: LocalDateTime, b: LocalDateTime) = (Duration.between(a, b).seconds.coerceAtLeast(0L) + 59L) / 60L

    private fun fmtShort(m: Long): String {
        val h = m / 60; val r = m % 60
        return when { h > 0 && r > 0 -> "${h}ч ${r}м"; h > 0 -> "${h}ч"; else -> "$r мин" }
    }

    private fun fmtLong(m: Long): String {
        val d = m / 1440; val h = (m % 1440) / 60; val r = m % 60
        return when { d > 0 -> "${d}д ${h}ч"; h > 0 && r > 0 -> "${h}ч ${r}м"; h > 0 -> "${h}ч"; else -> "$r мин" }
    }
}