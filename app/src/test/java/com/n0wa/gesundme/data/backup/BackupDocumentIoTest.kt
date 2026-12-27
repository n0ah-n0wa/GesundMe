package com.n0wa.gesundme.data.backup

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

class BackupDocumentIoTest {
    private val io = BackupDocumentIo(maxBytes = 16)

    @Test
    fun `named limit is ten mebibytes`() {
        assertEquals(10L * 1024L * 1024L, BackupDocumentLimits.MAX_INPUT_BYTES)
    }

    @Test
    fun `utf8 json round trips through fakes`() = runTest {
        val payload = """{"n":"вес"}""".toByteArray(StandardCharsets.UTF_8)
        val sink = FakeSink()

        val written = io.write(sink, payload)
        val read = io.read(FakeSource(sink.bytes()))

        assertEquals(BackupDocumentWriteResult.Success, written)
        assertTrue(read is BackupDocumentReadResult.Success)
        assertArrayEquals(payload, (read as BackupDocumentReadResult.Success).bytes)
        assertTrue(sink.closed)
    }

    @Test
    fun `stream larger than limit is rejected even when reported size is smaller`() = runTest {
        val oversized = ByteArray(17) { 'a'.code.toByte() }
        val result = io.read(FakeSource(oversized, reportedSizeBytes = 4L))

        assertEquals(BackupDocumentError.InputTooLarge, (result as BackupDocumentReadResult.Failure).error)
    }

    @Test
    fun `reported size above limit is rejected`() = runTest {
        val result = io.read(FakeSource(ByteArray(4), reportedSizeBytes = 17L))

        assertEquals(BackupDocumentError.InputTooLarge, (result as BackupDocumentReadResult.Failure).error)
    }

    @Test
    fun `null input stream is a typed error`() = runTest {
        val result = io.read(FakeSource(bytes = null))

        assertEquals(BackupDocumentError.NullStream, (result as BackupDocumentReadResult.Failure).error)
    }

    @Test
    fun `null output stream is a typed error`() = runTest {
        val result = io.write(FakeSink(openNull = true), byteArrayOf(1))

        assertEquals(BackupDocumentError.NullStream, (result as BackupDocumentWriteResult.Failure).error)
    }

    @Test
    fun `revoked uri security exception is permission revoked`() = runTest {
        val result = io.read(FakeSource(ByteArray(2), openError = SecurityException("revoked")))

        assertEquals(BackupDocumentError.PermissionRevoked, (result as BackupDocumentReadResult.Failure).error)
    }

    @Test
    fun `missing document is unavailable`() = runTest {
        val result = io.read(FakeSource(ByteArray(2), openError = FileNotFoundException("gone")))

        assertEquals(BackupDocumentError.DocumentUnavailable, (result as BackupDocumentReadResult.Failure).error)
    }

    @Test
    fun `provider exception is typed`() = runTest {
        val result = io.read(FakeSource(ByteArray(2), openError = IllegalStateException("provider")))

        assertEquals(BackupDocumentError.ProviderFailure, (result as BackupDocumentReadResult.Failure).error)
    }

    @Test
    fun `read failure is typed`() = runTest {
        val result = io.read(FakeSource(ByteArray(4), readError = IOException("disk")))

        assertEquals(BackupDocumentError.ReadFailed, (result as BackupDocumentReadResult.Failure).error)
    }

    @Test
    fun `write failure is typed`() = runTest {
        val result = io.write(FakeSink(writeError = IOException("full")), byteArrayOf(1, 2))

        assertEquals(BackupDocumentError.WriteFailed, (result as BackupDocumentWriteResult.Failure).error)
    }

    @Test
    fun `malformed utf8 is rejected`() = runTest {
        val result = io.read(FakeSource(byteArrayOf(0x7B, 0xFF.toByte(), 0x7D)))

        assertEquals(BackupDocumentError.MalformedUtf8, (result as BackupDocumentReadResult.Failure).error)
    }

    @Test
    fun `cancellation is rethrown and stream is closed`() = runTest {
        val source = FakeSource(ByteArray(4), readError = CancellationException("cancelled"))

        val thrown = runCatching { io.read(source) }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertTrue(source.closed)
    }

    @Test
    fun `write larger than limit is rejected`() = runTest {
        val sink = FakeSink()
        val result = io.write(sink, ByteArray(17))

        assertEquals(BackupDocumentError.OutputTooLarge, (result as BackupDocumentWriteResult.Failure).error)
        assertFalse(sink.opened)
    }

    private class FakeSource(
        private val bytes: ByteArray?,
        private val reportedSizeBytes: Long? = bytes?.size?.toLong(),
        private val openError: Exception? = null,
        private val readError: Exception? = null,
    ) : BackupDocumentSource {
        var closed = false

        override fun reportedSizeBytes(): Long? = reportedSizeBytes

        override fun openInputStream(): InputStream? {
            openError?.let { throw it }
            val payload = bytes ?: return null
            return object : ByteArrayInputStream(payload) {
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    readError?.let { throw it }
                    return super.read(b, off, len)
                }

                override fun close() {
                    closed = true
                    super.close()
                }
            }
        }
    }

    private class FakeSink(private val openNull: Boolean = false, private val writeError: Exception? = null) : BackupDocumentSink {
        private val buffer = ByteArrayOutputStream()
        var closed = false
        var opened = false

        fun bytes(): ByteArray = buffer.toByteArray()

        override fun openOutputStream(): OutputStream? {
            opened = true
            if (openNull) {
                return null
            }
            return object : OutputStream() {
                override fun write(b: Int) {
                    writeError?.let { throw it }
                    buffer.write(b)
                }

                override fun write(b: ByteArray, off: Int, len: Int) {
                    writeError?.let { throw it }
                    buffer.write(b, off, len)
                }

                override fun close() {
                    closed = true
                    super.close()
                }
            }
        }
    }
}
