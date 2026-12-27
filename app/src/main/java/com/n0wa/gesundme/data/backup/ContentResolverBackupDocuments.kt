package com.n0wa.gesundme.data.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.InputStream
import java.io.OutputStream

/**
 * Android SAF/`ContentResolver` adapter. [Uri] stays in the data layer and is
 * never stored as a preference or passed into domain types.
 */
class ContentResolverBackupDocuments(private val contentResolver: ContentResolver, private val io: BackupDocumentIo = BackupDocumentIo()) {
    suspend fun read(uri: Uri): BackupDocumentReadResult = io.read(ContentResolverDocumentSource(contentResolver, uri))

    suspend fun write(uri: Uri, bytes: ByteArray): BackupDocumentWriteResult =
        io.write(ContentResolverDocumentSink(contentResolver, uri), bytes)

    fun sink(uri: Uri): BackupDocumentSink = ContentResolverDocumentSink(contentResolver, uri)
}

internal class ContentResolverDocumentSource(private val contentResolver: ContentResolver, private val uri: Uri) : BackupDocumentSource {
    override fun reportedSizeBytes(): Long? {
        contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) {
                return null
            }
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index < 0 || cursor.isNull(index)) {
                return null
            }
            return cursor.getLong(index)
        }
        return null
    }

    override fun openInputStream(): InputStream? = contentResolver.openInputStream(uri)
}

internal class ContentResolverDocumentSink(private val contentResolver: ContentResolver, private val uri: Uri) : BackupDocumentSink {
    override fun openOutputStream(): OutputStream? = contentResolver.openOutputStream(uri)
}
