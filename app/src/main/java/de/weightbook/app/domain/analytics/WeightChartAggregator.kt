package de.weightbook.app.domain.analytics

import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.domain.model.AverageBucket
import de.weightbook.app.domain.model.ChartMode
import de.weightbook.app.domain.model.ChartPoint
import de.weightbook.app.domain.model.ChartRange
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.WeekFields

object WeightChartAggregator {

    fun filterByRange(
        entriesAsc: List<WeightEntryEntity>,
        range: ChartRange,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<WeightEntryEntity> {
        val days = range.days ?: return entriesAsc
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val cutoffStart = today.minusDays(days.toLong() - 1L).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return entriesAsc.filter { it.timestampEpochMs >= cutoffStart }
    }

    fun buildSeries(
        filteredEntriesAsc: List<WeightEntryEntity>,
        mode: ChartMode,
        bucket: AverageBucket,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ChartPoint> {
        if (filteredEntriesAsc.isEmpty()) return emptyList()

        if (mode == ChartMode.POINTS) {
            return filteredEntriesAsc.map { entry ->
                val date = Instant.ofEpochMilli(entry.timestampEpochMs).atZone(zoneId).toLocalDate()
                ChartPoint(
                    timestampEpochMs = entry.timestampEpochMs,
                    weightKg = entry.weightKg,
                    count = 1,
                    bucket = null,
                    localDate = date
                )
            }
        }

        val weekFields = WeekFields.ISO

        return when (bucket) {
            AverageBucket.DAY -> {
                val grouped = linkedMapOf<LocalDate, MutableList<WeightEntryEntity>>()
                for (e in filteredEntriesAsc) {
                    val d = Instant.ofEpochMilli(e.timestampEpochMs).atZone(zoneId).toLocalDate()
                    grouped.getOrPut(d) { mutableListOf() }.add(e)
                }
                grouped.entries.map { (date, list) ->
                    val avgWeight = list.map { it.weightKg }.average()
                    val avgTs = list.map { it.timestampEpochMs }.average().toLong()
                    ChartPoint(
                        timestampEpochMs = avgTs,
                        weightKg = avgWeight,
                        count = list.size,
                        bucket = AverageBucket.DAY,
                        localDate = date
                    )
                }
            }

            AverageBucket.WEEK -> {
                val grouped = linkedMapOf<Pair<Int, Int>, MutableList<WeightEntryEntity>>()
                for (e in filteredEntriesAsc) {
                    val d = Instant.ofEpochMilli(e.timestampEpochMs).atZone(zoneId).toLocalDate()
                    val key = d.get(weekFields.weekBasedYear()) to d.get(weekFields.weekOfWeekBasedYear())
                    grouped.getOrPut(key) { mutableListOf() }.add(e)
                }
                grouped.entries.map { (weekKey, list) ->
                    val avgWeight = list.map { it.weightKg }.average()
                    val avgTs = list.map { it.timestampEpochMs }.average().toLong()
                    val repDate = Instant.ofEpochMilli(avgTs).atZone(zoneId).toLocalDate()
                    ChartPoint(
                        timestampEpochMs = avgTs,
                        weightKg = avgWeight,
                        count = list.size,
                        bucket = AverageBucket.WEEK,
                        localDate = repDate,
                        isoWeekYear = weekKey.first,
                        isoWeekNumber = weekKey.second
                    )
                }
            }

            AverageBucket.MONTH -> {
                val grouped = linkedMapOf<YearMonth, MutableList<WeightEntryEntity>>()
                for (e in filteredEntriesAsc) {
                    val ym = YearMonth.from(Instant.ofEpochMilli(e.timestampEpochMs).atZone(zoneId))
                    grouped.getOrPut(ym) { mutableListOf() }.add(e)
                }
                grouped.entries.map { (ym, list) ->
                    val avgWeight = list.map { it.weightKg }.average()
                    val avgTs = list.map { it.timestampEpochMs }.average().toLong()
                    ChartPoint(
                        timestampEpochMs = avgTs,
                        weightKg = avgWeight,
                        count = list.size,
                        bucket = AverageBucket.MONTH,
                        localDate = ym.atDay(1)
                    )
                }
            }
        }
    }
}
