package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.DeckPhase
import com.pocketvcr.core.model.deck.DeckState
import com.pocketvcr.core.model.deck.ServoSettle
import com.pocketvcr.core.model.deck.Transport
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Follows the deck's own state, except for how far the tape has played, which changes with every tick and is kept out
 * of it.
 */
@Immutable
internal data class PlayerDeckState(
  val transport: Transport = Transport.Empty,
  /**
   * In whole seconds, so the screen is redrawn once a second and not on every tick.
   */
  val counter: Duration = Duration.ZERO,
  val duration: Duration = Duration.ZERO,
  val phase: DeckPhase? = null,
  val pending: DeckButton? = null,
  /**
   * Signed. Null outside picture search.
   */
  val searchRate: Float? = null,
  /**
   * Counting from 0.
   */
  val indexTarget: Int? = null,
  /**
   * Counting from 0 among the videos that play.
   */
  val part: Int = 0,
  val settle: ServoSettle? = null,
  val settleLength: Duration = Duration.ZERO,
  val settleStartedAt: ComparableTimeMark? = null,
  val frameShown: Boolean = false,
  /**
   * The picture's videos were let go of while the player was out of sight, and its first frame is not back yet.
   */
  val pictureAway: Boolean = false,
)

internal fun DeckState.shownAfter(
  before: PlayerDeckState,
  now: () -> ComparableTimeMark,
): PlayerDeckState =
  PlayerDeckState(
    transport = transport,
    counter = counter.inWholeSeconds.seconds,
    duration = duration,
    phase = phase,
    pending = pending,
    searchRate = searchRate,
    indexTarget = indexTarget,
    part = part,
    settle = settle,
    settleLength = settleLength,
    settleStartedAt = if (settle == before.settle) before.settleStartedAt else now(),
    frameShown = before.frameShown || transport.showsPicture,
    pictureAway = before.pictureAway,
  )
