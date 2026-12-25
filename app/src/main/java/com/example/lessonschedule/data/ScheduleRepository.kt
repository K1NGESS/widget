package com.example.lessonschedule.data

import android.content.Context
import com.example.lessonschedule.model.BellSlot
import com.example.lessonschedule.model.LessonEntry
import com.example.lessonschedule.model.ScheduleData
import org.json.JSONArray
import org.json.JSONObject

object ScheduleRepository {
    private const val PREFS = "lesson_schedule_prefs"
    private const val KEY = "schedule_json"
    private const val VER = 2

    fun load(context: Context): ScheduleData {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null)
        if (raw.isNullOrBlank()) return createDefault().also { save(context, it) }
        return runCatching {
            val data = fromJson(raw)
            if (JSONObject(raw).optInt("schemaVersion", 1) < VER) save(context, data)
            data
        }.getOrElse { createDefault().also { save(context, it) } }
    }

    fun save(context: Context, data: ScheduleData) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, toJson(data)).apply()
    }

    private fun toJson(data: ScheduleData): String {
        val root = JSONObject().put("schemaVersion", VER)
        val wb = JSONObject()
        val wl = JSONObject()
        val wa = JSONObject()
        for (day in 1..6) {
            wb.put(day.toString(), JSONArray().apply {
                data.bellsForDay(day).forEach { s ->
                    put(JSONObject().put("n", s.lessonNumber).put("start", s.startTime).put("end", s.endTime).put("label", s.label))
                }
            })
            wl.put(day.toString(), JSONArray().apply {
                data.lessonsForDay(day).filter { it.subject.isNotBlank() }.forEach { l ->
                    put(JSONObject().put("n", l.lessonNumber).put("subject", l.subject.trim()).put("room", l.room.trim()))
                }
            })
            data.arrivalTimeForDay(day).takeIf { it.isNotEmpty() }?.let { wa.put(day.toString(), it) }
        }
        return root.put("weekBells", wb).put("week", wl).put("arrivalTimes", wa).toString()
    }

    private fun fromJson(raw: String): ScheduleData {
        val root = JSONObject(raw)
        val defs = BellPresets.defaultWeekBells()
        val wb = mutableMapOf<Int, List<BellSlot>>()
        val wl = mutableMapOf<Int, List<LessonEntry>>()
        val wa = mutableMapOf<Int, String>()
        val wbObj = root.optJSONObject("weekBells")
        val wlObj = root.optJSONObject("week") ?: JSONObject()
        val waObj = root.optJSONObject("arrivalTimes")

        for (day in 1..6) {
            val k = day.toString()
            val parsedBells = wbObj?.optJSONArray(k)?.let { arr ->
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val n = o.optInt("n", i + 1)
                    BellSlot(n, o.optString("start", "08:00"), o.optString("end", "08:40"), o.optString("label", if (n == 0) "РОВ" else n.toString()))
                }.sortedBy { it.lessonNumber }
            }.orEmpty()
            wb[day] = parsedBells.ifEmpty { defs[day].orEmpty() }

            val arrL = wlObj.optJSONArray(k) ?: JSONArray()
            wl[day] = (0 until arrL.length()).mapNotNull { i ->
                val o = arrL.getJSONObject(i)
                val subj = o.optString("subject", "").trim()
                if (subj.isEmpty()) null else LessonEntry(o.optInt("n", 1), subj, o.optString("room", "").trim())
            }.sortedBy { it.lessonNumber }

            waObj?.optString(k, "")?.trim()?.takeIf { it.isNotEmpty() }?.let { wa[day] = it }
        }
        return ScheduleData(wb, wl, wa)
    }

    private fun createDefault() = ScheduleData(
        weekBells = BellPresets.defaultWeekBells(),
        weekLessons = mapOf(
            1 to listOf(LessonEntry(0, "Разговоры о важном"), LessonEntry(1, "Математика", "204"), LessonEntry(2, "Русский язык", "112"), LessonEntry(3, "Физика", "305"), LessonEntry(4, "История", "210")),
            2 to listOf(LessonEntry(1, "Физкультура", "Спортзал"), LessonEntry(2, "Химия", "308"), LessonEntry(3, "Геометрия", "204"), LessonEntry(4, "Русский язык", "112"), LessonEntry(5, "ОБЗР", "105"), LessonEntry(6, "Иностранный", "108")),
            3 to listOf(LessonEntry(1, "Геометрия", "204"), LessonEntry(2, "Химия", "308"), LessonEntry(3, "Иностранный", "108"), LessonEntry(4, "Обществознание", "210")),
            4 to listOf(LessonEntry(0, "Разговоры о важном"), LessonEntry(1, "Физика", "305"), LessonEntry(2, "Русский язык", "112"), LessonEntry(3, "Алгебра", "204"), LessonEntry(4, "История", "210")),
            5 to listOf(LessonEntry(1, "Информатика", "402"), LessonEntry(2, "Литература", "112"), LessonEntry(3, "Геометрия", "204"), LessonEntry(4, "Иностранный", "108")),
            6 to listOf(LessonEntry(1, "Алгебра", "204"), LessonEntry(2, "Биология", "301"), LessonEntry(3, "Физика", "305"))
        )
    )
}