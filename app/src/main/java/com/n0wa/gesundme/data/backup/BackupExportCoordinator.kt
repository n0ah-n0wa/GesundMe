package com.n0wa.gesundme.data.backup

import com.n0wa.gesundme.core.time.ClockProvider
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.mapper.toDomain
import com.n0wa.gesundme.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject

fun interface BackupExportSnapshotSource {
    suspend fun read(): BackupExportSnapshot
}

fun interface BackupDocumentEncoder {
    fun encodeToUtf8(document: BackupDocumentDto): ByteArray
}

class DaoBackupExportSnapshotSource @Inject constructor(
    private val dao: WeightEntryDao,
    private val settingsRepository: SettingsRepository,
) : BackupExportSnapshotSource {
    override suspend fun read(): BackupExportSnapshot = BackupExportSnapshot(
        entries = dao.getAllSnapshot().map { entity -> entity.toDomain() },
        settings = settingsRepository.getSettings().first(),
    )
}

/**
 * Builds a version 1 JSON backup from a read-only snapshot and writes it through
 * the document adapter. Room and DataStore are not modified. UI state never
 * receives the raw JSON payload.
 */
class BackupExportCoordinator(
    private val snapshotSource: BackupExportSnapshotSource,
    private val encoder: BackupDocumentEncoder = BackupJsonCodec(),
    private val mapper: BackupExportMapper = BackupExportMapper(),
    private val documentIo: BackupDocumentIo = BackupDocumentIo(),
    private val clock: ClockProvider,
    private val appMetadata: BackupAppMetadataDto,
) {
    private val mutableState = MutableStateFlow<BackupExportState>(BackupExportState.Idle)
    val state: StateFlow<BackupExportState> = mutableState.asStateFlow()

    fun suggestedFileName(): String {
        val localDate = clock.instant().atZone(clock.zoneId()).toLocalDate()
        return "gesundme-backup-$localDate.json"
    }

    suspend fun export(sink: BackupDocumentSink) {
        if (mutableState.value is BackupExportState.Preparing || mutableState.value is BackupExportState.Exporting) {
            return
        }
        mutableState.value = BackupExportState.Preparing
        val snapshot = try {
            snapshotSource.read()
        } catch (cancelled: CancellationException) {
            mutableState.value = BackupExportState.Idle
            throw cancelled
        } catch (_: Exception) {
            mutableState.value = BackupExportState.Error(BackupExportError.SnapshotFailed)
            return
        }

        val bytes = try {
            val document = mapper.toDocument(
                snapshot = snapshot,
                createdAtEpochMillis = clock.epochMillis(),
                app = appMetadata,
            )
            encoder.encodeToUtf8(document)
        } catch (cancelled: CancellationException) {
            mutableState.value = BackupExportState.Idle
            throw cancelled
        } catch (_: Exception) {
            mutableState.value = BackupExportState.Error(BackupExportError.SerializationFailed)
            return
        }

        mutableState.value = BackupExportState.Exporting
        val writeResult = try {
            documentIo.write(sink, bytes)
        } catch (cancelled: CancellationException) {
            mutableState.value = BackupExportState.Idle
            throw cancelled
        }
        mutableState.value = when (writeResult) {
            BackupDocumentWriteResult.Success -> BackupExportState.Success(
                suggestedFileName = suggestedFileName(),
                entryCount = snapshot.entries.size,
            )
            is BackupDocumentWriteResult.Failure -> BackupExportState.Error(BackupExportError.WriteFailed)
        }
    }
}

sealed class BackupExportState {
    data object Idle : BackupExportState()

    data object Preparing : BackupExportState()

    data object Exporting : BackupExportState()

    data class Success(val suggestedFileName: String, val entryCount: Int) : BackupExportState()

    data class Error(val error: BackupExportError) : BackupExportState()
}

enum class BackupExportError {
    SnapshotFailed,
    SerializationFailed,
    WriteFailed,
}
