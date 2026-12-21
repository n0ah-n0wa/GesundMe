package com.n0wa.gesundme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the GitHub Actions quality gates required for pull requests and main.
 */
class CiWorkflowAuditTest {

    @Test
    fun `workflow file exists and is the only CI workflow`() {
        val workflowsDir = File(projectRoot(), ".github/workflows")
        assertTrue("Missing .github/workflows", workflowsDir.isDirectory)

        val workflows = workflowsDir.listFiles { file ->
            file.isFile && (file.extension == "yml" || file.extension == "yaml")
        }.orEmpty()
        assertTrue("Expected exactly one CI workflow, found ${workflows.map { it.name }}", workflows.size == 1)
    }

    @Test
    fun `workflow triggers on pull requests and pushes to main`() {
        val workflow = readWorkflow()

        assertTrue(workflow.contains("pull_request"))
        assertTrue(workflow.contains("push"))
        assertTrue(workflow.contains("main"))
    }

    @Test
    fun `workflow validates the wrapper and runs required Gradle quality gates`() {
        val workflow = readWorkflow()

        assertTrue(
            workflow.contains("wrapper-validation") ||
                workflow.contains("validate-wrappers") ||
                workflow.contains("gradle/actions/setup-gradle"),
        )
        assertTrue(workflow.contains("./gradlew --no-daemon ktlintCheck") || workflow.contains("ktlintCheck"))
        assertTrue(workflow.contains("./gradlew --no-daemon testDebugUnitTest"))
        assertTrue(workflow.contains("./gradlew --no-daemon lintDebug"))
        assertTrue(workflow.contains("./gradlew --no-daemon assembleDebug"))
        assertTrue(workflow.contains("./gradlew --no-daemon assembleRelease"))
        assertFalse(workflow.contains("continue-on-error"))
    }

    @Test
    fun `workflow uses JDK 17, pins actions and uploads reports`() {
        val workflow = readWorkflow()

        assertTrue(workflow.contains("java-version") && workflow.contains("17"))
        assertTrue(workflow.contains("actions/checkout@"))
        assertTrue(workflow.contains("actions/setup-java@"))
        assertTrue(workflow.contains("actions/upload-artifact@"))
        assertTrue(workflow.contains("testDebugUnitTest") && workflow.contains("reports"))
        assertTrue(workflow.contains("lint"))
        assertFalse(workflow.contains("secrets."))
    }

    @Test
    fun `ktlint is configured as the project formatter`() {
        val rootBuild = readProjectFile("build.gradle.kts")
        val appBuild = readProjectFile("app/build.gradle.kts")
        val versions = readProjectFile("gradle/libs.versions.toml")

        val configured = listOf(rootBuild, appBuild, versions).any { text ->
            text.contains("ktlint")
        }
        assertTrue("ktlint must be configured in Gradle", configured)
        assertTrue(File(projectRoot(), ".editorconfig").exists())
    }

    @Test
    fun `README CI instructions match the workflow when present`() {
        val readme = readProjectFile("README.md")
        if (!readme.contains("GitHub Actions") && !readme.contains("CI")) {
            return
        }

        assertTrue(readme.contains("testDebugUnitTest"))
        assertTrue(readme.contains("lintDebug"))
        assertTrue(readme.contains("assembleDebug"))
        assertTrue(readme.contains("assembleRelease"))
        assertTrue(readme.contains("ktlintCheck"))
    }

    private fun readWorkflow(): String {
        val workflowsDir = File(projectRoot(), ".github/workflows")
        val workflow = workflowsDir.listFiles { file ->
            file.isFile && (file.extension == "yml" || file.extension == "yaml")
        }?.singleOrNull() ?: error("CI workflow is missing")
        return workflow.readText()
    }

    private fun readProjectFile(relativePath: String): String {
        val file = File(projectRoot(), relativePath)
        check(file.exists()) { "Missing $relativePath from ${projectRoot().absolutePath}" }
        return file.readText()
    }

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
