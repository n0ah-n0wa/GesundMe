package com.n0wa.gesundme.domain.repository

import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvImportOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParseSelection
import com.n0wa.gesundme.domain.backup.ImportMode

interface CsvImportRepository {
    suspend fun importCsv(
        sourceUri: String,
        mode: ImportMode,
        delimiter: CsvDelimiter? = null,
        columnSelection: CsvColumnSelection = CsvColumnSelection(),
        valueSelection: CsvValueParseSelection = CsvValueParseSelection(),
        validOnly: Boolean = false,
    ): CsvImportOutcome
}
