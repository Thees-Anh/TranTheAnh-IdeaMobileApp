package com.pawquest

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Enforces the layer boundaries described in docs/ARCHITECTURE.md by reading the import
 * lines of every production Kotlin file in commonMain, androidMain and iosMain.
 *
 * - domain: pure business rules; no data, presentation, DI, UI toolkit, platform or network code.
 * - data: implements domain contracts; never reaches up into presentation or DI.
 * - presentation: talks to domain use cases/repositories only, never to data or the network client.
 *
 * It runs on the JVM host because commonTest has no file-system access.
 */
class LayerDependencyTest {
    private class Rule(val layer: String, val forbidden: List<String>)

    private val rules = listOf(
        Rule(
            "domain",
            listOf(
                "com.pawquest.data", "com.pawquest.presentation", "com.pawquest.di",
                "com.pawquest.localization", "com.pawquest.resources",
                "androidx.", "android.", "org.jetbrains.compose", "platform.",
                "io.github.jan", "io.ktor",
            ),
        ),
        Rule(
            "data",
            listOf(
                "com.pawquest.presentation", "com.pawquest.di",
                "com.pawquest.localization", "com.pawquest.resources",
                "androidx.compose", "org.jetbrains.compose",
            ),
        ),
        Rule("presentation", listOf("com.pawquest.data", "com.pawquest.di", "io.github.jan", "io.ktor")),
    )

    /**
     * Existing exceptions, each "relative/path.kt -> import prefix". Do not add to this list
     * to make a new violation pass; move the code to the right layer instead.
     */
    private val knownExceptions = setOf(
        // Observable offline flag uses Compose runtime state; to be replaced by a StateFlow.
        "commonMain/kotlin/com/pawquest/data/offline/OfflineCache.kt -> androidx.compose.runtime",
    )

    private val sourceSets = listOf("commonMain", "androidMain", "iosMain")

    private fun srcRoot(): File =
        listOf(File("src"), File("shared/src")).firstOrNull { File(it, "commonMain").isDirectory }
            ?: fail("Cannot find shared/src from working directory ${File(".").absolutePath}")

    @Test
    fun layersOnlyImportWhatTheirLayerAllows() {
        val src = srcRoot()
        val violations = mutableListOf<String>()
        for (rule in rules) {
            var scanned = 0
            for (set in sourceSets) {
                val dir = File(src, "$set/kotlin/com/pawquest/${rule.layer}")
                if (!dir.isDirectory) continue
                dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                    scanned++
                    val path = file.relativeTo(src).invariantSeparatorsPath
                    file.useLines { lines ->
                        lines.map { it.trim() }
                            .filter { it.startsWith("import ") }
                            .map { it.removePrefix("import ").substringBefore(" as ").trim() }
                            .forEach { imported ->
                                val hit = rule.forbidden.firstOrNull { imported.startsWith(it) } ?: return@forEach
                                val allowed = knownExceptions.any { entry ->
                                    val (p, prefix) = entry.split(" -> ")
                                    p == path && imported.startsWith(prefix)
                                }
                                if (!allowed) violations += "$path imports $imported (${rule.layer} must not use $hit)"
                            }
                    }
                }
            }
            assertTrue(scanned > 0, "No Kotlin files found for layer '${rule.layer}'; the scan paths are wrong")
        }
        if (violations.isNotEmpty()) {
            fail("Layer rule violations:\n" + violations.joinToString("\n") { "  - $it" })
        }
    }
}
