package de.weightbook.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.weightbook.app.WeightBookApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as WeightBookApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.settingsRepository.getSettings()
                ReminderScheduler.syncReminder(context, settings)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
