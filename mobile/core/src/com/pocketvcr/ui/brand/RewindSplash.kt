package com.pocketvcr.ui.brand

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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.intro_skip
import com.pocketvcr.resources.intro_splash_description
import org.jetbrains.compose.resources.stringResource

/**
 * Plays the logo for [SplashMillis], then sweeps the bands up and calls [onHandedOff] once the last covers the screen.
 * Each bump of [skips] (a tap, which calls [onSkip], or back) jumps to the sweep, which plays out at its own speed.
 * [frozenAt] holds the clock at that time. While [held] the clock waits at its start, the starfield with no logo. The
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

private class RewindSplashProvider : PreviewParameterProvider<Float> {
  override val values = sequenceOf(0f, 500f, 1500f, SplashMillis + 200f)
}

@WindowPreviews
@Composable
private fun RewindSplashPreview(
  @PreviewParameter(RewindSplashProvider::class) frozenAt: Float,
) {
  PreviewTheme(ground = Ground.Night) {
    RewindSplash(skips = 0, onSkip = {}, onHandedOff = {}, frozenAt = frozenAt)
  }
}
