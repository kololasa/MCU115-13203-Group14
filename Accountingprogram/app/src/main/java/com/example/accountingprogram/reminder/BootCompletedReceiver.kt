package com.example.accountingprogram.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = AppPreferences(context)
        if (prefs.isReminderEnabled) {
            ReminderScheduler.scheduleDailyReminder(context, prefs.reminderHour, prefs.reminderMinute)
        }
    }
}
