package de.weightbook.app.domain.analytics

import de.weightbook.app.domain.model.ChartPoint
import de.weightbook.app.domain.model.ChartXAxisScale
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ChartAxisTick(
    val fraction: Float,
    val label: String
)

object ChartXAxisBuilder {

    private const val MILLIS_PER_DAY = 86_400_000.0
    private const val SHORT_SPAN_MAX_DAYS = 45.0
    private const val MEDIUM_SPAN_MAX_DAYS = 300.0
    private const val LONG_SPAN_MAX_DAYS = 730.0

    /**
     * Returns normalized X positions in [0f, 1f] for each point according to the chosen X-axis scale.
     * In TIME_PROPORTIONAL mode, bounds span from the first to the last visible point's timestamp.
     */
    fun computePointFractions(
        points: List<ChartPoint>,
        scale: ChartXAxisScale
    ): List<Float> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return listOf(0.5f)

        if (scale == ChartXAxisScale.EQUAL_SPACING) {
            val denom = (points.size - 1).toFloat()
            return List(points.size) { idx -> idx.toFloat() / denom }
        }

        val minTs = points.first().timestampEpochMs
        val maxTs = points.last().timestampEpochMs
        val span = (maxTs - minTs).toDouble()
        if (span <= 0.0) {
            val denom = (points.size - 1).toFloat()
            return List(points.size) { idx -> idx.toFloat() / denom }
        }

        return points.map { pt ->
            ((pt.timestampEpochMs - minTs).toDouble() / span).toFloat().coerceIn(0f, 1f)
        }
    }

    /**
     * Computes adaptive X-axis ticks and labels:
     * - <= 45 days: day + month (e.g. 02.12. / Dec 2)
     * - 46 days .. 10 months: month short name (with 'yy when crossing years)
     * - 10 .. 24 months: month + short year (e.g. Aug '25)
     * - > 24 months: year labels (e.g. 2024, 2025, 2026)
     */
    fun buildTicks(
        points: List<ChartPoint>,
        scale: ChartXAxisScale,
        locale: Locale = Locale.getDefault(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ChartAxisTick> {
        if (points.isEmpty()) return emptyList()

        val minTs = points.first().timestampEpochMs
        val maxTs = points.last().timestampEpochMs
        val spanDays = ((maxTs - minTs).toDouble() / MILLIS_PER_DAY).coerceAtLeast(1.0)
        val startDate = Instant.ofEpochMilli(minTs).atZone(zoneId).toLocalDate()
        val endDate = Instant.ofEpochMilli(maxTs).atZone(zoneId).toLocalDate()
        val crossesYear = startDate.year != endDate.year

        if (points.size == 1) {
            return listOf(
                ChartAxisTick(
                    fraction = 0.5f,
                    label = formatAdaptiveLabel(startDate, spanDays, crossesYear, locale)
                )
            )
        }

        if (scale == ChartXAxisScale.EQUAL_SPACING) {
            val indices = when {
                points.size <= 4 -> points.indices.toList()
                else -> listOf(
                    0,
                    (points.size - 1) / 3,
                    ((points.size - 1) * 2) / 3,
                    points.size - 1
                ).distinct()
            }
            val denom = (points.size - 1).toFloat()
            return indices.map { idx ->
                val date = Instant.ofEpochMilli(points[idx].timestampEpochMs).atZone(zoneId).toLocalDate()
                ChartAxisTick(
                    fraction = idx.toFloat() / denom,
                    label = formatAdaptiveLabel(date, spanDays, crossesYear, locale)
                )
            }
        }

        val totalSpanMs = (maxTs - minTs).toDouble()
        if (totalSpanMs <= 0.0) {
            return listOf(
                ChartAxisTick(0.5f, formatAdaptiveLabel(startDate, spanDays, crossesYear, locale))
            )
        }

        // For multi-year spans (> 24 months), place clean ticks directly on Jan 1 year boundaries
        if (spanDays > LONG_SPAN_MAX_DAYS) {
            val yearTicks = mutableListOf<ChartAxisTick>()
            for (year in startDate.year..endDate.year) {
                val jan1Ms = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                if (jan1Ms in minTs..maxTs) {
                    val frac = ((jan1Ms - minTs).toDouble() / totalSpanMs).toFloat().coerceIn(0f, 1f)
                    yearTicks.add(ChartAxisTick(frac, year.toString()))
                }
            }
            if (yearTicks.size >= 2) {
                // Downsample if there are more than 5 years so labels never collide
                return if (yearTicks.size <= 5) {
                    yearTicks
                } else {
                    val step = (yearTicks.size + 4) / 5
                    yearTicks.filterIndexed { i, _ -> i % step == 0 || i == yearTicks.lastIndex }
                }
            }
        }

        val tickCount = if (spanDays > MEDIUM_SPAN_MAX_DAYS) 5 else 4
        val rawTicks = List(tickCount) { i ->
            val frac = i.toFloat() / (tickCount - 1).toFloat()
            val ts = minTs + (frac * totalSpanMs).toLong()
            val date = Instant.ofEpochMilli(ts).atZone(zoneId).toLocalDate()
            ChartAxisTick(
                fraction = frac,
                label = formatAdaptiveLabel(date, spanDays, crossesYear, locale)
            )
        }

        // Deduplicate consecutive identical labels (e.g. if short span rounds to same day)
        val deduped = mutableListOf<ChartAxisTick>()
        for (tick in rawTicks) {
            if (deduped.isEmpty() || deduped.last().label != tick.label) {
                deduped.add(tick)
            }
        }
        return deduped
    }

    internal fun formatAdaptiveLabel(
        date: LocalDate,
        spanDays: Double,
        crossesYear: Boolean,
        locale: Locale
    ): String {
        return when {
            spanDays <= SHORT_SPAN_MAX_DAYS -> {
                val pattern = if (locale.language == "en") "MMM d" else "dd.MM."
                date.format(DateTimeFormatter.ofPattern(pattern, locale))
            }
            spanDays <= MEDIUM_SPAN_MAX_DAYS -> {
                val mon = date.format(DateTimeFormatter.ofPattern("MMM", locale)).trimEnd('.')
                if (crossesYear) "$mon '${String.format(Locale.US, "%02d", date.year % 100)}" else mon
            }
            spanDays <= LONG_SPAN_MAX_DAYS -> {
                val mon = date.format(DateTimeFormatter.ofPattern("MMM", locale)).trimEnd('.')
                "$mon '${String.format(Locale.US, "%02d", date.year % 100)}"
            }
            else -> date.year.toString()
        }
    }
}
