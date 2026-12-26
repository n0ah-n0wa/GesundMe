package com.n0wa.gesundme.data.backup

import kotlinx.serialization.Serializable

/**
 * Public GesundMe backup contract, format version 1.
 *
 * These DTOs are the interchange model. They are not Room entities and do not carry
 * local row ids, display units, privacy lock state, reminder delivery state,
 * permissions, or device data.
 */
object BackupFormat {
    const val IDENTIFIER: String = "gesundme-backup"
    const val VERSION: Int = 1
}

@Serializable
data class BackupDocumentDto(
    val format: String,
    val formatVersion: Int,
    val createdAtEpochMillis: Long,
    val app: BackupAppMetadataDto,
    val data: BackupDataDto,
)

@Serializable
data class BackupAppMetadataDto(val applicationId: String, val versionName: String, val versionCode: Int)

@Serializable
data class BackupDataDto(val weightEntries: List<BackupWeightEntryDto>, val settings: BackupSettingsDto? = null)

@Serializable
data class BackupWeightEntryDto(val timestampEpochMillis: Long, val weightKg: Double)

@Serializable
data class BackupSettingsDto(
    val measurementSystem: String,
    val heightCm: Int,
    val reminderEnabled: Boolean,
    val reminderHour: Int,
    val reminderMinute: Int,
)
