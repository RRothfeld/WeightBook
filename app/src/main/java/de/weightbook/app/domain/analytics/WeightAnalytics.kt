package de.weightbook.app.domain.analytics

import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.domain.model.DiaryEntryItem
import de.weightbook.app.domain.model.DiaryMonthGroup
import de.weightbook.app.domain.model.GoalForecast
import de.weightbook.app.domain.model.GoalProgress
import de.weightbook.app.domain.model.PeriodStats
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

object WeightAnalytics {

    private const val MILLIS_PER_DAY = 86_400_000.0
    private const val FORECAST_WINDOW_DAYS = 30L
    private const val MIN_FORECAST_POINTS = 3
    private const val MIN_FORECAST_SPAN_DAYS = 2.0
    private const val STEADY_WEEKLY_THRESHOLD_KG = 0.03
    private const val MAX_FORECAST_DAYS = 1825L // 5 years

    fun computeGoalProgress(
        entriesAsc: List<WeightEntryEntity>,
        targetWeightKg: Double?
    ): GoalProgress? {
        if (entriesAsc.isEmpty() || targetWeightKg == null || targetWeightKg <= 0.0) return null
        val startKg = entriesAsc.first().weightKg
        val currentKg = entriesAsc.last().weightKg
        val totalChangeKg = currentKg - startKg
        val remainingKg = currentKg - targetWeightKg
        val totalDistance = startKg - targetWeightKg

        val isReached = when {
            abs(remainingKg) < 0.05 -> true
            totalDistance > 0.0 && currentKg <= targetWeightKg -> true
            totalDistance < 0.0 && currentKg >= targetWeightKg -> true
            else -> false
        }

        val fraction = when {
            isReached -> 1f
            abs(totalDistance) < 0.05 -> 1f
            else -> ((startKg - currentKg) / totalDistance).toFloat().coerceIn(0f, 1f)
        }

        return GoalProgress(
            startWeightKg = startKg,
            currentWeightKg = currentKg,
            targetWeightKg = targetWeightKg,
            totalChangeKg = totalChangeKg,
            remainingKg = abs(remainingKg),
            progressFraction = fraction,
            progressPercent = (fraction * 100f).roundToInt(),
            isReached = isReached
        )
    }

    /**
     * Ordinary least squares linear regression on entries from the last 30 days
     * to compute weekly rate (kg/week) and estimated goal arrival date.
     */
    fun computeGoalForecast(
        entriesAsc: List<WeightEntryEntity>,
        targetWeightKg: Double?,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): GoalForecast {
        if (targetWeightKg == null || targetWeightKg <= 0.0) return GoalForecast.NoGoal
        val latest = entriesAsc.lastOrNull() ?: return GoalForecast.InsufficientData

        val diffToTarget = targetWeightKg - latest.weightKg
        if (abs(diffToTarget) < 0.05) {
            return GoalForecast.Reached
        }

        val cutoffMs = nowEpochMs - FORECAST_WINDOW_DAYS * 86_400_000L
        val recent = entriesAsc.filter { it.timestampEpochMs >= cutoffMs }
        if (recent.size < MIN_FORECAST_POINTS) {
            return GoalForecast.InsufficientData
        }

        val firstMs = recent.first().timestampEpochMs
        val lastMs = recent.last().timestampEpochMs
        val spanDays = (lastMs - firstMs) / MILLIS_PER_DAY
        if (spanDays < MIN_FORECAST_SPAN_DAYS) {
            return GoalForecast.InsufficientData
        }

        val slopePerDay = linearSlopeKgPerDay(recent) ?: return GoalForecast.InsufficientData
        val weeklyRateKg = slopePerDay * 7.0

        if (abs(weeklyRateKg) < STEADY_WEEKLY_THRESHOLD_KG) {
            return GoalForecast.Steady
        }

        val movingTowardGoal = (diffToTarget < 0.0 && slopePerDay < 0.0) ||
            (diffToTarget > 0.0 && slopePerDay > 0.0)

        if (!movingTowardGoal) {
            return GoalForecast.MovingAway(weeklyRateKg = weeklyRateKg)
        }

        val daysNeeded = ceil(abs(diffToTarget) / abs(slopePerDay)).toLong()
        if (daysNeeded > MAX_FORECAST_DAYS) {
            return GoalForecast.Steady
        }

        val baseDate = Instant.ofEpochMilli(maxOf(nowEpochMs, latest.timestampEpochMs))
            .atZone(zoneId)
            .toLocalDate()
        return GoalForecast.Estimated(
            estimatedDate = baseDate.plusDays(daysNeeded),
            weeklyRateKg = weeklyRateKg
        )
    }

    fun computePeriodStats(entriesAsc: List<WeightEntryEntity>): PeriodStats? {
        if (entriesAsc.isEmpty()) return null
        val weights = entriesAsc.map { it.weightKg }
        val avg = weights.average()
        val min = weights.min()
        val max = weights.max()

        val weeklyChange = if (entriesAsc.size >= 2) {
            val spanDays = (entriesAsc.last().timestampEpochMs - entriesAsc.first().timestampEpochMs) / MILLIS_PER_DAY
            if (spanDays >= 1.0) {
                linearSlopeKgPerDay(entriesAsc)?.times(7.0)
            } else {
                null
            }
        } else {
            null
        }

        return PeriodStats(
            averageKg = avg,
            minKg = min,
            maxKg = max,
            weeklyChangeKg = weeklyChange,
            entryCount = entriesAsc.size
        )
    }

    fun computeLast7DaysAverageKg(
        entriesAsc: List<WeightEntryEntity>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Double? {
        val cutoff = nowEpochMs - 7L * 86_400_000L
        val recent = entriesAsc.filter { it.timestampEpochMs >= cutoff }
        if (recent.isEmpty()) return null
        return recent.map { it.weightKg }.average()
    }

    fun buildDiaryGroups(
        entriesAsc: List<WeightEntryEntity>,
        heightCm: Double?,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DiaryMonthGroup> {
        if (entriesAsc.isEmpty()) return emptyList()

        val itemsDesc = entriesAsc.mapIndexed { idx, entry ->
            val delta = if (idx == 0) null else entry.weightKg - entriesAsc[idx - 1].weightKg
            DiaryEntryItem(
                entry = entry,
                deltaFromPreviousKg = delta,
                bmi = BmiCalculator.calculate(entry.weightKg, heightCm)
            )
        }.reversed()

        val grouped = linkedMapOf<YearMonth, MutableList<DiaryEntryItem>>()
        for (item in itemsDesc) {
            val ym = YearMonth.from(
                Instant.ofEpochMilli(item.entry.timestampEpochMs).atZone(zoneId)
            )
            grouped.getOrPut(ym) { mutableListOf() }.add(item)
        }

        return grouped.entries.map { (ym, list) ->
            DiaryMonthGroup(
                yearMonth = ym,
                averageWeightKg = list.map { it.entry.weightKg }.average(),
                items = list
            )
        }
    }

    internal fun linearSlopeKgPerDay(entriesAsc: List<WeightEntryEntity>): Double? {
        if (entriesAsc.size < 2) return null
        val t0 = entriesAsc.first().timestampEpochMs
        val xs = entriesAsc.map { (it.timestampEpochMs - t0) / MILLIS_PER_DAY }
        val ys = entriesAsc.map { it.weightKg }

        val meanX = xs.average()
        val meanY = ys.average()

        var num = 0.0
        var den = 0.0
        for (i in xs.indices) {
            val dx = xs[i] - meanX
            num += dx * (ys[i] - meanY)
            den += dx * dx
        }
        if (den < 1e-9) return null
        return num / den
    }
}
