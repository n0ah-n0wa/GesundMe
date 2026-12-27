package com.n0wa.gesundme.data.backup

import android.net.Uri
import com.n0wa.gesundme.domain.backup.BackupExportFailure
import com.n0wa.gesundme.domain.backup.BackupExportOutcome
import com.n0wa.gesundme.domain.repository.BackupExportRepository
import javax.inject.Inject

class BackupExportRepositoryImpl @Inject constructor(
    private val coordinator: BackupExportCoordinator,
    private val documents: ContentResolverBackupDocuments,
) : BackupExportRepository {
    override fun suggestedFileName(): String = coordinator.suggestedFileName()

    override suspend fun export(destinationUri: String): BackupExportOutcome {
        coordinator.export(documents.sink(Uri.parse(destinationUri)))
        return when (val state = coordinator.state.value) {
            is BackupExportState.Success -> BackupExportOutcome.Success(
                suggestedFileName = state.suggestedFileName,
                entryCount = state.entryCount,
            )
            is BackupExportState.Error -> BackupExportOutcome.Failed(state.error.toFailure())
            else -> BackupExportOutcome.Failed(BackupExportFailure.WriteFailed)
        }
    }

    private fun BackupExportError.toFailure(): BackupExportFailure = when (this) {
        BackupExportError.SnapshotFailed -> BackupExportFailure.SnapshotFailed
        BackupExportError.SerializationFailed -> BackupExportFailure.SerializationFailed
        BackupExportError.WriteFailed -> BackupExportFailure.WriteFailed
    }
}
