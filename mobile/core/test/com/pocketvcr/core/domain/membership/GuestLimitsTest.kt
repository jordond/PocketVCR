package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.platform.media.ExportQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuestLimitsTest {
  private val guest = Standing()
  private val member = Standing(hasCard = true)

  @Test
  fun canAddTape_guestBelowTheLimit_isTrue() {
    assertTrue(guest.canAddTape(GuestLimits.ShelfTapes - 1))
  }

  @Test
  fun canAddTape_guestAtTheLimit_isFalse() {
    assertFalse(guest.canAddTape(GuestLimits.ShelfTapes))
  }

  @Test
  fun canAddTape_guestOverTheLimit_isFalse() {
    assertFalse(guest.canAddTape(GuestLimits.ShelfTapes + 3))
  }

  @Test
  fun canAddTape_memberOverTheLimit_isTrue() {
    assertTrue(member.canAddTape(GuestLimits.ShelfTapes + 3))
  }

  @Test
  fun allowsQuality_guest_isEverythingUpToTheLimit() {
    assertEquals(
      listOf(ExportQuality.P480, ExportQuality.P720),
      ExportQuality.entries.filter { guest.allows(it) },
    )
  }

  @Test
  fun allowsQuality_member_isEverything() {
    assertTrue(ExportQuality.entries.all { member.allows(it) })
  }

  @Test
  fun allowsShape_guest_isTheOriginalOnly() {
    assertEquals(listOf(PictureShape.Original), PictureShape.entries.filter { guest.allows(it) })
  }

  @Test
  fun allowsShape_member_isEverything() {
    assertTrue(PictureShape.entries.all { member.allows(it) })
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
