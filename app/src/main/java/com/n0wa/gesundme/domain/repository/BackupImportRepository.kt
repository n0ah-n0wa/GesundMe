package com.n0wa.gesundme.domain.repository

import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.ImportMode

interface BackupImportRepository {
    suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome

    suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome
}
