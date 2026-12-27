package com.n0wa.gesundme.data.backup

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ContentResolverBackupDocumentsTest {
    @Test
    fun `content resolver adapter round trips utf8 json without exposing uri to domain`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "backup-document.json")
        file.writeBytes(ByteArray(0))
        val uri = Uri.fromFile(file)
        val documents = ContentResolverBackupDocuments(context.contentResolver)
        val payload = """{"format":"gesundme-backup","note":"вес"}""".toByteArray(StandardCharsets.UTF_8)

        val written = documents.write(uri, payload)
        val read = documents.read(uri)

        assertEquals(BackupDocumentWriteResult.Success, written)
        assertTrue(read is BackupDocumentReadResult.Success)
        assertArrayEquals(payload, (read as BackupDocumentReadResult.Success).bytes)
        assertTrue(file.delete())
    }
}
