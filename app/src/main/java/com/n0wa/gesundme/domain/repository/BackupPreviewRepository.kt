package com.n0wa.gesundme.domain.repository

import com.n0wa.gesundme.domain.backup.BackupPreviewOutcome

interface BackupPreviewRepository {
    suspend fun preview(sourceUri: String): BackupPreviewOutcome
}
