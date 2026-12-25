package com.example.lessonschedule

import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.lessonschedule.data.BellPresets
import com.example.lessonschedule.data.LessonListParser
import com.example.lessonschedule.data.ScheduleCalculator
import com.example.lessonschedule.data.ScheduleRepository
import com.example.lessonschedule.model.BellSlot
import com.example.lessonschedule.model.LessonEntry
import com.example.lessonschedule.model.ScheduleData
import com.example.lessonschedule.widget.ScheduleWidgetProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

class MainActivity : AppCompatActivity() {

    private lateinit var segTabLessons: TextView
    private lateinit var segTabBells: TextView
    private lateinit var layoutLessonsTab: View
    private lateinit var layoutBellsTab: View
    private lateinit var lessonsContainer: LinearLayout
    private lateinit var bellsContainer: LinearLayout
    private lateinit var tvArrivalChip: TextView
    private lateinit var btnClearArrival: ImageButton
    private lateinit var tvSelectedDayTitle: TextView
    private lateinit var tvBellsDaySummary: TextView
    private lateinit var dayChips: List<TextView>

    private var selectedDay = 1
    private var activeTab = 0
    private var editableWeekBells = mutableMapOf<Int, MutableList<BellSlot>>()
    private var editableWeekLessons = mutableMapOf<Int, MutableList<LessonEntry>>()
    private var editableArrivalTimes = mutableMapOf<Int, String>()
    private val lessonRowInputs = mutableListOf<Triple<Int, EditText, EditText>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val root = findViewById<View>(R.id.root_container)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }

        segTabLessons = findViewById(R.id.seg_tab_lessons)
        segTabBells = findViewById(R.id.seg_tab_bells)
        layoutLessonsTab = findViewById(R.id.layout_lessons_tab)
        layoutBellsTab = findViewById(R.id.layout_bells_tab)
        lessonsContainer = findViewById(R.id.lessons_container)
        bellsContainer = findViewById(R.id.bells_container)
        tvArrivalChip = findViewById(R.id.tv_arrival_chip)
        btnClearArrival = findViewById(R.id.btn_clear_arrival)
        tvSelectedDayTitle = findViewById(R.id.tv_selected_day_title)
        tvBellsDaySummary = findViewById(R.id.tv_bells_day_summary)
        dayChips = listOf(R.id.day_1, R.id.day_2, R.id.day_3, R.id.day_4, R.id.day_5, R.id.day_6).map { findViewById(it) }

        loadData()
        setupControls()

        selectedDay = savedInstanceState?.getInt("day") ?: LocalDate.now().dayOfWeek.value.let { if (it in 1..6) it else 1 }
        activeTab = savedInstanceState?.getInt("tab") ?: 0
        refreshUi()
        ScheduleWidgetProvider.updateAllWidgets(this)
        handleShareIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        flushInputs()
        persist(showToast = false)
        outState.putInt("day", selectedDay)
        outState.putInt("tab", activeTab)
        super.onSaveInstanceState(outState)
    }

    private fun handleShareIntent(incoming: Intent?) {
        if (incoming?.action != Intent.ACTION_SEND || incoming.type?.startsWith("text/") != true) return
        val text = incoming.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (text.isEmpty()) return
        selectedDay = LocalDate.now().plusDays(1).dayOfWeek.value.let { if (it in 1..6) it else 1 }
        activeTab = 0
        refreshUi()
        incoming.removeExtra(Intent.EXTRA_TEXT)
        showPasteDialog(text)
    }

    private fun loadData() {
        val loaded = ScheduleRepository.load(this)
        val defs = BellPresets.defaultWeekBells()
        editableWeekBells.clear(); editableWeekLessons.clear(); editableArrivalTimes.clear()
        for (d in 1..6) {
            editableWeekBells[d] = loaded.bellsForDay(d).ifEmpty { defs[d].orEmpty() }.toMutableList()
            editableWeekLessons[d] = loaded.lessonsForDay(d).toMutableList()
            loaded.arrivalTimeForDay(d).takeIf { it.isNotEmpty() }?.let { editableArrivalTimes[d] = it }
        }
    }

    private fun setupControls() {
        segTabLessons.setOnClickListener { if (activeTab != 0) { activeTab = 0; refreshUi() } }
        segTabBells.setOnClickListener { if (activeTab != 1) { flushInputs(); activeTab = 1; refreshUi() } }

        dayChips.forEachIndexed { idx, chip ->
            chip.setOnClickListener {
                val d = idx + 1
                if (selectedDay != d) { if (activeTab == 0) flushInputs(); selectedDay = d; refreshUi() }
            }
        }

        tvArrivalChip.setOnClickListener {
            val cur = editableArrivalTimes[selectedDay] ?: editableWeekBells[selectedDay]?.firstOrNull()?.startTime ?: "08:00"
            pickTime(cur) { t -> editableArrivalTimes[selectedDay] = t.format(ScheduleCalculator.TIME_FORMAT); renderArrival() }
        }
        btnClearArrival.setOnClickListener { editableArrivalTimes.remove(selectedDay); renderArrival() }
        findViewById<View>(R.id.btn_paste_list).setOnClickListener { flushInputs(); showPasteDialog() }
        findViewById<View>(R.id.btn_clear_day).setOnClickListener {
            editableWeekLessons[selectedDay] = mutableListOf()
            editableArrivalTimes.remove(selectedDay)
            refreshUi()
        }

        findViewById<MaterialButton>(R.id.btn_bell_presets).setOnClickListener { showPresetsDialog() }
        findViewById<MaterialButton>(R.id.btn_shorten_bells).setOnClickListener { showShortenDialog() }
        findViewById<MaterialButton>(R.id.btn_copy_bells).setOnClickListener { showCopyBellsDialog() }
        findViewById<MaterialButton>(R.id.btn_add_bell).setOnClickListener {
            val list = editableWeekBells.getOrPut(selectedDay) { mutableListOf() }
            val nextNum = (list.maxOfOrNull { it.lessonNumber } ?: 0) + 1
            val prevEnd = list.lastOrNull()?.endTime?.let { ScheduleCalculator.parseTimeOrNull(it) } ?: LocalTime.of(14, 15)
            val st = BellPresets.safePlusMinutes(prevEnd, 10)
            val en = BellPresets.safePlusMinutes(st, 40)
            list.add(BellSlot(nextNum, st.format(ScheduleCalculator.TIME_FORMAT), en.format(ScheduleCalculator.TIME_FORMAT), nextNum.toString()))
            renderBells()
        }
        findViewById<MaterialButton>(R.id.btn_save).setOnClickListener { flushInputs(); persist(showToast = true) }

        val pinBtn = findViewById<MaterialButton>(R.id.btn_pin_widget)
        val mgr = AppWidgetManager.getInstance(this)
        if (mgr.isRequestPinAppWidgetSupported) {
            pinBtn.setOnClickListener {
                if (!mgr.requestPinAppWidget(ComponentName(this, ScheduleWidgetProvider::class.java), null, null)) {
                    Toast.makeText(this, "Добавьте виджет «Расписание» через меню рабочего стола", Toast.LENGTH_LONG).show()
                }
            }
        } else pinBtn.visibility = View.GONE
    }

    private fun refreshUi() {
        segTabLessons.isSelected = activeTab == 0
        segTabBells.isSelected = activeTab == 1
        layoutLessonsTab.visibility = if (activeTab == 0) View.VISIBLE else View.GONE
        layoutBellsTab.visibility = if (activeTab == 1) View.VISIBLE else View.GONE
        dayChips.forEachIndexed { idx, chip -> chip.isSelected = (idx + 1 == selectedDay) }
        tvSelectedDayTitle.text = ScheduleCalculator.DAY_NAMES[selectedDay - 1]
        renderArrival()
        if (activeTab == 0) renderLessons() else renderBells()
    }

    private fun renderArrival() {
        val arr = editableArrivalTimes[selectedDay].orEmpty()
        if (arr.isNotEmpty()) {
            tvArrivalChip.text = "Прийти к $arr"
            tvArrivalChip.setBackgroundResource(R.drawable.bg_pill_emerald)
            tvArrivalChip.setTextColor(getColor(R.color.emerald_light))
            btnClearArrival.visibility = View.VISIBLE
        } else {
            tvArrivalChip.text = "Прийти к ..."
            tvArrivalChip.setBackgroundResource(R.drawable.bg_pill_button)
            tvArrivalChip.setTextColor(getColor(R.color.text_secondary))
            btnClearArrival.visibility = View.GONE
        }
    }

    private fun persist(showToast: Boolean) {
        val data = ScheduleData(
            editableWeekBells.mapValues { it.value.toList() },
            editableWeekLessons.mapValues { it.value.toList() },
            editableArrivalTimes.toMap()
        )
        ScheduleRepository.save(this, data)
        ScheduleWidgetProvider.updateAllWidgets(this)
        if (showToast) Toast.makeText(this, "Сохранено! Виджет обновлён", Toast.LENGTH_SHORT).show()
    }

    private fun flushInputs() {
        if (lessonRowInputs.isEmpty()) return
        editableWeekLessons[selectedDay] = lessonRowInputs.mapNotNull { (n, etS, etR) ->
            val s = etS.text.toString().trim()
            if (s.isEmpty()) null else LessonEntry(n, s, etR.text.toString().trim())
        }.toMutableList()
    }

    private fun renderLessons() {
        lessonsContainer.removeAllViews(); lessonRowInputs.clear()
        val inf = LayoutInflater.from(this)
        val bells = editableWeekBells[selectedDay].orEmpty().sortedBy { it.lessonNumber }
        val byNum = editableWeekLessons[selectedDay].orEmpty().associateBy { it.lessonNumber }
        for (slot in bells) {
            val row = inf.inflate(R.layout.item_edit_lesson, lessonsContainer, false)
            val etS = row.findViewById<EditText>(R.id.et_subject)
            val etR = row.findViewById<EditText>(R.id.et_room)
            row.findViewById<TextView>(R.id.tv_lesson_badge).text = slot.displayLabel()
            row.findViewById<TextView>(R.id.tv_lesson_time).text = "${slot.startTime}–${slot.endTime}"
            byNum[slot.lessonNumber]?.let { etS.setText(it.subject); etR.setText(it.room) }
            row.findViewById<ImageButton>(R.id.btn_clear_lesson).setOnClickListener { etS.setText(""); etR.setText("") }
            lessonRowInputs.add(Triple(slot.lessonNumber, etS, etR))
            lessonsContainer.addView(row)
        }
    }

    private fun renderBells() {
        bellsContainer.removeAllViews()
        val inf = LayoutInflater.from(this)
        val bells = editableWeekBells[selectedDay].orEmpty().sortedBy { it.lessonNumber }.toMutableList()
        editableWeekBells[selectedDay] = bells
        val dayName = ScheduleCalculator.DAY_NAMES[selectedDay - 1]
        tvBellsDaySummary.text = "$dayName • ${bells.size} слотов (${bells.firstOrNull()?.startTime ?: "--:--"}–${bells.lastOrNull()?.endTime ?: "--:--"})"

        bells.forEachIndexed { idx, slot ->
            val row = inf.inflate(R.layout.item_edit_bell, bellsContainer, false)
            val tvBadge = row.findViewById<TextView>(R.id.tv_bell_badge)
            val btnSt = row.findViewById<TextView>(R.id.btn_start_time)
            val btnEn = row.findViewById<TextView>(R.id.btn_end_time)
            val btnDel = row.findViewById<ImageButton>(R.id.btn_delete_bell)
            tvBadge.text = slot.displayLabel()
            btnSt.text = slot.startTime
            btnEn.text = slot.endTime

            val sT = ScheduleCalculator.parseTimeOrNull(slot.startTime)
            val eT = ScheduleCalculator.parseTimeOrNull(slot.endTime)
            val nT = bells.getOrNull(idx + 1)?.startTime?.let { ScheduleCalculator.parseTimeOrNull(it) }
            val dur = if (sT != null && eT != null) Duration.between(sT, eT).toMinutes() else 0L
            val brk = if (eT != null && nT != null) Duration.between(eT, nT).toMinutes() else -1L
            row.findViewById<TextView>(R.id.tv_bell_meta).text = when {
                dur > 0 && brk >= 0 -> "$dur мин • перемена $brk мин"
                dur > 0 -> "$dur мин • последний"
                else -> "Нажмите на время"
            }

            tvBadge.setOnClickListener { showRenameDialog(idx) }
            btnSt.setOnClickListener {
                pickTime(slot.startTime) { picked ->
                    val list = editableWeekBells[selectedDay] ?: return@pickTime
                    val curEnd = ScheduleCalculator.parseTimeOrNull(list[idx].endTime)
                    val fixedEnd = if (curEnd == null || !curEnd.isAfter(picked)) BellPresets.safePlusMinutes(picked, 40) else curEnd
                    list[idx] = list[idx].copy(startTime = picked.format(ScheduleCalculator.TIME_FORMAT), endTime = fixedEnd.format(ScheduleCalculator.TIME_FORMAT))
                    renderBells()
                }
            }
            btnEn.setOnClickListener {
                pickTime(slot.endTime) { picked ->
                    val list = editableWeekBells[selectedDay] ?: return@pickTime
                    val curStart = ScheduleCalculator.parseTimeOrNull(list[idx].startTime)
                    if (curStart != null && !picked.isAfter(curStart)) {
                        Toast.makeText(this, "Конец урока должен быть позже начала", Toast.LENGTH_SHORT).show()
                        return@pickTime
                    }
                    list[idx] = list[idx].copy(endTime = picked.format(ScheduleCalculator.TIME_FORMAT))
                    renderBells()
                }
            }
            btnDel.visibility = if (bells.size > 1) View.VISIBLE else View.INVISIBLE
            btnDel.setOnClickListener { removeBellAt(idx) }
            bellsContainer.addView(row)
        }
    }

    private fun showRenameDialog(idx: Int) {
        val list = editableWeekBells[selectedDay] ?: return
        val slot = list.getOrNull(idx) ?: return
        val input = EditText(this).apply {
            setText(slot.displayLabel()); hint = "РОВ, 0, 1"; setSingleLine(true)
            setTextColor(getColor(R.color.text_primary)); setPadding(48, 32, 48, 32)
        }
        MaterialAlertDialogBuilder(this).setTitle("Подпись урока").setView(input)
            .setPositiveButton("Готово") { _, _ ->
                list[idx] = slot.copy(label = input.text.toString().trim().take(6).ifBlank { slot.lessonNumber.toString() })
                renderBells()
            }.setNegativeButton("Отмена", null).show()
    }

    private fun removeBellAt(idx: Int) {
        val bells = editableWeekBells[selectedDay] ?: return
        if (bells.size <= 1) return
        val removed = bells.removeAt(idx).lessonNumber
        val map = mutableMapOf<Int, Int>()
        var next = 1
        editableWeekBells[selectedDay] = bells.map { s ->
            if (s.lessonNumber == 0) { map[0] = 0; s } else {
                val n = next++; map[s.lessonNumber] = n
                val lbl = if (s.label.isBlank() || s.label == s.lessonNumber.toString()) n.toString() else s.label
                s.copy(lessonNumber = n, label = lbl)
            }
        }.toMutableList()
        editableWeekLessons[selectedDay] = editableWeekLessons[selectedDay].orEmpty()
            .filter { it.lessonNumber != removed }
            .mapNotNull { e -> map[e.lessonNumber]?.let { e.copy(lessonNumber = it) } }.toMutableList()
        renderBells()
    }

    private fun showPasteDialog(prefill: String = "") {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_paste_lessons, null)
        val etPaste = v.findViewById<EditText>(R.id.et_paste_lessons)
        val spinner = v.findViewById<Spinner>(R.id.spinner_start_slot)
        val btnArr = v.findViewById<MaterialButton>(R.id.btn_dialog_arrival)
        val btnArrClr = v.findViewById<ImageButton>(R.id.btn_dialog_arrival_clear)
        val tvPreview = v.findViewById<TextView>(R.id.tv_paste_preview)

        val dayName = ScheduleCalculator.DAY_NAMES[selectedDay - 1]
        val bells = editableWeekBells[selectedDay].orEmpty().sortedBy { it.lessonNumber }
        if (bells.isEmpty()) return

        spinner.adapter = ArrayAdapter(this, R.layout.item_spinner_slot, bells.map { "${it.fullTitle()} (${it.startTime}–${it.endTime})" }).apply {
            setDropDownViewResource(R.layout.item_spinner_dropdown_slot)
        }
        var startIdx = if (bells.first().lessonNumber == 0 && bells.size > 1) {
            val first = LessonListParser.parse(prefill).firstOrNull()?.subject?.lowercase().orEmpty()
            if (first.contains("ров") || first.contains("разговор")) 0 else 1
        } else 0
        spinner.setSelection(startIdx)
        var chosenArr = editableArrivalTimes[selectedDay].orEmpty()

        fun refreshArr() {
            if (chosenArr.isNotEmpty()) { btnArr.text = "Прийти к $chosenArr"; btnArrClr.visibility = View.VISIBLE }
            else { btnArr.text = "Прийти к... (по умолч. ${bells.getOrNull(startIdx)?.startTime ?: "08:00"})"; btnArrClr.visibility = View.GONE }
        }
        fun refreshPreview() {
            val parsed = LessonListParser.parse(etPaste.text.toString())
            tvPreview.text = if (parsed.isEmpty()) "Вставьте список уроков (по одному в строке)" else parsed.mapIndexed { i, it ->
                val slot = bells.getOrNull(startIdx + i)
                val pref = slot?.let { s -> "${s.displayLabel()} (${s.startTime})" } ?: "+${bells.last().lessonNumber + (startIdx + i - bells.size + 1)}"
                "$pref  ${it.subject}${if (it.room.isNotEmpty()) " [${it.room}]" else ""}"
            }.joinToString("\n")
        }

        v.findViewById<MaterialButton>(R.id.btn_paste_clipboard).setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            if (clip.isBlank()) Toast.makeText(this, "Буфер пуст", Toast.LENGTH_SHORT).show() else etPaste.setText(clip)
        }
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, view: View?, pos: Int, id: Long) { startIdx = pos; refreshArr(); refreshPreview() }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        btnArr.setOnClickListener {
            pickTime(chosenArr.ifBlank { bells.getOrNull(startIdx)?.startTime ?: "08:00" }) {
                chosenArr = it.format(ScheduleCalculator.TIME_FORMAT); refreshArr()
            }
        }
        btnArrClr.setOnClickListener { chosenArr = ""; refreshArr() }
        etPaste.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = refreshPreview()
            override fun afterTextChanged(s: Editable?) {}
        })
        if (prefill.isNotEmpty()) etPaste.setText(prefill)
        refreshArr(); refreshPreview()

        MaterialAlertDialogBuilder(this).setTitle("Вставить уроки • $dayName").setView(v)
            .setPositiveButton("Применить") { _, _ ->
                val parsed = LessonListParser.parse(etPaste.text.toString())
                if (parsed.isEmpty()) return@setPositiveButton
                val mBells = bells.toMutableList()
                while (mBells.size < startIdx + parsed.size) {
                    val last = mBells.last()
                    val st = BellPresets.safePlusMinutes(ScheduleCalculator.parseTimeOrNull(last.endTime) ?: LocalTime.of(14, 0), 10)
                    val en = BellPresets.safePlusMinutes(st, 40)
                    val n = last.lessonNumber + 1
                    mBells.add(BellSlot(n, st.format(ScheduleCalculator.TIME_FORMAT), en.format(ScheduleCalculator.TIME_FORMAT), n.toString()))
                }
                editableWeekBells[selectedDay] = mBells
                editableWeekLessons[selectedDay] = parsed.mapIndexed { i, l -> LessonEntry(mBells[startIdx + i].lessonNumber, l.subject, l.room) }.toMutableList()
                if (chosenArr.isNotEmpty()) editableArrivalTimes[selectedDay] = chosenArr else editableArrivalTimes.remove(selectedDay)
                refreshUi()
                persist(showToast = false)
                Toast.makeText(this, "Добавлено уроков: ${parsed.size} ($dayName)", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Отмена", null).show()
    }

    private fun showPresetsDialog() {
        val items = arrayOf(
            "Пн / Чт — 1 смена (с РОВ 8:00)",
            "Обычный день — 1 смена (Вт, Ср, Пт)",
            "Суббота — базовые (40 мин / 10 мин)",
            "Сокращённые (30 мин / 10 мин)",
            "Пн / Чт — 2 смена (с РОВ 12:55)",
            "Обычный день — 2 смена (0 урок 12:25)",
            "Сбросить ВСЮ неделю (1 смена)"
        )
        MaterialAlertDialogBuilder(this).setTitle("Шаблон • ${ScheduleCalculator.DAY_NAMES[selectedDay - 1]}")
            .setItems(items) { _, w ->
                when (w) {
                    0 -> editableWeekBells[selectedDay] = BellPresets.monThuShift1().toMutableList()
                    1 -> editableWeekBells[selectedDay] = BellPresets.regularShift1().toMutableList()
                    2 -> editableWeekBells[selectedDay] = BellPresets.saturdayDefault().toMutableList()
                    3 -> editableWeekBells[selectedDay] = BellPresets.shortened30().toMutableList()
                    4 -> editableWeekBells[selectedDay] = BellPresets.monThuShift2().toMutableList()
                    5 -> editableWeekBells[selectedDay] = BellPresets.regularShift2().toMutableList()
                    6 -> BellPresets.defaultWeekBells().forEach { (d, b) -> editableWeekBells[d] = b.toMutableList() }
                }
                renderBells()
            }.setNegativeButton("Отмена", null).show()
    }

    private fun showShortenDialog() {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_shorten_bells, null)
        val etL = v.findViewById<EditText>(R.id.et_lesson_minutes)
        val etB = v.findViewById<EditText>(R.id.et_break_minutes)
        MaterialAlertDialogBuilder(this).setTitle("Пересчитать • ${ScheduleCalculator.DAY_NAMES[selectedDay - 1]}")
            .setMessage("Все слоты дня пересчитаются подряд от начала 1-го урока.").setView(v)
            .setPositiveButton("Пересчитать") { _, _ ->
                val l = etL.text.toString().toIntOrNull()?.coerceIn(10, 90) ?: 30
                val b = etB.text.toString().toIntOrNull()?.coerceIn(0, 60) ?: 10
                editableWeekBells[selectedDay] = BellPresets.recalculateSlots(editableWeekBells[selectedDay].orEmpty(), l, b).toMutableList()
                renderBells()
            }.setNegativeButton("Отмена", null).show()
    }

    private fun showCopyBellsDialog() {
        val src = selectedDay
        val checked = BooleanArray(6) { it + 1 == src }
        MaterialAlertDialogBuilder(this).setTitle("Копировать (${ScheduleCalculator.DAY_NAMES[src - 1]}) на:")
            .setMultiChoiceItems(ScheduleCalculator.DAY_NAMES, checked) { _, w, c -> checked[w] = c }
            .setPositiveButton("Копировать") { _, _ ->
                val list = editableWeekBells[src].orEmpty()
                for (i in 0..5) if (checked[i] && i + 1 != src) editableWeekBells[i + 1] = list.map { it.copy() }.toMutableList()
                Toast.makeText(this, "Звонки скопированы", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Отмена", null).show()
    }

    private fun pickTime(cur: String, onPicked: (LocalTime) -> Unit) {
        val t = ScheduleCalculator.parseTimeOrNull(cur) ?: LocalTime.of(8, 0)
        TimePickerDialog(this, { _, h, m -> onPicked(LocalTime.of(h, m)) }, t.hour, t.minute, true).show()
    }
}