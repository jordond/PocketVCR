package com.pocketvcr.core.platform.files

import com.pocketvcr.appModules
import com.pocketvcr.kotlinSources
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val HelperFile = "FileNames.kt"
private const val FileKitPackage = "io.github.vinceglb.filekit"

/** What reads a name or a parent through kotlinx-io, makes a directory with it, or hands out its path to do either. */
private val ForbiddenImports =
  listOf("name", "nameWithoutExtension", "extension", "parent", "createDirectories", "toKotlinxIoPath")
    .map { "import $FileKitPackage.$it" }
    .toSet()
private const val KotlinxIoFiles = "import kotlinx.io.files."

/**
 * On iOS kotlinx-io reads a path's name with `basename(3)` and its parent with `dirname(3)`, which
 * share one buffer between threads, and its `createDirectories` fails when two callers make one
 * directory. FileKit's `name`, `parent()` and `createDirectories` are those, so the app reads a
 * name with `fileName` and makes a directory with `Directories`.
 */
class FileNameReadsTest {
  @Test
  fun fileKitNamesParentsAndDirectories_areNotUsedInTheApp() {
    val sources = appSources()
    assertTrue(sources.any { it.name == HelperFile }, "the scan did not reach $HelperFile")

    val offenders =
      sources
        .filter { file ->
          file.readLines().map(String::trim).any { it in ForbiddenImports || it.startsWith(KotlinxIoFiles) }
        }.map { it.name }
        .sorted()

    assertEquals(emptyList(), offenders, "read a name with fileName and make a directory with Directories")
  }

  private fun appSources(): List<File> = appModules().flatMap(::kotlinSources)
}
