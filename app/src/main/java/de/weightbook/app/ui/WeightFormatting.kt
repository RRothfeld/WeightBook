package de.weightbook.app.ui

import androidx.annotation.StringRes
import de.weightbook.app.R
import de.weightbook.app.data.prefs.WeightUnit
import de.weightbook.app.domain.model.AverageBucket
import de.weightbook.app.domain.model.BmiCategory
import de.weightbook.app.domain.model.ChartPoint
import de.weightbook.app.domain.model.WeightUnitConverter
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs

object WeightFormatting {

    fun formatNumber(value: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.1f", value)

    fun formatWeightValue(weightKg: Double, unit: WeightUnit, locale: Locale = Locale.getDefault()): String {
        val converted = WeightUnitConverter.kgToUnit(weightKg, unit)
        return String.format(locale, "%.1f", converted)
    }

    fun formatWeight(weightKg: Double, unit: WeightUnit, locale: Locale = Locale.getDefault()): String =
        "${formatWeightValue(weightKg, unit, locale)} ${unit.symbol}"

    fun formatDelta(deltaKg: Double, unit: WeightUnit, locale: Locale = Locale.getDefault()): String {
        val converted = WeightUnitConverter.kgToUnit(deltaKg, unit)
        val rounded = WeightUnitConverter.roundToTenth(converted)
        val sign = when {
            rounded > 0.0 -> "+"
            rounded < 0.0 -> "−"
            else -> "±"
        }
        return "$sign${String.format(locale, "%.1f", abs(rounded))} ${unit.symbol}"
    }

    fun formatDeltaValueOnly(deltaKg: Double, unit: WeightUnit, locale: Locale = Locale.getDefault()): String {
        val converted = WeightUnitConverter.kgToUnit(deltaKg, unit)
        val rounded = WeightUnitConverter.roundToTenth(converted)
        val sign = when {
            rounded > 0.0 -> "+"
            rounded < 0.0 -> "−"
            else -> "±"
        }
        return "$sign${String.format(locale, "%.1f", abs(rounded))}"
    }

    fun formatBmi(bmi: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.1f", bmi)

    @StringRes
    fun bmiCategoryLabelRes(category: BmiCategory): Int = when (category) {
        BmiCategory.UNDERWEIGHT -> R.string.bmi_underweight
        BmiCategory.NORMAL -> R.string.bmi_normal
        BmiCategory.OVERWEIGHT -> R.string.bmi_overweight
        BmiCategory.OBESE -> R.string.bmi_obese
    }

    fun formatDateTime(
        epochMs: Long,
        locale: Locale = Locale.getDefault(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(zoneId)
        val dateFmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm", locale)
        return "${zdt.format(dateFmt)} · ${zdt.format(timeFmt)}"
    }

    fun formatDate(
        date: LocalDate,
        locale: Locale = Locale.getDefault()
    ): String {
        val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        return date.format(fmt)
    }

    fun formatMonthYear(yearMonth: YearMonth, locale: Locale = Locale.getDefault()): String {
        val fmt = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
        return yearMonth.atDay(1).format(fmt).replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(locale) else it.toString()
        }
    }

    fun formatShortAxisLabel(point: ChartPoint, locale: Locale = Locale.getDefault()): String {
        return when (point.bucket) {
            AverageBucket.WEEK -> {
                val prefix = if (locale.language == "de") "KW" else if (locale.language == "fr") "S" else "W"
                "$prefix${point.isoWeekNumber ?: 1}"
            }
            AverageBucket.MONTH -> {
                point.localDate.format(DateTimeFormatter.ofPattern("MMM", locale))
            }
            else -> {
                val pattern = if (locale.language == "en") "MMM d" else "dd.MM."
                point.localDate.format(DateTimeFormatter.ofPattern(pattern, locale))
            }
        }
    }

    fun formatPointDetailLabel(
        point: ChartPoint,
        locale: Locale = Locale.getDefault(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return when (point.bucket) {
            null -> formatDateTime(point.timestampEpochMs, locale, zoneId)
            AverageBucket.DAY -> formatDate(point.localDate, locale)
            AverageBucket.WEEK -> {
                val prefix = if (locale.language == "de") "KW" else if (locale.language == "fr") "Sem." else "W"
                "$prefix ${point.isoWeekNumber ?: 1} (${point.isoWeekYear ?: point.localDate.year})"
            }
            AverageBucket.MONTH -> formatMonthYear(YearMonth.from(point.localDate), locale)
        }
    }

    fun formatClockTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
}
