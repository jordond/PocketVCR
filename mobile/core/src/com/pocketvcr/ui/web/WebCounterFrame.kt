package com.pocketvcr.ui.web

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalNightGround
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.counter_sign
import com.pocketvcr.ui.brand.RewindSplash
import com.pocketvcr.ui.store.StoreSign
import org.jetbrains.compose.resources.stringResource

private val SignMaxWidth = 520.dp

private val StripeColours = listOf(Palette.magenta, Palette.orange, Palette.yellow, Palette.lime, Palette.teal)

/**
 * Stands each screen that would stand on the night on the till's yellow instead ([LocalNightGround]). Each load opens
 * with the rewind logo, whose last band is this yellow. The logo waits on its starfield until [faceReady], so its words
 * are never drawn in a stand-in face. With motion reduced or frozen there is no logo.
 */
@Composable
internal fun WebCounterFrame(
  faceReady: Boolean = true,
  content: @Composable () -> Unit,
) {
  val still = skipMotion()
  var splashShowing by remember { mutableStateOf(!still) }
  val showSplash = splashShowing && !still
  var skips by remember { mutableIntStateOf(0) }
  Box(Modifier.fillMaxSize()) {
    GroundSurface(
      Ground.Till,
      // Under the logo the counter can be neither read nor reached from the keyboard.
      Modifier
        .fillMaxSize()
        .focusProperties { canFocus = !showSplash }
        .then(if (showSplash) Modifier.clearAndSetSemantics {} else Modifier),
    ) {
      Column(Modifier.fillMaxSize()) {
        LandingStripes()
        StoreSign(
          title = stringResource(Res.string.counter_sign),
          modifier =
            Modifier
              .align(Alignment.CenterHorizontally)
              .widthIn(max = SignMaxWidth)
              .padding(top = Theme.spacing.sm, bottom = Theme.spacing.sm + Theme.elevation.md)
              .padding(horizontal = Theme.spacing.md),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
          CompositionLocalProvider(LocalNightGround provides Ground.Till) { content() }
        }
      }
    }
    if (showSplash) {
      val focus = remember { FocusRequester() }
      LaunchedEffect(focus) { focus.requestFocus() }
      RewindSplash(
        skips = skips,
        onSkip = { skips++ },
        onHandedOff = { splashShowing = false },
        held = !faceReady,
        modifier =
          Modifier
            .focusRequester(focus)
            .onKeyEvent { event ->
              if (event.type == KeyEventType.KeyDown) skips++
              true
            }.focusable(),
      )
    }
  }
}

// Match site/src/components/Stripes.astro.
@Composable
private fun LandingStripes() {
  Column(Modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().height(Theme.spacing.sm)) {
      for (colour in StripeColours) Box(Modifier.weight(1f).fillMaxHeight().background(colour))
    }
    Box(Modifier.fillMaxWidth().height(Theme.borders.bold).background(Palette.ink))
  }
}

@WindowPreviews
@Composable
private fun WebCounterFramePreview() {
  PreviewTheme(ground = Ground.Till) {
    WebCounterFrame {}
  }
}

@LargeTextPreview
@Composable
private fun WebCounterFrameLargeTextPreview() {
  PreviewTheme(ground = Ground.Till) {
    WebCounterFrame {}
  }
}
