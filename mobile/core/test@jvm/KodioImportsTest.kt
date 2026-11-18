package com.pocketvcr.ui.ktx

import com.pocketvcr.kotlinSources
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

  private fun sharedSources(): List<File> = kotlinSources()
}
