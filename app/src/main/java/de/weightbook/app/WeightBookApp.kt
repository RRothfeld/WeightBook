package de.weightbook.app

import android.app.Application
import de.weightbook.app.data.db.WeightBookDatabase
import de.weightbook.app.data.prefs.SettingsRepository
import de.weightbook.app.data.repository.WeightRepository

class WeightBookApp : Application() {

    val database: WeightBookDatabase by lazy {
        WeightBookDatabase.build(this)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }

    val weightRepository: WeightRepository by lazy {
        WeightRepository(
            context = this,
            dao = database.dao(),
            settingsRepository = settingsRepository
        )
    }
}
