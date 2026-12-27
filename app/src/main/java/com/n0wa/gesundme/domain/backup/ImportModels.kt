package com.n0wa.gesundme.domain.backup

enum class ImportMode {
    Merge,
    Replace,
}

data class ImportMeasurement(val timestampEpochMillis: Long, val weightKg: Double)

data class ImportPreview(
    val mode: ImportMode,
    val incoming: Int,
    val added: Int,
    val duplicatesSkipped: Int,
    val inputDuplicatesSkipped: Int,
    val existingDuplicatesSkipped: Int,
    val rejectedRows: Int,
    val replacedDeleted: Int,
    val entriesToInsert: List<ImportMeasurement>,
) {
    fun toResult(): ImportResult = ImportResult(
        mode = mode,
        incoming = incoming,
        added = added,
        duplicatesSkipped = duplicatesSkipped,
        inputDuplicatesSkipped = inputDuplicatesSkipped,
        existingDuplicatesSkipped = existingDuplicatesSkipped,
        rejectedRows = rejectedRows,
        replacedDeleted = replacedDeleted,
    )
}

data class ImportResult(
    val mode: ImportMode,
    val incoming: Int,
    val added: Int,
    val duplicatesSkipped: Int,
    val rejectedRows: Int,
    val replacedDeleted: Int,
    val inputDuplicatesSkipped: Int = 0,
    val existingDuplicatesSkipped: Int = 0,
)
