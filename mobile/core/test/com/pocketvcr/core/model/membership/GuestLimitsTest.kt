package com.pocketvcr.core.model.membership

import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.core.model.export.ExportQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuestLimitsTest {
  private val guest = Standing()
  private val member = Standing(hasCard = true)

  @Test
  fun allowsQuality_guest_isEverythingUpToTheLimit() {
    assertEquals(
      listOf(ExportQuality.P480, ExportQuality.P720, ExportQuality.P1080),
      ExportQuality.entries.filter { guest.allows(it) },
    )
  }

  @Test
  fun allowsQuality_member_isEverything() {
    assertTrue(ExportQuality.entries.all { member.allows(it) })
  }

  @Test
  fun allowsIcon_guest_isRentalOnly() {
    assertEquals(listOf(AppIcon.Rental), AppIcon.entries.filter { guest.allows(it) })
  }

  @Test
  fun allowsIcon_member_isEverything() {
    assertTrue(AppIcon.entries.all { member.allows(it) })
  }

  @Test
  fun watermarked_guest_isTrue() {
    assertTrue(guest.watermarked)
  }

  @Test
  fun watermarked_member_isFalse() {
    assertFalse(member.watermarked)
  }
}
