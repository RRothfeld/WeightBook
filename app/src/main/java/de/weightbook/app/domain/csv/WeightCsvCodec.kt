package de.weightbook.app.domain.csv

import de.weightbook.app.data.db.ProfileEntity
import de.weightbook.app.data.db.WeightEntryEntity
import de.weightbook.app.data.prefs.WeightUnit
import de.weightbook.app.domain.model.WeightUnitConverter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ImportedWeightRow(
    val profileName: String?,
    val heightCm: Double?,
    val targetWeightKg: Double?,
    val showBmi: Boolean? = null,
    val timestampEpochMs: Long,
    val weightKg: Double
)

object WeightCsvCodec {

    private const val HEADER = "profile_name,height_cm,target_weight_kg,show_bmi,timestamp_iso,weight_kg"

    fun exportCsv(
        profiles: List<ProfileEntity>,
        entries: List<WeightEntryEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val profileMap = profiles.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine(HEADER)

        val entriesByProfile = entries.groupBy { it.profileId }

        for (profile in profiles) {
            val profileEntries = entriesByProfile[profile.id]
                .orEmpty()
                .sortedWith(compareBy<WeightEntryEntity> { it.timestampEpochMs }.thenBy { it.id })

            for (entry in profileEntries) {
                val p = profileMap[entry.profileId] ?: profile
                val isoTime = Instant.ofEpochMilli(entry.timestampEpochMs)
                    .atZone(zoneId)
                    .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

                sb.append(escapeField(p.name)).append(',')
                sb.append(p.heightCm?.let { formatDecimal(it) } ?: "").append(',')
                sb.append(p.targetWeightKg?.let { formatDecimal(it) } ?: "").append(',')
                sb.append(p.showBmi).append(',')
                sb.append(isoTime).append(',')
                sb.appendLine(formatDecimal(entry.weightKg))
            }
        }
        return sb.toString()
    }

