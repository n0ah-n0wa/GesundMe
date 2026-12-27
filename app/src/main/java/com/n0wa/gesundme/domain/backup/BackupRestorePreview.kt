package com.n0wa.gesundme.domain.backup

data class BackupRestorePreview(
    val formatVersion: Int,
    val createdAtEpochMillis: Long,
    val entryCount: Int,
    val earliestTimestampEpochMillis: Long?,
    val latestTimestampEpochMillis: Long?,
    val settingsPresent: Boolean,
    val warningCount: Int,
    val duplicateCount: Int,
    val mergeDuplicatesSkipped: Int = 0,
    val replaceDuplicatesSkipped: Int = 0,
    val existingEntryCount: Int = 0,
) {
    fun duplicatesSkipped(mode: ImportMode): Int = when (mode) {
        ImportMode.Merge -> mergeDuplicatesSkipped
        ImportMode.Replace -> replaceDuplicatesSkipped
    }
}

sealed class BackupPreviewOutcome {
    data class Ready(val preview: BackupRestorePreview) : BackupPreviewOutcome()

    data class Failed(val reason: BackupPreviewFailure) : BackupPreviewOutcome()
}

enum class BackupPreviewFailure {
    FileTooLarge,
    WrongFormat,
    UnsupportedVersion,
    InvalidFields,
    Unreadable,
}
