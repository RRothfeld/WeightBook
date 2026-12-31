package de.weightbook.app.domain.analytics

import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.domain.model.GoalForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class WeightAnalyticsTest {

    private val zone = ZoneOffset.UTC
    private val baseDate = LocalDate.of(2026, 12, 31)
    private val nowMs = baseDate.atTime(8, 0).toInstant(zone).toEpochMilli()

    private fun entry(daysAgo: Long, kg: Double, id: Long = 1L): WeightEntryEntity {
        val ts = baseDate.minusDays(daysAgo).atTime(7, 30).toInstant(zone).toEpochMilli()
        return WeightEntryEntity(id = id, profileId = 1L, timestampEpochMs = ts, weightKg = kg)
    }

    @Test
    fun computesGoalProgressForLossAndGain() {
        val lossEntries = listOf(entry(20, 82.0, 1), entry(10, 80.0, 2), entry(0, 78.5, 3))
        val lossProgress = WeightAnalytics.computeGoalProgress(lossEntries, targetWeightKg = 75.0)!!
        assertEquals(50, lossProgress.progressPercent)
        assertEquals(-3.5, lossProgress.totalChangeKg, 0.01)
        assertEquals(3.5, lossProgress.remainingKg, 0.01)
        assertFalse(lossProgress.isReached)

        val gainEntries = listOf(entry(20, 60.0, 1), entry(0, 65.0, 2))
        val gainProgress = WeightAnalytics.computeGoalProgress(gainEntries, targetWeightKg = 70.0)!!
        assertEquals(50, gainProgress.progressPercent)
        assertEquals(5.0, gainProgress.totalChangeKg, 0.01)
        assertFalse(gainProgress.isReached)
    }

    @Test
    fun computesLinear30DayForecastAccurately() {
        // Losing exactly 0.1 kg/day => -0.7 kg/week; 3.0 kg left => 30 days from baseDate
        val entries = listOf(
            entry(20, 80.0, 1),
            entry(10, 79.0, 2),
            entry(0, 78.0, 3)
        )
        val forecast = WeightAnalytics.computeGoalForecast(
            entriesAsc = entries,
            targetWeightKg = 75.0,
            nowEpochMs = nowMs,
            zoneId = zone
        )
        assertTrue(forecast is GoalForecast.Estimated)
        val est = forecast as GoalForecast.Estimated
        assertEquals(-0.7, est.weeklyRateKg, 0.02)
        assertEquals(baseDate.plusDays(30), est.estimatedDate)
    }

    @Test
    fun detectsMovingAwaySteadyAndInsufficientData() {
        val movingAway = listOf(entry(14, 78.0, 1), entry(7, 79.0, 2), entry(0, 80.0, 3))
        val awayRes = WeightAnalytics.computeGoalForecast(movingAway, 75.0, nowMs, zone)
        assertTrue(awayRes is GoalForecast.MovingAway)

        val steady = listOf(entry(14, 78.0, 1), entry(7, 78.01, 2), entry(0, 78.0, 3))
        assertEquals(GoalForecast.Steady, WeightAnalytics.computeGoalForecast(steady, 75.0, nowMs, zone))

        val tooFew = listOf(entry(5, 79.0, 1), entry(0, 78.5, 2))
        assertEquals(GoalForecast.InsufficientData, WeightAnalytics.computeGoalForecast(tooFew, 75.0, nowMs, zone))
    }

    @Test
    fun buildsMonthlyDiaryGroupsWithChronologicalDeltas() {
        val entries = listOf(
            entry(35, 81.0, 1),
            entry(5, 80.0, 2),
            entry(0, 79.4, 3)
        )
        val groups = WeightAnalytics.buildDiaryGroups(entries, heightCm = 180.0, zoneId = zone)
        assertEquals(2, groups.size)
        // Newest month first (Dec 2026)
        assertEquals(2, groups[0].items.size)
        assertEquals(-0.6, groups[0].items[0].deltaFromPreviousKg!!, 0.01)
        assertEquals(-1.0, groups[0].items[1].deltaFromPreviousKg!!, 0.01)
        assertEquals(79.7, groups[0].averageWeightKg, 0.01)
        // Oldest entry has null delta
        assertNull(groups[1].items[0].deltaFromPreviousKg)
    }
}
