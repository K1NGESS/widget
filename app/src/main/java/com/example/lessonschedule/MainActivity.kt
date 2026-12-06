package com.example.lessonschedule

import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.lessonschedule.data.ScheduleCalculator
import com.example.lessonschedule.data.ScheduleRepository
import com.example.lessonschedule.model.BellSlot
import com.example.lessonschedule.model.LessonEntry
import com.example.lessonschedule.model.ScheduleData
import com.example.lessonschedule.widget.ScheduleWidgetProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.tabs.TabLayout
import java.time.LocalTime

class MainActivity : AppCompatActivity() {

    private lateinit var tabLayout: TabLayout
    private lateinit var layoutLessonsTab: View
    private lateinit var layoutBellsTab: View
    private lateinit var lessonsContainer: LinearLayout
    private lateinit var bellsContainer: LinearLayout

    private lateinit var dayChips: List<TextView>
    private var selectedDay = 1 // 1 = Пн .. 6 = Сб

    private var editableBells = mutableListOf<BellSlot>()
    private var editableWeek = mutableMapOf<Int, MutableList<LessonEntry>>()

    // Ссылки на поля текущего дня для удобного сбора текста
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

        tabLayout = findViewById(R.id.tab_layout)
        layoutLessonsTab = findViewById(R.id.layout_lessons_tab)
        layoutBellsTab = findViewById(R.id.layout_bells_tab)
        lessonsContainer = findViewById(R.id.lessons_container)
        bellsContainer = findViewById(R.id.bells_container)

        dayChips = listOf(
            findViewById(R.id.day_1),
            findViewById(R.id.day_2),
            findViewById(R.id.day_3),
            findViewById(R.id.day_4),
            findViewById(R.id.day_5),
            findViewById(R.id.day_6)
        )

        loadScheduleIntoMemory()
        setupTabs()
        setupDayChips()
        setupButtons()

        // При старте открываем текущий день недели (если Вс — Пн)
        val todayDow = java.time.LocalDate.now().dayOfWeek.value
        selectedDay = if (todayDow in 1..6) todayDow else 1
        renderDaySelection()
        renderLessonsForSelectedDay()
        renderBells()

