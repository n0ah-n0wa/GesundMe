package com.n0wa.gesundme.domain.backup

import java.math.BigDecimal

/**
 * Canonical duplicate identity for imported measurements.
 *
 * Two readings are duplicates only when they share a timestamp and their
 * canonical kilogram weights differ by at most [WEIGHT_TOLERANCE_KG]. The
 * tolerance is compared in decimal form because 0.001 is not an exact
 * IEEE-754 value. A shared calendar date alone is not a duplicate.
 */
object MeasurementDuplicateIdentity {
    const val WEIGHT_TOLERANCE_KG: Double = 0.001

    fun areDuplicates(
        leftTimestampEpochMillis: Long,
        leftWeightKg: Double,
        rightTimestampEpochMillis: Long,
        rightWeightKg: Double,
    ): Boolean {
        if (leftTimestampEpochMillis != rightTimestampEpochMillis) {
            return false
        }
        val deltaKg = BigDecimal.valueOf(leftWeightKg).subtract(BigDecimal.valueOf(rightWeightKg)).abs()
        return deltaKg <= BigDecimal.valueOf(WEIGHT_TOLERANCE_KG)
    }
}
