package de.weightbook.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import de.weightbook.app.MainActivity
import de.weightbook.app.R
import de.weightbook.app.WeightBookApp
import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.data.prefs.LocaleHelper
import de.weightbook.app.data.prefs.WeightUnit
import de.weightbook.app.domain.model.WeightUnitConverter
import de.weightbook.app.ui.WeightFormatting
import kotlinx.coroutines.delay
import java.util.Locale

private val SEAM_BG = ColorProvider(day = Color(0xFFCFDFDF), night = Color(0xFF0B1012))
private val CARD_BG = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF172023))
private val TILE_BG = ColorProvider(day = Color(0xFFE7F0F0), night = Color(0xFF223035))
private val TILE_ALT_BG = ColorProvider(day = Color(0xFFDAE8E8), night = Color(0xFF28383E))
private val TEXT_PRIMARY = ColorProvider(day = Color(0xFF132124), night = Color(0xFFEAF3F5))
private val TEXT_MUTED = ColorProvider(day = Color(0xFF546B70), night = Color(0xFF93ABB1))
private val CHECK_IDLE_TINT = ColorProvider(day = Color(0xFF7B9398), night = Color(0xFF6E888E))
private val PRIMARY_BG = ColorProvider(day = Color(0xFF0F8B77), night = Color(0xFF2BB69E))
private val PRIMARY_FG = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF062520))
private val SAVED_BG = ColorProvider(day = Color(0xFF16875D), night = Color(0xFF4CD1A0))
private val SAVED_FG = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF042117))

private val SEAM_SIZE = 2.dp

class WeightBookWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(TINY_1X1_SIZE, COMPACT_WIDE_2X1_SIZE, WIDE_3X1_SIZE, WIDE_4X1_SIZE, SQUARE_2X2_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as WeightBookApp
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)

        val initialSettings = app.settingsRepository.getSettings()
        val configuredProfileId = app.settingsRepository.getWidgetProfileId(appWidgetId)
        val initialProfile = configuredProfileId?.let { app.weightRepository.getProfileById(it) }
            ?: app.weightRepository.ensureDefaultProfileIfEmpty()
        val initialEntries = app.database.dao().getEntriesForProfile(initialProfile.id)

        provideContent {
            val prefs = currentState<Preferences>()
            val refreshTick = prefs[LAST_UPDATED_KEY] ?: 0L
            val settings by app.settingsRepository.settingsFlow.collectAsState(initial = initialSettings)
            val profiles by app.weightRepository.profilesFlow.collectAsState(initial = listOf(initialProfile))

            val targetProfileId = remember(refreshTick) {
                app.settingsRepository.getWidgetProfileId(appWidgetId)
            } ?: initialProfile.id
            val profile = profiles.find { it.id == targetProfileId } ?: profiles.firstOrNull() ?: initialProfile

            val entriesFlow = remember(profile.id) {
                app.weightRepository.observeEntriesForProfile(profile.id)
            }
            val entries by entriesFlow.collectAsState(
                initial = if (profile.id == initialProfile.id) initialEntries else emptyList()
            )

            val latestWeightKg = entries.lastOrNull()?.weightKg ?: DEFAULT_FALLBACK_WEIGHT_KG
            val isDirty = prefs[DRAFT_IS_DIRTY_KEY] ?: false
            val draftWeightKg = if (isDirty) {
                prefs[DRAFT_WEIGHT_KG_KEY] ?: latestWeightKg
            } else {
                latestWeightKg
            }
            val lastSavedMs = prefs[LAST_SAVED_MS_KEY] ?: 0L
            val recentlySaved = !isDirty && lastSavedMs > 0L && (System.currentTimeMillis() - lastSavedMs) < 4_000L

            val locale = remember(settings.appLanguage) {
                LocaleHelper.resolveLocale(settings.appLanguage)
            }
            val localizedContext = remember(settings.appLanguage) {
                LocaleHelper.localizedContext(context, settings.appLanguage)
            }

            WidgetBody(
                context = context,
                localizedContext = localizedContext,
                profileId = profile.id,
                profileName = profile.name,
                draftWeightKg = draftWeightKg,
                unit = settings.weightUnit,
                locale = locale,
                isDirty = isDirty,
                recentlySaved = recentlySaved
            )
        }
    }

    @Composable
    private fun WidgetBody(
        context: Context,
        localizedContext: Context,
        profileId: Long,
        profileName: String,
        draftWeightKg: Double,
        unit: WeightUnit,
        locale: Locale,
        isDirty: Boolean,
        recentlySaved: Boolean
    ) {
        val size = LocalSize.current
        val isTiny1x1 = size.width < 115.dp && size.height < 115.dp
        val isCompactWide2x1 = size.width >= 115.dp && size.width < 220.dp && size.height < 115.dp
        val isWideSingleRow = size.width >= 220.dp && size.height < 115.dp

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_PROFILE_ID, profileId)
        }

        val weightShort = WeightFormatting.formatWeightValue(draftWeightKg, unit, locale)
        val weightFull = WeightFormatting.formatWeight(draftWeightKg, unit, locale)
        val decimalSep = if (locale.language == "de" || locale.language == "fr") "," else "."

        val saveContentDesc = localizedContext.getString(
            if (recentlySaved) R.string.widget_saved else R.string.widget_save
        )

        // 3-state visual feedback for the unified Value=Save tile:
        // Idle (synced) -> Dirty (bright teal) -> Saved (vivid green flash)
        val valueTileBg = when {
            recentlySaved -> SAVED_BG
            isDirty -> PRIMARY_BG
            else -> CARD_BG
        }
        val valueTileFg = when {
            recentlySaved -> SAVED_FG
            isDirty -> PRIMARY_FG
            else -> TEXT_PRIMARY
        }
        val valueTileSubFg = when {
            recentlySaved -> SAVED_FG
            isDirty -> PRIMARY_FG
            else -> TEXT_MUTED
        }
        val valueCheckTint = when {
            recentlySaved -> SAVED_FG
            isDirty -> PRIMARY_FG
            else -> CHECK_IDLE_TINT
        }

        fun stepAction(delta: Double) = actionRunCallback<StepWeightWidgetAction>(
            actionParametersOf(
                PROFILE_ID_PARAM to profileId,
                STEP_DELTA_PARAM to delta
            )
        )

        val saveAction = actionRunCallback<SaveWeightWidgetAction>(
            actionParametersOf(PROFILE_ID_PARAM to profileId)
        )

        // 1x1 Edge-to-Edge: Top half = Value + Save, Bottom half = 50/50 - / + (±0.1)
        if (isTiny1x1) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(SEAM_BG)
                    .cornerRadius(20.dp)
            ) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(valueTileBg)
                        .clickable(saveAction),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = weightShort,
                        maxLines = 1,
                        style = TextStyle(
                            color = valueTileFg,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    )
                    Spacer(GlanceModifier.width(3.dp))
                    Image(
                        provider = ImageProvider(R.drawable.ic_check_save),
                        contentDescription = saveContentDesc,
                        colorFilter = ColorFilter.tint(valueCheckTint),
                        modifier = GlanceModifier.size(13.dp)
                    )
                }

                Spacer(GlanceModifier.height(SEAM_SIZE))

                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                ) {
                    FullBleedTile(
                        label = "−",
                        fontSize = 20.sp,
                        bg = TILE_BG,
                        onClick = stepAction(-0.1),
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                    )
                    Spacer(GlanceModifier.width(SEAM_SIZE))
                    FullBleedTile(
                        label = "+",
                        fontSize = 20.sp,
                        bg = TILE_BG,
                        onClick = stepAction(0.1),
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                    )
                }
            }
            return
        }

        // 2x1 Edge-to-Edge: Top half = Full-width Value + Save, Bottom half = -1 | -,1 | +,1 | +1
        if (isCompactWide2x1) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(SEAM_BG)
                    .cornerRadius(22.dp)
            ) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(valueTileBg)
                        .clickable(saveAction),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = weightFull,
                        maxLines = 1,
                        style = TextStyle(
                            color = valueTileFg,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(GlanceModifier.width(5.dp))
                    Image(
                        provider = ImageProvider(R.drawable.ic_check_save),
                        contentDescription = saveContentDesc,
                        colorFilter = ColorFilter.tint(valueCheckTint),
                        modifier = GlanceModifier.size(15.dp)
                    )
                }

                Spacer(GlanceModifier.height(SEAM_SIZE))

                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                ) {
                    FullBleedTile(
                        label = "−1",
                        fontSize = 12.5.sp,
                        bg = TILE_ALT_BG,
                        onClick = stepAction(-1.0),
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                    )
                    Spacer(GlanceModifier.width(SEAM_SIZE))
                    FullBleedTile(
                        label = "−${decimalSep}1",
                        fontSize = 12.sp,
                        bg = TILE_BG,
                        onClick = stepAction(-0.1),
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                    )
                    Spacer(GlanceModifier.width(SEAM_SIZE))
                    FullBleedTile(
                        label = "+${decimalSep}1",
                        fontSize = 12.sp,
                        bg = TILE_BG,
                        onClick = stepAction(0.1),
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                    )
                    Spacer(GlanceModifier.width(SEAM_SIZE))
                    FullBleedTile(
                        label = "+1",
                        fontSize = 12.5.sp,
                        bg = TILE_ALT_BG,
                        onClick = stepAction(1.0),
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                    )
                }
            }
            return
        }

        // 3x1 / 4x1 Edge-to-Edge: Symmetric 5-column full-height bar (-1 | -,1 | Value ✓ | +,1 | +1)
        if (isWideSingleRow) {
            val isExtraWide = size.width >= 270.dp
            val outerTileWidth: Dp = if (isExtraWide) 46.dp else 38.dp
            val innerTileWidth: Dp = if (isExtraWide) 48.dp else 40.dp
            val stepFont: TextUnit = if (isExtraWide) 14.sp else 12.sp

            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(SEAM_BG)
                    .cornerRadius(22.dp)
            ) {
                FullBleedTile(
                    label = "−1",
                    fontSize = stepFont,
                    bg = TILE_ALT_BG,
                    onClick = stepAction(-1.0),
                    modifier = GlanceModifier.width(outerTileWidth).fillMaxHeight()
                )
                Spacer(GlanceModifier.width(SEAM_SIZE))
                FullBleedTile(
                    label = "−${decimalSep}1",
                    fontSize = stepFont,
                    bg = TILE_BG,
                    onClick = stepAction(-0.1),
                    modifier = GlanceModifier.width(innerTileWidth).fillMaxHeight()
                )
                Spacer(GlanceModifier.width(SEAM_SIZE))

                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .background(valueTileBg)
                        .clickable(saveAction)
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = weightShort,
                            maxLines = 1,
                            style = TextStyle(
                                color = valueTileFg,
                                fontSize = if (isExtraWide) 18.sp else 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(GlanceModifier.width(3.dp))
                        Image(
                            provider = ImageProvider(R.drawable.ic_check_save),
                            contentDescription = saveContentDesc,
                            colorFilter = ColorFilter.tint(valueCheckTint),
                            modifier = GlanceModifier.size(if (isExtraWide) 15.dp else 13.dp)
                        )
                    }
                    Text(
                        text = "${unit.symbol} · $profileName",
                        maxLines = 1,
                        style = TextStyle(
                            color = valueTileSubFg,
                            fontSize = 10.sp
                        )
                    )
                }

                Spacer(GlanceModifier.width(SEAM_SIZE))
                FullBleedTile(
                    label = "+${decimalSep}1",
                    fontSize = stepFont,
                    bg = TILE_BG,
                    onClick = stepAction(0.1),
                    modifier = GlanceModifier.width(innerTileWidth).fillMaxHeight()
                )
                Spacer(GlanceModifier.width(SEAM_SIZE))
                FullBleedTile(
                    label = "+1",
                    fontSize = stepFont,
                    bg = TILE_ALT_BG,
                    onClick = stepAction(1.0),
                    modifier = GlanceModifier.width(outerTileWidth).fillMaxHeight()
                )
            }
            return
        }

        // 2x2+ Edge-to-Edge: Slim profile bar (opens App) -> Value = Save -> Huge 2x2 step grid (Left Minus, Right Plus)
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(SEAM_BG)
                .cornerRadius(24.dp)
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(CARD_BG)
                    .clickable(actionStartActivity(openAppIntent))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = profileName,
                    maxLines = 1,
                    style = TextStyle(
                        color = TEXT_MUTED,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                Image(
                    provider = ImageProvider(R.drawable.ic_open_in_app),
                    contentDescription = profileName,
                    colorFilter = ColorFilter.tint(TEXT_MUTED),
                    modifier = GlanceModifier.size(13.dp)
                )
            }

            Spacer(GlanceModifier.height(SEAM_SIZE))

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .background(valueTileBg)
                    .clickable(saveAction),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = weightFull,
                    maxLines = 1,
                    style = TextStyle(
                        color = valueTileFg,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(GlanceModifier.width(6.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_check_save),
                    contentDescription = saveContentDesc,
                    colorFilter = ColorFilter.tint(valueCheckTint),
                    modifier = GlanceModifier.size(18.dp)
                )
            }

            Spacer(GlanceModifier.height(SEAM_SIZE))

            // Row 1: -1 | +1
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            ) {
                FullBleedTile(
                    label = "−1",
                    fontSize = 15.sp,
                    bg = TILE_ALT_BG,
                    onClick = stepAction(-1.0),
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                )
                Spacer(GlanceModifier.width(SEAM_SIZE))
                FullBleedTile(
                    label = "+1",
                    fontSize = 15.sp,
                    bg = TILE_ALT_BG,
                    onClick = stepAction(1.0),
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                )
            }

            Spacer(GlanceModifier.height(SEAM_SIZE))

            // Row 2: -0,1 | +0,1
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            ) {
                FullBleedTile(
                    label = "−0${decimalSep}1",
                    fontSize = 15.sp,
                    bg = TILE_BG,
                    onClick = stepAction(-0.1),
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                )
                Spacer(GlanceModifier.width(SEAM_SIZE))
                FullBleedTile(
                    label = "+0${decimalSep}1",
                    fontSize = 15.sp,
                    bg = TILE_BG,
                    onClick = stepAction(0.1),
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                )
            }
        }
    }

    @Composable
    private fun FullBleedTile(
        label: String,
        fontSize: TextUnit,
        bg: androidx.glance.unit.ColorProvider,
        onClick: Action,
        modifier: GlanceModifier = GlanceModifier
    ) {
        Box(
            modifier = modifier
                .background(bg)
                .clickable(onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                maxLines = 1,
                style = TextStyle(
                    color = TEXT_PRIMARY,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
        }
    }

    companion object {
        const val DEFAULT_FALLBACK_WEIGHT_KG = 75.0
        val PROFILE_ID_PARAM = ActionParameters.Key<Long>("profile_id")
        val STEP_DELTA_PARAM = ActionParameters.Key<Double>("step_delta")

        internal val DRAFT_WEIGHT_KG_KEY = doublePreferencesKey("draft_weight_kg")
        internal val DRAFT_IS_DIRTY_KEY = booleanPreferencesKey("draft_is_dirty")
        internal val LAST_SAVED_MS_KEY = longPreferencesKey("last_saved_ms")
        internal val LAST_UPDATED_KEY = longPreferencesKey("last_updated_ms")

        private val TINY_1X1_SIZE = DpSize(50.dp, 50.dp)
        private val COMPACT_WIDE_2X1_SIZE = DpSize(120.dp, 50.dp)
        private val WIDE_3X1_SIZE = DpSize(220.dp, 50.dp)
        private val WIDE_4X1_SIZE = DpSize(270.dp, 50.dp)
        private val SQUARE_2X2_SIZE = DpSize(120.dp, 120.dp)

        suspend fun refreshAll(
            context: Context,
            resetDraftForProfileId: Long? = null,
            resetAllDrafts: Boolean = false
        ) {
            val app = context.applicationContext as WeightBookApp
            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(WeightBookWidget::class.java)
            val now = System.currentTimeMillis()
            val widget = WeightBookWidget()

            glanceIds.forEach { glanceId ->
                runCatching {
                    val appWidgetId = manager.getAppWidgetId(glanceId)
                    val boundProfileId = app.settingsRepository.getWidgetProfileId(appWidgetId)
                    val shouldResetDraft = resetAllDrafts ||
                        (resetDraftForProfileId != null && (boundProfileId == null || boundProfileId == resetDraftForProfileId))

                    updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                        prefs.toMutablePreferences().apply {
                            if (shouldResetDraft) {
                                remove(DRAFT_WEIGHT_KG_KEY)
                                this[DRAFT_IS_DIRTY_KEY] = false
                            }
                            this[LAST_UPDATED_KEY] = now
                        }
                    }
                    widget.update(context, glanceId)
                }
            }
        }
    }
}

class StepWeightWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as WeightBookApp
        val deltaInUnit = parameters[WeightBookWidget.STEP_DELTA_PARAM] ?: return
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val profileId = parameters[WeightBookWidget.PROFILE_ID_PARAM]
            ?: app.settingsRepository.getWidgetProfileId(appWidgetId)
            ?: app.weightRepository.ensureDefaultProfileIfEmpty().id

        val settings = app.settingsRepository.getSettings()
        val latestKg = app.weightRepository.getLatestEntryForProfile(profileId)?.weightKg
            ?: WeightBookWidget.DEFAULT_FALLBACK_WEIGHT_KG

        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            val currentKg = if (prefs[WeightBookWidget.DRAFT_IS_DIRTY_KEY] == true) {
                prefs[WeightBookWidget.DRAFT_WEIGHT_KG_KEY] ?: latestKg
            } else {
                latestKg
            }
            val nextKg = WeightUnitConverter.stepInUnit(currentKg, deltaInUnit, settings.weightUnit)
            prefs.toMutablePreferences().apply {
                this[WeightBookWidget.DRAFT_WEIGHT_KG_KEY] = nextKg
                this[WeightBookWidget.DRAFT_IS_DIRTY_KEY] = true
                this[WeightBookWidget.LAST_SAVED_MS_KEY] = 0L
                this[WeightBookWidget.LAST_UPDATED_KEY] = System.currentTimeMillis()
            }
        }
        WeightBookWidget().update(context, glanceId)
    }
}

class SaveWeightWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as WeightBookApp
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val profileId = parameters[WeightBookWidget.PROFILE_ID_PARAM]
            ?: app.settingsRepository.getWidgetProfileId(appWidgetId)
            ?: app.weightRepository.ensureDefaultProfileIfEmpty().id

        val latestKg = app.weightRepository.getLatestEntryForProfile(profileId)?.weightKg
            ?: WeightBookWidget.DEFAULT_FALLBACK_WEIGHT_KG

        var weightToSaveKg = latestKg
        val now = System.currentTimeMillis()

        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            weightToSaveKg = if (prefs[WeightBookWidget.DRAFT_IS_DIRTY_KEY] == true) {
                prefs[WeightBookWidget.DRAFT_WEIGHT_KG_KEY] ?: latestKg
            } else {
                latestKg
            }
            prefs.toMutablePreferences().apply {
                remove(WeightBookWidget.DRAFT_WEIGHT_KG_KEY)
                this[WeightBookWidget.DRAFT_IS_DIRTY_KEY] = false
                this[WeightBookWidget.LAST_SAVED_MS_KEY] = now
                this[WeightBookWidget.LAST_UPDATED_KEY] = now
            }
        }

        app.database.dao().insertEntry(
            WeightEntryEntity(
                profileId = profileId,
                timestampEpochMs = now,
                weightKg = WeightUnitConverter.roundToHundredth(weightToSaveKg)
            )
        )

        WeightBookWidget.refreshAll(context, resetDraftForProfileId = profileId)

        // Briefly keep the green "Saved" flash visible (~2.2s), then settle back to calm idle state
        delay(2_200L)
        runCatching {
            var shouldSettle = false
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                if (prefs[WeightBookWidget.LAST_SAVED_MS_KEY] == now) {
                    shouldSettle = true
                    prefs.toMutablePreferences().apply {
                        this[WeightBookWidget.LAST_SAVED_MS_KEY] = 0L
                        this[WeightBookWidget.LAST_UPDATED_KEY] = System.currentTimeMillis()
                    }
                } else {
                    prefs
                }
            }
            if (shouldSettle) {
                WeightBookWidget().update(context, glanceId)
            }
        }
    }
}

class WeightBookWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeightBookWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val app = context.applicationContext as WeightBookApp
        appWidgetIds.forEach { appWidgetId ->
            app.settingsRepository.removeWidgetProfileId(appWidgetId)
        }
    }
}
