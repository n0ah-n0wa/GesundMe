package com.n0wa.gesundme.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomPersistenceAuditTest {

    @Test
    fun `schema export is enabled and version 1 schema json is present`() {
        val databaseSource = readProjectFile(
            "app/src/main/java/com/n0wa/gesundme/data/local/db/GesundMeDatabase.kt",
        )
        val schema = readProjectFile(
            "app/schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/1.json",
        )

        assertTrue(databaseSource.contains("exportSchema = true"))
        assertTrue(databaseSource.contains("version = 1"))
        assertTrue(schema.contains("\"version\": 1"))
        assertTrue(schema.contains("\"identityHash\": \"4e89482f5fd8878404e73ff65de77207\""))
        assertTrue(schema.contains("weight_entries"))
        assertTrue(schema.contains("index_weight_entries_timestamp"))
    }

    @Test
    fun `database builder does not use destructive migration fallback`() {
        val module = readProjectFile(
            "app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt",
        )

        assertFalse(module.contains("fallbackToDestructiveMigration"))
        assertTrue(module.contains("gesundme_database"))
    }

    @Test
    fun `opening the checked-in version 1 schema preserves representative entries`() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbFile = context.getDatabasePath("gesundme_schema_preserve.db")
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) {
            dbFile.delete()
        }

        createDatabaseFromCheckedInSchema(dbFile)
        insertRepresentativeEntries(dbFile)

        val room = Room.databaseBuilder(context, GesundMeDatabase::class.java, dbFile.name)
            .build()
        try {
            val entries = room.weightDao().getAll().first().sortedBy { it.id }
            assertEquals(2, entries.size)
            assertEquals(42L, entries[0].id)
            assertEquals(1_704_067_200_000L, entries[0].timestamp)
            assertEquals(81.4f, entries[0].weightKg)
            assertEquals(108L, entries[1].id)
            assertEquals(1_718_452_800_000L, entries[1].timestamp)
            assertEquals(69.75f, entries[1].weightKg)

            val loaded = room.weightDao().getById(42L)
            assertEquals(81.4f, loaded?.weightKg)
            assertEquals(1_704_067_200_000L, loaded?.timestamp)
        } finally {
            room.close()
            dbFile.delete()
        }
    }

    private fun createDatabaseFromCheckedInSchema(dbFile: File) {
        val schema = readProjectFile(
            "app/schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/1.json",
        )
        val createTable = Regex(""""createSql": "CREATE TABLE IF NOT EXISTS `\$\{TABLE_NAME\}`[^"]+"""")
            .find(schema)
            ?.value
            ?.substringAfter("\"createSql\": \"")
            ?.substringBeforeLast("\"")
            ?.replace("\${TABLE_NAME}", "weight_entries")
            ?: error("Missing table createSql")
        val createIndex = Regex(""""createSql": "CREATE INDEX IF NOT EXISTS `index_weight_entries_timestamp`[^"]+"""")
            .find(schema)
            ?.value
            ?.substringAfter("\"createSql\": \"")
            ?.substringBeforeLast("\"")
            ?.replace("\${TABLE_NAME}", "weight_entries")
            ?: error("Missing index createSql")

        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            db.execSQL(createTable)
            db.execSQL(createIndex)
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            )
            db.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '4e89482f5fd8878404e73ff65de77207')",
            )
            db.version = 1
        }
    }

    private fun insertRepresentativeEntries(dbFile: File) {
        SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                "INSERT INTO weight_entries (id, timestamp, weightKg) VALUES (42, 1704067200000, 81.4)",
            )
            db.execSQL(
                "INSERT INTO weight_entries (id, timestamp, weightKg) VALUES (108, 1718452800000, 69.75)",
            )
        }
    }

    private fun readProjectFile(relativePath: String): String {
        val candidates = listOf(
            File(relativePath),
            File("..", relativePath),
            File("C:/Workspace/GesundMe", relativePath),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Missing $relativePath from ${File(".").absolutePath}")
        return file.readText()
    }
}
