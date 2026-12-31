package de.weightbook.app.domain.analytics

import de.weightbook.app.domain.model.ChartPoint
import de.weightbook.app.domain.model.ChartXAxisScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class ChartXAxisBuilderTest {

    private val zone = ZoneOffset.UTC

    private fun point(date: LocalDate, kg: Double): ChartPoint = ChartPoint(
        timestampEpochMs = date.atTime(8, 0).toInstant(zone).toEpochMilli(),
        weightKg = kg,
        count = 1,
        bucket = null,
        localDate = date
    )

    @Test
    fun positionsPointsProportionallyToTimeVsEqually() {
        // Day 0, Day 1, Day 10 -> in equal spacing Day 1 is at 0.5; in time-proportional it is at 0.1
        val points = listOf(
            point(LocalDate.of(2025, 8, 15), 4.03),
            point(LocalDate.of(2025, 8, 16), 3.70),
            point(LocalDate.of(2025, 8, 25), 4.20)
        )

        val equal = ChartXAxisBuilder.computePointFractions(points, ChartXAxisScale.EQUAL_SPACING)
        assertEquals(0.0f, equal[0], 0.001f)
        assertEquals(0.5f, equal[1], 0.001f)
        assertEquals(1.0f, equal[2], 0.001f)

        val timeScaled = ChartXAxisBuilder.computePointFractions(points, ChartXAxisScale.TIME_PROPORTIONAL)
        assertEquals(0.0f, timeScaled[0], 0.001f)
        assertEquals(0.1f, timeScaled[1], 0.001f)
        assertEquals(1.0f, timeScaled[2], 0.001f)
    }

    @Test
    fun formatsAdaptiveLabelsBySpanTier() {
        val sampleDate = LocalDate.of(2026, 8, 15)

        val shortDe = ChartXAxisBuilder.formatAdaptiveLabel(sampleDate, spanDays = 30.0, crossesYear = false, locale = Locale.GERMAN)
        assertEquals("15.08.", shortDe)

        val mediumDe = ChartXAxisBuilder.formatAdaptiveLabel(sampleDate, spanDays = 150.0, crossesYear = false, locale = Locale.GERMAN)
        assertEquals("Aug", mediumDe)

        val longDe = ChartXAxisBuilder.formatAdaptiveLabel(sampleDate, spanDays = 365.0, crossesYear = true, locale = Locale.GERMAN)
        assertEquals("Aug '26", longDe)

        val multiYear = ChartXAxisBuilder.formatAdaptiveLabel(sampleDate, spanDays = 900.0, crossesYear = true, locale = Locale.GERMAN)
        assertEquals("2026", multiYear)
    }

    @Test
    fun placesYearBoundaryTicksForMultiYearTimeScaledCharts() {
        val points = listOf(
            point(LocalDate.of(2023, 6, 1), 88.0),
            point(LocalDate.of(2025, 3, 1), 82.0),
            point(LocalDate.of(2026, 11, 1), 78.0)
        )

        val ticks = ChartXAxisBuilder.buildTicks(points, ChartXAxisScale.TIME_PROPORTIONAL, Locale.GERMAN, zone)
        assertEquals(listOf("2024", "2025", "2026"), ticks.map { it.label })
        assertTrue(ticks[0].fraction < ticks[1].fraction && ticks[1].fraction < ticks[2].fraction)
    }
}