        // Актуализируем виджет при открытии приложения
        ScheduleWidgetProvider.updateAllWidgets(this)
    }

    private fun loadScheduleIntoMemory() {
        val loaded = ScheduleRepository.load(this)
        editableBells = loaded.bellSlots.sortedBy { it.lessonNumber }.toMutableList()
        editableWeek = mutableMapOf()
        for (day in 1..6) {
            editableWeek[day] = loaded.weekLessons[day].orEmpty().toMutableList()
        }
    }

    private fun setupTabs() {
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                if (tab.position == 0) {
                    layoutLessonsTab.visibility = View.VISIBLE
                    layoutBellsTab.visibility = View.GONE
                    renderLessonsForSelectedDay()
                } else {
                    flushCurrentDayInputs()
                    layoutLessonsTab.visibility = View.GONE
                    layoutBellsTab.visibility = View.VISIBLE
                    renderBells()
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }

    private fun setupDayChips() {
        dayChips.forEachIndexed { index, chip ->
            val day = index + 1
            chip.setOnClickListener {
                if (selectedDay != day) {
                    flushCurrentDayInputs()
                    selectedDay = day
                    renderDaySelection()
                    renderLessonsForSelectedDay()
                }
            }
        }
    }

    private fun renderDaySelection() {
        dayChips.forEachIndexed { index, chip ->
            chip.isSelected = (index + 1 == selectedDay)
        }
    }

    private fun setupButtons() {
        findViewById<TextView>(R.id.btn_clear_day).setOnClickListener {
            editableWeek[selectedDay] = mutableListOf()
            renderLessonsForSelectedDay()
        }

        findViewById<MaterialButton>(R.id.btn_add_bell).setOnClickListener {
            val nextNum = (editableBells.maxOfOrNull { it.lessonNumber } ?: 0) + 1
            val prevEnd = editableBells.lastOrNull()?.endTime?.let {
                runCatching { LocalTime.parse(it, ScheduleCalculator.TIME_FORMAT) }.getOrNull()
            } ?: LocalTime.of(14, 55)

            val newStart = if (prevEnd.isBefore(LocalTime.of(22, 0))) prevEnd.plusMinutes(10) else prevEnd
            val newEnd = if (newStart.isBefore(LocalTime.of(23, 0))) newStart.plusMinutes(45) else LocalTime.of(23, 59)

            editableBells.add(
                BellSlot(
                    lessonNumber = nextNum,
                    startTime = newStart.format(ScheduleCalculator.TIME_FORMAT),
                    endTime = newEnd.format(ScheduleCalculator.TIME_FORMAT)
                )
            )
            renderBells()
        }

        findViewById<MaterialButton>(R.id.btn_save).setOnClickListener {
            flushCurrentDayInputs()
            val data = ScheduleData(
                bellSlots = editableBells.toList(),
                weekLessons = editableWeek.mapValues { it.value.toList() }
            )
            ScheduleRepository.save(this, data)
            ScheduleWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "Сохранено! Виджет обновлён", Toast.LENGTH_SHORT).show()
        }

        val pinBtn = findViewById<MaterialButton>(R.id.btn_pin_widget)
        val appWidgetManager = AppWidgetManager.getInstance(this)
        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            pinBtn.setOnClickListener {
                val provider = ComponentName(this, ScheduleWidgetProvider::class.java)
                val success = appWidgetManager.requestPinAppWidget(provider, null, null)
                if (!success) {
                    Toast.makeText(
                        this,
                        "Добавьте виджет «Расписание» через меню рабочего стола",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            pinBtn.visibility = View.GONE
        }
    }

    private fun flushCurrentDayInputs() {
        if (lessonRowInputs.isEmpty()) return
        val updated = mutableListOf<LessonEntry>()
        for ((lessonNumber, subjectEdit, roomEdit) in lessonRowInputs) {
            val subject = subjectEdit.text.toString().trim()
            val room = roomEdit.text.toString().trim()
            if (subject.isNotEmpty()) {
                updated.add(LessonEntry(lessonNumber, subject, room))
            }
        }
        editableWeek[selectedDay] = updated
    }

    private fun renderLessonsForSelectedDay() {
        lessonsContainer.removeAllViews()
        lessonRowInputs.clear()

        val inflater = LayoutInflater.from(this)
        val currentDayLessons = editableWeek[selectedDay].orEmpty().associateBy { it.lessonNumber }

        for (slot in editableBells.sortedBy { it.lessonNumber }) {
            val row = inflater.inflate(R.layout.item_edit_lesson, lessonsContainer, false)
            val tvNumber = row.findViewById<TextView>(R.id.tv_lesson_number)
            val tvTime = row.findViewById<TextView>(R.id.tv_lesson_time)
            val etSubject = row.findViewById<EditText>(R.id.et_subject)
            val etRoom = row.findViewById<EditText>(R.id.et_room)
            val btnClear = row.findViewById<ImageButton>(R.id.btn_clear_lesson)

            tvNumber.text = "${slot.lessonNumber} урок"
            tvTime.text = "${slot.startTime}–${slot.endTime}"

            val existing = currentDayLessons[slot.lessonNumber]
            etSubject.setText(existing?.subject ?: "")
            etRoom.setText(existing?.room ?: "")

            btnClear.setOnClickListener {
                etSubject.setText("")
                etRoom.setText("")
            }

            lessonRowInputs.add(Triple(slot.lessonNumber, etSubject, etRoom))
            lessonsContainer.addView(row)
        }
    }

    private fun renderBells() {
        bellsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)

        editableBells.forEachIndexed { index, slot ->
            val row = inflater.inflate(R.layout.item_edit_bell, bellsContainer, false)
            val tvNum = row.findViewById<TextView>(R.id.tv_bell_number)
            val btnStart = row.findViewById<TextView>(R.id.btn_start_time)
            val btnEnd = row.findViewById<TextView>(R.id.btn_end_time)
            val btnDelete = row.findViewById<ImageButton>(R.id.btn_delete_bell)

            tvNum.text = "${slot.lessonNumber} урок"
            btnStart.text = slot.startTime
            btnEnd.text = slot.endTime

            btnStart.setOnClickListener {
                pickTime(slot.startTime) { picked ->
                    val endTime = LocalTime.parse(editableBells[index].endTime, ScheduleCalculator.TIME_FORMAT)
                    val fixedEnd = if (!endTime.isAfter(picked)) {
                        picked.plusMinutes(45)
                    } else {
                        endTime
                    }
                    editableBells[index] = slot.copy(
                        startTime = picked.format(ScheduleCalculator.TIME_FORMAT),
                        endTime = fixedEnd.format(ScheduleCalculator.TIME_FORMAT)
                    )
                    renderBells()
                }
            }

            btnEnd.setOnClickListener {
                pickTime(slot.endTime) { picked ->
                    val startTime = LocalTime.parse(editableBells[index].startTime, ScheduleCalculator.TIME_FORMAT)
                    if (!picked.isAfter(startTime)) {
                        Toast.makeText(
                            this,
                            "Конец урока должен быть позже начала",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@pickTime
                    }
                    editableBells[index] = slot.copy(
                        endTime = picked.format(ScheduleCalculator.TIME_FORMAT)
                    )
                    renderBells()
                }
            }

            btnDelete.visibility = if (editableBells.size > 1) View.VISIBLE else View.INVISIBLE
            btnDelete.setOnClickListener {
                removeBellSlotAt(index)
            }

            bellsContainer.addView(row)
        }
    }

    private fun removeBellSlotAt(index: Int) {
        if (editableBells.size <= 1) return
        val removedNumber = editableBells[index].lessonNumber
        editableBells.removeAt(index)

        // Перенумеровываем звонки 1..N и синхронизируем номера уроков по дням
        val numberMapping = mutableMapOf<Int, Int>()
        editableBells = editableBells.mapIndexed { newIdx, slot ->
            val newNumber = newIdx + 1
            numberMapping[slot.lessonNumber] = newNumber
            slot.copy(lessonNumber = newNumber)
        }.toMutableList()

        for (day in 1..6) {
            val remapped = editableWeek[day].orEmpty()
                .filter { it.lessonNumber != removedNumber }
                .mapNotNull { entry ->
                    val mappedNum = numberMapping[entry.lessonNumber] ?: return@mapNotNull null
                    entry.copy(lessonNumber = mappedNum)
                }
                .toMutableList()
            editableWeek[day] = remapped
        }
        renderBells()
    }

    private fun pickTime(current: String, onPicked: (LocalTime) -> Unit) {
        val parsed = runCatching { LocalTime.parse(current, ScheduleCalculator.TIME_FORMAT) }
            .getOrElse { LocalTime.of(8, 30) }
        TimePickerDialog(
            this,
            { _, hour, minute ->
                onPicked(LocalTime.of(hour, minute))
            },
            parsed.hour,
            parsed.minute,
            true
        ).show()
    }
}