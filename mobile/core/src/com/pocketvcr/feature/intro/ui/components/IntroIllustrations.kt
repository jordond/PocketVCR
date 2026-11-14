package com.pocketvcr.feature.intro.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_readout_tape_in
import com.pocketvcr.resources.intro_cassette_label
import com.pocketvcr.resources.intro_sticker
import com.pocketvcr.ui.components.Cassette
import com.pocketvcr.ui.components.CassetteView
import com.pocketvcr.ui.components.Deck
import com.pocketvcr.ui.components.DeckTape
import com.pocketvcr.ui.components.Television
import com.pocketvcr.ui.components.deckFixedHeight
import com.pocketvcr.ui.components.televisionFixedHeight
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

private const val ArrivalScale = 0.6f
private const val SeatedAt = 0.9f

/** The deck's height for each unit of its width, with the room the cassette hovers in above it. */
private const val DeckHeightPerWidth = 0.8f
private const val HoverRise = 0.5f
private const val HoverScale = 1.12f
private const val ScreenHeightPerWidth = 3f / 4f

private fun fitWidth(
  maxWidth: Dp,
  maxHeight: Dp,
  heightPerWidth: Float,
  fixedHeight: Dp = Dp.Hairline,
): Dp = minOf(maxWidth, ((maxHeight - fixedHeight) / heightPerWidth).coerceAtLeast(Dp.Hairline))

private fun androidx.compose.ui.graphics.GraphicsLayerScope.popIn(progress: Float) {
  val scale = lerp(ArrivalScale, 1f, progress)
  scaleX = scale
  scaleY = scale
}

@Composable
internal fun PickVideoIllustration(
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val thumbnail = rememberArrival(active, Motion.Pop)
  val handover = rememberArrival(active, tween(Motion.Base, easing = Motion.EaseIn), delayMillis = Motion.Slow)
  val cassette = rememberArrival(active, Motion.Pop, delayMillis = Motion.Slow)
  BoxWithConstraints(modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
    val width = fitWidth(maxWidth, maxHeight, ScreenHeightPerWidth)
    HomeVideoScene(
      Modifier.width(width).graphicsLayer {
        popIn(thumbnail.value)
        alpha = 1f - handover.value
      },
    )
    Cassette(
      label = stringResource(Res.string.intro_cassette_label),
      sleeveColor = SleeveColor.Magenta,
      elevation = Theme.elevation.lg,
      modifier =
        Modifier.width(width).graphicsLayer {
          popIn(cassette.value)
          alpha = if (cassette.value > 0f) 1f else 0f
        },
    )
  }
}

/** The cassette hovers over the deck's well, drops into it as its shadow closes, and the lid shuts over it. */
@Composable
internal fun PopItInIllustration(
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val insertion = rememberArrival(active, Motion.Clunk)
  val seated by remember { derivedStateOf { insertion.value >= SeatedAt } }
  var place by remember { mutableStateOf(Rect.Zero) }
  val label = stringResource(Res.string.intro_cassette_label)
  BoxWithConstraints(modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
    val width = fitWidth(maxWidth, maxHeight, DeckHeightPerWidth, deckFixedHeight(keyed = false))
    Box(Modifier.width(width).padding(end = Theme.elevation.lg), contentAlignment = Alignment.BottomCenter) {
      Deck(
        readout = if (seated) stringResource(Res.string.deck_readout_tape_in) else "",
        tape = if (seated) DeckTape(label = label, sleeveColor = SleeveColor.Yellow) else null,
        lid = { ((insertion.value - SeatedAt) / (1f - SeatedAt)).coerceIn(0f, 1f) },
        elevation = Theme.elevation.lg,
        onCassetteBounds = { place = it },
        modifier = Modifier.fillMaxWidth(),
      )
      if (!seated) {
        Cassette(
          label = label,
          sleeveColor = SleeveColor.Yellow,
          elevation = Theme.elevation.lg,
          shadowColor = Theme.colors.shadow,
          lift = { 1f - insertion.value },
          modifier =
            Modifier
              .matchParentSize()
              .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints.fixedWidth(place.width.toInt()))
                layout(constraints.maxWidth, constraints.maxHeight) {
                  placeable.place(place.left.toInt(), place.top.toInt())
                }
              }.graphicsLayer {
                val hover = 1f - insertion.value.coerceIn(0f, 1f)
                translationY = -hover * size.height * HoverRise
                scaleX = lerp(1f, HoverScale, hover)
                scaleY = scaleX
                transformOrigin = TransformOrigin.Center
              },
        )
      }
    }
  }
}

@Composable
internal fun TakeItHomeIllustration(
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val skipMotion = rememberSkipMotion()
  BoxWithConstraints(modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
    val width = fitWidth(maxWidth, maxHeight, ScreenHeightPerWidth, televisionFixedHeight())
    Box(Modifier.width(width)) {
      Television(Modifier.fillMaxWidth()) {
        HomeVideoScene(Modifier.fillMaxSize(), framed = false)
      }
      if (active || skipMotion) {
        Sticker(
          text = stringResource(Res.string.intro_sticker),
          modifier = Modifier.align(Alignment.BottomEnd).padding(end = Theme.spacing.xs),
        )
      }
    }
  }
}

/** Motion is frozen so the illustration is drawn as it ends up, and not at the start of its arrival. */
@Composable
private fun PreviewIllustration(illustration: @Composable (Modifier) -> Unit) {
  Theme {
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      illustration(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md).height(320.dp))
    }
  }
}

@Preview
@Composable
private fun PickVideoIllustrationPreview() {
  PreviewIllustration { PickVideoIllustration(active = true, modifier = it) }
}

@Preview
@Composable
private fun PopItInIllustrationPreview() {
  PreviewIllustration { PopItInIllustration(active = true, modifier = it) }
}

@Preview
@Composable
private fun TakeItHomeIllustrationPreview() {
  PreviewIllustration { TakeItHomeIllustration(active = true, modifier = it) }
}
