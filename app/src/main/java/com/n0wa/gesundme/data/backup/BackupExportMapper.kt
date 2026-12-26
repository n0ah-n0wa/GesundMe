package com.n0wa.gesundme.data.backup

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry

/**
 * History and settings captured together for one export.
 *
 * The mapper reads this snapshot and never writes Room or DataStore.
 */
data class BackupExportSnapshot(val entries: List<WeightEntry>, val settings: UserSettings)

/**
 * Maps a local snapshot onto the public backup DTO.
 *
 * Measurements stay in canonical kilograms and are sorted by timestamp, then
 * weight. Settings expose only the portable fields from the version 1 contract.
 * Room ids, `weightUnit`, `privacyEnabled`, and reminder delivery state are
 * omitted.
 */
class BackupExportMapper {
    fun toDocument(snapshot: BackupExportSnapshot, createdAtEpochMillis: Long, app: BackupAppMetadataDto): BackupDocumentDto {
        val weightEntries = snapshot.entries
            .sortedWith(compareBy<WeightEntry> { it.timestamp }.thenBy { it.weightKg }.thenBy { it.id })
            .map { entry ->
                BackupWeightEntryDto(
                    timestampEpochMillis = entry.timestamp,
                    weightKg = entry.weightKg.toDouble(),
                )
            }
        return BackupDocumentDto(
            format = BackupFormat.IDENTIFIER,
            formatVersion = BackupFormat.VERSION,
            createdAtEpochMillis = createdAtEpochMillis,
            app = app,
            data = BackupDataDto(
                weightEntries = weightEntries,
                settings = snapshot.settings.toBackupSettings(),
            ),
        )
    }

    private fun UserSettings.toBackupSettings(): BackupSettingsDto = BackupSettingsDto(
        measurementSystem = measurementSystem.name,
        heightCm = heightCm,
        reminderEnabled = reminderEnabled,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
    )
}
