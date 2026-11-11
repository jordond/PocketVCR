package app.bekindrewind.ui.ktx

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SharedModule = "shared"
private const val ClockOwner = "LoopPhase.kt"
private val EndlessClocks =
    listOf(
        "rememberInfiniteTransition",
        "withInfiniteAnimationFrameMillis",
        "withInfiniteAnimationFrameNanos",
    )

class LoopPhaseUsageTest {
    @Test
    fun endlessClocks_outsideLoopPhase_areNotStarted() {
        val sources = sharedSources()
        assertTrue(sources.any { it.name == ClockOwner }, "the scan did not reach $ClockOwner")

        val offenders =
            sources
                .filter { it.name != ClockOwner }
                .filter { file -> EndlessClocks.any { it in file.readText() } }
                .map { it.name }
                .sorted()

        assertEquals(emptyList(), offenders, "use rememberLoopPhase so the clock can be frozen")
    }

    private fun sharedSources(): List<File> {
        val start = File(System.getProperty("user.dir").orEmpty()).absoluteFile
        val module =
            generateSequence(start) { it.parentFile }
                .flatMap { sequenceOf(it, File(it, SharedModule)) }
                .firstOrNull { File(it, "module.yaml").isFile && File(it, "src").isDirectory && it.name == SharedModule }
        requireNotNull(module) { "no $SharedModule module above $start" }
        return module
            .listFiles { file -> file.isDirectory && (file.name == "src" || file.name.startsWith("src@")) }
            .orEmpty()
            .flatMap { root -> root.walkTopDown().filter { it.extension == "kt" }.toList() }
    }
}
