package com.n0wa.gesundme.domain.backup

/**
 * Pure import policy for Merge and Replace.
 *
 * Callers supply already validated incoming rows, a rejected-row count, and an
 * optional existing snapshot. This policy never reads Room or DataStore.
 *
 * Merge skips exact duplicates against the input file and against existing
 * rows. Replace deletes the current history, then inserts each unique incoming
 * measurement once. Input-file duplicates are counted separately and are not
 * inserted twice in either mode.
 */
class ImportPolicy @javax.inject.Inject constructor() {
    fun preview(
        mode: ImportMode,
        incoming: List<ImportMeasurement>,
        existing: List<ImportMeasurement>,
        rejectedRows: Int = 0,
    ): ImportPreview {
        val uniqueIncoming = mutableListOf<ImportMeasurement>()
        var inputDuplicatesSkipped = 0
        incoming.forEach { candidate ->
            if (uniqueIncoming.any { kept -> isDuplicate(kept, candidate) }) {
                inputDuplicatesSkipped += 1
            } else {
                uniqueIncoming += candidate
            }
        }

        val entriesToInsert: List<ImportMeasurement>
        val existingDuplicatesSkipped: Int
        val replacedDeleted: Int
        when (mode) {
            ImportMode.Merge -> {
                entriesToInsert = uniqueIncoming.filterNot { candidate ->
                    existing.any { stored -> isDuplicate(stored, candidate) }
                }
                existingDuplicatesSkipped = uniqueIncoming.size - entriesToInsert.size
                replacedDeleted = 0
            }
            ImportMode.Replace -> {
                entriesToInsert = uniqueIncoming
                existingDuplicatesSkipped = 0
                replacedDeleted = existing.size
            }
        }

        return ImportPreview(
            mode = mode,
            incoming = incoming.size + rejectedRows,
            added = entriesToInsert.size,
            duplicatesSkipped = inputDuplicatesSkipped + existingDuplicatesSkipped,
            inputDuplicatesSkipped = inputDuplicatesSkipped,
            existingDuplicatesSkipped = existingDuplicatesSkipped,
            rejectedRows = rejectedRows,
            replacedDeleted = replacedDeleted,
            entriesToInsert = entriesToInsert,
        )
    }

    private fun isDuplicate(left: ImportMeasurement, right: ImportMeasurement): Boolean = MeasurementDuplicateIdentity.areDuplicates(
        leftTimestampEpochMillis = left.timestampEpochMillis,
        leftWeightKg = left.weightKg,
        rightTimestampEpochMillis = right.timestampEpochMillis,
        rightWeightKg = right.weightKg,
    )
}
