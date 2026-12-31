package de.weightbook.app.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.weightbook.app.R
import de.weightbook.app.data.db.ProfileEntity
import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.data.prefs.AppLanguage
import de.weightbook.app.data.prefs.AppSettings
import de.weightbook.app.data.prefs.ThemeMode
import de.weightbook.app.data.prefs.WeightUnit
import de.weightbook.app.data.repository.WeightRepository
import de.weightbook.app.domain.analytics.BmiCalculator
import de.weightbook.app.domain.analytics.WeightAnalytics
import de.weightbook.app.domain.analytics.WeightChartAggregator
import de.weightbook.app.domain.model.AverageBucket
import de.weightbook.app.domain.model.BmiResult
import de.weightbook.app.domain.model.ChartMode
import de.weightbook.app.domain.model.ChartPoint
import de.weightbook.app.domain.model.ChartRange
import de.weightbook.app.domain.model.ChartXAxisScale
import de.weightbook.app.domain.model.DiaryMonthGroup
import de.weightbook.app.domain.model.GoalForecast
import de.weightbook.app.domain.model.GoalProgress
import de.weightbook.app.domain.model.NormalWeightRange
import de.weightbook.app.domain.model.PeriodStats
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UiMessage(
    @StringRes val resId: Int,
    val formatArgs: List<Any> = emptyList(),
    val id: Long = System.nanoTime()
)

