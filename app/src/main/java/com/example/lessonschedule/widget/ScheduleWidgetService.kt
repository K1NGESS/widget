package com.example.lessonschedule.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.lessonschedule.R
import com.example.lessonschedule.data.ScheduleCalculator
import com.example.lessonschedule.data.ScheduleRepository
import com.example.lessonschedule.model.DisplayLesson

class ScheduleWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return ScheduleRemoteViewsFactory(applicationContext)
    }
}

private class ScheduleRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<DisplayLesson> = emptyList()

    override fun onCreate() {
        loadItems()
    }

    override fun onDataSetChanged() {
        loadItems()
    }

    private fun loadItems() {
        val data = ScheduleRepository.load(context)
        items = ScheduleCalculator.computeWidgetState(data).lessons
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_lesson_item)
        if (position !in items.indices) return views

        val item = items[position]
        val timeText = "${item.startTime.format(ScheduleCalculator.TIME_FORMAT)}–${item.endTime.format(ScheduleCalculator.TIME_FORMAT)}"

        views.setTextViewText(R.id.item_number, item.lessonNumber.toString())
        views.setTextViewText(R.id.item_time, timeText)
        views.setTextViewText(R.id.item_subject, item.subject)

        val rightLabel = when {
            item.isCurrent && item.room.isNotBlank() -> "${item.room} • идёт"
            item.isCurrent -> "сейчас"
            item.isNext && item.room.isNotBlank() -> "${item.room} • след."
            item.isNext -> "след."
            else -> item.room
        }
        views.setTextViewText(R.id.item_room, rightLabel)

        if (item.isCurrent) {
            views.setInt(
                R.id.widget_lesson_row,
                "setBackgroundResource",
                R.drawable.widget_lesson_current_bg
            )
            views.setTextColor(R.id.item_number, Color.parseColor("#FFFFFF"))
            views.setTextColor(R.id.item_time, Color.parseColor("#D6E4FF"))
            views.setTextColor(R.id.item_subject, Color.parseColor("#FFFFFF"))
            views.setTextColor(R.id.item_room, Color.parseColor("#9BC0FF"))
        } else {
            views.setInt(
                R.id.widget_lesson_row,
                "setBackgroundResource",
                R.drawable.widget_lesson_normal_bg
            )
            views.setTextColor(R.id.item_number, Color.parseColor("#9DB2D9"))
            views.setTextColor(R.id.item_time, Color.parseColor("#9AA7C4"))
            views.setTextColor(R.id.item_subject, Color.parseColor("#F4F6FB"))
            views.setTextColor(
                R.id.item_room,
                Color.parseColor(if (item.isNext) "#7CE0ED" else "#8FA6D4")
            )
        }

        // Нажатие на любую строку открывает MainActivity (через PendingIntentTemplate)
        views.setOnClickFillInIntent(R.id.widget_lesson_row, Intent())
        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = true
}