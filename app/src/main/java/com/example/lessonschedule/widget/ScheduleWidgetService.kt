package com.example.lessonschedule.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.lessonschedule.R
import com.example.lessonschedule.data.ScheduleCalculator
import com.example.lessonschedule.data.ScheduleRepository
import com.example.lessonschedule.model.DisplayLesson

class ScheduleWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = ScheduleRemoteViewsFactory(applicationContext)
}

private class ScheduleRemoteViewsFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {
    private var items: List<DisplayLesson> = emptyList()
    override fun onCreate() = load()
    override fun onDataSetChanged() = load()
    override fun onDestroy() { items = emptyList() }
    override fun getCount() = items.size
    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount() = 1
    override fun getItemId(pos: Int) = pos.toLong()
    override fun hasStableIds() = true

    private fun load() {
        items = ScheduleCalculator.computeWidgetState(ScheduleRepository.load(context)).lessons
    }

    override fun getViewAt(pos: Int): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_lesson_item)
        val item = items.getOrNull(pos) ?: return v
        val timeText = "${item.startTime.format(ScheduleCalculator.TIME_FORMAT)}–${item.endTime.format(ScheduleCalculator.TIME_FORMAT)}"
        v.setTextViewText(R.id.item_number, item.label)
        v.setTextViewText(R.id.item_subject, item.subject)
        v.setTextViewText(R.id.item_meta, if (item.room.isNotBlank()) "$timeText • ${item.room}" else timeText)

        when {
            item.isCurrent -> {
                v.setInt(R.id.widget_lesson_row, "setBackgroundResource", R.drawable.widget_lesson_current_bg)
                v.setImageViewResource(R.id.item_indicator, R.drawable.widget_indicator_active)
                v.setInt(R.id.item_number, "setBackgroundResource", R.drawable.widget_num_badge_active)
                v.setTextColor(R.id.item_number, Color.parseColor("#FFFFFF"))
                v.setTextColor(R.id.item_subject, Color.parseColor("#FFFFFF"))
                v.setTextColor(R.id.item_meta, Color.parseColor("#C7D2FE"))
                v.setViewVisibility(R.id.item_status_tag, View.VISIBLE)
                v.setTextViewText(R.id.item_status_tag, "ИДЁТ")
                v.setTextColor(R.id.item_status_tag, Color.parseColor("#E0E7FF"))
                v.setInt(R.id.item_status_tag, "setBackgroundResource", R.drawable.widget_num_badge_active)
            }
            item.isNext -> {
                v.setInt(R.id.widget_lesson_row, "setBackgroundResource", R.drawable.widget_lesson_next_bg)
                v.setImageViewResource(R.id.item_indicator, R.drawable.widget_indicator_next)
                v.setInt(R.id.item_number, "setBackgroundResource", R.drawable.widget_num_badge_next)
                v.setTextColor(R.id.item_number, Color.parseColor("#67E8F9"))
                v.setTextColor(R.id.item_subject, Color.parseColor("#F8FAFC"))
                v.setTextColor(R.id.item_meta, Color.parseColor("#A5F3FC"))
                v.setViewVisibility(R.id.item_status_tag, View.VISIBLE)
                v.setTextViewText(R.id.item_status_tag, "СЛЕД.")
                v.setTextColor(R.id.item_status_tag, Color.parseColor("#67E8F9"))
                v.setInt(R.id.item_status_tag, "setBackgroundResource", R.drawable.widget_num_badge_next)
            }
            item.isPast -> {
                v.setInt(R.id.widget_lesson_row, "setBackgroundResource", R.drawable.widget_lesson_past_bg)
                v.setImageViewResource(R.id.item_indicator, R.drawable.widget_indicator_transparent)
                v.setInt(R.id.item_number, "setBackgroundResource", R.drawable.widget_num_badge_normal)
                v.setTextColor(R.id.item_number, Color.parseColor("#64748B"))
                v.setTextColor(R.id.item_subject, Color.parseColor("#8896AE"))
                v.setTextColor(R.id.item_meta, Color.parseColor("#64748B"))
                v.setViewVisibility(R.id.item_status_tag, View.GONE)
            }
            else -> {
                v.setInt(R.id.widget_lesson_row, "setBackgroundResource", R.drawable.widget_lesson_normal_bg)
                v.setImageViewResource(R.id.item_indicator, R.drawable.widget_indicator_transparent)
                v.setInt(R.id.item_number, "setBackgroundResource", R.drawable.widget_num_badge_normal)
                v.setTextColor(R.id.item_number, Color.parseColor("#A5B4FC"))
                v.setTextColor(R.id.item_subject, Color.parseColor("#F1F5F9"))
                v.setTextColor(R.id.item_meta, Color.parseColor("#94A3B8"))
                v.setViewVisibility(R.id.item_status_tag, View.GONE)
            }
        }
        v.setOnClickFillInIntent(R.id.widget_lesson_row, Intent())
        return v
    }
}