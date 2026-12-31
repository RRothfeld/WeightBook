package de.weightbook.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.weightBookDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "weightbook_settings"
)

class SettingsRepository(private val context: Context) {

    private val widgetPrefs by lazy {
        context.getSharedPreferences("weightbook_widget_bindings", Context.MODE_PRIVATE)
    }

    val settingsFlow: Flow<AppSettings> = context.weightBookDataStore.data.map { prefs ->
        AppSettings(
            selectedProfileId = prefs[KEY_SELECTED_PROFILE_ID],
            weightUnit = prefs[KEY_WEIGHT_UNIT]?.let { runCatching { WeightUnit.valueOf(it) }.getOrNull() }
                ?: WeightUnit.KG,
            themeMode = prefs[KEY_THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            appLanguage = prefs[KEY_APP_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.SYSTEM,
            reminderEnabled = prefs[KEY_REMINDER_ENABLED] ?: false,
            reminderHour = prefs[KEY_REMINDER_HOUR] ?: 7,
            reminderMinute = prefs[KEY_REMINDER_MINUTE] ?: 30,
            reminderSkipIfLoggedToday = prefs[KEY_REMINDER_SKIP_IF_LOGGED] ?: true,
            showBmiZoneInChart = prefs[KEY_SHOW_BMI_ZONE] ?: true
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun setSelectedProfileId(profileId: Long?) {
        context.weightBookDataStore.edit { prefs ->
            if (profileId == null) {
                prefs.remove(KEY_SELECTED_PROFILE_ID)
            } else {
                prefs[KEY_SELECTED_PROFILE_ID] = profileId
            }
        }
    }

    suspend fun setWeightUnit(unit: WeightUnit) {
        context.weightBookDataStore.edit { it[KEY_WEIGHT_UNIT] = unit.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.weightBookDataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.weightBookDataStore.edit { it[KEY_APP_LANGUAGE] = language.name }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.weightBookDataStore.edit { it[KEY_REMINDER_ENABLED] = enabled }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.weightBookDataStore.edit {
            it[KEY_REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[KEY_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setReminderSkipIfLoggedToday(skip: Boolean) {
        context.weightBookDataStore.edit { it[KEY_REMINDER_SKIP_IF_LOGGED] = skip }
    }

    suspend fun setShowBmiZoneInChart(show: Boolean) {
        context.weightBookDataStore.edit { it[KEY_SHOW_BMI_ZONE] = show }
    }

    fun getWidgetProfileId(appWidgetId: Int): Long? {
        val value = widgetPrefs.getLong(widgetKey(appWidgetId), -1L)
        return if (value > 0L) value else null
    }

    fun setWidgetProfileId(appWidgetId: Int, profileId: Long) {
        widgetPrefs.edit().putLong(widgetKey(appWidgetId), profileId).apply()
    }

    fun removeWidgetProfileId(appWidgetId: Int) {
        widgetPrefs.edit().remove(widgetKey(appWidgetId)).apply()
    }

    private fun widgetKey(appWidgetId: Int): String = "widget_profile_$appWidgetId"

    companion object {
        private val KEY_SELECTED_PROFILE_ID = longPreferencesKey("selected_profile_id")
        private val KEY_WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        private val KEY_REMINDER_HOUR = intPreferencesKey("reminder_hour")
        private val KEY_REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        private val KEY_REMINDER_SKIP_IF_LOGGED = booleanPreferencesKey("reminder_skip_if_logged")
        private val KEY_SHOW_BMI_ZONE = booleanPreferencesKey("show_bmi_zone")
    }
}
