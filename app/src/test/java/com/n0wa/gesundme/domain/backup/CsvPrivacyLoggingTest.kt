package com.n0wa.gesundme.domain.backup

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class CsvPrivacyLoggingTest {
    @Test
    fun `csv import sources do not log personal values or file contents`() {
        csvSources().forEach { file ->
            val source = file.readText()
            assertFalse("${file.name} logs with android.util.Log", source.contains("android.util.Log"))
            assertFalse("${file.name} uses println", source.contains("println("))
            assertFalse("${file.name} uses Timber", source.contains("Timber"))
        }
    }

    private fun csvSources(): List<File> {
        val roots = listOf(
            File("src/main/java/com/n0wa/gesundme"),
            File("app/src/main/java/com/n0wa/gesundme"),
        )
        val root = roots.first { it.isDirectory }
        return root.walkTopDown()
            .filter { file ->
                file.isFile &&
                    file.extension == "kt" &&
                    (
                        file.name.contains("Csv") ||
                            file.name == "SettingsViewModel.kt" ||
                            file.name == "SettingsScreen.kt" ||
                            file.name == "BackupDocumentIo.kt" ||
                            file.name == "ContentResolverBackupDocuments.kt"
                        )
            }
            .toList()
            .also { files -> check(files.isNotEmpty()) }
    }
}
