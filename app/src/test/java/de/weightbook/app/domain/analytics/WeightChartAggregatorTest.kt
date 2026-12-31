package de.weightbook.app.domain.analytics

import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.domain.model.AverageBucket
import de.weightbook.app.domain.model.ChartMode
import de.weightbook.app.domain.model.ChartRange
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class WeightChartAggregatorTest {

    private val zone = ZoneOffset.UTC
    private val baseDate = LocalDate.of(2026, 12, 31)
    private val nowMs = baseDate.atTime(12, 0).toInstant(zone).toEpochMilli()

    private fun entry(date: LocalDate, hour: Int, kg: Double, id: Long): WeightEntryEntity =
        WeightEntryEntity(
            id = id,
            profileId = 1L,
            timestampEpochMs = date.atTime(hour, 0).toInstant(zone).toEpochMilli(),
            weightKg = kg
        )

    @Test
    fun preservesMultipleEntriesPerDayInPointsModeAndAveragesInDayMode() {
        val entries = listOf(
            entry(LocalDate.of(2026, 12, 30), 7, 79.0, 1),
            entry(LocalDate.of(2026, 12, 30), 20, 79.8, 2),
            entry(LocalDate.of(2026, 12, 31), 7, 78.6, 3)
        )

        val points = WeightChartAggregator.buildSeries(entries, ChartMode.POINTS, AverageBucket.DAY, zone)
        assertEquals(3, points.size)

        val daily = WeightChartAggregator.buildSeries(entries, ChartMode.AVERAGE, AverageBucket.DAY, zone)
        assertEquals(2, daily.size)
        assertEquals(79.4, daily[0].weightKg, 0.01)
        assertEquals(2, daily[0].count)
        assertEquals(78.6, daily[1].weightKg, 0.01)
    }

    @Test
    fun aggregatesByWeekAndMonthAndFiltersByRange() {
        val entries = listOf(
            entry(LocalDate.of(2026, 11, 10), 8, 82.0, 1),
            entry(LocalDate.of(2026, 11, 20), 8, 81.0, 2),
            entry(LocalDate.of(2026, 12, 28), 8, 79.0, 3),
            entry(LocalDate.of(2026, 12, 30), 8, 78.0, 4)
        )

        val last7 = WeightChartAggregator.filterByRange(entries, ChartRange.DAYS_7, nowMs, zone)
        assertEquals(2, last7.size)

        val monthly = WeightChartAggregator.buildSeries(entries, ChartMode.AVERAGE, AverageBucket.MONTH, zone)
        assertEquals(2, monthly.size)
        assertEquals(81.5, monthly[0].weightKg, 0.01)
        assertEquals(78.5, monthly[1].weightKg, 0.01)

        val weekly = WeightChartAggregator.buildSeries(last7, ChartMode.AVERAGE, AverageBucket.WEEK, zone)
        assertEquals(1, weekly.size)
        assertEquals(78.5, weekly[0].weightKg, 0.01)
        assertEquals(2, weekly[0].count)
    }
}
