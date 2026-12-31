package de.weightbook.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.weightbook.app.R
import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.data.prefs.WeightUnit
import de.weightbook.app.domain.model.WeightUnitConverter
import de.weightbook.app.ui.WeightFormatting
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightEntryDialog(
    initialEntry: WeightEntryEntity?,
    defaultWeightKg: Double,
    weightUnit: WeightUnit,
    locale: Locale,
    onDismiss: () -> Unit,
    onSave: (weightKg: Double, timestampEpochMs: Long) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val zone = ZoneId.systemDefault()
    val initialZdt = remember(initialEntry) {
        Instant.ofEpochMilli(initialEntry?.timestampEpochMs ?: System.currentTimeMillis()).atZone(zone)
    }

    var weightKg by remember(initialEntry, defaultWeightKg) {
        mutableStateOf(initialEntry?.weightKg ?: defaultWeightKg)
    }
    var weightText by remember(initialEntry, defaultWeightKg, weightUnit) {
        mutableStateOf(WeightFormatting.formatWeightValue(weightKg, weightUnit, locale))
    }
    var selectedDate by remember(initialEntry) { mutableStateOf(initialZdt.toLocalDate()) }
    var selectedTime by remember(initialEntry) {
        mutableStateOf(LocalTime.of(initialZdt.hour, initialZdt.minute))
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showValidationError by remember { mutableStateOf(false) }

    fun stepWeight(deltaInUnit: Double) {
        val nextKg = WeightUnitConverter.stepInUnit(weightKg, deltaInUnit, weightUnit)
        weightKg = nextKg
        weightText = WeightFormatting.formatWeightValue(nextKg, weightUnit, locale)
        showValidationError = false
    }

    fun parseTypedWeightKg(): Double? {
        val normalized = weightText.trim().replace(',', '.')
        val value = normalized.toDoubleOrNull() ?: return null
        val minVal = if (weightUnit == WeightUnit.KG) 10.0 else 22.0
        val maxVal = if (weightUnit == WeightUnit.KG) 350.0 else 770.0
        if (value !in minVal..maxVal) return null
        return WeightUnitConverter.roundToHundredth(WeightUnitConverter.unitToKg(value, weightUnit))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initialEntry == null) R.string.dialog_add_weight_title
                    else R.string.dialog_edit_weight_title
                ),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        weightText = raw
                        showValidationError = false
                        val parsed = raw.trim().replace(',', '.').toDoubleOrNull()
                        if (parsed != null && parsed > 0.0) {
                            weightKg = WeightUnitConverter.unitToKg(parsed, weightUnit)
                        }
                    },
                    singleLine = true,
                    label = { Text(stringResource(R.string.dialog_weight_label, weightUnit.symbol)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = showValidationError,
                    supportingText = if (showValidationError) {
                        { Text(stringResource(R.string.dialog_invalid_weight)) }
                    } else null,
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick +/-1 and +/-0.1 steppers in active unit
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val steps = listOf(-1.0 to "−1", -0.1 to "−0.1", 0.1 to "+0.1", 1.0 to "+1")
                    steps.forEach { (delta, rawLabel) ->
                        val label = if (locale.language == "de" || locale.language == "fr") {
                            rawLabel.replace('.', ',')
                        } else {
                            rawLabel
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { stepWeight(delta) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }

                // Date and Time selectors
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1.3f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = stringResource(R.string.dialog_date_label),
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = WeightFormatting.formatDate(selectedDate, locale),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(0.9f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showTimePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = stringResource(R.string.dialog_time_label),
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = WeightFormatting.formatClockTime(selectedTime.hour, selectedTime.minute),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (onDelete != null) {
                    Spacer(Modifier.height(2.dp))
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = " " + stringResource(R.string.dialog_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validatedKg = parseTypedWeightKg()
                    if (validatedKg == null) {
                        showValidationError = true
                    } else {
                        val ts = selectedDate.atTime(selectedTime).atZone(zone).toInstant().toEpochMilli()
                        onSave(validatedKg, ts)
                    }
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

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.dialog_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedTime.hour,
            initialMinute = selectedTime.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.dialog_time_label)) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.dialog_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}
