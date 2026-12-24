package com.pocketvcr.core.platform.export

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.storage.SystemDirectories
import com.pocketvcr.core.platform.storage.sweep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class ExportFolderTest {
  private val fileSystem = FileSystem.SYSTEM
  private val root: Path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "export-test-${Uuid.random()}"
  private val directory: Path = root / "exports"
  private val folder = ExportFolder(directory, SystemDirectories(FileSystem.SYSTEM), Dispatchers.IO)

  @AfterTest
  fun deleteRoot() = fileSystem.deleteRecursively(root)

  private fun write(output: VideoRef) {
    fileSystem.write((output as VideoRef.File).path.toPath()) { writeUtf8("video") }
  }

  @Test
  fun newOutput_nameWithSlashes_isASafeFileName() {
    val output = folder.newOutput("a/b\\c:d") as VideoRef.File

    assertEquals(directory / "a_b_c_d.mp4", output.path.toPath())
  }

  @Test
  fun newOutput_existingFileOfThatName_isReplaced() {
    write(folder.newOutput("tape"))

    val output = folder.newOutput("tape")

    assertFalse(fileSystem.exists((output as VideoRef.File).path.toPath()))
  }

  @Test
  fun sweep_removesEveryExport() =
    runTest {
      val first = folder.newOutput("one").also(::write)
      val second = folder.newOutput("two").also(::write)

      folder.sweep()

      assertFalse(fileSystem.exists((first as VideoRef.File).path.toPath()))
      assertFalse(fileSystem.exists((second as VideoRef.File).path.toPath()))
    }

  @Test
  fun sweep_withNoDirectory_doesNothing() = runTest { folder.sweep() }

  @Test
  fun delete_removesTheFile() =
    runTest {
      val output = folder.newOutput("one").also(::write)
      val other = folder.newOutput("two").also(::write)

      folder.delete(output)

      assertFalse(fileSystem.exists((output as VideoRef.File).path.toPath()))
      assertTrue(fileSystem.exists((other as VideoRef.File).path.toPath()))
    }

  @Test
  fun safeFileName_blankOrOnlyDots_isTheFallback() {
    assertEquals("tape", safeFileName("   "))
    assertEquals("tape", safeFileName("..."))
    assertEquals("tape", safeFileName(". . ."))
    assertEquals("tape", safeFileName("... ..."))
  }

  @Test
  fun safeFileName_leadingDotsAndSpaces_areDropped() {
    assertEquals("hidden", safeFileName(". .hidden"))
  }

  @Test
  fun safeFileName_dotInsideTheName_isKept() {
    assertEquals("Vol. 2", safeFileName("Vol. 2"))
  }

  @Test
  fun safeFileName_longName_isShortened() {
    assertEquals(100, safeFileName("a".repeat(300)).length)
  }
}
