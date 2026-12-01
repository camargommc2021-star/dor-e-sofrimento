package com.meutreino.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Lembrete de treino. days usa 1 = segunda … 7 = domingo. */
data class ReminderConfig(
    val enabled: Boolean,
    val days: Set<Int>,
    val hour: Int,
    val minute: Int,
)

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("dor_prefs", Context.MODE_PRIVATE)

    // ---- Tema ----
    private val _theme = MutableStateFlow(sp.getInt(K_THEME, THEME_DARK))
    val theme: StateFlow<Int> = _theme.asStateFlow()

    fun setTheme(mode: Int) {
        sp.edit().putInt(K_THEME, mode).apply()
        _theme.value = mode
    }

    // ---- Peso informado nos ajustes (usado se não houver registro em Corpo) ----
    private val _userWeight = MutableStateFlow(sp.getFloat(K_WEIGHT, 0f).toDouble())
    val userWeight: StateFlow<Double> = _userWeight.asStateFlow()

    fun setUserWeight(kg: Double) {
        sp.edit().putFloat(K_WEIGHT, kg.toFloat()).apply()
        _userWeight.value = kg
    }

    // ---- Cronômetro de descanso ----
    var restEndAt: Long
        get() = sp.getLong(K_REST_END, 0L)
        set(value) = sp.edit().putLong(K_REST_END, value).apply()

    var restTotal: Int
        get() = sp.getInt(K_REST_TOTAL, 90)
        set(value) = sp.edit().putInt(K_REST_TOTAL, value).apply()

    var restSessionId: Long
        get() = sp.getLong(K_REST_SESSION, 0L)
        set(value) = sp.edit().putLong(K_REST_SESSION, value).apply()

    // ---- Lembretes ----
    private val _reminder = MutableStateFlow(readReminder())
    val reminder: StateFlow<ReminderConfig> = _reminder.asStateFlow()

    fun setReminder(config: ReminderConfig) {
        sp.edit()
            .putBoolean(K_REM_ON, config.enabled)
            .putStringSet(K_REM_DAYS, config.days.map { it.toString() }.toSet())
            .putInt(K_REM_HOUR, config.hour)
            .putInt(K_REM_MIN, config.minute)
            .apply()
        _reminder.value = config
    }

    private fun readReminder(): ReminderConfig {
        val days = (sp.getStringSet(K_REM_DAYS, null) ?: setOf("1", "3", "5"))
            .mapNotNull { it.toIntOrNull() }
            .toSet()
        return ReminderConfig(
            enabled = sp.getBoolean(K_REM_ON, false),
            days = days,
            hour = sp.getInt(K_REM_HOUR, 18),
            minute = sp.getInt(K_REM_MIN, 0),
        )
    }

    var seededFichas: Boolean
        get() = sp.getBoolean(K_SEEDED_FICHAS, false)
        set(value) = sp.edit().putBoolean(K_SEEDED_FICHAS, value).apply()

    var appliedSeedPhotos: Set<String>
        get() = sp.getStringSet(K_SEED_PHOTOS, null)?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet(K_SEED_PHOTOS, value).apply()

    var askedNotifications: Boolean
        get() = sp.getBoolean(K_ASKED_NOTIF, false)
        set(value) = sp.edit().putBoolean(K_ASKED_NOTIF, value).apply()

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_DARK = 1
        const val THEME_LIGHT = 2

        private const val K_THEME = "theme"
        private const val K_WEIGHT = "user_weight"
        private const val K_REST_END = "rest_end"
        private const val K_REST_TOTAL = "rest_total"
        private const val K_REST_SESSION = "rest_session"
        private const val K_REM_ON = "rem_on"
        private const val K_REM_DAYS = "rem_days"
        private const val K_REM_HOUR = "rem_hour"
        private const val K_REM_MIN = "rem_min"
        private const val K_ASKED_NOTIF = "asked_notif"
        private const val K_SEEDED_FICHAS = "seeded_fichas"
        private const val K_SEED_PHOTOS = "seed_photos"
    }
}
