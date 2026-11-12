package app.bekindrewind.ui.ktx

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SharedModule = "shared"
private const val KodioFilePrefix = "Kodio"
private const val KodioImport = "import space.kodio"

class KodioImportsTest {
  @Test
  fun kodioImports_onlyInKodioFiles() {
    val sources = sharedSources()
    assertTrue(sources.any { it.name.startsWith(KodioFilePrefix) }, "the scan did not reach a $KodioFilePrefix file")

    val offenders =
      sources
        .filter { !it.name.startsWith(KodioFilePrefix) }
        .filter { file -> file.readLines().any { it.startsWith(KodioImport) } }
        .map { it.name }
        .sorted()

    assertEquals(emptyList(), offenders, "reach the audio library through a file named $KodioFilePrefix*")
  }

  private fun sharedSources(): List<File> {
    val start = File(System.getProperty("user.dir").orEmpty()).absoluteFile
    val module =
      generateSequence(start) { it.parentFile }
        .flatMap { sequenceOf(it, File(it, SharedModule)) }
        .firstOrNull { it.name == SharedModule && File(it, "module.yaml").isFile && File(it, "src").isDirectory }
    requireNotNull(module) { "no $SharedModule module above $start" }
    return module
      .listFiles { file -> file.isDirectory && (file.name == "src" || file.name.startsWith("src@")) }
      .orEmpty()
      .flatMap { root -> root.walkTopDown().filter { it.extension == "kt" }.toList() }
  }
}
