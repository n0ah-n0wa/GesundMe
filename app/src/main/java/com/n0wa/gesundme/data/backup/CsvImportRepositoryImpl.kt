package com.n0wa.gesundme.data.backup

import android.net.Uri
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvImportFailure
import com.n0wa.gesundme.domain.backup.CsvImportOutcome
import com.n0wa.gesundme.domain.backup.CsvImportSummary
import com.n0wa.gesundme.domain.backup.CsvPreviewBuilder
import com.n0wa.gesundme.domain.backup.CsvPreviewFileError
import com.n0wa.gesundme.domain.backup.CsvPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParseSelection
import com.n0wa.gesundme.domain.backup.ImportMeasurement
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.repository.CsvImportRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * Re-reads and re-parses a confirmed CSV, then writes unique valid rows through
 * the shared Room import adapter. Settings are never restored from CSV.
 */
class CsvImportRepositoryImpl @Inject constructor(
    private val documents: ContentResolverBackupDocuments,
    private val previewBuilder: CsvPreviewBuilder,
    private val importAdapter: WeightHistoryImportAdapter,
) : CsvImportRepository {
    override suspend fun importCsv(
        sourceUri: String,
        mode: ImportMode,
        delimiter: CsvDelimiter?,
        columnSelection: CsvColumnSelection,
        valueSelection: CsvValueParseSelection,
        validOnly: Boolean,
    ): CsvImportOutcome {
        val read = documents.read(Uri.parse(sourceUri))
        val bytes = when (read) {
            is BackupDocumentReadResult.Success -> read.bytes
            is BackupDocumentReadResult.Failure -> return CsvImportOutcome.Failed(read.error.toCsvImportFailure())
        }
        val parsed = previewBuilder.build(
            utf8 = bytes,
            delimiter = delimiter,
            columnSelection = columnSelection,
            valueSelection = valueSelection,
            validOnly = validOnly,
        )
        val preview = when (parsed) {
            is CsvPreviewOutcome.Ready -> parsed.preview
            is CsvPreviewOutcome.Failed -> return CsvImportOutcome.Failed(parsed.error.toCsvImportFailure())
            else -> return CsvImportOutcome.Failed(CsvImportFailure.InvalidFields)
        }
        if (!preview.canImport) {
            return CsvImportOutcome.Failed(CsvImportFailure.InvalidRows)
        }
        val incoming = (preview.validRows + preview.duplicateRows)
            .sortedBy { it.sourceRowNumber }
            .map { row ->
                ImportMeasurement(
                    timestampEpochMillis = row.timestampEpochMillis,
                    weightKg = row.weightKg,
                )
            }
        val importResult = try {
            importAdapter.importMeasurements(
                mode = mode,
                incoming = incoming,
                rejectedRows = preview.invalidCount,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return CsvImportOutcome.Failed(CsvImportFailure.DatabaseFailed)
        }
        return CsvImportOutcome.Completed(
            CsvImportSummary(
                mode = importResult.mode,
                added = importResult.added,
                inputDuplicatesSkipped = importResult.inputDuplicatesSkipped,
                existingDuplicatesSkipped = importResult.existingDuplicatesSkipped,
                skippedInvalidRows = importResult.rejectedRows,
                replacedDeleted = importResult.replacedDeleted,
            ),
        )
    }

    private fun BackupDocumentError.toCsvImportFailure(): CsvImportFailure = when (this) {
        BackupDocumentError.InputTooLarge -> CsvImportFailure.FileTooLarge
        else -> CsvImportFailure.Unreadable
    }

    private fun CsvPreviewFileError.toCsvImportFailure(): CsvImportFailure = CsvImportFailure.InvalidFields
}
