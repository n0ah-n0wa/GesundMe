package com.n0wa.gesundme.domain.backup

sealed class BackupExportOutcome {
    data class Success(val suggestedFileName: String, val entryCount: Int) : BackupExportOutcome()

    data class Failed(val reason: BackupExportFailure) : BackupExportOutcome()
}

enum class BackupExportFailure {
    SnapshotFailed,
    SerializationFailed,
    WriteFailed,
}
