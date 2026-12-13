package com.example.accountingprogram.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = AppPreferences(context)
        if (!prefs.isReminderEnabled) return

        ReminderScheduler.showReminderNotification(context, prefs.reminderMessage)
        // Re-schedule for the next day at the configured hour & minute
        ReminderScheduler.scheduleDailyReminder(context, prefs.reminderHour, prefs.reminderMinute)
    }
}
