package de.weightbook.app.data.repository

import android.content.Context
import de.weightbook.app.R
import de.weightbook.app.data.db.ProfileEntity
import de.weightbook.app.data.db.WeightBookDao
import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.data.prefs.AppLanguage
import de.weightbook.app.data.prefs.AppSettings
import de.weightbook.app.data.prefs.LocaleHelper
import de.weightbook.app.data.prefs.SettingsRepository
import de.weightbook.app.data.prefs.ThemeMode
import de.weightbook.app.data.prefs.WeightUnit
import de.weightbook.app.domain.csv.WeightCsvCodec
import de.weightbook.app.domain.model.WeightUnitConverter
import de.weightbook.app.notifications.ReminderScheduler
import de.weightbook.app.widget.WeightBookWidget
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs

data class CsvImportSummary(
    val importedCount: Int,
    val skippedCount: Int
)

class WeightRepository(
    private val context: Context,
    private val dao: WeightBookDao,
    val settingsRepository: SettingsRepository
) {
    val profilesFlow: Flow<List<ProfileEntity>> = dao.observeProfiles()
    val settingsFlow: Flow<AppSettings> = settingsRepository.settingsFlow

    fun observeEntriesForProfile(profileId: Long): Flow<List<WeightEntryEntity>> =
        dao.observeEntriesForProfile(profileId)

    suspend fun getProfileById(profileId: Long): ProfileEntity? = dao.getProfileById(profileId)

    suspend fun getLatestEntryForProfile(profileId: Long): WeightEntryEntity? =
        dao.getLatestEntryForProfile(profileId)

    suspend fun ensureDefaultProfileIfEmpty(): ProfileEntity {
        val existing = dao.getAllProfiles()
        if (existing.isNotEmpty()) {
            val settings = settingsRepository.getSettings()
            if (settings.selectedProfileId == null || existing.none { it.id == settings.selectedProfileId }) {
                settingsRepository.setSelectedProfileId(existing.first().id)
            }
            return existing.first()
        }
        val settings = settingsRepository.getSettings()
        val localized = LocaleHelper.localizedContext(context, settings.appLanguage)
        val defaultName = localized.getString(R.string.default_profile_name)
        val id = dao.insertProfile(
            ProfileEntity(
                name = defaultName,
                heightCm = null,
                targetWeightKg = null
            )
        )
        settingsRepository.setSelectedProfileId(id)
        return dao.getProfileById(id)!!
    }

    suspend fun selectProfile(profileId: Long) {
        settingsRepository.setSelectedProfileId(profileId)
    }

    suspend fun addProfile(
        name: String,
        heightCm: Double? = null,
        targetWeightKg: Double? = null,
        showBmi: Boolean = true
    ): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty())
        val id = dao.insertProfile(
            ProfileEntity(
                name = trimmed,
                heightCm = heightCm,
                targetWeightKg = targetWeightKg,
                showBmi = showBmi
            )
        )
        settingsRepository.setSelectedProfileId(id)
        refreshWidgets()
        return id
    }

    suspend fun updateProfile(profile: ProfileEntity) {
        dao.updateProfile(profile.copy(name = profile.name.trim()))
        refreshWidgets()
    }

    suspend fun updateProfileChartSettings(
        profileId: Long,
        transform: (ProfileEntity) -> ProfileEntity
    ) {
        val current = dao.getProfileById(profileId) ?: return
        val updated = transform(current)
        if (updated != current) {
            dao.updateProfile(updated)
        }
    }

    suspend fun deleteProfile(profile: ProfileEntity): Boolean {
        val all = dao.getAllProfiles()
        if (all.size <= 1) return false
        dao.deleteProfile(profile)
        val remaining = dao.getAllProfiles()
        val settings = settingsRepository.getSettings()
        if (settings.selectedProfileId == profile.id) {
            settingsRepository.setSelectedProfileId(remaining.firstOrNull()?.id)
        }
        refreshWidgets()
        return true
    }

    suspend fun addEntry(
        profileId: Long,
        weightKg: Double,
        timestampEpochMs: Long = System.currentTimeMillis()
    ): Long {
        val rounded = WeightUnitConverter.roundToHundredth(weightKg)
        val id = dao.insertEntry(
            WeightEntryEntity(
                profileId = profileId,
                timestampEpochMs = timestampEpochMs,
                weightKg = rounded
            )
        )
        refreshWidgets(resetDraftForProfileId = profileId)
        return id
    }

    suspend fun updateEntry(entry: WeightEntryEntity) {
        dao.updateEntry(entry.copy(weightKg = WeightUnitConverter.roundToHundredth(entry.weightKg)))
        refreshWidgets(resetDraftForProfileId = entry.profileId)
    }

    suspend fun deleteEntry(entryId: Long, profileId: Long) {
        dao.deleteEntryById(entryId)
        refreshWidgets(resetDraftForProfileId = profileId)
    }

    suspend fun setWeightUnit(unit: WeightUnit) {
        settingsRepository.setWeightUnit(unit)
        refreshWidgets()
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        settingsRepository.setAppLanguage(language)
        refreshWidgets()
    }

    suspend fun setShowBmiZoneInChart(show: Boolean) {
        settingsRepository.setShowBmiZoneInChart(show)
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        settingsRepository.setReminderEnabled(enabled)
        ReminderScheduler.syncReminder(context, settingsRepository.getSettings())
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        settingsRepository.setReminderTime(hour, minute)
        ReminderScheduler.syncReminder(context, settingsRepository.getSettings())
    }

    suspend fun setReminderSkipIfLoggedToday(skip: Boolean) {
        settingsRepository.setReminderSkipIfLoggedToday(skip)
        ReminderScheduler.syncReminder(context, settingsRepository.getSettings())
    }

    suspend fun exportAllAsCsv(): String {
        val profiles = dao.getAllProfiles()
        val entries = dao.getAllEntries()
        return WeightCsvCodec.exportCsv(profiles = profiles, entries = entries)
    }

    suspend fun importCsv(csvContent: String, activeProfileId: Long?): CsvImportSummary {
        val rows = WeightCsvCodec.parseCsv(csvContent)
        if (rows.isEmpty()) return CsvImportSummary(0, 0)

        val defaultProfile = activeProfileId?.let { dao.getProfileById(it) }
            ?: ensureDefaultProfileIfEmpty()

        val profilesByLowerName = dao.getAllProfiles()
            .associateBy { it.name.trim().lowercase() }
            .toMutableMap()

        // Cache existing entries per profile for duplicate-free merge
        val existingByProfile = mutableMapOf<Long, MutableList<WeightEntryEntity>>()
        var imported = 0
        var skipped = 0

        for (row in rows) {
            val targetProfile = if (row.profileName.isNullOrBlank()) {
                defaultProfile
            } else {
                val key = row.profileName.trim().lowercase()
                val existing = profilesByLowerName[key]
                if (existing != null) {
                    val updated = existing.copy(
                        heightCm = existing.heightCm ?: row.heightCm,
                        targetWeightKg = existing.targetWeightKg ?: row.targetWeightKg,
                        showBmi = row.showBmi ?: existing.showBmi
                    )
                    if (updated != existing) {
                        dao.updateProfile(updated)
                        profilesByLowerName[key] = updated
                    }
                    updated
                } else {
                    val newId = dao.insertProfile(
                        ProfileEntity(
                            name = row.profileName.trim(),
                            heightCm = row.heightCm,
                            targetWeightKg = row.targetWeightKg,
                            showBmi = row.showBmi ?: true
                        )
                    )
                    val created = dao.getProfileById(newId)!!
                    profilesByLowerName[key] = created
                    created
                }
            }

            val existingList = existingByProfile.getOrPut(targetProfile.id) {
                dao.getEntriesForProfile(targetProfile.id).toMutableList()
            }

            val isDuplicate = existingList.any { e ->
                abs(e.timestampEpochMs - row.timestampEpochMs) < 60_000L &&
                    abs(e.weightKg - row.weightKg) < 0.02
            }

            if (isDuplicate) {
                skipped++
            } else {
                val newEntry = WeightEntryEntity(
                    profileId = targetProfile.id,
                    timestampEpochMs = row.timestampEpochMs,
                    weightKg = row.weightKg
                )
                val insertedId = dao.insertEntry(newEntry)
                existingList.add(newEntry.copy(id = insertedId))
                imported++
            }
        }

        if (imported > 0) {
            refreshWidgets(resetAllDrafts = true)
        }
        return CsvImportSummary(importedCount = imported, skippedCount = skipped)
    }

    private suspend fun refreshWidgets(
        resetDraftForProfileId: Long? = null,
        resetAllDrafts: Boolean = false
    ) {
        runCatching {
            WeightBookWidget.refreshAll(
                context = context,
                resetDraftForProfileId = resetDraftForProfileId,
                resetAllDrafts = resetAllDrafts
            )
        }
    }
}
