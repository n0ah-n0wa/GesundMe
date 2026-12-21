package com.n0wa.gesundme.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Documents the current backup behavior without changing it.
 *
 * allowBackup remains true. The checked-in backup and data-extraction files are
 * still the Android Studio sample templates with no include/exclude rules.
 * That means the platform default backup set is used. Whether weight history
 * and settings should stay in cloud backup is an open product decision.
 */
class BackupRulesAuditTest {

    @Test
    fun `manifest keeps backup enabled and points at the existing rule files`() {
        val manifest = readProjectFile("app/src/main/AndroidManifest.xml")

        assertTrue(manifest.contains("android:allowBackup=\"true\""))
        assertTrue(manifest.contains("android:fullBackupContent=\"@xml/backup_rules\""))
        assertTrue(manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))
    }

    @Test
    fun `backup rule files remain the unmodified sample templates`() {
        val backupRules = readProjectFile("app/src/main/res/xml/backup_rules.xml")
        val extractionRules = readProjectFile("app/src/main/res/xml/data_extraction_rules.xml")

        assertTrue(backupRules.contains("<full-backup-content>"))
        assertTrue(backupRules.contains("Sample backup rules file"))
        assertTrue(backupRules.contains("<!--"))
        assertTrue(extractionRules.contains("<data-extraction-rules>"))
        assertTrue(extractionRules.contains("Sample data extraction rules file"))
        assertTrue(extractionRules.contains("<!-- TODO: Use <include> and <exclude>"))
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
