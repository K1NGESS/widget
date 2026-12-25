package com.example.lessonschedule.data

data class ParsedLessonLine(val subject: String, val room: String = "")

object LessonListParser {
    private val LEAD_NUM = Regex("""^\s*\d{1,2}\s*[.):\-–—]\s*""")
    private val LEAD_BUL = Regex("""^\s*[•▪◦‣*\-–—+]+\s*""")
    private val BRACKET_ROOM = Regex("""^(.+?)\s*[(\[]\s*(?:каб\.?\s*)?([^)\]]{1,20})\s*[)\]]$""")
    private val DASH_ROOM = Regex("""^(.+?)\s+[-–—]\s*(?:каб\.?\s*)?(\d{1,4}[а-яА-Яa-zA-Z]?|спортзал|зал|актовый)$""", RegexOption.IGNORE_CASE)
    private val CAB_ROOM = Regex("""^(.+?)\s+каб\.?\s*(\d{1,4}[а-яА-Яa-zA-Z]?)$""", RegexOption.IGNORE_CASE)
    private val TRAIL_ROOM = Regex("""^(.+?)\s+(\d{2,4}[а-яА-Яa-zA-Z]?)$""")

    fun parse(rawText: String): List<ParsedLessonLine> {
        if (rawText.isBlank()) return emptyList()
        val out = mutableListOf<ParsedLessonLine>()
        for (raw in rawText.lines()) {
            var line = raw.trim().trim('*', '_', '~', '`', '"', '\'', '«', '»').trim()
            if (line.isEmpty()) continue
            line = LEAD_BUL.replaceFirst(LEAD_NUM.replaceFirst(line, ""), "").trim('*', '_', '~', '`').trim()
            if (line.isEmpty() || (line.endsWith(":") && line.length <= 40)) continue
            line = line.replace(Regex("""\s+"""), " ")
            val (subjRaw, room) = extractRoom(line)
            val subj = normalize(subjRaw)
            if (subj.isNotEmpty()) out.add(ParsedLessonLine(subj, room.trim()))
        }
        return out
    }

    private fun extractRoom(line: String): Pair<String, String> {
        for (rx in listOf(BRACKET_ROOM, DASH_ROOM, CAB_ROOM, TRAIL_ROOM)) {
            rx.matchEntire(line)?.let { return it.groupValues[1].trim() to it.groupValues[2].trim() }
        }
        return line to ""
    }

    private fun normalize(s: String): String {
        val c = s.trim().trimEnd(',', ';')
        if (c.isEmpty()) return ""
        return when (c.lowercase()) {
            "обзр" -> "ОБЗР"
            "ров" -> "РОВ"
            "изо" -> "ИЗО"
            else -> c.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }
}