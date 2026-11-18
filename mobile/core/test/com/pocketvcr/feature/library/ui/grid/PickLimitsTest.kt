package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.ui.components.taping.TapingCount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PickLimitsTest {
  @Test
  fun picksBeingTaped_areNotCountedOnTopOfTheShelfThatHoldsThem() {
    val picks = List(3) { DeviceVideoId("pick-$it") }
    val state = VideoGridModel.State(picked = picks, shelfVideos = 6, taping = TapingCount.Start)

    assertEquals(6, state.limits.count)
  }

  @Test
  fun aMember_countsAgainstTheTapesLimit() {
    val limits = PickLimits(onTape = 0, picked = 3, guestShelf = null)

    assertEquals(PickBound.Tape, limits.bound)
    assertEquals(3, limits.count)
    assertEquals(TapeLimits.MostVideos, limits.limit)
    assertEquals(9, limits.left)
    assertEquals(9, limits.room)
  }

  @Test
  fun aTapeThatHoldsSome_startsTheCountFromThem() {
    val limits = PickLimits(onTape = 4, picked = 2, guestShelf = null)

    assertEquals(6, limits.count)
    assertEquals(6, limits.left)
  }

  @Test
  fun aGuestNearTheShelfLimit_countsTheShelfWhichIsTighter() {
    val limits = PickLimits(onTape = 0, picked = 2, guestShelf = 4)

    assertEquals(PickBound.Shelf, limits.bound)
    assertEquals(6, limits.count)
    assertEquals(GuestLimits.ShelfVideos, limits.limit)
    assertEquals(0, limits.left)
    assertTrue(limits.shelfFull)
    assertFalse(limits.tapeFull)
  }

  @Test
  fun aGuestWithAnEmptyShelf_stillCountsTheShelfBecauseSixIsNearerThanTwelve() {
    assertEquals(PickBound.Shelf, PickLimits(0, 1, 0).bound)
  }

  @Test
  fun aGuestOnAFullTape_hasTheTapeAsTheTighterLimitOnlyWhenTheShelfHasMoreRoom() {
    val limits = PickLimits(onTape = TapeLimits.MostVideos - 1, picked = 1, guestShelf = 0)

    // The shelf has 5 left and the tape none.
    assertEquals(PickBound.Tape, limits.bound)
    assertTrue(limits.tapeFull)
    assertFalse(limits.shelfFull)
    assertEquals(0, limits.room)
  }

  @Test
  fun aTie_goesToTheShelf() {
    val limits = PickLimits(onTape = TapeLimits.MostVideos - 2, picked = 0, guestShelf = GuestLimits.ShelfVideos - 2)

    assertEquals(PickBound.Shelf, limits.bound)
  }

  @Test
  fun aShelfAlreadyOverTheLimit_hasNoRoomAndNothingNegativeIsShown() {
    val limits = PickLimits(onTape = 0, picked = 0, guestShelf = 9)

    assertEquals(0, limits.left)
    assertEquals(0, limits.room)
    assertTrue(limits.shelfFull)
  }
}
