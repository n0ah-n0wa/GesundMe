package com.n0wa.gesundme.data.backup

import android.net.Uri
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvFilePreviewFailure
import com.n0wa.gesundme.domain.backup.CsvFilePreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvPreviewBuilder
import com.n0wa.gesundme.domain.backup.CsvPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParseSelection
import com.n0wa.gesundme.domain.backup.ImportMeasurement
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.backup.ImportPolicy
import com.n0wa.gesundme.domain.repository.CsvPreviewRepository
import javax.inject.Inject

/**
 * Reads a CSV document and builds a mapping preview. This path never writes Room or DataStore.
 */
class CsvPreviewRepositoryImpl @Inject constructor(
    private val documents: ContentResolverBackupDocuments,
    private val previewBuilder: CsvPreviewBuilder,
    private val dao: WeightEntryDao,
    private val policy: ImportPolicy,
) : CsvPreviewRepository {
    override suspend fun preview(
        sourceUri: String,
        delimiter: CsvDelimiter?,
        columnSelection: CsvColumnSelection,
        valueSelection: CsvValueParseSelection,
        validOnly: Boolean,
    ): CsvFilePreviewOutcome {
        val read = documents.read(Uri.parse(sourceUri))
        val bytes = when (read) {
            is BackupDocumentReadResult.Success -> read.bytes
            is BackupDocumentReadResult.Failure -> return CsvFilePreviewOutcome.Failed(read.error.toCsvFailure())
        }
        val result = previewBuilder.build(
            utf8 = bytes,
            delimiter = delimiter,
            columnSelection = columnSelection,
            valueSelection = valueSelection,
            validOnly = validOnly,
        )
        if (result !is CsvPreviewOutcome.Ready) {
            return CsvFilePreviewOutcome.Parsed(result)
        }
        val existing = dao.getAllSnapshot().map { entity ->
            ImportMeasurement(
                timestampEpochMillis = entity.timestamp,
                weightKg = entity.weightKg.toDouble(),
            )
        }
        val incoming = result.preview.validRows.map { row ->
            ImportMeasurement(
                timestampEpochMillis = row.timestampEpochMillis,
                weightKg = row.weightKg,
            )
        }
        val mergePreview = policy.preview(
            mode = ImportMode.Merge,
            incoming = incoming,
            existing = existing,
            rejectedRows = result.preview.invalidCount,
        )
        val replacePreview = policy.preview(
            mode = ImportMode.Replace,
            incoming = incoming,
            existing = existing,
            rejectedRows = result.preview.invalidCount,
        )
        return CsvFilePreviewOutcome.Parsed(
            result = result,
            mergeDuplicatesSkipped = mergePreview.duplicatesSkipped,
            replaceDuplicatesSkipped = replacePreview.duplicatesSkipped,
            existingEntryCount = existing.size,
        )
    }

    private fun BackupDocumentError.toCsvFailure(): CsvFilePreviewFailure = when (this) {
        BackupDocumentError.InputTooLarge -> CsvFilePreviewFailure.FileTooLarge
        else -> CsvFilePreviewFailure.Unreadable
    }
}
