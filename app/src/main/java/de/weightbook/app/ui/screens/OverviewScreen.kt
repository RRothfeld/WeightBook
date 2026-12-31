package de.weightbook.app.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.weightbook.app.R
import de.weightbook.app.data.prefs.WeightUnit
import de.weightbook.app.domain.analytics.ChartXAxisBuilder
import de.weightbook.app.domain.model.AverageBucket
import de.weightbook.app.domain.model.ChartMode
import de.weightbook.app.domain.model.ChartPoint
import de.weightbook.app.domain.model.ChartRange
import de.weightbook.app.domain.model.ChartXAxisScale
import de.weightbook.app.domain.model.GoalForecast
import de.weightbook.app.domain.model.NormalWeightRange
import de.weightbook.app.ui.WeightBookUiState
import de.weightbook.app.ui.WeightFormatting
import de.weightbook.app.ui.components.ProfileSwitcherBar
import de.weightbook.app.ui.theme.LocalWeightBookColors
import java.util.Locale
import kotlin.math.abs

@Composable
fun OverviewScreen(
    state: WeightBookUiState,
    locale: Locale,
    onSelectProfile: (Long) -> Unit,
    onSelectRange: (ChartRange) -> Unit,
    onSelectChartMode: (ChartMode) -> Unit,
    onSelectAverageBucket: (AverageBucket) -> Unit,
    onToggleXAxisScale: () -> Unit,
    onToggleBmiZone: () -> Unit,
    onOpenAddDialog: () -> Unit
) {
    val customColors = LocalWeightBookColors.current
    val unit = state.settings.weightUnit
    var selectedChartPointIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(
        state.chartPoints,
        state.chartRange,
        state.chartMode,
        state.averageBucket,
        state.chartXAxisScale
    ) {
        selectedChartPointIndex = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with app title + active profile indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            state.activeProfile?.let { profile ->
                if (state.profiles.size == 1) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        ProfileSwitcherBar(
            profiles = state.profiles,
            activeProfileId = state.activeProfile?.id,
            onSelectProfile = onSelectProfile
        )

        // Hero KPI + BMI + Goal Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val latest = state.latestEntry
                if (latest == null) {
                    Text(
                        text = stringResource(R.string.overview_no_entries_yet),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.overview_log_first_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.overview_current_weight),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = WeightFormatting.formatWeightValue(latest.weightKg, unit, locale),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = unit.symbol,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val bmi = state.currentBmi
                            if (bmi != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = customColors.accentSoft
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.overview_bmi_badge,
                                            WeightFormatting.formatBmi(bmi.value, locale),
                                            stringResource(WeightFormatting.bmiCategoryLabelRes(bmi.category))
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = customColors.accentPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            } else if (state.activeProfile?.showBmi == true) {
                                Text(
                                    text = stringResource(R.string.overview_bmi_needs_height),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val delta = state.deltaFromPreviousKg
                            if (delta != null) {
                                val deltaColor = if (delta <= 0.0) customColors.trendDown else customColors.trendUp
                                Text(
                                    text = stringResource(
                                        R.string.overview_delta_last,
                                        WeightFormatting.formatDelta(delta, unit, locale)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = deltaColor
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.overview_first_entry),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Goal progress & 30-day OLS forecast
                    val progress = state.goalProgress
                    if (progress != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.overview_start_label,
                                        WeightFormatting.formatWeight(progress.startWeightKg, unit, locale)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (progress.isReached) {
                                        stringResource(R.string.overview_goal_reached)
                                    } else {
                                        stringResource(R.string.overview_goal_pct, progress.progressPercent)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = customColors.accentPrimary
                                )
                                Text(
                                    text = stringResource(
                                        R.string.overview_goal_label,
                                        WeightFormatting.formatWeight(progress.targetWeightKg, unit, locale)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = customColors.targetLine
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progress.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = customColors.accentPrimary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.overview_so_far,
                                        WeightFormatting.formatDelta(progress.totalChangeKg, unit, locale)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (progress.isReached) {
                                        stringResource(R.string.overview_goal_reached)
                                    } else {
                                        stringResource(
                                            R.string.overview_remaining,
                                            WeightFormatting.formatWeight(progress.remainingKg, unit, locale)
                                        )
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Goal forecast line
                            GoalForecastBanner(
                                forecast = state.goalForecast,
                                unit = unit,
                                locale = locale
                            )
                        }
                    }
                }
            }
        }

        // Interactive Chart Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Timeframe selector row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val ranges = listOf(
                        ChartRange.DAYS_7 to R.string.range_7d,
                        ChartRange.DAYS_30 to R.string.range_30d,
                        ChartRange.MONTHS_3 to R.string.range_3m,
                        ChartRange.MONTHS_6 to R.string.range_6m,
                        ChartRange.YEAR_1 to R.string.range_1y,
                        ChartRange.ALL to R.string.range_all
                    )
                    ranges.forEach { (range, labelRes) ->
                        val active = state.chartRange == range
                        CompactChip(
                            label = stringResource(labelRes),
                            selected = active,
                            onClick = { onSelectRange(range) }
                        )
                    }
                }

                // Points vs Average + Bucket + BMI Zone row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactChip(
                        label = stringResource(R.string.chart_mode_points),
                        selected = state.chartMode == ChartMode.POINTS,
                        onClick = { onSelectChartMode(ChartMode.POINTS) }
                    )
                    CompactChip(
                        label = stringResource(R.string.chart_mode_average),
                        selected = state.chartMode == ChartMode.AVERAGE,
                        onClick = { onSelectChartMode(ChartMode.AVERAGE) }
                    )

                    if (state.chartMode == ChartMode.AVERAGE) {
                        Spacer(Modifier.width(4.dp))
                        CompactChip(
                            label = stringResource(R.string.chart_bucket_day),
                            selected = state.averageBucket == AverageBucket.DAY,
                            onClick = { onSelectAverageBucket(AverageBucket.DAY) },
                            secondaryStyle = true
                        )
                        CompactChip(
                            label = stringResource(R.string.chart_bucket_week),
                            selected = state.averageBucket == AverageBucket.WEEK,
                            onClick = { onSelectAverageBucket(AverageBucket.WEEK) },
                            secondaryStyle = true
                        )
                        CompactChip(
                            label = stringResource(R.string.chart_bucket_month),
                            selected = state.averageBucket == AverageBucket.MONTH,
                            onClick = { onSelectAverageBucket(AverageBucket.MONTH) },
                            secondaryStyle = true
                        )
                    }

                    Spacer(Modifier.width(4.dp))
                    CompactChip(
                        label = stringResource(R.string.chart_time_scaled),
                        selected = state.chartXAxisScale == ChartXAxisScale.TIME_PROPORTIONAL,
                        onClick = onToggleXAxisScale,
                        secondaryStyle = true
                    )

                    if (state.normalWeightRange != null) {
                        CompactChip(
                            label = stringResource(R.string.chart_bmi_zone),
                            selected = state.showBmiZone,
                            onClick = onToggleBmiZone,
                            secondaryStyle = true
                        )
                    }
                }

                // Chart Canvas
                if (state.chartPoints.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.chart_empty_range),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    WeightLineChart(
                        points = state.chartPoints,
                        xAxisScale = state.chartXAxisScale,
                        targetWeightKg = state.activeProfile?.targetWeightKg,
                        normalRange = if (state.showBmiZone) state.normalWeightRange else null,
                        unit = unit,
                        locale = locale,
                        selectedIndex = selectedChartPointIndex,
                        onSelectIndex = { selectedChartPointIndex = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Point detail readout bar
                    val selectedPoint = selectedChartPointIndex?.let { state.chartPoints.getOrNull(it) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectedPoint != null) {
                            val label = WeightFormatting.formatPointDetailLabel(selectedPoint, locale)
                            val detailText = if (selectedPoint.bucket != null) {
                                "$label · ${stringResource(R.string.chart_avg_from, selectedPoint.count)}"
                            } else {
                                label
                            }
                            Text(
                                text = detailText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = WeightFormatting.formatWeight(selectedPoint.weightKg, unit, locale),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = customColors.accentPrimary
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.chart_tap_hint),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val countText = when {
                                state.chartMode == ChartMode.POINTS ->
                                    stringResource(R.string.chart_count_points, state.chartPoints.size)
                                state.averageBucket == AverageBucket.DAY ->
                                    stringResource(R.string.chart_count_days, state.chartPoints.size)
                                state.averageBucket == AverageBucket.WEEK ->
                                    stringResource(R.string.chart_count_weeks, state.chartPoints.size)
                                else ->
                                    stringResource(R.string.chart_count_months, state.chartPoints.size)
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Period stats strip
                state.periodStats?.let { stats ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatMiniTile(
                            label = stringResource(R.string.stat_period_avg),
                            value = WeightFormatting.formatWeight(stats.averageKg, unit, locale),
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniTile(
                            label = stringResource(R.string.stat_min_max),
                            value = "${WeightFormatting.formatWeightValue(stats.minKg, unit, locale)} / ${WeightFormatting.formatWeightValue(stats.maxKg, unit, locale)}",
                            modifier = Modifier.weight(1f)
                        )
                        val trendVal = stats.weeklyChangeKg?.let { wk ->
                            stringResource(
                                R.string.stat_per_week,
                                WeightFormatting.formatDeltaValueOnly(wk, unit, locale)
                            )
                        } ?: "–"
                        val trendColor = when {
                            stats.weeklyChangeKg == null -> MaterialTheme.colorScheme.onSurface
                            stats.weeklyChangeKg <= 0.0 -> customColors.trendDown
                            else -> customColors.trendUp
                        }
                        StatMiniTile(
                            label = stringResource(R.string.stat_weekly_trend),
                            value = trendVal,
                            valueColor = trendColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Primary Log Weight CTA
        Button(
            onClick = onOpenAddDialog,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.overview_log_weight_button),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun GoalForecastBanner(
    forecast: GoalForecast,
    unit: WeightUnit,
    locale: Locale
) {
    val customColors = LocalWeightBookColors.current
    val (icon, text, tint) = when (forecast) {
        GoalForecast.NoGoal -> return
        GoalForecast.Reached -> Triple(
            Icons.Rounded.CheckCircle,
            stringResource(R.string.overview_goal_reached),
            customColors.trendDown
        )
        is GoalForecast.Estimated -> Triple(
            Icons.Rounded.AutoGraph,
            stringResource(
                R.string.overview_forecast_eta,
                WeightFormatting.formatDate(forecast.estimatedDate, locale),
                WeightFormatting.formatDelta(forecast.weeklyRateKg, unit, locale)
            ),
            customColors.accentPrimary
        )
        is GoalForecast.MovingAway -> Triple(
            Icons.Rounded.AutoGraph,
            stringResource(
                R.string.overview_forecast_away,
                WeightFormatting.formatDelta(forecast.weeklyRateKg, unit, locale)
            ),
            customColors.trendUp
        )
        GoalForecast.Steady -> Triple(
            Icons.Rounded.AutoGraph,
            stringResource(R.string.overview_forecast_steady),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        GoalForecast.InsufficientData -> Triple(
            Icons.Rounded.AutoGraph,
            stringResource(R.string.overview_forecast_collecting),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = tint
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CompactChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    secondaryStyle: Boolean = false
) {
    val bg = when {
        selected && secondaryStyle -> MaterialTheme.colorScheme.secondaryContainer
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        selected && secondaryStyle -> MaterialTheme.colorScheme.onSecondaryContainer
        selected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun StatMiniTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WeightLineChart(
    points: List<ChartPoint>,
    xAxisScale: ChartXAxisScale,
    targetWeightKg: Double?,
    normalRange: NormalWeightRange?,
    unit: WeightUnit,
    locale: Locale,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val customColors = LocalWeightBookColors.current
    val lineColor = customColors.accentPrimary
    val targetColor = customColors.targetLine
    val bmiBandColor = customColors.bmiNormalBand
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    val targetTextPrefix = targetWeightKg?.let {
        stringResource(R.string.chart_target_line, WeightFormatting.formatWeightValue(it, unit, locale))
    }

    val pointFractions = remember(points, xAxisScale) {
        ChartXAxisBuilder.computePointFractions(points, xAxisScale)
    }
    val xTicks = remember(points, xAxisScale, locale) {
        ChartXAxisBuilder.buildTicks(points, xAxisScale, locale)
    }

    var cachedCoords by remember { mutableStateOf<List<Offset>>(emptyList()) }

    Canvas(
        modifier = modifier.pointerInput(points, xAxisScale) {
            detectTapGestures { offset ->
                if (cachedCoords.isNotEmpty()) {
                    var bestIdx = 0
                    var bestScore = Float.MAX_VALUE
                    cachedCoords.forEachIndexed { idx, pt ->
                        val dx = abs(offset.x - pt.x)
                        val dy = abs(offset.y - pt.y)
                        val score = dx + dy * 0.15f
                        if (score < bestScore) {
                            bestScore = score
                            bestIdx = idx
                        }
                    }
                    onSelectIndex(bestIdx)
                }
            }
        }
    ) {
        val padLeft = 44.dp.toPx()
        val padRight = 14.dp.toPx()
        val padTop = 14.dp.toPx()
        val padBottom = 24.dp.toPx()
        val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
        val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)

        val allVals = buildList {
            points.forEach { add(it.weightKg) }
            if (targetWeightKg != null) add(targetWeightKg)
        }
        val rawMin = allVals.minOrNull() ?: 60.0
        val rawMax = allVals.maxOrNull() ?: 80.0
        val margin = maxOf(0.4, (rawMax - rawMin) * 0.14)
        val minVal = rawMin - margin
        val maxVal = rawMax + margin
        val span = (maxVal - minVal).coerceAtLeast(0.8)

        fun yFor(kg: Double): Float =
            padTop + (((maxVal - kg) / span).toFloat() * plotH)

        fun xForFraction(fraction: Float): Float =
            padLeft + fraction.coerceIn(0f, 1f) * plotW

        // BMI normal weight shaded zone
        if (normalRange != null) {
            val yTop = yFor(normalRange.maxKg).coerceIn(padTop, padTop + plotH)
            val yBot = yFor(normalRange.minKg).coerceIn(padTop, padTop + plotH)
            if (yBot > yTop) {
                drawRect(
                    color = bmiBandColor,
                    topLeft = Offset(padLeft, yTop),
                    size = Size(plotW, yBot - yTop)
                )
            }
        }

        // Y-axis gridlines & labels (3 steps)
        val axisTextPaint = Paint().apply {
            isAntiAlias = true
            color = labelColor.toArgb()
            textSize = 10.dp.toPx()
            textAlign = Paint.Align.RIGHT
        }
        for (i in 0..2) {
            val v = minVal + (i / 2.0) * span
            val y = yFor(v)
            drawLine(
                color = gridColor,
                start = Offset(padLeft, y),
                end = Offset(padLeft + plotW, y),
                strokeWidth = 1.dp.toPx()
            )
            drawContext.canvas.nativeCanvas.drawText(
                WeightFormatting.formatWeightValue(v, unit, locale),
                padLeft - 6.dp.toPx(),
                y + 3.5.dp.toPx(),
                axisTextPaint
            )
        }

        // Adaptive X-axis subtle vertical guide lines & labels
        val xPaint = Paint().apply {
            isAntiAlias = true
            color = labelColor.toArgb()
            textSize = 10.dp.toPx()
            textAlign = Paint.Align.CENTER
        }
        xTicks.forEach { tick ->
            val rawX = xForFraction(tick.fraction)
            drawLine(
                color = gridColor.copy(alpha = 0.65f),
                start = Offset(rawX, padTop),
                end = Offset(rawX, padTop + plotH),
                strokeWidth = 0.8.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
            val clampedX = rawX.coerceIn(padLeft + 16.dp.toPx(), padLeft + plotW - 16.dp.toPx())
            drawContext.canvas.nativeCanvas.drawText(
                tick.label,
                clampedX,
                size.height - 4.dp.toPx(),
                xPaint
            )
        }

        // Target dashed line
        if (targetWeightKg != null && targetTextPrefix != null) {
            val yTarget = yFor(targetWeightKg).coerceIn(padTop, padTop + plotH)
            drawLine(
                color = targetColor,
                start = Offset(padLeft, yTarget),
                end = Offset(padLeft + plotW, yTarget),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
            val targetPaint = Paint().apply {
                isAntiAlias = true
                color = targetColor.toArgb()
                textSize = 10.dp.toPx()
                isFakeBoldText = true
                textAlign = Paint.Align.RIGHT
            }
            drawContext.canvas.nativeCanvas.drawText(
                targetTextPrefix,
                padLeft + plotW - 2.dp.toPx(),
                (yTarget - 4.dp.toPx()).coerceAtLeast(padTop + 10.dp.toPx()),
                targetPaint
            )
        }

        // Plot coordinates
        val coords = points.mapIndexed { idx, p ->
            val frac = pointFractions.getOrElse(idx) { 0.5f }
            Offset(xForFraction(frac), yFor(p.weightKg))
        }
        cachedCoords = coords

        if (coords.size > 1) {
            val linePath = Path().apply {
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }
            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, padTop + plotH)
                lineTo(coords.first().x, padTop + plotH)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.01f)),
                    startY = padTop,
                    endY = padTop + plotH
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(
                    width = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        // Draw vertical selection guide
        selectedIndex?.let { selIdx ->
            coords.getOrNull(selIdx)?.let { selPt ->
                drawLine(
                    color = lineColor.copy(alpha = 0.45f),
                    start = Offset(selPt.x, padTop),
                    end = Offset(selPt.x, padTop + plotH),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
            }
        }

        // Points (compact dots when dense or clustered)
        val showAllDots = coords.size <= 45
        val normalDotRadius = if (coords.size > 20) 2.3.dp.toPx() else 3.2.dp.toPx()
        val normalStroke = if (coords.size > 20) 1.6.dp.toPx() else 2.dp.toPx()
        coords.forEachIndexed { idx, pt ->
            val isSelected = idx == selectedIndex
            if (showAllDots || isSelected || idx == 0 || idx == coords.lastIndex) {
                val radius = if (isSelected) 5.5.dp.toPx() else normalDotRadius
                drawCircle(
                    color = if (isSelected) lineColor else surfaceColor,
                    radius = radius,
                    center = pt
                )
                drawCircle(
                    color = lineColor,
                    radius = radius,
                    center = pt,
                    style = Stroke(width = if (isSelected) 2.dp.toPx() else normalStroke)
                )
            }
        }
    }
}
