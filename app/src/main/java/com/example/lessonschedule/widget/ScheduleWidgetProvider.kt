package com.example.lessonschedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.lessonschedule.MainActivity
import com.example.lessonschedule.R
import com.example.lessonschedule.data.ScheduleCalculator
import com.example.lessonschedule.data.ScheduleRepository
import com.example.lessonschedule.model.StatusType

class ScheduleWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateAppWidget(context, mgr, it) }
        scheduleNextMinuteTick(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelMinuteTick(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_WIDGET, ACTION_MINUTE_TICK,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> updateAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.lessonschedule.ACTION_REFRESH_WIDGET"
        const val ACTION_MINUTE_TICK = "com.example.lessonschedule.ACTION_MINUTE_TICK"

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            if (ids.isEmpty()) { cancelMinuteTick(context); return }
            ids.forEach { updateAppWidget(context, mgr, it) }
            scheduleNextMinuteTick(context)
        }

        private fun updateAppWidget(context: Context, mgr: AppWidgetManager, id: Int) {
            val state = ScheduleCalculator.computeWidgetState(ScheduleRepository.load(context))
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            views.setTextViewText(R.id.widget_day_title, state.dayHeader)
            views.setTextViewText(R.id.widget_countdown_badge, state.statusText)

            if (state.arrivalBadgeText.isNotEmpty()) {
                views.setViewVisibility(R.id.widget_arrival_badge, View.VISIBLE)
                views.setTextViewText(R.id.widget_arrival_badge, state.arrivalBadgeText)
            } else {
                views.setViewVisibility(R.id.widget_arrival_badge, View.GONE)
            }

            val badgeBg = when (state.statusType) {
                StatusType.ACTIVE -> R.drawable.widget_badge_active
                StatusType.BREAK -> R.drawable.widget_badge_break
                StatusType.ARRIVAL -> R.drawable.widget_badge_arrival
                StatusType.TOMORROW -> R.drawable.widget_badge_tomorrow
            }
            views.setInt(R.id.widget_countdown_badge, "setBackgroundResource", badgeBg)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(context, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_header, openPending)
            views.setOnClickPendingIntent(R.id.widget_empty, openPending)
            views.setPendingIntentTemplate(R.id.widget_list, openPending)

            val refPending = PendingIntent.getBroadcast(
                context, 1,
                Intent(context, ScheduleWidgetProvider::class.java).apply { action = ACTION_REFRESH_WIDGET },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, refPending)

            val svc = Intent(context, ScheduleWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_list, svc)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)
            if (state.scrollTargetIndex > 0) views.setScrollPosition(R.id.widget_list, state.scrollTargetIndex)

            mgr.updateAppWidget(id, views)
            mgr.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
        }

        private fun tickPending(context: Context) = PendingIntent.getBroadcast(
            context, 2001,
            Intent(context, ScheduleWidgetProvider::class.java).apply { action = ACTION_MINUTE_TICK },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun scheduleNextMinuteTick(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val next = ((System.currentTimeMillis() / 60_000L) + 1L) * 60_000L + 200L
            val pi = tickPending(context)
            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) am.setExact(AlarmManager.RTC, next, pi)
                else am.setWindow(AlarmManager.RTC, next, 15_000L, pi)
            } catch (_: SecurityException) { am.set(AlarmManager.RTC, next, pi) }
        }

        private fun cancelMinuteTick(context: Context) {
            (context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.cancel(tickPending(context))
        }
    }
}