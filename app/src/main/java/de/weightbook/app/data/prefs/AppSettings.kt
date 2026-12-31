package de.weightbook.app.data.prefs

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

enum class AppLanguage(val languageTag: String?) {
    SYSTEM(null),
    EN("en"),
    DE("de"),
    FR("fr")
}

enum class WeightUnit(val symbol: String) {
    KG("kg"),
    LB("lb")
}

data class AppSettings(
    val selectedProfileId: Long? = null,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 7,
    val reminderMinute: Int = 30,
    val reminderSkipIfLoggedToday: Boolean = true,
    val showBmiZoneInChart: Boolean = true
)
