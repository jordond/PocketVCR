package com.pocketvcr.ui.components.brand

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.intro_skip
import com.pocketvcr.resources.intro_splash_description
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

/**
 * The rewind logo in front of intro card 1 on the first launch, and over the web app as the page loads.
 * It plays for [SplashMillis],
 * then the bands sweep up and [onHandedOff] is called once the last has covered the screen. Each
 * bump of [skips] (a tap, which calls [onSkip], or back) jumps to the sweep, which plays out at its
 * own speed. [frozenAt] holds the clock there, for the preview. While [held] the clock waits at its
 * start, which is the starfield with no logo yet, as while the web app's display face loads. The
 * clock is read only while drawing, so the splash does not recompose each frame.
 */
@Composable
internal fun RewindSplash(
  skips: Int,
  onSkip: () -> Unit,
  onHandedOff: () -> Unit,
  modifier: Modifier = Modifier,
  frozenAt: Float? = null,
  held: Boolean = false,
) {
  val clock = remember { Animatable(frozenAt ?: 0f) }
  val currentOnSkip by rememberUpdatedState(onSkip)
  val currentOnHandedOff by rememberUpdatedState(onHandedOff)
  if (frozenAt == null) {
    LaunchedEffect(skips, held) {
      if (held) return@LaunchedEffect
      if (skips > 0 && clock.value < SplashMillis) clock.snapTo(SplashMillis)
      val left = (HandOffMillis - clock.value).toInt().coerceAtLeast(0)
      clock.animateTo(HandOffMillis, tween(left, easing = LinearEasing))
      currentOnHandedOff()
    }
  }
  val description = stringResource(Res.string.intro_splash_description)
  val skip = stringResource(Res.string.intro_skip)

  BoxWithConstraints(
    modifier
      .fillMaxSize()
      .clearAndSetSemantics {
        contentDescription = description
        onClick(label = skip) {
          currentOnSkip()
          true
        }
      }.pointerInput(Unit) { detectTapGestures { currentOnSkip() } },
  ) {
    val layouts = rememberRewindLogoLayouts(constraints.maxWidth, constraints.maxHeight)
    Spacer(
      Modifier.fillMaxSize().clearAndSetSemantics {}.drawBehind {
        val t = clock.value
        drawStarfield(layouts, t)
        drawRewindLogo(layouts, t)
        drawScanlines(layouts)
        drawHandOff(layouts, t)
      },
    )
  }
}

/** The logo as it rests, once the last echo has settled. */
@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun RewindSplashPreview() {
  Theme {
    RewindSplash(skips = 0, onSkip = {}, onHandedOff = {}, frozenAt = 1500f)
  }
}
