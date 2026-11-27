package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.feature.trim.ui.components.TrimScale
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The gauge is laid out in every phase, from what the State offers, so each State the model offers
 * has to give the bar places that are numbers: one that is not cannot be laid out.
 */
internal class TrimModelGaugeTest : TrimModelTestBase() {
  /** Where the bar puts the picture's place, the part's two ends and the two tabs, as it stretches to the close-up. */
  private fun placesAlongTheBar(state: TrimModel.State): List<Float> =
    listOf(0f, 0.5f, 1f).flatMap { zoom ->
      val scale = TrimScale.of(state.draft.length, state.windowStart, zoom)
      listOf(state.place, state.draft.from, state.draft.to, state.draft.at(Tab.Start), state.draft.at(Tab.End))
        .map(scale::along)
    }

  private fun assertCanBeLaidOut(state: TrimModel.State) {
    val places = placesAlongTheBar(state)

    assertTrue(places.all { it.isFinite() && it in 0f..1f }, "places along the bar: $places")
  }

  @Test
  fun state_beforeAnythingIsOpened_givesTheBarPlacesThatAreNumbers() =
    test {
      val model = TrimModel(repository, opening(), TapePlayerFactory { player }, NoAnalytics)

      assertEquals(Phase.Opening, model.state.value.phase)
      assertEquals(Duration.ZERO, model.state.value.length)
      assertCanBeLaidOut(model.state.value)
    }

  @Test
  fun state_beforeTheLengthIsKnown_putsTheMarkerAndTheTabsAtTheStartOfTheBar() =
    test {
      val made = shelve(copied = false)
      prepare.copyGate = CompletableDeferred()

      val state = open(made).state.value

      assertIs<Phase.Preparing>(state.phase)
      assertEquals(Duration.ZERO, state.length)
      assertCanBeLaidOut(state)
      assertTrue(placesAlongTheBar(state).take(5).all { it == 0f })
    }

  @Test
  fun state_videoUnderTwoSeconds_givesTheBarPlacesThatAreNumbers() =
    test {
      val state = open(shelve(length = 1.seconds)).state.value

      assertIs<Phase.TooShort>(state.phase)
      assertCanBeLaidOut(state)
    }

  @Test
  fun state_videoGone_givesTheBarPlacesThatAreNumbers() =
    test {
      val made = shelve()
      access.gone = setOf(made.parts[0].video)

      val state = open(made).state.value

      assertIs<Phase.Unavailable>(state.phase)
      assertCanBeLaidOut(state)
    }

  @Test
  fun state_copyCannotBeMade_givesTheBarPlacesThatAreNumbers() =
    test {
      val made = shelve(copied = false)
      prepare.copyResult = CopyOutcome.Failed(MediaError.NoSpace)

      val state = open(made).state.value

      assertIs<Phase.Failed>(state.phase)
      assertCanBeLaidOut(state)
    }

  @Test
  fun state_ready_putsTheMarkerAndTheTabsWhereTheyAreInTheVideo() =
    test {
      val state = open(shelve(), at = 60.seconds).state.value
      val scale = TrimScale.of(state.length, state.windowStart, zoom = 0f)

      assertEquals(Phase.Ready, state.phase)
      assertCanBeLaidOut(state)
      assertEquals(0.25f, scale.along(state.place))
      assertEquals(0f, scale.along(state.draft.at(Tab.Start)))
    }

  /** The close-up's samples make pictures, which a test on the JVM has no Skia for. */
  @Test
  fun samples_everyStateTheDesignDrawsWithoutPictures_givesTheBarPlacesThatAreNumbers() {
    (TrimSample.entries - setOf(TrimSample.Fine, TrimSample.Reduced))
      .forEach { sample -> assertCanBeLaidOut(trimState(sample)) }
  }
}
