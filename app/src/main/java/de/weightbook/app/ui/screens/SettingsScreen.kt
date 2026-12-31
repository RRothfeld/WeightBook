package de.weightbook.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.weightbook.app.R
import de.weightbook.app.data.db.ProfileEntity
import de.weightbook.app.data.prefs.AppLanguage
import de.weightbook.app.data.prefs.ThemeMode
import de.weightbook.app.data.prefs.WeightUnit
import de.weightbook.app.domain.analytics.BmiCalculator
import de.weightbook.app.domain.model.WeightUnitConverter
import de.weightbook.app.ui.WeightBookUiState
import de.weightbook.app.ui.WeightFormatting
import de.weightbook.app.ui.theme.LocalWeightBookColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: WeightBookUiState,
    locale: Locale,
    onSelectProfile: (Long) -> Unit,
    onAddProfile: (name: String, heightCm: Double?, targetWeightKg: Double?, showBmi: Boolean) -> Unit,
    onUpdateProfile: (ProfileEntity) -> Unit,
    onDeleteProfile: (ProfileEntity) -> Unit,
    onSelectUnit: (WeightUnit) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onChangeReminderTime: (Int, Int) -> Unit,
    onToggleReminderSkipLogged: (Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val customColors = LocalWeightBookColors.current
    val settings = state.settings
    val unit = settings.weightUnit

    var showAddProfileDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ProfileEntity?>(null) }
    var deletingProfile by remember { mutableStateOf<ProfileEntity?>(null) }
    var showReminderTimePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // Profiles Card
        SettingsCard(title = stringResource(R.string.settings_section_profiles)) {
            state.profiles.forEachIndexed { idx, profile ->
                val isSelected = profile.id == state.activeProfile?.id
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectProfile(profile.id) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = if (isSelected) customColors.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) customColors.accentPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            val metaParts = buildList {
                                profile.heightCm?.let { add("${it.toInt()} cm") }
                                profile.targetWeightKg?.let {
                                    add(
                                        stringResource(
                                            R.string.overview_goal_label,
                                            WeightFormatting.formatWeight(it, unit, locale)
                                        )
                                    )
                                }
                            }
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { editingProfile = profile }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.settings_edit_profile),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (state.profiles.size > 1) {
                            IconButton(onClick = { deletingProfile = profile }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.dialog_delete),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // Show live normal BMI range for active profile if height is configured
            state.normalWeightRange?.let { range ->
                Text(
                    text = stringResource(
                        R.string.settings_profile_normal_range,
                        WeightFormatting.formatWeight(range.minKg, unit, locale),
                        WeightFormatting.formatWeight(range.maxKg, unit, locale)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.accentPrimary
                )
            }

            OutlinedButton(
                onClick = { showAddProfileDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.settings_add_profile))
            }
        }

        // Units Card
        SettingsCard(title = stringResource(R.string.settings_section_units)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OptionPill(
                    label = stringResource(R.string.settings_unit_kg),
                    selected = unit == WeightUnit.KG,
                    onClick = { onSelectUnit(WeightUnit.KG) },
                    modifier = Modifier.weight(1f)
                )
                OptionPill(
                    label = stringResource(R.string.settings_unit_lb),
                    selected = unit == WeightUnit.LB,
                    onClick = { onSelectUnit(WeightUnit.LB) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Daily Weigh-In Reminder Card
        SettingsCard(title = stringResource(R.string.settings_section_reminder)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.settings_reminder_enable),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = settings.reminderEnabled,
                    onCheckedChange = onToggleReminder
                )
            }

            if (settings.reminderEnabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showReminderTimePicker = true }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = customColors.accentPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_reminder_time),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        text = WeightFormatting.formatClockTime(settings.reminderHour, settings.reminderMinute),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = customColors.accentPrimary
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.settings_reminder_skip_logged),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = stringResource(R.string.settings_reminder_skip_logged_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.reminderSkipIfLoggedToday,
                        onCheckedChange = onToggleReminderSkipLogged
                    )
                }
            }
        }

        // CSV Export / Import Card
        SettingsCard(title = stringResource(R.string.settings_section_backup)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_csv_export))
                }
                OutlinedButton(
                    onClick = onImportCsv,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_csv_import))
                }
            }
            Text(
                text = stringResource(R.string.settings_csv_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Appearance & Language Card
        SettingsCard(title = stringResource(R.string.settings_section_appearance)) {
            Text(
                text = stringResource(R.string.settings_theme_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OptionPill(
                    label = stringResource(R.string.settings_theme_system),
                    selected = settings.themeMode == ThemeMode.SYSTEM,
                    onClick = { onSelectTheme(ThemeMode.SYSTEM) },
                    modifier = Modifier.weight(1f)
                )
                OptionPill(
                    label = stringResource(R.string.settings_theme_dark),
                    selected = settings.themeMode == ThemeMode.DARK,
                    onClick = { onSelectTheme(ThemeMode.DARK) },
                    modifier = Modifier.weight(1f)
                )
                OptionPill(
                    label = stringResource(R.string.settings_theme_light),
                    selected = settings.themeMode == ThemeMode.LIGHT,
                    onClick = { onSelectTheme(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.settings_language_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OptionPill(
                    label = stringResource(R.string.settings_language_system),
                    selected = settings.appLanguage == AppLanguage.SYSTEM,
                    onClick = { onSelectLanguage(AppLanguage.SYSTEM) },
                    modifier = Modifier.weight(1f)
                )
                OptionPill(
                    label = stringResource(R.string.settings_language_en),
                    selected = settings.appLanguage == AppLanguage.EN,
                    onClick = { onSelectLanguage(AppLanguage.EN) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OptionPill(
                    label = stringResource(R.string.settings_language_de),
                    selected = settings.appLanguage == AppLanguage.DE,
                    onClick = { onSelectLanguage(AppLanguage.DE) },
                    modifier = Modifier.weight(1f)
                )
                OptionPill(
                    label = stringResource(R.string.settings_language_fr),
                    selected = settings.appLanguage == AppLanguage.FR,
                    onClick = { onSelectLanguage(AppLanguage.FR) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Privacy Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = customColors.accentPrimary
            )
            Text(
                text = stringResource(R.string.settings_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(6.dp))
    }

    if (showAddProfileDialog) {
        ProfileEditorDialog(
            initialProfile = null,
            unit = unit,
            locale = locale,
            onDismiss = { showAddProfileDialog = false },
            onSave = { name, heightCm, targetKg, showBmi ->
                onAddProfile(name, heightCm, targetKg, showBmi)
                showAddProfileDialog = false
            }
        )
    }

    editingProfile?.let { profile ->
        ProfileEditorDialog(
            initialProfile = profile,
            unit = unit,
            locale = locale,
            onDismiss = { editingProfile = null },
            onSave = { name, heightCm, targetKg, showBmi ->
                onUpdateProfile(
                    profile.copy(
                        name = name,
                        heightCm = heightCm,
                        targetWeightKg = targetKg,
                        showBmi = showBmi
                    )
                )
                editingProfile = null
            }
        )
    }

    deletingProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = { deletingProfile = null },
            title = { Text(stringResource(R.string.dialog_delete)) },
            text = { Text(stringResource(R.string.settings_profile_delete_confirm, profile.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProfile(profile)
                        deletingProfile = null
                    }
                ) {
                    Text(stringResource(R.string.dialog_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProfile = null }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }

    if (showReminderTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = settings.reminderHour,
            initialMinute = settings.reminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            title = { Text(stringResource(R.string.settings_reminder_time)) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onChangeReminderTime(timeState.hour, timeState.minute)
                        showReminderTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.dialog_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val customColors = LocalWeightBookColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = customColors.accentPrimary
            )
            content()
        }
    }
}

@Composable
private fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun ProfileEditorDialog(
    initialProfile: ProfileEntity?,
    unit: WeightUnit,
    locale: Locale,
    onDismiss: () -> Unit,
    onSave: (name: String, heightCm: Double?, targetWeightKg: Double?, showBmi: Boolean) -> Unit
) {
    var name by remember(initialProfile) { mutableStateOf(initialProfile?.name.orEmpty()) }
    var heightText by remember(initialProfile) {
        mutableStateOf(initialProfile?.heightCm?.toInt()?.toString().orEmpty())
    }
    var targetText by remember(initialProfile, unit) {
        mutableStateOf(
            initialProfile?.targetWeightKg?.let {
                WeightFormatting.formatWeightValue(it, unit, locale)
            }.orEmpty()
        )
    }
    var isChildProfile by remember(initialProfile) {
        mutableStateOf(!(initialProfile?.showBmi ?: true))
    }

    val parsedHeight = heightText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 30.0..280.0 }
    val previewNormal = if (!isChildProfile) BmiCalculator.normalWeightRangeKg(parsedHeight) else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initialProfile == null) R.string.settings_add_profile
                    else R.string.settings_edit_profile
                ),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.settings_profile_name)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = stringResource(R.string.settings_profile_is_child),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = stringResource(R.string.settings_profile_is_child_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isChildProfile,
                        onCheckedChange = { isChildProfile = it }
                    )
                }
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.settings_profile_height)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.settings_profile_target, unit.symbol)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                previewNormal?.let { range ->
                    Text(
                        text = stringResource(
                            R.string.settings_profile_normal_range,
                            WeightFormatting.formatWeight(range.minKg, unit, locale),
                            WeightFormatting.formatWeight(range.maxKg, unit, locale)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val targetDisplay = targetText.trim().replace(',', '.').toDoubleOrNull()
                    val targetKg = targetDisplay?.let {
                        WeightUnitConverter.roundToHundredth(WeightUnitConverter.unitToKg(it, unit))
                    }?.takeIf { it in 0.5..350.0 }
                    onSave(name.trim(), parsedHeight, targetKg, !isChildProfile)
                }
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        }
    )
}
