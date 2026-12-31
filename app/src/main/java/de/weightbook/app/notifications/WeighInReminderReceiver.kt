package de.weightbook.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.weightbook.app.WeightBookApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class WeighInReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as WeightBookApp

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.settingsRepository.getSettings()
                if (!settings.reminderEnabled) return@launch

                val profiles = app.database.dao().getAllProfiles()
                val activeProfile = profiles.find { it.id == settings.selectedProfileId }
                    ?: profiles.firstOrNull()

                if (activeProfile != null) {
                    val shouldSkip = if (settings.reminderSkipIfLoggedToday) {
                        val zone = ZoneId.systemDefault()
                        val todayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
                        val tomorrowStart = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                        app.database.dao().countEntriesInRange(
                            profileId = activeProfile.id,
                            startMs = todayStart,
                            endMs = tomorrowStart
                        ) > 0
                    } else {
                        false
                    }

                    if (!shouldSkip) {
                        WeighInReminderNotification.show(
                            context = context,
                            language = settings.appLanguage,
                            profileId = activeProfile.id,
                            profileName = activeProfile.name
                        )
                    }
                }

                // Schedule next day's reminder
                ReminderScheduler.scheduleNext(context, settings.reminderHour, settings.reminderMinute)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
