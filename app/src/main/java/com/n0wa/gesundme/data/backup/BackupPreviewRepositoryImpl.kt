package com.n0wa.gesundme.data.backup

import android.net.Uri
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.domain.backup.BackupPreviewFailure
import com.n0wa.gesundme.domain.backup.BackupPreviewOutcome
import com.n0wa.gesundme.domain.backup.BackupRestorePreview
import com.n0wa.gesundme.domain.backup.ImportMeasurement
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.backup.ImportPolicy
import com.n0wa.gesundme.domain.repository.BackupPreviewRepository
import javax.inject.Inject

/**
 * Reads a JSON backup and builds a preview. This path never writes Room or DataStore.
 */
class BackupPreviewRepositoryImpl @Inject constructor(
    private val documents: ContentResolverBackupDocuments,
    private val codec: BackupJsonCodec,
    private val validator: BackupValidator,
    private val dao: WeightEntryDao,
    private val policy: ImportPolicy,
) : BackupPreviewRepository {
    override suspend fun preview(sourceUri: String): BackupPreviewOutcome {
        val read = documents.read(Uri.parse(sourceUri))
        val bytes = when (read) {
            is BackupDocumentReadResult.Success -> read.bytes
            is BackupDocumentReadResult.Failure -> return BackupPreviewOutcome.Failed(read.error.toPreviewFailure())
        }
        val document = when (val decoded = codec.decode(bytes)) {
            is BackupDecodeResult.Success -> decoded.document
            is BackupDecodeResult.Failure -> return BackupPreviewOutcome.Failed(decoded.error.toPreviewFailure())
        }
        val validation = validator.validate(document)
        if (!validation.canMutateDatabase) {
            return BackupPreviewOutcome.Failed(validation.toPreviewFailure())
        }
        val existing = dao.getAllSnapshot().map { entity ->
            ImportMeasurement(
                timestampEpochMillis = entity.timestamp,
                weightKg = entity.weightKg.toDouble(),
            )
        }
        return BackupPreviewOutcome.Ready(document.toPreview(validation, existing))
    }

    private fun BackupDocumentError.toPreviewFailure(): BackupPreviewFailure = when (this) {
        BackupDocumentError.InputTooLarge -> BackupPreviewFailure.FileTooLarge
        else -> BackupPreviewFailure.Unreadable
    }

    private fun BackupCodecError.toPreviewFailure(): BackupPreviewFailure = when (this) {
        BackupCodecError.WrongFormat -> BackupPreviewFailure.WrongFormat
        BackupCodecError.UnsupportedVersion -> BackupPreviewFailure.UnsupportedVersion
        BackupCodecError.MalformedJson,
        BackupCodecError.MissingRequiredField,
        -> BackupPreviewFailure.InvalidFields
    }

    private fun BackupValidationResult.toPreviewFailure(): BackupPreviewFailure = when {
        errors.any { it.code == BackupValidationCode.WrongFormat } -> BackupPreviewFailure.WrongFormat
        errors.any { it.code == BackupValidationCode.UnsupportedVersion } -> BackupPreviewFailure.UnsupportedVersion
        else -> BackupPreviewFailure.InvalidFields
    }

    private fun BackupDocumentDto.toPreview(validation: BackupValidationResult, existing: List<ImportMeasurement>): BackupRestorePreview {
        val timestamps = data.weightEntries.map { entry -> entry.timestampEpochMillis }
        val incoming = data.weightEntries.map { entry ->
            ImportMeasurement(
                timestampEpochMillis = entry.timestampEpochMillis,
                weightKg = entry.weightKg,
            )
        }
        val mergePreview = policy.preview(ImportMode.Merge, incoming, existing)
        val replacePreview = policy.preview(ImportMode.Replace, incoming, existing)
        return BackupRestorePreview(
            formatVersion = formatVersion,
            createdAtEpochMillis = createdAtEpochMillis,
            entryCount = data.weightEntries.size,
            earliestTimestampEpochMillis = timestamps.minOrNull(),
            latestTimestampEpochMillis = timestamps.maxOrNull(),
            settingsPresent = data.settings != null,
            warningCount = validation.warnings.size,
            duplicateCount = validation.warnings.count { issue -> issue.code == BackupValidationCode.DuplicateEntry },
            mergeDuplicatesSkipped = mergePreview.duplicatesSkipped,
            replaceDuplicatesSkipped = replacePreview.duplicatesSkipped,
            existingEntryCount = existing.size,
        )
    }
}
