package com.n0wa.gesundme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards repository hygiene and a README that matches the live app.
 */
class RepositoryHygieneAuditTest {

    @Test
    fun `local build diagnostic files are absent from the repository root`() {
        listOf("build_error.txt", "build_errors.txt", "build_output.txt").forEach { name ->
            assertFalse(
                "$name is a local Gradle diagnostic log and must not remain in the project",
                projectFile(name).exists(),
            )
        }
    }

    @Test
    fun `gitignore excludes local IDE state, caches, local properties and build outputs`() {
        val gitignore = readProjectFile(".gitignore")

        assertTrue(gitignore.contains("local.properties"))
        assertTrue(gitignore.contains(".gradle"))
        assertTrue(gitignore.contains("/build") || gitignore.contains("**/build"))
        assertTrue(gitignore.contains(".idea"))
        assertTrue(gitignore.contains(".kotlin"))
        assertTrue(gitignore.contains("build_error.txt"))
        assertTrue(gitignore.contains("build_errors.txt"))
        assertTrue(gitignore.contains("build_output.txt"))
    }

    @Test
    fun `README uses the real clone URL and omits unsupported claims`() {
        val readme = readProjectFile("README.md")

        assertTrue(readme.contains("https://github.com/n0ah-n0wa/GesundMe.git"))
        assertFalse(readme.contains("yourusername"))
        assertFalse(readme.contains("Production Ready"))
        assertFalse(readme.contains("≥30%"))
        assertFalse(readme.contains(">=30%"))
        assertFalse(readme.contains("jacocoTestReport"))
        assertFalse(readme.contains("No linter errors or warnings"))
    }

    @Test
    fun `README documents current packages, commands and deferred features`() {
        val readme = readProjectFile("README.md")

        assertTrue(readme.contains("feature/home"))
        assertTrue(readme.contains("feature/weightentry"))
        assertTrue(readme.contains("feature/statistics"))
        assertTrue(readme.contains("feature/settings"))
        assertTrue(readme.contains("feature/entries"))
        assertTrue(readme.contains("core/design"))
        assertTrue(readme.contains("core/notification"))
        assertTrue(readme.contains("core/time"))
        assertTrue(readme.contains("core/security"))
        assertFalse(readme.contains("UseCaseModule"))
        assertFalse(readme.contains("presentation/"))

        assertTrue(readme.contains("testDebugUnitTest"))
        assertTrue(readme.contains("assembleDebug"))
        assertTrue(readme.contains(".\\gradlew.bat") || readme.contains("./gradlew"))

        assertTrue(readme.contains("nutrition", ignoreCase = true) || readme.contains("calories", ignoreCase = true))
        assertTrue(readme.contains("workout", ignoreCase = true))
        assertTrue(readme.contains("Health Connect"))
        assertTrue(
            readme.contains("not implemented", ignoreCase = true) ||
                readme.contains("deferred", ignoreCase = true) ||
                readme.contains("future", ignoreCase = true),
        )
    }

    private fun readProjectFile(relativePath: String): String {
        val file = File(projectRoot(), relativePath)
        check(file.exists()) { "Missing $relativePath from ${projectRoot().absolutePath}" }
        return file.readText()
    }

    private fun projectFile(relativePath: String): File = File(projectRoot(), relativePath)

    private fun projectRoot(): File {
        var current = File(".").canonicalFile
        repeat(6) {
            if (File(current, "settings.gradle.kts").exists() && File(current, "README.md").exists()) {
                return current
            }
            current = current.parentFile ?: return@repeat
        }
        error("Could not locate repository root from ${File(".").absolutePath}")
    }
}
