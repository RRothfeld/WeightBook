package de.weightbook.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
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
import java.util.Locale

private val CARD_BG = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF172023))
private val SURFACE_VAR_BG = ColorProvider(day = Color(0xFFE7F0F0), night = Color(0xFF202C30))
private val STEP_BTN_BG = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF29383D))
private val TEXT_PRIMARY = ColorProvider(day = Color(0xFF132124), night = Color(0xFFEAF3F5))
private val TEXT_MUTED = ColorProvider(day = Color(0xFF546B70), night = Color(0xFF93ABB1))
private val PRIMARY_BG = ColorProvider(day = Color(0xFF0F8B77), night = Color(0xFF2BB69E))
private val PRIMARY_FG = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF062520))
private val SAVED_BG = ColorProvider(day = Color(0xFF16875D), night = Color(0xFF4CD1A0))
private val DIRTY_ACCENT = ColorProvider(day = Color(0xFFC67D1B), night = Color(0xFFE2A24B))

class WeightBookWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(TINY_1X1_SIZE, COMPACT_WIDE_2X1_SIZE, WIDE_4X1_SIZE, SQUARE_2X2_SIZE)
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
            val recentlySaved = !isDirty && lastSavedMs > 0L && (System.currentTimeMillis() - lastSavedMs) < 5_000L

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
        val isWide4x1 = size.width >= 220.dp && size.height < 115.dp

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_PROFILE_ID, profileId)
        }

        val weightShort = WeightFormatting.formatWeightValue(draftWeightKg, unit, locale)
        val weightFull = WeightFormatting.formatWeight(draftWeightKg, unit, locale)
        val decimalSep = if (locale.language == "de" || locale.language == "fr") "," else "."

        val saveLabel = localizedContext.getString(
            if (recentlySaved) R.string.widget_saved else R.string.widget_save
        )
        val okLabel = localizedContext.getString(R.string.widget_ok)
        val saveBg = if (recentlySaved) SAVED_BG else PRIMARY_BG

        fun stepAction(delta: Double) = actionRunCallback<StepWeightWidgetAction>(
            actionParametersOf(
                PROFILE_ID_PARAM to profileId,
                STEP_DELTA_PARAM to delta
            )
        )

        val saveAction = actionRunCallback<SaveWeightWidgetAction>(
            actionParametersOf(PROFILE_ID_PARAM to profileId)
        )

        // 1x1 Layout (Variant B: Value + -0.1 / +0.1 + Save directly in 1x1)
        if (isTiny1x1) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(CARD_BG)
                    .cornerRadius(20.dp)
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = weightShort,
                    maxLines = 1,
                    style = TextStyle(
                        color = if (isDirty) DIRTY_ACCENT else TEXT_PRIMARY,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(actionStartActivity(openAppIntent))
                )
                Spacer(GlanceModifier.height(3.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(SURFACE_VAR_BG)
                            .cornerRadius(8.dp)
                            .clickable(stepAction(-0.1))
                            .padding(vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "−${decimalSep}1",
                            maxLines = 1,
                            style = TextStyle(
                                color = TEXT_PRIMARY,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Spacer(GlanceModifier.width(3.dp))
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(SURFACE_VAR_BG)
                            .cornerRadius(8.dp)
                            .clickable(stepAction(0.1))
                            .padding(vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+${decimalSep}1",
                            maxLines = 1,
                            style = TextStyle(
                                color = TEXT_PRIMARY,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
                Spacer(GlanceModifier.height(3.dp))
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(saveBg)
                        .cornerRadius(10.dp)
                        .clickable(saveAction)
                        .padding(vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_check_save),
                        contentDescription = saveLabel,
                        colorFilter = ColorFilter.tint(PRIMARY_FG),
                        modifier = GlanceModifier.size(12.dp)
                    )
                    Spacer(GlanceModifier.width(2.dp))
                    Text(
                        text = okLabel,
                        maxLines = 1,
                        style = TextStyle(
                            color = PRIMARY_FG,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
            return
        }

        // 2x1 Compact Wide Layout
        if (isCompactWide2x1) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(CARD_BG)
                    .cornerRadius(22.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepPillButton(
                    label = "−${decimalSep}1",
                    onClick = stepAction(-0.1),
                    modifier = GlanceModifier.width(34.dp).height(34.dp)
                )
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(openAppIntent))
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = weightFull,
                        maxLines = 1,
                        style = TextStyle(
                            color = if (isDirty) DIRTY_ACCENT else TEXT_PRIMARY,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                StepPillButton(
                    label = "+${decimalSep}1",
                    onClick = stepAction(0.1),
                    modifier = GlanceModifier.width(34.dp).height(34.dp)
                )
                Spacer(GlanceModifier.width(5.dp))
                Box(
                    modifier = GlanceModifier
                        .size(34.dp)
                        .background(saveBg)
                        .cornerRadius(12.dp)
                        .clickable(saveAction),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_check_save),
                        contentDescription = saveLabel,
                        colorFilter = ColorFilter.tint(PRIMARY_FG),
                        modifier = GlanceModifier.size(18.dp)
                    )
                }
            }
            return
        }

        // 3x1 / 4x1 Wide Single-Row Layout (-1, -0.1, Weight, +0.1, +1, Save)
        if (isWide4x1) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(CARD_BG)
                    .cornerRadius(22.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepPillButton(
                    label = "−1",
                    onClick = stepAction(-1.0),
                    modifier = GlanceModifier.width(34.dp).height(36.dp)
                )
                Spacer(GlanceModifier.width(4.dp))
                StepPillButton(
                    label = "−0${decimalSep}1",
                    onClick = stepAction(-0.1),
                    modifier = GlanceModifier.width(40.dp).height(36.dp)
                )
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(openAppIntent))
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = weightShort,
                        maxLines = 1,
                        style = TextStyle(
                            color = if (isDirty) DIRTY_ACCENT else TEXT_PRIMARY,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "${unit.symbol} · $profileName",
                        maxLines = 1,
                        style = TextStyle(
                            color = TEXT_MUTED,
                            fontSize = 10.sp
                        )
                    )
                }
                StepPillButton(
                    label = "+0${decimalSep}1",
                    onClick = stepAction(0.1),
                    modifier = GlanceModifier.width(40.dp).height(36.dp)
                )
                Spacer(GlanceModifier.width(4.dp))
                StepPillButton(
                    label = "+1",
                    onClick = stepAction(1.0),
                    modifier = GlanceModifier.width(34.dp).height(36.dp)
                )
                Spacer(GlanceModifier.width(6.dp))
                Box(
                    modifier = GlanceModifier
                        .size(36.dp)
                        .background(saveBg)
                        .cornerRadius(12.dp)
                        .clickable(saveAction),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_check_save),
                        contentDescription = saveLabel,
                        colorFilter = ColorFilter.tint(PRIMARY_FG),
                        modifier = GlanceModifier.size(18.dp)
                    )
                }
            }
            return
        }

        // 2x2+ Square / Large Layout (Profile, Big Weight, [ -1 | +1 ] [ -0.1 | +0.1 ], Save button)
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(CARD_BG)
                .cornerRadius(22.dp)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionStartActivity(openAppIntent)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = profileName,
                    maxLines = 1,
                    style = TextStyle(
                        color = TEXT_MUTED,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                if (isDirty) {
                    Box(
                        modifier = GlanceModifier
                            .size(8.dp)
                            .background(DIRTY_ACCENT)
                            .cornerRadius(4.dp)
                    ) {}
                }
            }

            Spacer(GlanceModifier.height(4.dp))

            Text(
                text = weightFull,
                maxLines = 1,
                style = TextStyle(
                    color = if (isDirty) DIRTY_ACCENT else TEXT_PRIMARY,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier.clickable(actionStartActivity(openAppIntent))
            )

            Spacer(GlanceModifier.height(8.dp))

            // Side-by-side ±1 and ±0.1 groups
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(SURFACE_VAR_BG)
                        .cornerRadius(12.dp)
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(STEP_BTN_BG)
                            .cornerRadius(9.dp)
                            .clickable(stepAction(-1.0))
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "−1",
                            maxLines = 1,
                            style = TextStyle(color = TEXT_PRIMARY, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(GlanceModifier.width(3.dp))
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(STEP_BTN_BG)
                            .cornerRadius(9.dp)
                            .clickable(stepAction(1.0))
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+1",
                            maxLines = 1,
                            style = TextStyle(color = TEXT_PRIMARY, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(GlanceModifier.width(6.dp))

                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(SURFACE_VAR_BG)
                        .cornerRadius(12.dp)
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(STEP_BTN_BG)
                            .cornerRadius(9.dp)
                            .clickable(stepAction(-0.1))
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "−${decimalSep}1",
                            maxLines = 1,
                            style = TextStyle(color = TEXT_PRIMARY, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(GlanceModifier.width(3.dp))
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(STEP_BTN_BG)
                            .cornerRadius(9.dp)
                            .clickable(stepAction(0.1))
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+${decimalSep}1",
                            maxLines = 1,
                            style = TextStyle(color = TEXT_PRIMARY, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            Spacer(GlanceModifier.height(8.dp))

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(saveBg)
                    .cornerRadius(14.dp)
                    .clickable(saveAction)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_check_save),
                    contentDescription = saveLabel,
                    colorFilter = ColorFilter.tint(PRIMARY_FG),
                    modifier = GlanceModifier.size(16.dp)
                )
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    text = saveLabel,
                    maxLines = 1,
                    style = TextStyle(
                        color = PRIMARY_FG,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }

    @Composable
    private fun StepPillButton(
        label: String,
        onClick: androidx.glance.action.Action,
        modifier: GlanceModifier = GlanceModifier
    ) {
        Box(
            modifier = modifier
                .background(SURFACE_VAR_BG)
                .cornerRadius(12.dp)
                .clickable(onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                maxLines = 1,
                style = TextStyle(
                    color = TEXT_PRIMARY,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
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
        private val WIDE_4X1_SIZE = DpSize(220.dp, 50.dp)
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
