package com.n0wa.gesundme.data.backup

import android.net.Uri
import com.n0wa.gesundme.domain.backup.BackupImportFailure
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportSummary
import com.n0wa.gesundme.domain.backup.ImportMeasurement
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.repository.BackupImportRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * Executes a confirmed JSON backup import.
 *
 * The file is read and validated again before any mutation. Weight history is
 * written through the Room transaction adapter. Settings restore is a separate
 * DataStore write and is never presented as one atomic operation with Room.
 */
class BackupImportRepositoryImpl @Inject constructor(
    private val documents: ContentResolverBackupDocuments,
    private val codec: BackupJsonCodec,
    private val validator: BackupValidator,
    private val importAdapter: WeightHistoryImportAdapter,
    private val settingsRestoreCoordinator: SettingsRestoreCoordinator,
) : BackupImportRepository {
    override suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome {
        val document = when (val loaded = loadValidatedDocument(sourceUri)) {
            is LoadedDocument.Ready -> loaded.document
            is LoadedDocument.Failed -> return BackupImportOutcome.Failed(loaded.reason)
        }
        val incoming = document.data.weightEntries.map { entry ->
            ImportMeasurement(
                timestampEpochMillis = entry.timestampEpochMillis,
                weightKg = entry.weightKg,
            )
        }
        val importResult = try {
            importAdapter.importMeasurements(mode = mode, incoming = incoming)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return BackupImportOutcome.Failed(BackupImportFailure.DatabaseFailed)
        }
        val importedSettings = document.data.settings
        val shouldRestoreSettings = restoreSettings && importedSettings != null
        if (!shouldRestoreSettings) {
            return BackupImportOutcome.Completed(
                BackupImportSummary(
                    mode = importResult.mode,
                    added = importResult.added,
                    duplicatesSkipped = importResult.duplicatesSkipped,
                    replacedDeleted = importResult.replacedDeleted,
                    settingsRestoreAttempted = false,
                    settingsRestored = false,
                ),
            )
        }
        return when (
            val settingsResult = settingsRestoreCoordinator.restore(
                imported = importedSettings,
                measurementsCommitted = true,
            )
        ) {
            is SettingsRestoreResult.Restored -> BackupImportOutcome.Completed(
                BackupImportSummary(
                    mode = importResult.mode,
                    added = importResult.added,
                    duplicatesSkipped = importResult.duplicatesSkipped,
                    replacedDeleted = importResult.replacedDeleted,
                    settingsRestoreAttempted = true,
                    settingsRestored = true,
                ),
            )
            is SettingsRestoreResult.Failed -> BackupImportOutcome.PartialSettingsFailure(
                summary = BackupImportSummary(
                    mode = importResult.mode,
                    added = importResult.added,
                    duplicatesSkipped = importResult.duplicatesSkipped,
                    replacedDeleted = importResult.replacedDeleted,
                    settingsRestoreAttempted = true,
                    settingsRestored = false,
                ),
                message = PARTIAL_SETTINGS_FAILURE_MESSAGE,
            )
        }
    }

    override suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome {
        val document = when (val loaded = loadValidatedDocument(sourceUri)) {
            is LoadedDocument.Ready -> loaded.document
            is LoadedDocument.Failed -> return BackupImportOutcome.Failed(loaded.reason)
        }
        val importedSettings = document.data.settings
            ?: return BackupImportOutcome.Failed(BackupImportFailure.InvalidFields)
        return when (
            val settingsResult = settingsRestoreCoordinator.restore(
                imported = importedSettings,
                measurementsCommitted = true,
            )
        ) {
            is SettingsRestoreResult.Restored -> BackupImportOutcome.Completed(
                BackupImportSummary(
                    mode = ImportMode.Merge,
                    added = 0,
                    duplicatesSkipped = 0,
                    replacedDeleted = 0,
                    settingsRestoreAttempted = true,
                    settingsRestored = true,
                ),
            )
            is SettingsRestoreResult.Failed -> BackupImportOutcome.PartialSettingsFailure(
                summary = BackupImportSummary(
                    mode = ImportMode.Merge,
                    added = 0,
                    duplicatesSkipped = 0,
                    replacedDeleted = 0,
                    settingsRestoreAttempted = true,
                    settingsRestored = false,
                ),
                message = PARTIAL_SETTINGS_FAILURE_MESSAGE,
            )
        }
    }

    private suspend fun loadValidatedDocument(sourceUri: String): LoadedDocument {
        val read = documents.read(Uri.parse(sourceUri))
        val bytes = when (read) {
            is BackupDocumentReadResult.Success -> read.bytes
            is BackupDocumentReadResult.Failure -> return LoadedDocument.Failed(read.error.toImportFailure())
        }
        val document = when (val decoded = codec.decode(bytes)) {
            is BackupDecodeResult.Success -> decoded.document
            is BackupDecodeResult.Failure -> return LoadedDocument.Failed(decoded.error.toImportFailure())
        }
        val validation = validator.validate(document)
        if (!validation.canMutateDatabase) {
            return LoadedDocument.Failed(validation.toImportFailure())
        }
        return LoadedDocument.Ready(document)
    }

    private fun BackupDocumentError.toImportFailure(): BackupImportFailure = when (this) {
        BackupDocumentError.InputTooLarge -> BackupImportFailure.FileTooLarge
        else -> BackupImportFailure.Unreadable
    }

    private fun BackupCodecError.toImportFailure(): BackupImportFailure = when (this) {
        BackupCodecError.WrongFormat -> BackupImportFailure.WrongFormat
        BackupCodecError.UnsupportedVersion -> BackupImportFailure.UnsupportedVersion
        BackupCodecError.MalformedJson,
        BackupCodecError.MissingRequiredField,
        -> BackupImportFailure.InvalidFields
    }

    private fun BackupValidationResult.toImportFailure(): BackupImportFailure = when {
        errors.any { it.code == BackupValidationCode.WrongFormat } -> BackupImportFailure.WrongFormat
        errors.any { it.code == BackupValidationCode.UnsupportedVersion } -> BackupImportFailure.UnsupportedVersion
        else -> BackupImportFailure.InvalidFields
    }

    private sealed class LoadedDocument {
        data class Ready(val document: BackupDocumentDto) : LoadedDocument()

        data class Failed(val reason: BackupImportFailure) : LoadedDocument()
    }

    companion object {
        const val PARTIAL_SETTINGS_FAILURE_MESSAGE =
            "Weight history was imported, but settings were not restored."
    }
}
