package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restores or cancels the daily study reminder after device reboot, time-zone change,
 * or system clock adjustment so scheduled reminders remain accurate without polling.
 */
class StudyReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            StudyReminderScheduler.reconcileFromStorage(context)
        }
    }
}
