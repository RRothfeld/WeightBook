package de.weightbook.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.weightbook.app.domain.model.AverageBucket
import de.weightbook.app.domain.model.ChartMode
import de.weightbook.app.domain.model.ChartRange
import de.weightbook.app.domain.model.ChartXAxisScale

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val heightCm: Double? = null,
    val targetWeightKg: Double? = null,
    val showBmi: Boolean = true,
    val chartRange: String = ChartRange.DAYS_30.name,
    val chartMode: String = ChartMode.POINTS.name,
    val averageBucket: String = AverageBucket.DAY.name,
    val chartXAxisScale: String = ChartXAxisScale.TIME_PROPORTIONAL.name,
    val showBmiZone: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    fun resolvedChartRange(): ChartRange =
        runCatching { ChartRange.valueOf(chartRange) }.getOrDefault(ChartRange.DAYS_30)

    fun resolvedChartMode(): ChartMode =
        runCatching { ChartMode.valueOf(chartMode) }.getOrDefault(ChartMode.POINTS)

    fun resolvedAverageBucket(): AverageBucket =
        runCatching { AverageBucket.valueOf(averageBucket) }.getOrDefault(AverageBucket.DAY)

    fun resolvedChartXAxisScale(): ChartXAxisScale =
        runCatching { ChartXAxisScale.valueOf(chartXAxisScale) }.getOrDefault(ChartXAxisScale.TIME_PROPORTIONAL)
}
