package com.pocketvcr.feature.deck.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.pocketvcr.feature.deck.ui.CutLength
import com.pocketvcr.feature.deck.ui.IdentLength
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.feature.deck.ui.TapeIdent
import com.pocketvcr.ui.components.brand.drawRewindLogo
import com.pocketvcr.ui.components.brand.drawScanlines
import com.pocketvcr.ui.components.brand.drawStarfield
import com.pocketvcr.ui.components.brand.rememberRewindLogoLayouts
import com.pocketvcr.ui.locals.LocalMotionClock
import com.pocketvcr.ui.locals.rememberSkipMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.colors
import dev.stateholder.dispatcher.Dispatcher
import kotlin.time.ComparableTimeMark

/** The cut: a flash fading out, and a bar of tape noise sweeping up the picture. */
private const val FlashAlpha = 0.5f
private const val CutBar = 0.35f
private const val CutBarAlpha = 0.6f

/** The screen's own colours: its content, paper, for the bar of noise, and white, what is on its primary, for the flash. */
private val Screen = Ground.Screen.colors

/**
 * The rewind logo at the head of a tape, on the television: the logo on its starfield,
 * then a short cut over the footage. The Model keeps the time: this draws [ident] as it stands
 * [startedAt], at the logo's start while that is null. With motion reduced or frozen nothing is
 * drawn, and [PlayerAction.SkipIdent] plays the tape at once.
 */
@Composable
internal fun TubeIdent(
  ident: TapeIdent,
  startedAt: ComparableTimeMark?,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  if (ident == TapeIdent.None) return
  val dispatch by rememberUpdatedState(dispatcher)
  if (rememberSkipMotion()) {
    LaunchedEffect(ident) { if (ident == TapeIdent.Logo) dispatch(PlayerAction.SkipIdent) }
    return
  }
  // The motion clock's time when the logo's started, so the logo follows the clock, which a screenshot can freeze. It is
  // read only while drawing, so the television does not recompose each frame.
  val clock = LocalMotionClock.current
  val origin =
    remember(clock, startedAt) {
      Snapshot.withoutReadObservation { clock.nowMillis - (startedAt?.elapsedNow()?.inWholeMilliseconds ?: 0L) }
    }

  BoxWithConstraints(modifier.clearAndSetSemantics {}) {
    val layouts = rememberRewindLogoLayouts(constraints.maxWidth, constraints.maxHeight)
    val identMillis = IdentLength.inWholeMilliseconds.toFloat()
    val cutMillis = CutLength.inWholeMilliseconds.toFloat()
    Spacer(
      Modifier.fillMaxSize().drawBehind {
        val t = if (startedAt == null) 0f else (clock.nowMillis - origin).toFloat()
        if (ident == TapeIdent.Logo) {
          drawStarfield(layouts, t)
          drawRewindLogo(layouts, t)
          drawScanlines(layouts)
        } else {
          val k = ((t - identMillis) / cutMillis).coerceIn(0f, 1f)
          val bar = size.height * CutBar
          drawRect(
            Screen.content,
            Offset(0f, (size.height - bar) * (1f - k)),
            Size(size.width, bar),
            alpha = CutBarAlpha * (1f - k),
          )
          drawRect(Screen.onPrimary, alpha = (1f - k) * FlashAlpha)
        }
      },
    )
  }
}
