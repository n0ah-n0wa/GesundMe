package com.n0wa.gesundme.domain.repository

import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvFilePreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParseSelection

interface CsvPreviewRepository {
    suspend fun preview(
        sourceUri: String,
        delimiter: CsvDelimiter? = null,
        columnSelection: CsvColumnSelection = CsvColumnSelection(),
        valueSelection: CsvValueParseSelection = CsvValueParseSelection(),
        validOnly: Boolean = false,
    ): CsvFilePreviewOutcome
}
