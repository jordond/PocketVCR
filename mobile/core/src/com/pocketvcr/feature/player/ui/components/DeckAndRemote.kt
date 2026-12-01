package com.pocketvcr.feature.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.LocalStacked
import com.pocketvcr.ui.hardware.remote.Remote

internal enum class PlayerRemoteFit {
  /**
   * As wide as the deck, and the deck's space grows to its height. Needs a column that scrolls.
   */
  Grows,

  /**
   * From the deck's bottom up over whatever is above it. Nothing moves. As wide as a stacked deck, and at its own
   * width beside any other.
   */
  Over,

  /**
   * At its own width in the deck's space, scrolling there.
   */
  Within,
}

/**
 * The deck fades out and can be neither pressed nor focused while the remote is out.
 */
@Composable
internal fun DeckAndRemote(
  panel: DeckPanel,
  remote: RemotePanel,
  arrival: PlayerArrival,
  deck: @Composable (Modifier) -> Unit,
  fit: PlayerRemoteFit,
  modifier: Modifier = Modifier,
  gap: Dp = Theme.spacing.sm,
  stacked: Boolean = false,
  // One transition, so the deck gives way in step with the remote.
  transition: Transition<Boolean> = updateTransition(remote.open, label = "Remote"),
  controls: (@Composable (Modifier) -> Unit)? = null,
) {
  val still = LocalReducedMotion.current
  val deckAlpha by transition.animateFloat(
    transitionSpec = { tween(Motion.Slow, easing = Motion.EaseOut) },
    label = "DeckGivesWay",
  ) { open -> if (open) 0f else 1f }
  val remoteOut: @Composable (Modifier) -> Unit = { remoteModifier ->
    transition.AnimatedVisibility(
      visible = { open -> open },
      enter =
        if (still) {
          fadeIn()
        } else {
          slideInVertically(tween(Motion.Slow, easing = Motion.EaseOut)) { it } + fadeIn()
        },
      exit =
        if (still) {
          fadeOut()
        } else {
          slideOutVertically(tween(Motion.Slow, easing = Motion.EaseIn)) { it } + fadeOut()
        },
    ) {
      Remote(
        controls = remote.controls,
        // The deck under the remote is not to be pressed through the gaps between its keys.
        modifier =
          remoteModifier
            .pointerInput(Unit) { detectTapGestures { } }
            // Only where the remote grows the column it is in is there anything to scroll.
            .then(
              if (fit ==
                PlayerRemoteFit.Grows
              ) {
                Modifier.scrolledIntoView(settled = !transition.isRunning)
              } else {
                Modifier
              },
            ),
      )
    }
  }
  Box(modifier, contentAlignment = Alignment.TopCenter) {
    Column(
      modifier =
        Modifier
          .graphicsLayer { alpha = deckAlpha }
          .focusProperties { canFocus = !remote.open }
          .then(if (remote.open) Modifier.clearAndSetSemantics {}.swallowPointerInput() else Modifier),
      verticalArrangement = Arrangement.spacedBy(gap),
    ) {
      CompositionLocalProvider(LocalStacked provides stacked) { deck(Modifier.fillMaxWidth()) }
      controls?.invoke(Modifier.graphicsLayer { alpha = arrival.chromeAlpha() })
    }
    val ownWidth = Modifier.width(Theme.sizes.remoteWidth)
    when (fit) {
      PlayerRemoteFit.Grows -> {
        remoteOut(Modifier.fillMaxWidth())
      }
      PlayerRemoteFit.Over -> {
        Box(
          modifier = Modifier.matchParentSize().wrapContentHeight(Alignment.Bottom, unbounded = true),
          contentAlignment = Alignment.BottomCenter,
        ) {
          remoteOut(if (stacked) Modifier.fillMaxWidth() else ownWidth)
        }
      }
      PlayerRemoteFit.Within -> {
        Box(
          modifier = Modifier.matchParentSize().verticalScroll(rememberScrollState()),
          contentAlignment = Alignment.TopCenter,
        ) {
          remoteOut(ownWidth)
        }
      }
    }
  }
}

/**
 * The remote is taller than the deck it covers, so on a short phone its foot row would open under
 * the screen's bottom edge and the home indicator. Once it has come up, the screen scrolls until
 * the whole remote and the inset under it are in view.
 */
@Composable
private fun Modifier.scrolledIntoView(settled: Boolean): Modifier {
  val requester = remember { BringIntoViewRequester() }
  val density = LocalDensity.current
  val under = WindowInsets.safeDrawing.getBottom(density) + with(density) { Theme.spacing.md.roundToPx() }
  var size by remember { mutableStateOf(IntSize.Zero) }
  LaunchedEffect(settled, size, under) {
    if (settled && size != IntSize.Zero) {
      requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), (size.height + under).toFloat()))
    }
  }
  return onSizeChanged { size = it }.bringIntoViewRequester(requester)
}

private fun Modifier.swallowPointerInput(): Modifier =
  pointerInput(Unit) {
    awaitPointerEventScope {
      while (true) {
        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
      }
    }
  }
