package com.n0wa.gesundme.domain.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementDuplicateIdentityTest {

    @Test
    fun `same timestamp and identical weight are duplicates`() {
        assertTrue(
            MeasurementDuplicateIdentity.areDuplicates(
                leftTimestampEpochMillis = 1_704_067_200_000L,
                leftWeightKg = 80.0,
                rightTimestampEpochMillis = 1_704_067_200_000L,
                rightWeightKg = 80.0,
            ),
        )
    }

    @Test
    fun `same timestamp and a 0_001 kg difference stay within the inclusive tolerance`() {
        assertTrue(
            MeasurementDuplicateIdentity.areDuplicates(
                leftTimestampEpochMillis = 1_704_067_200_000L,
                leftWeightKg = 80.0,
                rightTimestampEpochMillis = 1_704_067_200_000L,
                rightWeightKg = 80.0 + MeasurementDuplicateIdentity.WEIGHT_TOLERANCE_KG,
            ),
        )
    }

    @Test
    fun `same timestamp and a difference above 0_001 kg are not duplicates`() {
        assertFalse(
            MeasurementDuplicateIdentity.areDuplicates(
                leftTimestampEpochMillis = 1_704_067_200_000L,
                leftWeightKg = 80.0,
                rightTimestampEpochMillis = 1_704_067_200_000L,
                rightWeightKg = 80.002,
            ),
        )
    }

    @Test
    fun `different timestamps are not duplicates even on the same calendar day`() {
        val morning = 1_704_067_200_000L
        val evening = morning + 8 * 60 * 60 * 1000L

        assertFalse(
            MeasurementDuplicateIdentity.areDuplicates(
                leftTimestampEpochMillis = morning,
                leftWeightKg = 80.0,
                rightTimestampEpochMillis = evening,
                rightWeightKg = 80.0,
            ),
        )
    }
}
