package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private const val Callers = 16

class DirectoriesTest {
  private val root = createTempDirectory("directories").toFile()
  private val directory = File(root, "cache/parts")
  private val files = OverlappingFileSystem()
  private val directories = files.directories

  @AfterTest
  fun tearDown() {
    root.deleteRecursively()
  }

  @Test
  fun ensure_manyCallersAndNoDirectory_noneFailsAndTheDirectoryIsThere() {
    val failures =
      runBlocking {
        withTimeout(10.seconds) {
          List(Callers) {
            async(Dispatchers.IO) { runCatching { directories.ensure(PlatformFile(directory)) }.exceptionOrNull() }
          }.awaitAll().filterNotNull()
        }
      }

    assertEquals(emptyList(), failures)
    assertTrue(directory.isDirectory)
    assertTrue(files.madeTooLate > 0, "the callers did not race")
  }

  @Test
  fun ensure_aDirectoryThatIsThere_makesNothing() {
    directory.mkdirs()

    directories.ensure(PlatformFile(directory))

    assertEquals(0, files.makes)
  }

  @Test
  fun ensure_aFileHasTheDirectorysName_throws() {
    directory.parentFile.mkdirs()
    directory.writeText("not a directory")

    assertFailsWith<IOException> { directories.ensure(PlatformFile(directory)) }
    assertTrue(directory.isFile)
  }

  @Test
  fun ensure_aLinkToADirectory_isTakenAsTheDirectory() {
    val real = File(root, "real").apply { mkdirs() }
    directory.parentFile.mkdirs()
    Files.createSymbolicLink(directory.toPath(), real.toPath())

    directories.ensure(PlatformFile(directory))

    assertTrue(directory.isDirectory)
  }

  @Test
  fun ensure_aLinkToAFile_throws() {
    val real = File(root, "real").apply { writeText("not a directory") }
    directory.parentFile.mkdirs()
    Files.createSymbolicLink(directory.toPath(), real.toPath())

    assertFailsWith<IOException> { directories.ensure(PlatformFile(directory)) }
  }

  @Test
  fun ensure_aFileIsInTheWayAbove_throws() {
    directory.parentFile.parentFile.mkdirs()
    directory.parentFile.writeText("not a directory")

    assertFailsWith<IOException> { directories.ensure(PlatformFile(directory)) }
    assertFalse(directory.exists())
  }
}
