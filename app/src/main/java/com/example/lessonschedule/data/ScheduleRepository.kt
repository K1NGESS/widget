package com.example.lessonschedule.data

import android.content.Context
import com.example.lessonschedule.model.BellSlot
import com.example.lessonschedule.model.LessonEntry
import com.example.lessonschedule.model.ScheduleData
import org.json.JSONArray
import org.json.JSONObject

object ScheduleRepository {

    private const val PREFS_NAME = "lesson_schedule_prefs"
    private const val KEY_SCHEDULE_JSON = "schedule_json"

    fun load(context: Context): ScheduleData {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SCHEDULE_JSON, null)
        if (raw.isNullOrBlank()) {
            val defaultData = createDefaultSchedule()
            save(context, defaultData)
            return defaultData
        }
        return runCatching { fromJson(raw) }.getOrElse { createDefaultSchedule() }
    }

    fun save(context: Context, data: ScheduleData) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SCHEDULE_JSON, toJson(data)).apply()
    }

    private fun toJson(data: ScheduleData): String {
        val root = JSONObject()

        val bellsArray = JSONArray()
        data.bellSlots.sortedBy { it.lessonNumber }.forEach { slot ->
            bellsArray.put(
                JSONObject().apply {
                    put("n", slot.lessonNumber)
                    put("start", slot.startTime)
                    put("end", slot.endTime)
                }
            )
        }
        root.put("bells", bellsArray)

        val weekObj = JSONObject()
        for (day in 1..6) {
            val dayArray = JSONArray()
            data.weekLessons[day].orEmpty()
                .filter { it.subject.isNotBlank() }
                .sortedBy { it.lessonNumber }
                .forEach { lesson ->
                    dayArray.put(
                        JSONObject().apply {
                            put("n", lesson.lessonNumber)
                            put("subject", lesson.subject.trim())
                            put("room", lesson.room.trim())
                        }
                    )
                }
            weekObj.put(day.toString(), dayArray)
        }
        root.put("week", weekObj)

        return root.toString()
    }

    private fun fromJson(raw: String): ScheduleData {
        val root = JSONObject(raw)

        val bellsList = mutableListOf<BellSlot>()
        val bellsArray = root.optJSONArray("bells") ?: JSONArray()
        for (i in 0 until bellsArray.length()) {
            val obj = bellsArray.getJSONObject(i)
            bellsList.add(
                BellSlot(
                    lessonNumber = obj.optInt("n", i + 1),
                    startTime = obj.optString("start", "08:30"),
                    endTime = obj.optString("end", "09:15")
                )
            )
        }
        if (bellsList.isEmpty()) {
            bellsList.addAll(defaultBells())
        }

        val weekMap = mutableMapOf<Int, List<LessonEntry>>()
        val weekObj = root.optJSONObject("week") ?: JSONObject()
        for (day in 1..6) {
            val list = mutableListOf<LessonEntry>()
            val dayArray = weekObj.optJSONArray(day.toString()) ?: JSONArray()
            for (i in 0 until dayArray.length()) {
                val obj = dayArray.getJSONObject(i)
                val subject = obj.optString("subject", "").trim()
                if (subject.isNotEmpty()) {
                    list.add(
                        LessonEntry(
                            lessonNumber = obj.optInt("n", 1),
                            subject = subject,
                            room = obj.optString("room", "").trim()
                        )
                    )
                }
            }
            weekMap[day] = list.sortedBy { it.lessonNumber }
        }

        return ScheduleData(
            bellSlots = bellsList.sortedBy { it.lessonNumber },
            weekLessons = weekMap
        )
    }

    fun defaultBells(): List<BellSlot> = listOf(
        BellSlot(1, "08:30", "09:15"),
        BellSlot(2, "09:25", "10:10"),
        BellSlot(3, "10:25", "11:10"),
        BellSlot(4, "11:25", "12:10"),
        BellSlot(5, "12:20", "13:05"),
        BellSlot(6, "13:15", "14:00"),
        BellSlot(7, "14:10", "14:55")
    )

    private fun createDefaultSchedule(): ScheduleData {
        val sampleWeek = mapOf(
            1 to listOf(
                LessonEntry(1, "Математика", "204"),
                LessonEntry(2, "Русский язык", "112"),
                LessonEntry(3, "Физика", "305"),
                LessonEntry(4, "История", "210"),
                LessonEntry(5, "Английский язык", "108")
            ),
            2 to listOf(
                LessonEntry(1, "Литература", "112"),
                LessonEntry(2, "Алгебра", "204"),
                LessonEntry(3, "Биология", "301"),
                LessonEntry(4, "Физкультура", "Спортзал"),
                LessonEntry(5, "Информатика", "402")
            ),
            3 to listOf(
                LessonEntry(1, "Геометрия", "204"),
                LessonEntry(2, "Химия", "308"),
                LessonEntry(3, "Английский язык", "108"),
                LessonEntry(4, "Обществознание", "210"),
                LessonEntry(5, "География", "215")
            ),
            4 to listOf(
                LessonEntry(1, "Физика", "305"),
                LessonEntry(2, "Русский язык", "112"),
                LessonEntry(3, "Алгебра", "204"),
                LessonEntry(4, "История", "210"),
                LessonEntry(5, "Физкультура", "Спортзал")
            ),
            5 to listOf(
                LessonEntry(1, "Информатика", "402"),
                LessonEntry(2, "Литература", "112"),
                LessonEntry(3, "Геометрия", "204"),
                LessonEntry(4, "Английский язык", "108"),
                LessonEntry(5, "ОБЗР", "105")
            ),
            6 to listOf(
                LessonEntry(1, "Математика", "204"),
                LessonEntry(2, "Биология", "301"),
                LessonEntry(3, "Физика", "305")
            )
        )
        return ScheduleData(bellSlots = defaultBells(), weekLessons = sampleWeek)
    }
}