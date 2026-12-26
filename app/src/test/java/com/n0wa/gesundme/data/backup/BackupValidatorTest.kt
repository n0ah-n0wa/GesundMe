package com.n0wa.gesundme.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidatorTest {

    private val now = 1_704_153_600_000L
    private val validator = BackupValidator(nowEpochMillis = { now })

    @Test
    fun `a valid version 1 document has no errors or warnings`() {
        val result = validator.validate(sampleDocument(settings = sampleSettings()))

        assertTrue(result.errors.isEmpty())
        assertTrue(result.warnings.isEmpty())
        assertTrue(result.canMutateDatabase)
    }

    @Test
    fun `empty history without settings is valid`() {
        val result = validator.validate(sampleDocument(weightEntries = emptyList(), settings = null))

        assertTrue(result.canMutateDatabase)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun `wrong format and unsupported version are blocking errors`() {
        val wrongFormat = validator.validate(sampleDocument().copy(format = "other-backup"))
        val futureVersion = validator.validate(sampleDocument().copy(formatVersion = 2))

        assertEquals(listOf(BackupValidationCode.WrongFormat), wrongFormat.errors.map { it.code })
        assertEquals(listOf(BackupValidationCode.UnsupportedVersion), futureVersion.errors.map { it.code })
        assertFalse(wrongFormat.canMutateDatabase)
        assertFalse(futureVersion.canMutateDatabase)
    }

    @Test
    fun `non finite zero and negative weights are rejected with entry indexes`() {
        val result = validator.validate(
            sampleDocument(
                weightEntries = listOf(
                    BackupWeightEntryDto(1_704_067_200_000L, Double.NaN),
                    BackupWeightEntryDto(1_704_067_200_000L, Double.POSITIVE_INFINITY),
                    BackupWeightEntryDto(1_704_067_200_000L, 0.0),
                    BackupWeightEntryDto(1_704_067_200_000L, -4.0),
                ),
            ),
        )

        assertEquals(listOf(0, 1, 2, 3), result.errors.map { it.entryIndex })
        assertTrue(result.errors.all { it.code == BackupValidationCode.InvalidWeight })
        assertFalse(result.canMutateDatabase)
    }

    @Test
    fun `a large finite weight that still fits float storage is accepted`() {
        val result = validator.validate(
            sampleDocument(
                weightEntries = listOf(BackupWeightEntryDto(1_704_067_200_000L, Float.MAX_VALUE.toDouble())),
            ),
        )

        assertTrue(result.canMutateDatabase)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun `a finite double that overflows float storage is rejected`() {
        val result = validator.validate(
            sampleDocument(
                weightEntries = listOf(BackupWeightEntryDto(1_704_067_200_000L, Double.MAX_VALUE)),
            ),
        )

        assertEquals(BackupValidationCode.InvalidWeight, result.errors.single().code)
        assertEquals(0, result.errors.single().entryIndex)
    }

    @Test
    fun `timestamps before 1970 are rejected and future timestamps are warnings`() {
        val result = validator.validate(
            sampleDocument(
                weightEntries = listOf(
                    BackupWeightEntryDto(-1L, 80.0),
                    BackupWeightEntryDto(now + 1L, 81.0),
                ),
            ),
        )

        assertEquals(BackupValidationCode.TimestampBeforeEpoch, result.errors.single().code)
        assertEquals(0, result.errors.single().entryIndex)
        assertEquals(BackupValidationCode.FutureTimestamp, result.warnings.single().code)
        assertEquals(1, result.warnings.single().entryIndex)
        assertFalse(result.canMutateDatabase)
    }

    @Test
    fun `different readings on the same day are not duplicates`() {
        val morning = 1_704_067_200_000L
        val evening = morning + 8 * 60 * 60 * 1000L
        val result = validator.validate(
            sampleDocument(
                weightEntries = listOf(
                    BackupWeightEntryDto(morning, 80.0),
                    BackupWeightEntryDto(evening, 80.0),
                ),
            ),
        )

        assertTrue(result.canMutateDatabase)
        assertTrue(result.warnings.none { it.code == BackupValidationCode.DuplicateEntry })
    }

    @Test
    fun `same timestamp with weight difference above tolerance is not a duplicate`() {
        val timestamp = 1_704_067_200_000L
        val result = validator.validate(
            sampleDocument(
                weightEntries = listOf(
                    BackupWeightEntryDto(timestamp, 80.0),
                    BackupWeightEntryDto(timestamp, 80.002),
                ),
            ),
        )

        assertTrue(result.warnings.none { it.code == BackupValidationCode.DuplicateEntry })
        assertTrue(result.canMutateDatabase)
    }

    @Test
    fun `exact payload duplicates within 0_001 kg are warnings at the later index`() {
        val timestamp = 1_704_067_200_000L
        val identical = validator.validate(
            sampleDocument(
                weightEntries = listOf(
                    BackupWeightEntryDto(timestamp, 80.0),
                    BackupWeightEntryDto(timestamp, 80.0),
                ),
            ),
        )
        val onTolerance = validator.validate(
            sampleDocument(
                weightEntries = listOf(
                    BackupWeightEntryDto(timestamp, 80.0),
                    BackupWeightEntryDto(timestamp, 80.0 + BackupValidator.DUPLICATE_WEIGHT_TOLERANCE_KG),
                ),
            ),
        )

        assertTrue(identical.canMutateDatabase)
        assertEquals(BackupValidationCode.DuplicateEntry, identical.warnings.single().code)
        assertEquals(1, identical.warnings.single().entryIndex)
        assertTrue(onTolerance.canMutateDatabase)
        assertEquals(BackupValidationCode.DuplicateEntry, onTolerance.warnings.single().code)
        assertEquals(1, onTolerance.warnings.single().entryIndex)
    }

    @Test
    fun `invalid settings fields are blocking errors`() {
        val invalidSystem = validator.validate(sampleDocument(settings = sampleSettings().copy(measurementSystem = "CUSTOM")))
        val lowHeight = validator.validate(sampleDocument(settings = sampleSettings().copy(heightCm = 0)))
        val highHeight = validator.validate(sampleDocument(settings = sampleSettings().copy(heightCm = 301)))
        val badHour = validator.validate(sampleDocument(settings = sampleSettings().copy(reminderHour = 24)))
        val badMinute = validator.validate(sampleDocument(settings = sampleSettings().copy(reminderMinute = -1)))

        assertEquals(BackupValidationCode.InvalidMeasurementSystem, invalidSystem.errors.single().code)
        assertEquals(BackupValidationCode.InvalidHeight, lowHeight.errors.single().code)
        assertEquals(BackupValidationCode.InvalidHeight, highHeight.errors.single().code)
        assertEquals(BackupValidationCode.InvalidReminderHour, badHour.errors.single().code)
        assertEquals(BackupValidationCode.InvalidReminderMinute, badMinute.errors.single().code)
        assertFalse(invalidSystem.canMutateDatabase)
    }

    @Test
    fun `height bounds 1 and 300 and reminder bounds 0 and 23 or 59 are accepted`() {
        val low = validator.validate(
            sampleDocument(settings = sampleSettings().copy(heightCm = 1, reminderHour = 0, reminderMinute = 0)),
        )
        val high = validator.validate(
            sampleDocument(settings = sampleSettings().copy(heightCm = 300, reminderHour = 23, reminderMinute = 59)),
        )

        assertTrue(low.canMutateDatabase)
        assertTrue(high.canMutateDatabase)
    }

    @Test
    fun `a different app version name does not invalidate the backup`() {
        val result = validator.validate(
            sampleDocument().copy(
                app = BackupAppMetadataDto("com.other.app", "9.9", 42),
            ),
        )

        assertTrue(result.canMutateDatabase)
    }

    private fun sampleDocument(
        weightEntries: List<BackupWeightEntryDto> = listOf(
            BackupWeightEntryDto(1_704_067_200_000L, 84.6),
        ),
        settings: BackupSettingsDto? = null,
    ): BackupDocumentDto = BackupDocumentDto(
        format = BackupFormat.IDENTIFIER,
        formatVersion = BackupFormat.VERSION,
        createdAtEpochMillis = 1_704_067_200_000L,
        app = BackupAppMetadataDto("com.n0wa.gesundme", "1.0", 1),
        data = BackupDataDto(weightEntries = weightEntries, settings = settings),
    )

    private fun sampleSettings(): BackupSettingsDto = BackupSettingsDto(
        measurementSystem = "METRIC",
        heightCm = 186,
        reminderEnabled = false,
        reminderHour = 9,
        reminderMinute = 0,
    )
}
