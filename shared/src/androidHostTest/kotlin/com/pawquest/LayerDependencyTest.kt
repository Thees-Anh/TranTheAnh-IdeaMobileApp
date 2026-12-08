package com.pawquest

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Enforces the layer boundaries described in docs/PROJECT_STRUCTURE.md by reading every
 * production Kotlin file in commonMain, androidMain and iosMain. Both import lines and fully
 * qualified names in code (`com.pawquest.data.Foo.bar()`) count as a dependency.
 *
 * - domain: pure business rules; no data, presentation, DI, UI toolkit, platform, network or
 *   serialization code (JSON shapes belong to data/dto).
 * - data: implements domain contracts; never reaches up into presentation, DI or UI state.
 * - presentation: talks to domain use cases only, never to repositories, data or the network client.
 * - localization: translation catalog; UI that uses it lives in presentation.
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
                "androidx", "android", "org.jetbrains.compose", "platform",
                "io.github.jan", "io.ktor",
                // Wire and storage formats are data concerns: DTOs live in data/dto.
                "kotlinx.serialization",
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
        Rule(
            "presentation",
            listOf(
                "com.pawquest.data", "com.pawquest.di", "io.github.jan", "io.ktor",
                // Screens and ViewModels reach data only through domain/usecase.
                "com.pawquest.domain.repository",
            ),
        ),
        Rule("localization", listOf("com.pawquest.presentation", "com.pawquest.data", "com.pawquest.di")),
    )

    private val sourceSets = listOf("commonMain", "androidMain", "iosMain")

    /** A forbidden package used as a whole name segment, not preceded by another identifier or dot. */
    private fun pattern(prefix: String) = Regex("(?<![\\w.])" + Regex.escape(prefix) + "\\.")

    private fun srcRoot(): File =
        listOf(File("src"), File("shared/src")).firstOrNull { File(it, "commonMain").isDirectory }
            ?: fail("Cannot find shared/src from working directory ${File(".").absolutePath}")

    /** Drops comments and string literals so prose such as "see com.pawquest.data" is ignored. */
    private fun codeOnly(lines: List<String>): List<String> {
        var inBlock = false
        return lines.map { raw ->
            val out = StringBuilder()
            var i = 0
            var inString = false
            while (i < raw.length) {
                val c = raw[i]
                val next = raw.getOrNull(i + 1)
                when {
                    inBlock -> if (c == '*' && next == '/') { inBlock = false; i++ }
                    inString -> if (c == '\\') i++ else if (c == '"') inString = false
                    c == '/' && next == '/' -> break
                    c == '/' && next == '*' -> { inBlock = true; i++ }
                    c == '"' -> inString = true
                    else -> out.append(c)
                }
                i++
            }
            out.toString()
        }
    }

    @Test
    fun layersOnlyUseWhatTheirLayerAllows() {
        val src = srcRoot()
        val violations = mutableListOf<String>()
        for (rule in rules) {
            val patterns = rule.forbidden.map { it to pattern(it) }
            var scanned = 0
            for (set in sourceSets) {
                val dir = File(src, "$set/kotlin/com/pawquest/${rule.layer}")
                if (!dir.isDirectory) continue
                dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                    scanned++
                    val path = file.relativeTo(src).invariantSeparatorsPath
                    codeOnly(file.readLines()).forEachIndexed { index, line ->
                        if (line.trimStart().startsWith("package ")) return@forEachIndexed
                        for ((prefix, regex) in patterns) {
                            if (regex.containsMatchIn(line)) {
                                violations += "$path:${index + 1} uses $prefix (${rule.layer} must not): ${line.trim()}"
                            }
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

    /**
     * domain/repository is the list of contracts only. Implementations (including in-memory and
     * "unavailable" stand-ins) belong to data; policies and checks to domain/model or domain/usecase.
     */
    @Test
    fun domainRepositoryDeclaresInterfacesOnly() {
        val src = srcRoot()
        val topLevel = Regex("^(?:(?:public|internal|private|data|sealed|abstract|open|enum|value|inline)\\s+)*(class|object|fun|val|var)\\b")
        val violations = mutableListOf<String>()
        var scanned = 0
        for (set in sourceSets) {
            val dir = File(src, "$set/kotlin/com/pawquest/domain/repository")
            if (!dir.isDirectory) continue
            dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                scanned++
                val path = file.relativeTo(src).invariantSeparatorsPath
                codeOnly(file.readLines()).forEachIndexed { index, line ->
                    // Only column-0 declarations are top level; members of an interface are indented.
                    if (line.startsWith(" ") || line.startsWith("\t")) return@forEachIndexed
                    if (line.startsWith("fun interface")) return@forEachIndexed
                    topLevel.find(line)?.let { violations += "$path:${index + 1} declares a ${it.groupValues[1]}: ${line.trim()}" }
                }
            }
        }
        assertTrue(scanned > 0, "No Kotlin files found in domain/repository; the scan path is wrong")
        if (violations.isNotEmpty()) {
            fail("domain/repository must contain interfaces only:\n" + violations.joinToString("\n") { "  - $it" })
        }
    }
}
