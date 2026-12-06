package com.example.lessonschedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import com.example.lessonschedule.R
import com.example.lessonschedule.data.ScheduleCalculator
import com.example.lessonschedule.data.ScheduleRepository
import com.example.lessonschedule.model.StatusType

class ScheduleWidgetProvider : android.appwidget.AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_WIDGET,
            ACTION_MINUTE_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                updateAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.lessonschedule.ACTION_REFRESH_WIDGET"
        const val ACTION_MINUTE_TICK = "com.example.lessonschedule.ACTION_MINUTE_TICK"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, ScheduleWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(componentName)
            if (ids.isEmpty()) {
                cancelMinuteTick(context)
                return
            }
            for (id in ids) {
                updateAppWidget(context, manager, id)
            }
            scheduleNextMinuteTick(context)
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val data = ScheduleRepository.load(context)
            val state = ScheduleCalculator.computeWidgetState(data)

            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            views.setTextViewText(R.id.widget_day_title, state.dayHeader)
            views.setTextViewText(R.id.widget_countdown_badge, state.statusText)

            val badgeBg = when (state.statusType) {
                StatusType.ACTIVE -> R.drawable.widget_badge_active
                StatusType.BREAK -> R.drawable.widget_badge_break
                StatusType.TOMORROW -> R.drawable.widget_badge_tomorrow
            }
            views.setInt(R.id.widget_countdown_badge, "setBackgroundResource", badgeBg)

            // Открытие приложения при нажатии на виджет
            val openAppIntent = Intent(context, com.example.lessonschedule.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_header, openAppPending)
            views.setOnClickPendingIntent(R.id.widget_empty, openAppPending)
            views.setPendingIntentTemplate(R.id.widget_list, openAppPending)

            // Кнопка принудительного обновления прямо на виджете
            val refreshIntent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                1,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPending)

            // Адаптер списка уроков
            val serviceIntent = Intent(context, ScheduleWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                dataUriCompat(this)
            }
            views.setRemoteAdapter(R.id.widget_list, serviceIntent)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)

            if (state.scrollTargetIndex > 0) {
                views.setScrollPosition(R.id.widget_list, state.scrollTargetIndex)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_list)
        }

        private fun dataUriCompat(intent: Intent) {
            intent.data = Uri.parse(intent.toUri(Intent.URI_INTENT_SCHEME))
        }

        private fun minuteTickPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = ACTION_MINUTE_TICK
            }
            return PendingIntent.getBroadcast(
                context,
                2001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun scheduleNextMinuteTick(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val now = System.currentTimeMillis()
            val nextMinute = ((now / 60_000L) + 1L) * 60_000L + 200L
            val pending = minuteTickPendingIntent(context)

            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExact(AlarmManager.RTC, nextMinute, pending)
                } else {
                    alarmManager.setWindow(AlarmManager.RTC, nextMinute, 15_000L, pending)
                }
            } catch (_: SecurityException) {
                alarmManager.set(AlarmManager.RTC, nextMinute, pending)
            }
        }

        private fun cancelMinuteTick(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(minuteTickPendingIntent(context))
        }
    }
}