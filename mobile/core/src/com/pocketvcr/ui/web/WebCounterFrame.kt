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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.feature.deck.navigation.PlayerRoute
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.counter_sign
import com.pocketvcr.ui.components.StoreSign
import com.pocketvcr.ui.components.brand.RewindSplash
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.locals.rememberSkipMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalNightGround
import com.pocketvcr.ui.theme.Palette
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

/** The sign is a marquee over the counter, not a banner across the whole window. */
private val SignMaxWidth = 520.dp

private val StripeColours = listOf(Palette.magenta, Palette.orange, Palette.yellow, Palette.lime, Palette.teal)

/**
 * The web app's frame: the after-hours counter, on the landing page's yellow under its band of colours.
 * The shop's sign says "PocketVCR" across the top, and the screen ([content]) fills the rest. There is no foot strip:
 * the owner found it distracting. [top] is the route on top, which the frame does not read.
 *
 * The yellow is the till's ground, whose muted text and focus ring are ink, and each screen that would stand on the
 * night stands on it instead ([LocalNightGround]).
 *
 * Each load of the page opens with the rewind logo, whose last band is this yellow, so the counter is what
 * it hands off to. It waits on its starfield until [faceReady], the display face having loaded, so its words are never
 * drawn in a stand-in. A click or a key skips to the sweep. With motion reduced or frozen there is none.
 */
@Composable
internal fun WebCounterFrame(
  @Suppress("UNUSED_PARAMETER") top: NavKey?,
  faceReady: Boolean = true,
  content: @Composable () -> Unit,
) {
  val skipMotion = rememberSkipMotion()
  var splashShowing by remember { mutableStateOf(!skipMotion) }
  val showSplash = splashShowing && !skipMotion
  var skips by remember { mutableIntStateOf(0) }
  Box(Modifier.fillMaxSize()) {
    Ground(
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

/** The landing page's band of five colours across the top, over an ink rule (`site/src/components/Stripes.astro`). */
@Composable
private fun LandingStripes() {
  Column(Modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().height(Theme.spacing.sm)) {
      for (colour in StripeColours) Box(Modifier.weight(1f).fillMaxHeight().background(colour))
    }
    Box(Modifier.fillMaxWidth().height(Theme.borders.bold).background(Palette.ink))
  }
}

@Preview(widthDp = 1440, heightDp = 900)
@Composable
private fun WebCounterFramePreview() {
  Theme {
    WebCounterFrame(top = PlayerRoute(TapeId("preview"))) {}
  }
}
