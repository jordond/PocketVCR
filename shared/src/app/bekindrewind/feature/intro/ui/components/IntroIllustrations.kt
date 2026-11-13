package app.bekindrewind.feature.intro.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.deck_readout_tape_in
import app.bekindrewind.resources.intro_cassette_label
import app.bekindrewind.resources.intro_sticker
import app.bekindrewind.ui.components.Cassette
import app.bekindrewind.ui.components.CassetteView
import app.bekindrewind.ui.components.Deck
import app.bekindrewind.ui.components.DeckTape
import app.bekindrewind.ui.components.Television
import app.bekindrewind.ui.kit.Sticker
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.SleeveColor
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

private const val ArrivalScale = 0.6f
private const val CassetteInDeckShare = 0.7f
private const val SeatedAt = 0.9f
private const val ScreenHeightPerWidth = 3f / 4f

private val CassetteHeightPerWidth: Float get() = 1f / CassetteView.Top.aspectRatio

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

@Composable
internal fun PopItInIllustration(
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val insertion = rememberArrival(active, Motion.Clunk)
  val seated by remember { derivedStateOf { insertion.value >= SeatedAt } }
  BoxWithConstraints(modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
    val deckHeight = Theme.sizes.deckSlot + (Theme.borders.regular + Theme.spacing.xs) * 2
    val width =
      fitWidth(maxWidth, maxHeight, CassetteInDeckShare * CassetteHeightPerWidth, deckHeight)
    Column(Modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally) {
      Box(Modifier.fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
        Cassette(
          label = stringResource(Res.string.intro_cassette_label),
          sleeveColor = SleeveColor.Yellow,
          modifier =
            Modifier.fillMaxWidth(CassetteInDeckShare).graphicsLayer {
              translationY = insertion.value * size.height
            },
        )
      }
      Deck(
        readout = if (seated) stringResource(Res.string.deck_readout_tape_in) else "",
        tape =
          if (seated) {
            DeckTape(label = stringResource(Res.string.intro_cassette_label), sleeveColor = SleeveColor.Yellow)
          } else {
            null
          },
        flap = { insertion.value.coerceIn(0f, 1f) },
        elevation = Theme.elevation.lg,
        modifier = Modifier.fillMaxWidth(),
      )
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
    val chrome =
      Theme.sizes.televisionAerial + Theme.sizes.televisionStrip + Theme.spacing.xs +
        (Theme.borders.bold + Theme.spacing.sm) * 2
    val width = fitWidth(maxWidth, maxHeight, ScreenHeightPerWidth, chrome)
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
