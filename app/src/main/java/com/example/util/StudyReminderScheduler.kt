package com.example.util

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.R
import java.util.Calendar

private const val TAG = "StudyReminderScheduler"
const val STUDY_REMINDER_CHANNEL_ID = "jimi_daily_study"
const val STUDY_REMINDER_NOTIFICATION_ID = 1001
private const val STUDY_REMINDER_REQUEST_CODE = 2001

/**
 * Schedules a gentle daily inexact repeating local notification around 7:00 PM.
 * Requires no exact-alarm permission, respects notification permissions, and works offline.
 */
object StudyReminderScheduler {

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(STUDY_REMINDER_CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                STUDY_REMINDER_CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.reminder_channel_description)
            }
            manager.createNotificationChannel(channel)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to create reminder notification channel", e)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun nextTriggerTimeMillis(
        hourOfDay: Int = 19,
        minute: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }.timeInMillis
    }

    fun scheduleDaily(context: Context, hourOfDay: Int = 19, minute: Int = 0) {
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return
        try {
            ensureChannel(appContext)
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pendingIntent = buildPendingIntent(appContext)
            // Cancel any previous pending alarm before setting the new one to avoid duplicates.
            alarmManager.cancel(pendingIntent)

            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                nextTriggerTimeMillis(hourOfDay, minute),
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule daily reminder", e)
        }
    }

    fun reconcileFromStorage(context: Context) {
        val enabled = StorageManager(context, AccountStorage.activeUid(context)).load().reminderEnabled
        if (enabled && hasNotificationPermission(context)) {
            scheduleDaily(context)
        } else {
            cancel(context)
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        try {
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pendingIntent = buildPendingIntent(appContext)
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cancel daily reminder", e)
        }
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, StudyReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            STUDY_REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
