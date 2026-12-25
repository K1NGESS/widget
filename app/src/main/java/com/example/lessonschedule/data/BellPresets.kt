package com.example.lessonschedule.data

import com.example.lessonschedule.model.BellSlot
import java.time.LocalTime

object BellPresets {
    fun monThuShift1() = listOf(
        BellSlot(0, "08:00", "08:35", "РОВ"),
        BellSlot(1, "08:40", "09:20", "1"),
        BellSlot(2, "09:25", "10:05", "2"),
        BellSlot(3, "10:20", "11:00", "3"),
        BellSlot(4, "11:15", "11:55", "4"),
        BellSlot(5, "12:10", "12:50", "5"),
        BellSlot(6, "12:55", "13:35", "6"),
        BellSlot(7, "13:45", "14:25", "7")
    )

    fun regularShift1() = listOf(
        BellSlot(1, "08:00", "08:40", "1"),
        BellSlot(2, "08:55", "09:35", "2"),
        BellSlot(3, "09:50", "10:30", "3"),
        BellSlot(4, "10:45", "11:25", "4"),
        BellSlot(5, "11:40", "12:20", "5"),
        BellSlot(6, "12:25", "13:05", "6"),
        BellSlot(7, "13:20", "14:00", "7"),
        BellSlot(8, "14:15", "14:55", "8")
    )

    fun saturdayDefault() = listOf(
        BellSlot(1, "08:00", "08:40", "1"),
        BellSlot(2, "08:50", "09:30", "2"),
        BellSlot(3, "09:40", "10:20", "3"),
        BellSlot(4, "10:30", "11:10", "4"),
        BellSlot(5, "11:20", "12:00", "5"),
        BellSlot(6, "12:10", "12:50", "6")
    )

    fun monThuShift2() = listOf(
        BellSlot(0, "12:55", "13:35", "РОВ"),
        BellSlot(1, "13:45", "14:25", "1"),
        BellSlot(2, "14:35", "15:15", "2"),
        BellSlot(3, "15:30", "16:10", "3"),
        BellSlot(4, "16:15", "16:55", "4"),
        BellSlot(5, "17:00", "17:40", "5"),
        BellSlot(6, "17:45", "18:25", "6")
    )

    fun regularShift2() = listOf(
        BellSlot(0, "12:25", "13:05", "0"),
        BellSlot(1, "13:20", "14:00", "1"),
        BellSlot(2, "14:15", "14:55", "2"),
        BellSlot(3, "15:10", "15:50", "3"),
        BellSlot(4, "15:55", "16:35", "4"),
        BellSlot(5, "16:40", "17:20", "5"),
        BellSlot(6, "17:25", "18:05", "6")
    )

    fun shortened30(): List<BellSlot> {
        val list = mutableListOf<BellSlot>()
        var cur = LocalTime.of(8, 0)
        for (n in 1..7) {
            val end = safePlusMinutes(cur, 30)
            list.add(BellSlot(n, cur.format(ScheduleCalculator.TIME_FORMAT), end.format(ScheduleCalculator.TIME_FORMAT), n.toString()))
            cur = safePlusMinutes(end, 10)
        }
        return list
    }

    fun recalculateSlots(existing: List<BellSlot>, lessonMin: Int, breakMin: Int): List<BellSlot> {
        if (existing.isEmpty()) return shortened30()
        val sorted = existing.sortedBy { it.lessonNumber }
        var cur = ScheduleCalculator.parseTimeOrNull(sorted.first().startTime) ?: LocalTime.of(8, 0)
        return sorted.map { slot ->
            val end = safePlusMinutes(cur, lessonMin)
            val updated = slot.copy(startTime = cur.format(ScheduleCalculator.TIME_FORMAT), endTime = end.format(ScheduleCalculator.TIME_FORMAT))
            cur = safePlusMinutes(end, breakMin)
            updated
        }
    }

    fun defaultWeekBells() = mapOf(
        1 to monThuShift1(), 2 to regularShift1(), 3 to regularShift1(),
        4 to monThuShift1(), 5 to regularShift1(), 6 to saturdayDefault()
    )

    fun safePlusMinutes(base: LocalTime, minutes: Int): LocalTime {
        val total = (base.hour * 60 + base.minute + minutes).coerceIn(0, 23 * 60 + 59)
        return LocalTime.of(total / 60, total % 60)
    }
}