data class WeightBookUiState(
    val settings: AppSettings = AppSettings(),
    val profiles: List<ProfileEntity> = emptyList(),
    val activeProfile: ProfileEntity? = null,
    val entriesAsc: List<WeightEntryEntity> = emptyList(),
    val latestEntry: WeightEntryEntity? = null,
    val deltaFromPreviousKg: Double? = null,
    val currentBmi: BmiResult? = null,
    val normalWeightRange: NormalWeightRange? = null,
    val goalProgress: GoalProgress? = null,
    val goalForecast: GoalForecast = GoalForecast.NoGoal,
    val chartRange: ChartRange = ChartRange.DAYS_30,
    val chartMode: ChartMode = ChartMode.POINTS,
    val averageBucket: AverageBucket = AverageBucket.DAY,
    val chartXAxisScale: ChartXAxisScale = ChartXAxisScale.TIME_PROPORTIONAL,
    val showBmiZone: Boolean = true,
    val chartPoints: List<ChartPoint> = emptyList(),
    val periodStats: PeriodStats? = null,
    val last7DaysAvgKg: Double? = null,
    val totalChangeKg: Double? = null,
    val diaryGroups: List<DiaryMonthGroup> = emptyList(),
    val statusMessage: UiMessage? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: WeightRepository
) : ViewModel() {

    private val statusMessageFlow = MutableStateFlow<UiMessage?>(null)

    private val activeProfileFlow = combine(
        repository.profilesFlow,
        repository.settingsFlow
    ) { profiles, settings ->
        profiles.find { it.id == settings.selectedProfileId } ?: profiles.firstOrNull()
    }

    private val entriesForActiveProfileFlow = activeProfileFlow.flatMapLatest { profile ->
        if (profile == null) flowOf(emptyList()) else repository.observeEntriesForProfile(profile.id)
    }

    val uiState: StateFlow<WeightBookUiState> = combine(
        repository.settingsFlow,
        repository.profilesFlow,
        activeProfileFlow,
        entriesForActiveProfileFlow,
        statusMessageFlow
    ) { settings, profiles, activeProfile, entriesAsc, statusMsg ->
        val range = activeProfile?.resolvedChartRange() ?: ChartRange.DAYS_30
        val mode = activeProfile?.resolvedChartMode() ?: ChartMode.POINTS
        val bucket = activeProfile?.resolvedAverageBucket() ?: range.defaultAverageBucket()
        val xAxisScale = activeProfile?.resolvedChartXAxisScale() ?: ChartXAxisScale.TIME_PROPORTIONAL
        val showBmiZone = activeProfile?.showBmiZone ?: true

        val now = System.currentTimeMillis()
        val latest = entriesAsc.lastOrNull()
        val previous = if (entriesAsc.size >= 2) entriesAsc[entriesAsc.size - 2] else null
        val deltaPrev = if (latest != null && previous != null) latest.weightKg - previous.weightKg else null
        val bmiHeightCm = if (activeProfile?.showBmi == true) activeProfile.heightCm else null
        val bmi = latest?.let { BmiCalculator.calculate(it.weightKg, bmiHeightCm) }
        val normalRange = BmiCalculator.normalWeightRangeKg(bmiHeightCm)
        val goalProgress = WeightAnalytics.computeGoalProgress(entriesAsc, activeProfile?.targetWeightKg)
        val goalForecast = WeightAnalytics.computeGoalForecast(
            entriesAsc = entriesAsc,
            targetWeightKg = activeProfile?.targetWeightKg,
            nowEpochMs = now
        )

        val filtered = WeightChartAggregator.filterByRange(entriesAsc, range, nowEpochMs = now)
        val chartPoints = WeightChartAggregator.buildSeries(
            filteredEntriesAsc = filtered,
            mode = mode,
            bucket = bucket
        )
        val periodStats = WeightAnalytics.computePeriodStats(filtered)
        val last7dAvg = WeightAnalytics.computeLast7DaysAverageKg(entriesAsc, nowEpochMs = now)
        val totalChange = if (entriesAsc.size >= 2) {
            entriesAsc.last().weightKg - entriesAsc.first().weightKg
        } else {
            null
        }
        val diaryGroups = WeightAnalytics.buildDiaryGroups(entriesAsc, bmiHeightCm)

        WeightBookUiState(
            settings = settings,
            profiles = profiles,
            activeProfile = activeProfile,
            entriesAsc = entriesAsc,
            latestEntry = latest,
            deltaFromPreviousKg = deltaPrev,
            currentBmi = bmi,
            normalWeightRange = normalRange,
            goalProgress = goalProgress,
            goalForecast = goalForecast,
            chartRange = range,
            chartMode = mode,
            averageBucket = bucket,
            chartXAxisScale = xAxisScale,
            showBmiZone = showBmiZone,
            chartPoints = chartPoints,
            periodStats = periodStats,
            last7DaysAvgKg = last7dAvg,
            totalChangeKg = totalChange,
            diaryGroups = diaryGroups,
            statusMessage = statusMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = WeightBookUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultProfileIfEmpty()
        }
    }

    fun selectProfile(profileId: Long) {
        viewModelScope.launch {
            repository.selectProfile(profileId)
        }
    }

    fun setChartRange(range: ChartRange) {
        updateActiveProfileChart { profile ->
            profile.copy(
                chartRange = range.name,
                averageBucket = range.defaultAverageBucket().name
            )
        }
    }

    fun setChartMode(mode: ChartMode) {
        updateActiveProfileChart { profile ->
            profile.copy(chartMode = mode.name)
        }
    }

    fun setAverageBucket(bucket: AverageBucket) {
        updateActiveProfileChart { profile ->
            profile.copy(averageBucket = bucket.name)
        }
    }

    fun toggleChartXAxisScale() {
        updateActiveProfileChart { profile ->
            val next = if (profile.resolvedChartXAxisScale() == ChartXAxisScale.TIME_PROPORTIONAL) {
                ChartXAxisScale.EQUAL_SPACING
            } else {
                ChartXAxisScale.TIME_PROPORTIONAL
            }
            profile.copy(chartXAxisScale = next.name)
        }
    }

    fun toggleShowBmiZone() {
        updateActiveProfileChart { profile ->
            profile.copy(showBmiZone = !profile.showBmiZone)
        }
    }

    private fun updateActiveProfileChart(transform: (ProfileEntity) -> ProfileEntity) {
        val profileId = uiState.value.activeProfile?.id ?: return
        viewModelScope.launch {
            repository.updateProfileChartSettings(profileId, transform)
        }
    }

    fun addEntry(weightKg: Double, timestampEpochMs: Long) {
        viewModelScope.launch {
            val profile = uiState.value.activeProfile ?: repository.ensureDefaultProfileIfEmpty()
            repository.addEntry(profile.id, weightKg, timestampEpochMs)
            showMessage(R.string.msg_entry_saved)
        }
    }

    fun updateEntry(entry: WeightEntryEntity) {
        viewModelScope.launch {
            repository.updateEntry(entry)
            showMessage(R.string.msg_entry_saved)
        }
    }

    fun deleteEntry(entry: WeightEntryEntity) {
        viewModelScope.launch {
            repository.deleteEntry(entry.id, entry.profileId)
            showMessage(R.string.msg_entry_deleted)
        }
    }

    fun addProfile(name: String, heightCm: Double?, targetWeightKg: Double?, showBmi: Boolean) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.addProfile(trimmed, heightCm, targetWeightKg, showBmi)
            showMessage(R.string.msg_profile_saved)
        }
    }

    fun updateProfile(profile: ProfileEntity) {
        if (profile.name.isBlank()) return
        viewModelScope.launch {
            repository.updateProfile(profile)
            showMessage(R.string.msg_profile_saved)
        }
    }

    fun deleteProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            if (repository.deleteProfile(profile)) {
                showMessage(R.string.msg_profile_deleted)
            }
        }
    }

    fun setWeightUnit(unit: WeightUnit) {
        viewModelScope.launch {
            repository.setWeightUnit(unit)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setAppLanguage(language)
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setReminderEnabled(enabled)
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.setReminderTime(hour, minute)
        }
    }

    fun setReminderSkipIfLoggedToday(skip: Boolean) {
        viewModelScope.launch {
            repository.setReminderSkipIfLoggedToday(skip)
        }
    }

    suspend fun generateCsvExport(): String = repository.exportAllAsCsv()

    fun importCsv(content: String) {
        viewModelScope.launch {
            val activeId = uiState.value.activeProfile?.id
            val summary = repository.importCsv(content, activeProfileId = activeId)
            if (summary.importedCount > 0) {
                showMessage(
                    R.string.msg_csv_imported,
                    listOf(summary.importedCount, summary.skippedCount)
                )
            } else {
                showMessage(R.string.msg_csv_nothing_imported)
            }
        }
    }

    fun showMessage(@StringRes resId: Int, args: List<Any> = emptyList()) {
        statusMessageFlow.value = UiMessage(resId = resId, formatArgs = args)
    }

    fun clearMessage() {
        statusMessageFlow.value = null
    }

    class Factory(private val repository: WeightRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
