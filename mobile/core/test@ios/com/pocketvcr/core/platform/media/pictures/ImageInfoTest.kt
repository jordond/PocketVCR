package com.pocketvcr.core.platform.media.pictures

import platform.Foundation.NSNumber
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImageInfoTest {
  private val key = "flag"

  @Test
  fun flagged_numberSetToYes_isTrue() {
    assertTrue(mapOf<Any?, Any?>(key to NSNumber(bool = true)).flagged(key))
  }

  @Test
  fun flagged_booleanTrue_isTrue() {
    assertTrue(mapOf<Any?, Any?>(key to true).flagged(key))
  }

  @Test
  fun flagged_keyAbsent_isFalse() {
    assertFalse(mapOf<Any?, Any?>().flagged(key))
  }

  @Test
  fun flagged_noInfo_isFalse() {
    assertFalse(null.flagged(key))
  }
}
