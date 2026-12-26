package com.n0wa.gesundme.data.backup

import com.n0wa.gesundme.domain.backup.MeasurementDuplicateIdentity
import com.n0wa.gesundme.domain.measurement.MeasurementConversions

/**
 * Semantic validation for a decoded backup document.
 *
 * The current app accepts any finite weight greater than 0 kg and has no upper
 * domain bound. Height must stay in the existing 1..300 cm range. Timestamps
 * before Unix epoch are rejected because current queries start at 0. A future
 * measurement timestamp is a warning: JSON keeps the original instant.
 *
 * Duplicate identity is [MeasurementDuplicateIdentity]: the same timestamp and
 * a weight difference of at most [DUPLICATE_WEIGHT_TOLERANCE_KG]. Different
 * readings on one calendar day are not duplicates. Payload duplicates are
 * warnings; later import policy decides whether they are skipped.
 *
 * This validator does not read Room or DataStore.
 */
class BackupValidator(private val nowEpochMillis: () -> Long) {
    fun validate(document: BackupDocumentDto): BackupValidationResult {
        val errors = mutableListOf<BackupValidationIssue>()
        val warnings = mutableListOf<BackupValidationIssue>()

        if (document.format != BackupFormat.IDENTIFIER) {
            errors += BackupValidationIssue(BackupValidationCode.WrongFormat)
        }
        if (document.formatVersion != BackupFormat.VERSION) {
            errors += BackupValidationIssue(BackupValidationCode.UnsupportedVersion)
        }

        document.data.weightEntries.forEachIndexed { index, entry ->
            validateEntry(index, entry, errors, warnings)
        }
        document.data.settings?.let { settings ->
            validateSettings(settings, errors)
        }
        collectDuplicateWarnings(document.data.weightEntries, warnings)

        return BackupValidationResult(errors = errors, warnings = warnings)
    }

    private fun validateEntry(
        index: Int,
        entry: BackupWeightEntryDto,
        errors: MutableList<BackupValidationIssue>,
        warnings: MutableList<BackupValidationIssue>,
    ) {
        if (entry.timestampEpochMillis < 0L) {
            errors += BackupValidationIssue(BackupValidationCode.TimestampBeforeEpoch, entryIndex = index)
        } else if (entry.timestampEpochMillis > nowEpochMillis()) {
            warnings += BackupValidationIssue(BackupValidationCode.FutureTimestamp, entryIndex = index)
        }
        if (!isStorableWeight(entry.weightKg)) {
            errors += BackupValidationIssue(BackupValidationCode.InvalidWeight, entryIndex = index)
        }
    }

    private fun validateSettings(settings: BackupSettingsDto, errors: MutableList<BackupValidationIssue>) {
        if (settings.measurementSystem != "METRIC" && settings.measurementSystem != "IMPERIAL") {
            errors += BackupValidationIssue(BackupValidationCode.InvalidMeasurementSystem)
        }
        if (settings.heightCm !in MeasurementConversions.MIN_HEIGHT_CM..MeasurementConversions.MAX_HEIGHT_CM) {
            errors += BackupValidationIssue(BackupValidationCode.InvalidHeight)
        }
        if (settings.reminderHour !in 0..23) {
            errors += BackupValidationIssue(BackupValidationCode.InvalidReminderHour)
        }
        if (settings.reminderMinute !in 0..59) {
            errors += BackupValidationIssue(BackupValidationCode.InvalidReminderMinute)
        }
    }

    private fun collectDuplicateWarnings(entries: List<BackupWeightEntryDto>, warnings: MutableList<BackupValidationIssue>) {
        entries.forEachIndexed { index, entry ->
            if (!isStorableWeight(entry.weightKg) || entry.timestampEpochMillis < 0L) {
                return@forEachIndexed
            }
            val duplicateOfEarlier = entries.take(index).any { earlier ->
                earlier.timestampEpochMillis == entry.timestampEpochMillis &&
                    isStorableWeight(earlier.weightKg) &&
                    MeasurementDuplicateIdentity.areDuplicates(
                        leftTimestampEpochMillis = earlier.timestampEpochMillis,
                        leftWeightKg = earlier.weightKg,
                        rightTimestampEpochMillis = entry.timestampEpochMillis,
                        rightWeightKg = entry.weightKg,
                    )
            }
            if (duplicateOfEarlier) {
                warnings += BackupValidationIssue(BackupValidationCode.DuplicateEntry, entryIndex = index)
            }
        }
    }

    private fun isStorableWeight(weightKg: Double): Boolean {
        if (!weightKg.isFinite() || weightKg <= 0.0) {
            return false
        }
        val stored = weightKg.toFloat()
        return stored.isFinite() && stored > 0f
    }

    companion object {
        const val DUPLICATE_WEIGHT_TOLERANCE_KG: Double = MeasurementDuplicateIdentity.WEIGHT_TOLERANCE_KG
    }
}

data class BackupValidationResult(val errors: List<BackupValidationIssue>, val warnings: List<BackupValidationIssue>) {
    val canMutateDatabase: Boolean
        get() = errors.isEmpty()
}

data class BackupValidationIssue(val code: BackupValidationCode, val entryIndex: Int? = null)

enum class BackupValidationCode {
    WrongFormat,
    UnsupportedVersion,
    InvalidWeight,
    TimestampBeforeEpoch,
    FutureTimestamp,
    DuplicateEntry,
    InvalidMeasurementSystem,
    InvalidHeight,
    InvalidReminderHour,
    InvalidReminderMinute,
}
