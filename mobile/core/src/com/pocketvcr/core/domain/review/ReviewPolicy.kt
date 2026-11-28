package com.pocketvcr.core.domain.review

import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * When the app may ask the store for a rating. The store keeps a quota of its own, so
 * passing these is the least that must be true, not a promise the dialog shows.
 */
object ReviewPolicy {
  /** The first copy is often a try-out. A second shows the user came back to it. */
  const val MinSaves = 2

  const val MaxPrompts = 4

  val MinTimeSinceFirstSave = 1.days

  val MinTimeBetweenPrompts = 120.days

  /** The dialog lands on the tape, not over the export screen as it leaves. */
  val AfterCloseDelay = 600.milliseconds
}

/** What the prompt has counted and spent, kept across launches. */
@Serializable
data class ReviewState(
  /** Copies saved to the gallery or to a file. */
  val saves: Int = 0,
  val firstSaveAt: Instant? = null,
  val promptCount: Int = 0,
  val lastPromptAt: Instant? = null,
)

/** [state] is the state with the save that asks already counted. */
fun shouldAskForReview(
  state: ReviewState,
  now: Instant,
  askedThisSession: Boolean,
): Boolean {
  if (askedThisSession) return false
  if (state.promptCount >= ReviewPolicy.MaxPrompts) return false
  if (state.saves < ReviewPolicy.MinSaves) return false
  val firstSave = state.firstSaveAt ?: return false
  if (now - firstSave < ReviewPolicy.MinTimeSinceFirstSave) return false
  val lastPrompt = state.lastPromptAt ?: return true
  return now - lastPrompt >= ReviewPolicy.MinTimeBetweenPrompts
}
