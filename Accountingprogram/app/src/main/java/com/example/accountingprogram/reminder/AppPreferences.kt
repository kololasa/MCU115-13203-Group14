package com.example.accountingprogram.reminder

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeMode: Int
        get() = prefs.getInt(KEY_THEME_MODE, THEME_SYSTEM)
        set(value) = prefs.edit().putInt(KEY_THEME_MODE, value).apply()

    var monthlyBudgetCents: Long
        get() = prefs.getLong(KEY_MONTHLY_BUDGET_CENTS, 0L)
        set(value) = prefs.edit().putLong(KEY_MONTHLY_BUDGET_CENTS, value.coerceAtLeast(0L)).apply()

    fun applySavedTheme() {
        applyTheme(themeMode)
    }

    var isOnboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, value).apply()

    var isReminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_REMINDER_ENABLED, value).apply()

    var reminderHour: Int
        get() = prefs.getInt(KEY_REMINDER_HOUR, DEFAULT_HOUR)
        set(value) = prefs.edit().putInt(KEY_REMINDER_HOUR, value.coerceIn(0, 23)).apply()

    var reminderMinute: Int
        get() = prefs.getInt(KEY_REMINDER_MINUTE, DEFAULT_MINUTE)
        set(value) = prefs.edit().putInt(KEY_REMINDER_MINUTE, value.coerceIn(0, 59)).apply()

    var reminderMessage: String
        get() = prefs.getString(KEY_REMINDER_MESSAGE, DEFAULT_MESSAGE)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_MESSAGE
        set(value) {
            val trimmed = value.trim()
            prefs.edit().putString(
                KEY_REMINDER_MESSAGE,
                trimmed.ifEmpty { DEFAULT_MESSAGE }
            ).apply()
        }

    fun formattedReminderTime(): String =
        formatTime(reminderHour, reminderMinute)

    companion object {
        private const val PREFS_NAME = "accounting_app_prefs"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_REMINDER_MESSAGE = "reminder_message"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_MONTHLY_BUDGET_CENTS = "monthly_budget_cents"

        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2

        const val DEFAULT_HOUR = 21
        const val DEFAULT_MINUTE = 0
        const val DEFAULT_MESSAGE = "今天花費記帳了嗎？花 10 秒記錄一下今天的收支吧！"

        fun formatTime(hour: Int, minute: Int): String =
            String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

        fun applyTheme(mode: Int) {
            val delegateMode = when (mode) {
                THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            AppCompatDelegate.setDefaultNightMode(delegateMode)
        }
    }
}
