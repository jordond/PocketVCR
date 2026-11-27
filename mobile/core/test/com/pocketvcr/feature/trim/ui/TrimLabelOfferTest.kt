package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.FakeFitParts
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.asLabelSource
import com.pocketvcr.core.platform.media.FakePartPictures
import com.pocketvcr.core.platform.media.FakeTapeLabels
import com.pocketvcr.feature.library.domain.DefaultPartRemovals
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import com.pocketvcr.feature.library.ui.contents.LabelOffer
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/**
 * Cutting the first video's start from the trim screen reaches the list under it as a change to
 * the tape, which is what makes it offer the label again.
 */
internal class TrimLabelOfferTest : TrimModelTestBase() {
  private fun TestScope.contentsOf(made: Tape): TapeContentsModel {
    val contents =
      TapeContentsModel(
        repository,
        DefaultTapeAvailability(access),
        FakeFitParts(),
        prepare,
        FakePartPictures(),
        FakeMembershipRepository(Standing(hasCard = true)),
        FakeTapeLabels(),
        DefaultPartRemovals(repository, prepare, backgroundScope),
        NoAnalytics,
      )
    contents.open(made.id)
    runCurrent()
    return contents
  }

  @Test
  fun keep_firstVideosStartCut_theListOffersTheLabelAgain() =
    test {
      val made = shelve(count = 2)
      repository.setLabelSource(made.id, made.parts.first().asLabelSource())
      val contents = contentsOf(made)
      val model = open(made, index = 0, at = 20.seconds)
      model.stamp(Tab.Start)

      model.keep()
      runCurrent()

      assertEquals(LabelOffer.OldStart, contents.state.value.offers.label)
    }

  @Test
  fun keep_aLaterVideosStartCut_theListOffersNothing() =
    test {
      val made = shelve(count = 2)
      repository.setLabelSource(made.id, made.parts.first().asLabelSource())
      val contents = contentsOf(made)
      val model = open(made, index = 1, at = 20.seconds)
      model.stamp(Tab.Start)

      model.keep()
      runCurrent()

      assertNull(contents.state.value.offers.label)
    }
}
