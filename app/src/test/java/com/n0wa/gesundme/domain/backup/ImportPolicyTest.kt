package com.n0wa.gesundme.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportPolicyTest {

    private val policy = ImportPolicy()
    private val morning = 1_704_067_200_000L
    private val evening = morning + 8 * 60 * 60 * 1000L

    @Test
    fun `merge keeps existing rows and adds only non duplicate incoming measurements`() {
        val preview = policy.preview(
            mode = ImportMode.Merge,
            incoming = listOf(
                measurement(morning, 80.0),
                measurement(evening, 80.0),
            ),
            existing = listOf(measurement(morning, 80.0)),
        )

        assertEquals(ImportMode.Merge, preview.mode)
        assertEquals(2, preview.incoming)
        assertEquals(1, preview.added)
        assertEquals(1, preview.duplicatesSkipped)
        assertEquals(0, preview.inputDuplicatesSkipped)
        assertEquals(1, preview.existingDuplicatesSkipped)
        assertEquals(0, preview.rejectedRows)
        assertEquals(0, preview.replacedDeleted)
        assertEquals(listOf(measurement(evening, 80.0)), preview.entriesToInsert)
    }

    @Test
    fun `same timestamp with a different weight keeps both measurements`() {
        val preview = policy.preview(
            mode = ImportMode.Merge,
            incoming = listOf(measurement(morning, 81.5)),
            existing = listOf(measurement(morning, 80.0)),
        )

        assertEquals(1, preview.added)
        assertEquals(0, preview.duplicatesSkipped)
        assertEquals(listOf(measurement(morning, 81.5)), preview.entriesToInsert)
    }

    @Test
    fun `input file duplicates are counted separately and inserted only once`() {
        val preview = policy.preview(
            mode = ImportMode.Merge,
            incoming = listOf(
                measurement(morning, 80.0),
                measurement(morning, 80.0 + MeasurementDuplicateIdentity.WEIGHT_TOLERANCE_KG),
                measurement(morning, 80.0),
            ),
            existing = emptyList(),
        )

        assertEquals(3, preview.incoming)
        assertEquals(1, preview.added)
        assertEquals(2, preview.duplicatesSkipped)
        assertEquals(2, preview.inputDuplicatesSkipped)
        assertEquals(0, preview.existingDuplicatesSkipped)
        assertEquals(listOf(measurement(morning, 80.0)), preview.entriesToInsert)
    }

    @Test
    fun `replace deletes the current history and still inserts each input duplicate only once`() {
        val preview = policy.preview(
            mode = ImportMode.Replace,
            incoming = listOf(
                measurement(morning, 80.0),
                measurement(morning, 80.0),
                measurement(evening, 79.5),
            ),
            existing = listOf(
                measurement(morning, 70.0),
                measurement(evening, 71.0),
            ),
            rejectedRows = 1,
        )

        assertEquals(ImportMode.Replace, preview.mode)
        assertEquals(4, preview.incoming)
        assertEquals(2, preview.added)
        assertEquals(1, preview.duplicatesSkipped)
        assertEquals(1, preview.inputDuplicatesSkipped)
        assertEquals(0, preview.existingDuplicatesSkipped)
        assertEquals(1, preview.rejectedRows)
        assertEquals(2, preview.replacedDeleted)
        assertEquals(
            listOf(measurement(morning, 80.0), measurement(evening, 79.5)),
            preview.entriesToInsert,
        )
    }

    @Test
    fun `preview counters can be copied into an import result without Room`() {
        val preview = policy.preview(
            mode = ImportMode.Merge,
            incoming = listOf(measurement(morning, 80.0)),
            existing = emptyList(),
            rejectedRows = 2,
        )
        val result = preview.toResult()

        assertEquals(3, result.incoming)
        assertEquals(1, result.added)
        assertEquals(0, result.duplicatesSkipped)
        assertEquals(2, result.rejectedRows)
        assertEquals(0, result.replacedDeleted)
        assertTrue(preview.entriesToInsert.single().weightKg == 80.0)
    }

    private fun measurement(timestampEpochMillis: Long, weightKg: Double): ImportMeasurement =
        ImportMeasurement(timestampEpochMillis = timestampEpochMillis, weightKg = weightKg)
}
