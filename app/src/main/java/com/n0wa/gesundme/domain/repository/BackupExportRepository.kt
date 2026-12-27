package com.n0wa.gesundme.domain.repository

import com.n0wa.gesundme.domain.backup.BackupExportOutcome

interface BackupExportRepository {
    fun suggestedFileName(): String

    suspend fun export(destinationUri: String): BackupExportOutcome
}
