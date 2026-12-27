package com.n0wa.gesundme.data.backup

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

object BackupDocumentLimits {
    const val MAX_INPUT_BYTES: Long = 10L * 1024L * 1024L
}

interface BackupDocumentSource {
    fun reportedSizeBytes(): Long?

    fun openInputStream(): InputStream?
}

interface BackupDocumentSink {
    fun openOutputStream(): OutputStream?
}

/**
 * Stream-based document I/O with a hard input-size cap.
 *
 * Size is enforced while reading, so a missing or understated provider size
 * cannot bypass [BackupDocumentLimits.MAX_INPUT_BYTES]. JSON is treated as UTF-8.
 * Streams are closed with `use`. This type does not log document names or contents.
 */
class BackupDocumentIo(private val maxBytes: Long = BackupDocumentLimits.MAX_INPUT_BYTES) {
    suspend fun read(source: BackupDocumentSource): BackupDocumentReadResult {
        val reportedSize = try {
            source.reportedSizeBytes()
        } catch (error: Exception) {
            return BackupDocumentReadResult.Failure(mapOpenError(error))
        }
        if (reportedSize != null && reportedSize > maxBytes) {
            return BackupDocumentReadResult.Failure(BackupDocumentError.InputTooLarge)
        }
        val input = try {
            source.openInputStream()
        } catch (error: Exception) {
            return BackupDocumentReadResult.Failure(mapOpenError(error))
        } ?: return BackupDocumentReadResult.Failure(BackupDocumentError.NullStream)

        return input.use { stream ->
            val bytes = try {
                readLimited(stream)
            } catch (error: Exception) {
                return@use BackupDocumentReadResult.Failure(mapReadError(error))
            } ?: return@use BackupDocumentReadResult.Failure(BackupDocumentError.InputTooLarge)
            if (!isUtf8(bytes)) {
                BackupDocumentReadResult.Failure(BackupDocumentError.MalformedUtf8)
            } else {
                BackupDocumentReadResult.Success(bytes)
            }
        }
    }

    suspend fun write(sink: BackupDocumentSink, bytes: ByteArray): BackupDocumentWriteResult {
        if (bytes.size.toLong() > maxBytes) {
            return BackupDocumentWriteResult.Failure(BackupDocumentError.OutputTooLarge)
        }
        if (!isUtf8(bytes)) {
            return BackupDocumentWriteResult.Failure(BackupDocumentError.MalformedUtf8)
        }
        val output = try {
            sink.openOutputStream()
        } catch (error: Exception) {
            return BackupDocumentWriteResult.Failure(mapWriteError(error))
        } ?: return BackupDocumentWriteResult.Failure(BackupDocumentError.NullStream)

        return output.use { stream ->
            try {
                currentCoroutineContext().ensureActive()
                stream.write(bytes)
                stream.flush()
                BackupDocumentWriteResult.Success
            } catch (error: Exception) {
                BackupDocumentWriteResult.Failure(mapWriteError(error))
            }
        }
    }

    private suspend fun readLimited(stream: InputStream): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = stream.read(buffer)
            if (read < 0) {
                break
            }
            total += read
            if (total > maxBytes) {
                return null
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun isUtf8(bytes: ByteArray): Boolean = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
        true
    } catch (_: CharacterCodingException) {
        false
    }

    private fun mapOpenError(error: Exception): BackupDocumentError {
        rethrowIfCancelled(error)
        return when (error) {
            is SecurityException -> BackupDocumentError.PermissionRevoked
            is FileNotFoundException -> BackupDocumentError.DocumentUnavailable
            is IOException -> BackupDocumentError.ReadFailed
            else -> BackupDocumentError.ProviderFailure
        }
    }

    private fun mapReadError(error: Exception): BackupDocumentError {
        rethrowIfCancelled(error)
        return when (error) {
            is SecurityException -> BackupDocumentError.PermissionRevoked
            is FileNotFoundException -> BackupDocumentError.DocumentUnavailable
            is IOException -> BackupDocumentError.ReadFailed
            else -> BackupDocumentError.ProviderFailure
        }
    }

    private fun mapWriteError(error: Exception): BackupDocumentError {
        rethrowIfCancelled(error)
        return when (error) {
            is SecurityException -> BackupDocumentError.PermissionRevoked
            is FileNotFoundException -> BackupDocumentError.DocumentUnavailable
            is IOException -> BackupDocumentError.WriteFailed
            else -> BackupDocumentError.ProviderFailure
        }
    }

    private fun rethrowIfCancelled(error: Exception) {
        if (error is CancellationException) {
            throw error
        }
    }
}

sealed class BackupDocumentReadResult {
    data class Success(val bytes: ByteArray) : BackupDocumentReadResult() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Success) return false
            return bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int = bytes.contentHashCode()
    }

    data class Failure(val error: BackupDocumentError) : BackupDocumentReadResult()
}

sealed class BackupDocumentWriteResult {
    data object Success : BackupDocumentWriteResult()

    data class Failure(val error: BackupDocumentError) : BackupDocumentWriteResult()
}

enum class BackupDocumentError {
    InputTooLarge,
    OutputTooLarge,
    NullStream,
    PermissionRevoked,
    DocumentUnavailable,
    ProviderFailure,
    ReadFailed,
    WriteFailed,
    MalformedUtf8,
}
