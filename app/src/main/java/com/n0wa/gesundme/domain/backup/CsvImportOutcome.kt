package com.n0wa.gesundme.domain.backup

data class CsvImportSummary(
    val mode: ImportMode,
    val added: Int,
    val inputDuplicatesSkipped: Int,
    val existingDuplicatesSkipped: Int,
    val skippedInvalidRows: Int,
    val replacedDeleted: Int,
)

sealed class CsvImportOutcome {
    data class Completed(val summary: CsvImportSummary) : CsvImportOutcome()

    data class Failed(val reason: CsvImportFailure) : CsvImportOutcome()
}

enum class CsvImportFailure {
    FileTooLarge,
    Unreadable,
    InvalidFields,
    InvalidRows,
    DatabaseFailed,
}
