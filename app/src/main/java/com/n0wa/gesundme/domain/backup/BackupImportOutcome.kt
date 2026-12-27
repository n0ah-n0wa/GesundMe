package com.n0wa.gesundme.domain.backup

data class BackupImportSummary(
    val mode: ImportMode,
    val added: Int,
    val duplicatesSkipped: Int,
    val replacedDeleted: Int,
    val settingsRestoreAttempted: Boolean,
    val settingsRestored: Boolean,
)

sealed class BackupImportOutcome {
    data class Completed(val summary: BackupImportSummary) : BackupImportOutcome()

    data class PartialSettingsFailure(val summary: BackupImportSummary, val message: String) : BackupImportOutcome()

    data class Failed(val reason: BackupImportFailure) : BackupImportOutcome()
}

enum class BackupImportFailure {
    FileTooLarge,
    WrongFormat,
    UnsupportedVersion,
    InvalidFields,
    Unreadable,
    DatabaseFailed,
}
