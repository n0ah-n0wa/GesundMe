package com.n0wa.gesundme.data.backup

import androidx.room.withTransaction
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.domain.backup.ImportMeasurement
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.backup.ImportPolicy
import com.n0wa.gesundme.domain.backup.ImportResult
import javax.inject.Inject

/**
 * Transactional Room writer for already validated measurement imports.
 *
 * Duplicate checks run against a snapshot taken inside the same transaction as
 * the write. Merge only inserts new rows. Replace clears `weight_entries` and
 * inserts the unique validated set in that transaction, so a later failure
 * rolls the clear back with the inserts.
 */
class WeightHistoryImportAdapter @Inject constructor(
    private val database: GesundMeDatabase,
    private val dao: WeightEntryDao,
    private val policy: ImportPolicy,
) {
    suspend fun importMeasurements(mode: ImportMode, incoming: List<ImportMeasurement>, rejectedRows: Int = 0): ImportResult =
        database.withTransaction {
            val existing = dao.getAllSnapshot().map { entity ->
                ImportMeasurement(
                    timestampEpochMillis = entity.timestamp,
                    weightKg = entity.weightKg.toDouble(),
                )
            }
            val preview = policy.preview(
                mode = mode,
                incoming = incoming,
                existing = existing,
                rejectedRows = rejectedRows,
            )
            if (mode == ImportMode.Replace) {
                dao.clearAll()
            }
            if (preview.entriesToInsert.isNotEmpty()) {
                dao.insertAll(
                    preview.entriesToInsert.map { measurement ->
                        WeightEntryEntity(
                            id = 0L,
                            timestamp = measurement.timestampEpochMillis,
                            weightKg = measurement.weightKg.toFloat(),
                        )
                    },
                )
            }
            preview.toResult()
        }
}
