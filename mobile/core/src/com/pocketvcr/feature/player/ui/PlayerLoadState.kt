package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.ui.takeover.TakeoverStage
import kotlin.time.ComparableTimeMark

@Immutable
internal data class PlayerLoadState(
  val failed: Boolean = false,
  val failure: MediaError? = null,
  val wait: PlayerWait? = null,
  val takeover: TakeoverStage? = null,
  val takeoverStartedAt: ComparableTimeMark? = null,
  val ident: TapeIdent = TapeIdent.None,
  /**
   * Set once the takeover has gone. The television draws the logo from it.
   */
  val identStartedAt: ComparableTimeMark? = null,
)
