package com.pocketvcr.core.platform.files

import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.isDirectory
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

private const val Callers = 32
private const val Rounds = 20

/**
 * The race is in the real `mkdir`: callers that find no directory each make it, and all but the
 * first are told "File exists". No fake shows that the real call is survived.
 */
@OptIn(ExperimentalForeignApi::class)
class DirectoriesOnIosTest {
  private val root = NSTemporaryDirectory() + NSUUID().UUIDString
  private val directories = SystemDirectories(FileSystem.SYSTEM)

  @AfterTest
  fun tearDown() {
    NSFileManager.defaultManager.removeItemAtPath(root, error = null)
  }

  @Test
  fun ensure_manyCallersAndNoDirectory_noneFailsAndTheDirectoryIsThere() =
    runBlocking {
      repeat(Rounds) { round ->
        val directory = PlatformFile("$root/$round/cache/parts")

        List(Callers) { async(Dispatchers.IO) { directories.ensure(directory) } }.awaitAll()

        assertTrue(directory.isDirectory())
      }
    }
}
