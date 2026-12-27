package com.n0wa.gesundme.data.backup

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.testing.FixedClockProvider
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId

class BackupExportCoordinatorTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val clock = FixedClockProvider(Instant.parse("2026-12-26T23:30:00Z"), zone)
    private val settings = TestData.userSettings(heightCm = 186, privacyEnabled = true)
    private val entries = listOf(
        WeightEntry(id = 4L, timestamp = 1_704_067_200_000L, weightKg = 80.1f),
        WeightEntry(id = 8L, timestamp = 1_704_096_000_000L, weightKg = 81.0f),
    )
    private val metadata = BackupAppMetadataDto("com.n0wa.gesundme", "1.0", 1)
    private val codec = BackupJsonCodec()

    @Test
    fun `default filename uses the local calendar date`() {
        val coordinator = coordinator()

        assertEquals("gesundme-backup-2026-12-27.json", coordinator.suggestedFileName())
    }

    @Test
    fun `successful export writes utf8 json after the stream is closed`() = runTest {
        val sink = FakeSink()
        val coordinator = coordinator()

        coordinator.export(sink)

        val state = coordinator.state.value
        assertTrue(state is BackupExportState.Success)
        val success = state as BackupExportState.Success
        assertEquals("gesundme-backup-2026-12-27.json", success.suggestedFileName)
        assertEquals(2, success.entryCount)
        assertTrue(sink.closed)
        val json = sink.text()
        val decoded = codec.decode(json)
        assertTrue(decoded is BackupDecodeResult.Success)
        val document = (decoded as BackupDecodeResult.Success).document
        assertEquals(clock.epochMillis(), document.createdAtEpochMillis)
        assertEquals(2, document.data.weightEntries.size)
        assertFalse(json.contains("privacyEnabled"))
        assertFalse(json.contains("\"id\""))
        assertFalse(success.toString().contains(json))
        assertFalse(success.toString().contains("80.1"))
    }

    @Test
    fun `snapshot failure is an error and does not write`() = runTest {
        val sink = FakeSink()
        val coordinator = coordinator(snapshotSource = FailingSnapshotSource())

        coordinator.export(sink)

        assertEquals(BackupExportState.Error(BackupExportError.SnapshotFailed), coordinator.state.value)
        assertFalse(sink.opened)
        assertFalse(coordinator.state.value is BackupExportState.Success)
    }

    @Test
    fun `serialization failure is an error and does not write`() = runTest {
        val sink = FakeSink()
        val coordinator = coordinator(encoder = FailingEncoder())

        coordinator.export(sink)

        assertEquals(BackupExportState.Error(BackupExportError.SerializationFailed), coordinator.state.value)
        assertFalse(sink.opened)
        assertFalse(coordinator.state.value is BackupExportState.Success)
    }

    @Test
    fun `write failure is an error and is not reported as success`() = runTest {
        val sink = FakeSink(writeError = IOException("disk full"))
        val coordinator = coordinator()

        coordinator.export(sink)

        assertEquals(BackupExportState.Error(BackupExportError.WriteFailed), coordinator.state.value)
        assertTrue(sink.opened)
        assertFalse(coordinator.state.value is BackupExportState.Success)
    }

    @Test
    fun `cancellation returns to idle and is not an error`() = runTest {
        val sink = FakeSink(writeError = CancellationException("cancelled"))
        val coordinator = coordinator()

        val thrown = runCatching { coordinator.export(sink) }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertEquals(BackupExportState.Idle, coordinator.state.value)
        assertFalse(coordinator.state.value is BackupExportState.Error)
        assertFalse(coordinator.state.value is BackupExportState.Success)
    }

    @Test
    fun `export can run again after success`() = runTest {
        val first = FakeSink()
        val second = FakeSink()
        val coordinator = coordinator()

        coordinator.export(first)
        coordinator.export(second)

        assertTrue(coordinator.state.value is BackupExportState.Success)
        assertTrue(first.closed)
        assertTrue(second.closed)
        assertEquals(first.text(), second.text())
    }

    @Test
    fun `export can run again after failure`() = runTest {
        val coordinator = coordinator()
        coordinator.export(FakeSink(writeError = IOException("full")))
        val retry = FakeSink()

        coordinator.export(retry)

        assertTrue(coordinator.state.value is BackupExportState.Success)
        assertTrue(retry.closed)
        assertTrue(retry.text().contains("gesundme-backup"))
    }

    private fun coordinator(
        snapshotSource: BackupExportSnapshotSource = FakeSnapshotSource(entries, settings),
        encoder: BackupDocumentEncoder = codec,
    ): BackupExportCoordinator = BackupExportCoordinator(
        snapshotSource = snapshotSource,
        encoder = encoder,
        clock = clock,
        appMetadata = metadata,
    )

    private class FakeSnapshotSource(private val entries: List<WeightEntry>, private val settings: UserSettings) :
        BackupExportSnapshotSource {
        override suspend fun read(): BackupExportSnapshot = BackupExportSnapshot(entries, settings)
    }

    private class FailingSnapshotSource : BackupExportSnapshotSource {
        override suspend fun read(): BackupExportSnapshot = error("snapshot unavailable")
    }

    private class FailingEncoder : BackupDocumentEncoder {
        override fun encodeToUtf8(document: BackupDocumentDto): ByteArray = error("encode failed")
    }

    private class FakeSink(private val writeError: Exception? = null) : BackupDocumentSink {
        private val buffer = ByteArrayOutputStream()
        var opened = false
        var closed = false

        fun text(): String = buffer.toString(StandardCharsets.UTF_8)

        override fun openOutputStream(): OutputStream {
            opened = true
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
