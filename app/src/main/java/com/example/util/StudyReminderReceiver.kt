package com.example.util

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R

private const val TAG = "StudyReminderReceiver"

/**
 * Displays the daily HSK 1 study reminder notification when triggered by AlarmManager.
 * Skips nagging if the learner has already studied today.
 */
class StudyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (!StudyReminderScheduler.hasNotificationPermission(context)) return
        val progress = StorageManager(context, AccountStorage.activeUid(context)).load()
        if (!progress.reminderEnabled) {
            StudyReminderScheduler.cancel(context)
            return
        }
        if (StorageManager.isStudiedToday(progress.studyDates)) {
            return
        }

        try {
            StudyReminderScheduler.ensureChannel(context)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                STUDY_REMINDER_NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, STUDY_REMINDER_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_jimi)
                .setContentTitle(context.getString(R.string.reminder_notification_title))
                .setContentText(context.getString(R.string.reminder_notification_body))
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            NotificationManagerCompat.from(context).notify(STUDY_REMINDER_NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission missing when firing reminder", e)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to post daily study reminder notification", e)
        }
    }
}
