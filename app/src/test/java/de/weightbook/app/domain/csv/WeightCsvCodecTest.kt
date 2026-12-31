package de.weightbook.app.domain.csv

import de.weightbook.app.data.db.ProfileEntity
import de.weightbook.app.data.db.WeightEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class WeightCsvCodecTest {

    private val zone = ZoneOffset.UTC

    @Test
    fun roundTripsNativeWeightBookCsvWithMultipleProfiles() {
        val profiles = listOf(
            ProfileEntity(id = 1L, name = "Alex, Jr.", heightCm = 180.0, targetWeightKg = 75.0),
            ProfileEntity(id = 2L, name = "Sam", heightCm = 168.0, targetWeightKg = 62.5)
        )
        val ts1 = LocalDateTime.of(2026, 12, 30, 7, 30).toInstant(zone).toEpochMilli()
        val ts2 = LocalDateTime.of(2026, 12, 31, 8, 15).toInstant(zone).toEpochMilli()
        val entries = listOf(
            WeightEntryEntity(id = 1L, profileId = 1L, timestampEpochMs = ts1, weightKg = 78.4),
            WeightEntryEntity(id = 2L, profileId = 2L, timestampEpochMs = ts2, weightKg = 64.2)
        )

        val csv = WeightCsvCodec.exportCsv(profiles, entries, zone)
        val parsed = WeightCsvCodec.parseCsv(csv, zone)

        assertEquals(2, parsed.size)
        assertEquals("Alex, Jr.", parsed[0].profileName)
        assertEquals(180.0, parsed[0].heightCm!!, 0.01)
        assertEquals(75.0, parsed[0].targetWeightKg!!, 0.01)
        assertEquals(ts1, parsed[0].timestampEpochMs)
        assertEquals(78.4, parsed[0].weightKg, 0.01)

        assertEquals("Sam", parsed[1].profileName)
        assertEquals(64.2, parsed[1].weightKg, 0.01)
    }

    @Test
    fun importsGermanWeightFitSemicolonCsvIntoActiveProfile() {
        val csv = """
            Datum;Uhrzeit;Gewicht (kg);BMI
            30.12.2026;07:15;78,6;24,3
            31.12.2026;07:30;78,4;24,2
        """.trimIndent()

        val parsed = WeightCsvCodec.parseCsv(csv, zone)
        assertEquals(2, parsed.size)
        assertNull(parsed[0].profileName)
        assertEquals(78.6, parsed[0].weightKg, 0.01)
        assertEquals(78.4, parsed[1].weightKg, 0.01)
    }

    @Test
    fun importsEnglishPoundsCsvAndConvertsToKg() {
        val csv = "\uFEFFDate,Weight (lb)\n2026-12-30,176.37\n2026-12-31,175.0\n"
        val parsed = WeightCsvCodec.parseCsv(csv, zone)

        assertEquals(2, parsed.size)
        assertNull(parsed[0].profileName)
        assertEquals(80.0, parsed[0].weightKg, 0.05)
        assertEquals(79.38, parsed[1].weightKg, 0.05)
    }

    @Test
    fun importsBabyWeightsBelowFiveKgAndPreservesShowBmiFlag() {
        val babyCsv = """
            date,weight_kg
            2025-08-15,4.03
            2025-08-16,3.70
            2026-08-12,8.60
        """.trimIndent()
        val parsed = WeightCsvCodec.parseCsv(babyCsv, zone)
        assertEquals(3, parsed.size)
        assertEquals(4.03, parsed[0].weightKg, 0.01)
        assertEquals(3.70, parsed[1].weightKg, 0.01)
        assertEquals(8.60, parsed[2].weightKg, 0.01)

        val childProfile = ProfileEntity(
            id = 3L,
            name = "Baby",
            heightCm = 75.0,
            targetWeightKg = null,
            showBmi = false
        )
        val ts = LocalDateTime.of(2025, 8, 16, 8, 0).toInstant(zone).toEpochMilli()
        val exported = WeightCsvCodec.exportCsv(
            profiles = listOf(childProfile),
            entries = listOf(WeightEntryEntity(id = 10L, profileId = 3L, timestampEpochMs = ts, weightKg = 3.70)),
            zoneId = zone
        )
        val roundTripped = WeightCsvCodec.parseCsv(exported, zone)
        assertEquals(1, roundTripped.size)
        assertEquals("Baby", roundTripped[0].profileName)
        assertEquals(false, roundTripped[0].showBmi)
        assertEquals(3.70, roundTripped[0].weightKg, 0.01)
    }
}
