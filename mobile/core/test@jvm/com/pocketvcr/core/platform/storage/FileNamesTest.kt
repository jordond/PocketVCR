package com.pocketvcr.core.platform.storage

import io.github.vinceglb.filekit.PlatformFile
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class FileNamesTest {
  @Test
  fun fileNameOf_aPath_isWhatFollowsTheLastSeparator() {
    assertEquals("a@600.jpg", fileNameOf("/var/cache/parts/a@600.jpg"))
    assertEquals("copy.part.mp4", fileNameOf("C:\\Users\\me\\copies\\copy.part.mp4"))
  }

  @Test
  fun fileNameOf_aDirectoryWrittenWithItsSeparator_isTheDirectory() {
    assertEquals("parts", fileNameOf("/var/cache/parts/"))
  }

  @Test
  fun fileNameOf_aBareName_isThatName() {
    assertEquals("tape.mp4", fileNameOf("tape.mp4"))
  }

  @Test
  fun fileNameOf_nothingButSeparators_isEmpty() {
    assertEquals("", fileNameOf("/"))
    assertEquals("", fileNameOf(""))
  }

  @Test
  fun fileName_ofAFile_isItsName() {
    assertEquals("a b.mp4", PlatformFile(File("/tmp/kept videos/a b.mp4")).fileName)
  }
}
