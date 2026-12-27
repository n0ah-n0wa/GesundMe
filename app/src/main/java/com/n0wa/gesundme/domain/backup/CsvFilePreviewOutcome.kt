package com.n0wa.gesundme.domain.backup

sealed class CsvFilePreviewOutcome {
    data class Parsed(
        val result: CsvPreviewOutcome,
        val mergeDuplicatesSkipped: Int = 0,
        val replaceDuplicatesSkipped: Int = 0,
        val existingEntryCount: Int = 0,
    ) : CsvFilePreviewOutcome()

    data class Failed(val reason: CsvFilePreviewFailure) : CsvFilePreviewOutcome()
}

enum class CsvFilePreviewFailure {
    FileTooLarge,
    Unreadable,
}
