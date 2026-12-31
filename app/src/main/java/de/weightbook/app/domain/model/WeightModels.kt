package de.weightbook.app.domain.model

import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.data.prefs.WeightUnit
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

object WeightUnitConverter {
    const val KG_TO_LB = 2.2046226218

    fun kgToUnit(kg: Double, unit: WeightUnit): Double = when (unit) {
        WeightUnit.KG -> kg
        WeightUnit.LB -> kg * KG_TO_LB
    }

    fun unitToKg(value: Double, unit: WeightUnit): Double = when (unit) {
        WeightUnit.KG -> value
        WeightUnit.LB -> value / KG_TO_LB
    }

    fun roundToTenth(value: Double): Double = (value * 10.0).roundToInt() / 10.0

    fun roundToHundredth(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun stepInUnit(currentKg: Double, deltaInUnit: Double, unit: WeightUnit): Double {
        val currentDisplay = roundToTenth(kgToUnit(currentKg, unit))
        val minDisplay = if (unit == WeightUnit.KG) 0.5 else 1.0
        val maxDisplay = if (unit == WeightUnit.KG) 350.0 else 770.0
        val nextDisplay = roundToTenth((currentDisplay + deltaInUnit).coerceIn(minDisplay, maxDisplay))
        return roundToHundredth(unitToKg(nextDisplay, unit))
    }
}

enum class BmiCategory {
    UNDERWEIGHT,
    NORMAL,
    OVERWEIGHT,
    OBESE
}

data class BmiResult(
    val value: Double,
    val category: BmiCategory
)

data class NormalWeightRange(
    val minKg: Double,
    val maxKg: Double
)

enum class ChartRange(val days: Int?) {
    DAYS_7(7),
    DAYS_30(30),
    MONTHS_3(90),
    MONTHS_6(180),
    YEAR_1(365),
    ALL(null);

    fun defaultAverageBucket(): AverageBucket = when (this) {
        DAYS_7, DAYS_30 -> AverageBucket.DAY
        MONTHS_3, MONTHS_6 -> AverageBucket.WEEK
        YEAR_1, ALL -> AverageBucket.MONTH
    }
}

enum class ChartMode {
    POINTS,
    AVERAGE
}

enum class AverageBucket {
    DAY,
    WEEK,
    MONTH
}

enum class ChartXAxisScale {
    TIME_PROPORTIONAL,
    EQUAL_SPACING
}

data class ChartPoint(
    val timestampEpochMs: Long,
    val weightKg: Double,
    val count: Int,
    val bucket: AverageBucket?,
    val localDate: LocalDate,
    val isoWeekYear: Int? = null,
    val isoWeekNumber: Int? = null
)

sealed class GoalForecast {
    data object NoGoal : GoalForecast()
    data object Reached : GoalForecast()
    data class Estimated(val estimatedDate: LocalDate, val weeklyRateKg: Double) : GoalForecast()
    data class MovingAway(val weeklyRateKg: Double) : GoalForecast()
    data object Steady : GoalForecast()
    data object InsufficientData : GoalForecast()
}

data class GoalProgress(
    val startWeightKg: Double,
    val currentWeightKg: Double,
    val targetWeightKg: Double,
    val totalChangeKg: Double,
    val remainingKg: Double,
    val progressFraction: Float,
    val progressPercent: Int,
    val isReached: Boolean
)

data class PeriodStats(
    val averageKg: Double,
    val minKg: Double,
    val maxKg: Double,
    val weeklyChangeKg: Double?,
    val entryCount: Int
)

data class DiaryEntryItem(
    val entry: WeightEntryEntity,
    val deltaFromPreviousKg: Double?,
    val bmi: BmiResult?
)

data class DiaryMonthGroup(
    val yearMonth: YearMonth,
    val averageWeightKg: Double,
    val items: List<DiaryEntryItem>
)
