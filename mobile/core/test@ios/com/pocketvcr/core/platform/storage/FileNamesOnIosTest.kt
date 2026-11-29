package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

private const val Readers = 8
private const val Reads = 2_000

/**
 * FileKit's `name` is `basename(3)` here, which shares one buffer between threads, as two sweeps reading names hit.
 */
class FileNamesOnIosTest {
  @Test
  fun fileName_readFromManyThreadsAtOnce_isAlwaysTheFilesOwn() =
    runBlocking {
      val wrong =
        List(Readers) { reader ->
          async(Dispatchers.IO) {
            val name = "reader-$reader-of-$Readers.mp4"
            val file = PlatformFile("/var/mobile/copies/$name")
            (1..Reads).count { file.fileName != name }
          }
        }.awaitAll()

      assertEquals(List(Readers) { 0 }, wrong)
    }
}