    /**
     * Parses both native WeightBook CSV exports and third-party CSVs (such as WeightFit exports).
     * Rows from third-party CSVs have profileName == null so the repository can assign them to the active profile.
     */
    fun parseCsv(
        csvContent: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ImportedWeightRow> {
        val cleaned = csvContent.removePrefix("\uFEFF")
        val rawLines = cleaned.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (rawLines.isEmpty()) return emptyList()

        // Skip optional leading section lines such as "Body" or "WeightFit Export"
        val startIdx = findHeaderOrDataLineIndex(rawLines)
        if (startIdx >= rawLines.size) return emptyList()

        val delimiter = detectDelimiter(rawLines[startIdx])
        val firstCells = parseCsvLine(rawLines[startIdx], delimiter).map { it.trim() }

        val headerMapping = detectHeaderColumns(firstCells)
        val dataLines = if (headerMapping != null) {
            rawLines.drop(startIdx + 1)
        } else {
            rawLines.drop(startIdx)
        }

        val results = mutableListOf<ImportedWeightRow>()
        for (line in dataLines) {
            val cells = parseCsvLine(line, delimiter).map { it.trim() }
            if (cells.isEmpty() || cells.all { it.isEmpty() }) continue

            val row = if (headerMapping != null) {
                parseMappedRow(cells, headerMapping, zoneId)
            } else {
                parseHeaderlessRow(cells, zoneId)
            }
            if (row != null && row.weightKg in 0.5..500.0) {
                results.add(row)
            }
        }
        return results
    }

    private data class ColumnMapping(
        val profileIdx: Int?,
        val heightIdx: Int?,
        val targetIdx: Int?,
        val showBmiIdx: Int?,
        val dateIdx: Int?,
        val timeIdx: Int?,
        val weightIdx: Int,
        val unitIdx: Int?,
        val headerUnit: WeightUnit?
    )

    private fun findHeaderOrDataLineIndex(lines: List<String>): Int {
        for (i in lines.indices) {
            val line = lines[i]
            val delim = detectDelimiter(line)
            val cols = parseCsvLine(line, delim)
            if (cols.size >= 2) return i
        }
        return 0
    }

    private fun detectDelimiter(line: String): Char {
        var commas = 0
        var semicolons = 0
        var tabs = 0
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                !inQuotes && ch == ',' -> commas++
                !inQuotes && ch == ';' -> semicolons++
                !inQuotes && ch == '\t' -> tabs++
            }
        }
        return when {
            semicolons > commas && semicolons >= tabs -> ';'
            tabs > commas && tabs > semicolons -> '\t'
            else -> ','
        }
    }

    private fun detectHeaderColumns(cells: List<String>): ColumnMapping? {
        val normalized = cells.map { it.lowercase(Locale.ROOT).trim() }

        // Confirm it looks like a header (contains at least one recognized column name)
        val weightIdx = normalized.indexOfFirst { col ->
            col == "weight_kg" || col == "weight" || col == "gewicht" || col == "poids" ||
                col.startsWith("weight") || col.startsWith("gewicht") || col.startsWith("poids") ||
                col.contains("body weight") || col.contains("körpergewicht")
        }
        val dateIdx = normalized.indexOfFirst { col ->
            col == "timestamp_iso" || col == "timestamp" || col == "date" || col == "datum" ||
                col == "datetime" || col == "date_time" || col.startsWith("date") || col.startsWith("datum")
        }

        if (weightIdx < 0 || dateIdx < 0) return null

        val profileIdx = normalized.indexOfFirst {
            it == "profile_name" || it == "profile" || it == "profil" || it == "person" || it == "name"
        }.takeIf { it >= 0 }

        val heightIdx = normalized.indexOfFirst {
            it == "height_cm" || it == "height" || it == "größe" || it == "groesse" || it == "taille"
        }.takeIf { it >= 0 }

        val targetIdx = normalized.indexOfFirst {
            it == "target_weight_kg" || it == "target_weight" || it == "goal" || it == "zielgewicht"
        }.takeIf { it >= 0 }

        val showBmiIdx = normalized.indexOfFirst {
            it == "show_bmi" || it == "bmi_enabled"
        }.takeIf { it >= 0 }

        val timeIdx = normalized.indexOfFirst { col ->
            col != normalized[dateIdx] && (col == "time" || col == "uhrzeit" || col == "heure")
        }.takeIf { it >= 0 }

        val unitIdx = normalized.indexOfFirst {
            it == "unit" || it == "einheit" || it == "unité"
        }.takeIf { it >= 0 }

        val weightHeader = normalized[weightIdx]
        val headerUnit = when {
            weightHeader.contains("lb") || weightHeader.contains("pound") -> WeightUnit.LB
            weightHeader.contains("kg") -> WeightUnit.KG
            else -> null
        }

        return ColumnMapping(
            profileIdx = profileIdx,
            heightIdx = heightIdx,
            targetIdx = targetIdx,
            showBmiIdx = showBmiIdx,
            dateIdx = dateIdx,
            timeIdx = timeIdx,
            weightIdx = weightIdx,
            unitIdx = unitIdx,
            headerUnit = headerUnit
        )
    }

    private fun parseMappedRow(
        cells: List<String>,
        map: ColumnMapping,
        zoneId: ZoneId
    ): ImportedWeightRow? {
        val dateRaw = map.dateIdx?.let { cells.getOrNull(it) }?.trim().orEmpty()
        val timeRaw = map.timeIdx?.let { cells.getOrNull(it) }?.trim().orEmpty()
        val weightRaw = cells.getOrNull(map.weightIdx)?.trim().orEmpty()
        if (dateRaw.isEmpty() || weightRaw.isEmpty()) return null

        val timestampMs = parseDateTime(dateRaw, timeRaw.ifEmpty { null }, zoneId) ?: return null
        val unitFromCell = map.unitIdx?.let { cells.getOrNull(it) }?.let(::parseUnitToken)
        val (numericWeight, suffixUnit) = parseWeightValue(weightRaw) ?: return null

        val unit = suffixUnit ?: unitFromCell ?: map.headerUnit ?: WeightUnit.KG
        val weightKg = WeightUnitConverter.roundToHundredth(
            WeightUnitConverter.unitToKg(numericWeight, unit)
        )

        val profileName = map.profileIdx?.let { cells.getOrNull(it)?.trim() }?.takeIf { it.isNotEmpty() }
        val heightCm = map.heightIdx?.let { cells.getOrNull(it) }?.let(::parseFlexibleDouble)
            ?.takeIf { it in 30.0..280.0 }
        val targetKg = map.targetIdx?.let { cells.getOrNull(it) }?.let(::parseFlexibleDouble)
            ?.takeIf { it in 0.5..350.0 }
        val showBmi = map.showBmiIdx?.let { cells.getOrNull(it)?.trim()?.lowercase(Locale.ROOT) }?.let {
            when (it) {
                "true", "1", "yes", "ja" -> true
                "false", "0", "no", "nein" -> false
                else -> null
            }
        }

        return ImportedWeightRow(
            profileName = profileName,
            heightCm = heightCm,
            targetWeightKg = targetKg,
            showBmi = showBmi,
            timestampEpochMs = timestampMs,
            weightKg = weightKg
        )
    }

    private fun parseHeaderlessRow(cells: List<String>, zoneId: ZoneId): ImportedWeightRow? {
        if (cells.size < 2) return null
        // Try col 0 = date, col 1 = weight (or col 0 = date, col 1 = time, col 2 = weight)
        val ts0 = parseDateTime(cells[0], null, zoneId)
        if (ts0 != null) {
            val w1 = parseWeightValue(cells[1])
            if (w1 != null) {
                val unit = w1.second ?: WeightUnit.KG
                return ImportedWeightRow(
                    profileName = null,
                    heightCm = null,
                    targetWeightKg = null,
                    timestampEpochMs = ts0,
                    weightKg = WeightUnitConverter.roundToHundredth(
                        WeightUnitConverter.unitToKg(w1.first, unit)
                    )
                )
            }
            if (cells.size >= 3) {
                val tsWithTime = parseDateTime(cells[0], cells[1], zoneId)
                val w2 = parseWeightValue(cells[2])
                if (tsWithTime != null && w2 != null) {
                    val unit = w2.second ?: WeightUnit.KG
                    return ImportedWeightRow(
                        profileName = null,
                        heightCm = null,
                        targetWeightKg = null,
                        timestampEpochMs = tsWithTime,
                        weightKg = WeightUnitConverter.roundToHundredth(
                            WeightUnitConverter.unitToKg(w2.first, unit)
                        )
                    )
                }
            }
        }
        return null
    }

    private fun parseUnitToken(raw: String): WeightUnit? {
        val lower = raw.lowercase(Locale.ROOT).trim()
        return when {
            lower.contains("lb") || lower.contains("pound") -> WeightUnit.LB
            lower.contains("kg") -> WeightUnit.KG
            else -> null
        }
    }

    private fun parseWeightValue(raw: String): Pair<Double, WeightUnit?>? {
        val trimmed = raw.trim()
        val unit = parseUnitToken(trimmed)
        val cleaned = trimmed
            .replace(Regex("[a-zA-Z]+"), "")
            .trim()
        val value = parseFlexibleDouble(cleaned) ?: return null
        return value to unit
    }

    internal fun parseFlexibleDouble(raw: String): Double? {
        val s = raw.trim().replace(" ", "")
        if (s.isEmpty()) return null
        // Handle German decimal comma ("78,4") vs dot ("78.4")
        val normalized = if (s.contains(',') && !s.contains('.')) {
            s.replace(',', '.')
        } else {
            s.replace(",", "")
        }
        return normalized.toDoubleOrNull()
    }

    internal fun parseDateTime(
        dateRaw: String,
        timeRaw: String?,
        zoneId: ZoneId
    ): Long? {
        val d = dateRaw.trim()
        if (d.isEmpty()) return null

        // Epoch millis or epoch seconds
        if (d.all { it.isDigit() }) {
            val num = d.toLongOrNull()
            if (num != null) {
                return when {
                    d.length >= 12 -> num
                    d.length in 9..10 -> num * 1000L
                    else -> null
                }
            }
        }

        // Full ISO offset/zoned date time
        runCatching { OffsetDateTime.parse(d).toInstant().toEpochMilli() }.getOrNull()?.let { return it }
        runCatching { ZonedDateTime.parse(d).toInstant().toEpochMilli() }.getOrNull()?.let { return it }
        runCatching { Instant.parse(d).toEpochMilli() }.getOrNull()?.let { return it }

        val combined = if (!timeRaw.isNullOrBlank()) "$d ${timeRaw.trim()}" else d

        val dateTimeFormatters = listOf(
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"),
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"),
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm"),
            DateTimeFormatter.ofPattern("dd.MM.yy HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
        )
        for (fmt in dateTimeFormatters) {
            runCatching {
                LocalDateTime.parse(combined, fmt).atZone(zoneId).toInstant().toEpochMilli()
            }.getOrNull()?.let { return it }
        }

        // Date-only formats (attach parsed timeRaw or default 08:00 local)
        val parsedTime = timeRaw?.let(::parseLocalTime) ?: LocalTime.of(8, 0)
        val dateFormatters = listOf(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("yyyy/MM/dd"),
            DateTimeFormatter.ofPattern("dd.MM.yyyy"),
            DateTimeFormatter.ofPattern("d.M.yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("dd.MM.yy")
        )
        for (fmt in dateFormatters) {
            runCatching {
                LocalDate.parse(d, fmt).atTime(parsedTime).atZone(zoneId).toInstant().toEpochMilli()
            }.getOrNull()?.let { return it }
        }
        return null
    }

    private fun parseLocalTime(raw: String): LocalTime? {
        val t = raw.trim()
        val fmts = listOf(
            DateTimeFormatter.ofPattern("HH:mm:ss"),
            DateTimeFormatter.ofPattern("HH:mm"),
            DateTimeFormatter.ofPattern("H:mm")
        )
        for (fmt in fmts) {
            runCatching { LocalTime.parse(t, fmt) }.getOrNull()?.let { return it }
        }
        return null
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private fun escapeField(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        return if (!needsQuotes) {
            value
        } else {
            "\"${value.replace("\"", "\"\"")}\""
        }
    }

    private fun formatDecimal(value: Double): String {
        val formatted = String.format(Locale.US, "%.2f", value)
        return formatted.trimEnd('0').trimEnd('.')
    }
}
