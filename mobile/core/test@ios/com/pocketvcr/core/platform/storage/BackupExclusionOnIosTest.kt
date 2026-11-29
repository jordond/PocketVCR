package com.pocketvcr.core.platform.storage

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The mark is the file system's, so only the real call shows it is set.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class BackupExclusionOnIosTest {
  private val path = NSTemporaryDirectory() + NSUUID().UUIDString + ".json"

  @AfterTest
  fun tearDown() {
    NSFileManager.defaultManager.removeItemAtPath(path, error = null)
  }

  private fun excluded(): Boolean? =
    memScoped {
      val value = alloc<ObjCObjectVar<Any?>>()
      NSURL.fileURLWithPath(path).getResourceValue(value.ptr, forKey = NSURLIsExcludedFromBackupKey, error = null)
      (value.value as? NSNumber)?.boolValue
    }

  @Test
  fun excludeFromBackup_aFile_isMarked() {
    NSFileManager.defaultManager.createFileAtPath(path, contents = null, attributes = null)
    assertEquals(false, excluded())

    assertTrue(excludeFromBackup(path))

    assertEquals(true, excluded())
  }

  @Test
  fun excludeFromBackup_noFile_saysSo() {
    assertFalse(excludeFromBackup(path))
  }
}
