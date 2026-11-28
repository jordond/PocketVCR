package com.pocketvcr.core.domain.review

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

private val Now = Instant.fromEpochMilliseconds(1_795_000_000_000)

/** The least that passes every gate: two saves, the first a day ago, never asked. */
private val Eligible =
  ReviewState(saves = ReviewPolicy.MinSaves, firstSaveAt = Now - ReviewPolicy.MinTimeSinceFirstSave)

class ReviewPolicyTest {
  private fun asks(
    state: ReviewState,
    askedThisSession: Boolean = false,
  ) = shouldAskForReview(state, Now, askedThisSession)

  @Test
  fun everyGatePasses_asks() {
    assertTrue(asks(Eligible))
  }

  @Test
  fun oneSave_doesNotAsk() {
    assertFalse(asks(Eligible.copy(saves = 1)))
  }

  @Test
  fun firstSaveUnderADayAgo_doesNotAsk() {
    assertFalse(asks(Eligible.copy(firstSaveAt = Now - 23.hours)))
  }

  @Test
  fun noFirstSave_doesNotAsk() {
    assertFalse(asks(Eligible.copy(firstSaveAt = null)))
  }

  @Test
  fun askedUnder120DaysAgo_doesNotAsk() {
    assertFalse(asks(Eligible.copy(promptCount = 1, lastPromptAt = Now - 119.days)))
  }

  @Test
  fun asked120DaysAgo_asksAgain() {
    assertTrue(asks(Eligible.copy(promptCount = 1, lastPromptAt = Now - ReviewPolicy.MinTimeBetweenPrompts)))
  }

  @Test
  fun atTheLifetimeCap_doesNotAsk() {
    assertFalse(asks(Eligible.copy(promptCount = ReviewPolicy.MaxPrompts, lastPromptAt = Now - 365.days)))
  }

  @Test
  fun askedThisSession_doesNotAsk() {
    assertFalse(asks(Eligible, askedThisSession = true))
  }
}
