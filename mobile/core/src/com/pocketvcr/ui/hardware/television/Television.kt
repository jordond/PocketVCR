package com.pocketvcr.ui.hardware.television

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.TelevisionStand
import com.pocketvcr.ui.hardware.hardware
import kotlinx.coroutines.flow.first

private const val FlipMillis = 500

/**
 * Draws the television that frames [picture], 4:3 lying [TelevisionStance.Wide] and 3:4 on its side. Only the set
 * turns, in its own [TipMotion]: the picture, the corners and the [overlay] stay upright and are laid out again,
 * because a platform video surface can be neither turned nor clipped, nor rounded on Android. The rounded corners and
 * the switch-on effect are drawn over a rectangular picture. With [tips] false the set is in the new stance at once.
 * [onStood] is told the stance once the set rests in it.
 *
 * Takes its height from its width, or where its height is limited, is as wide as that allows. Lying wide, the shadow
 * reaches right outside its bounds. A screen on a hinge stays folded until first switched [on], then flips out before
 * its tube comes on, so a picture is never turned with it.
 */
@Composable
internal fun Television(
  modifier: Modifier = Modifier,
  on: Boolean = true,
  playing: Boolean = false,
  stance: TelevisionStance = TelevisionStance.Wide,
  tips: Boolean = true,
  onStood: (TelevisionStance) -> Unit = {},
  overlay: @Composable BoxScope.() -> Unit = {},
  picture: @Composable BoxScope.() -> Unit,
) {
  val skin = LocalHardwareSet.current.television
  val measure = televisionMeasure()
  val still = skipMotion()
  val flip = rememberFlipOut(hinged = skin.stand == TelevisionStand.Hinge, on = on)
  val out by remember(flip) { derivedStateOf { flip == null || flip.value >= 1f } }
  // A set that does not tip is a new one at rest in each stance it is given, so nothing is written while composing.
  val tip = remember(stance.takeIf { !tips }) { TelevisionTip(stance) }
  val standing = tip.rest == stance
  val power =
    animateFloatAsState(
      targetValue = if (on && out) 1f else 0f,
      animationSpec = if (still) snap() else tween(Motion.Slow, easing = Motion.EaseOut),
      label = "TubePower",
    )
  val dark by remember(power) { derivedStateOf { power.value <= 0f } }
  val afterglow = rememberAfterglow(dark, still)
  // The tube is covered from the moment the set is to turn until it has come to rest, and the
  // picture stays in it under the cover: a turn does not take the platform surface down.
  val cover =
    animateFloatAsState(
      targetValue = if (standing) 1f else 0f,
      animationSpec =
        when {
          still || (dark && !standing) -> snap()
          standing -> tween(Motion.Slow, easing = Motion.EaseOut)
          else -> tween(Motion.Fast)
        },
      label = "TubeCover",
    )
  val stood by rememberUpdatedState(onStood)
  val off by rememberUpdatedState(!on)
  LaunchedEffect(tip, stance, still) {
    if (tip.rest != stance) {
      // Covered first, and a screen on a hinge flips out before it twists.
      snapshotFlow { (cover.value <= 0f || power.value <= 0f) && (out || off) }.first { it }
      tip.turnTo(stance, skin.tip, still)
    }
    stood(stance)
  }

  Layout(
    contents =
      listOf(
        { TelevisionArt(skin, on = on, lit = on && playing, flip = flip, tip = tip) },
        {
          // Its corners, outline and overlay are for a tube at rest in a set that is out.
          TelevisionTube(
            power = power,
            cover = cover,
            afterglow = afterglow,
            atRest = tip.rest != null && out,
            skin = skin,
            overlay = overlay,
            picture = picture,
          )
        },
      ),
    modifier = modifier,
    measurePolicy = remember(measure, tip, flip) { televisionPolicy(measure, tip, folded = { !out }) },
  )
}

// From 0, folded, to 1, or null with no hinge. Starts out where the set is [on] from the first, or nothing moves.
@Composable
private fun rememberFlipOut(
  hinged: Boolean,
  on: Boolean,
): Animatable<Float, AnimationVector1D>? {
  if (!hinged) return null
  val still = skipMotion()
  val flip = remember { Animatable(if (on || still) 1f else 0f) }
  LaunchedEffect(on, still) {
    when {
      !on -> Unit
      still -> flip.snapTo(1f)
      else -> flip.animateTo(1f, tween(FlipMillis, easing = Motion.EaseOut))
    }
  }
  return flip
}

/**
 * Gives how far a deck reaches up under a joined set's television: past the room for a stand and the shadow, and over
 * the body's lower edge, so the two share one line.
 */
@Composable
internal fun televisionJoinOverlap(): Dp = Theme.sizes.deckFoot + Theme.elevation.lg + Theme.borders.bold

private class PreviewTelevision(
  val on: Boolean = true,
  val stance: TelevisionStance = TelevisionStance.Wide,
  val style: DeckStyle = DeckStyle.Rental,
  val playing: Boolean = false,
)

private class TelevisionProvider : PreviewParameterProvider<PreviewTelevision> {
  override val values =
    sequenceOf(
      PreviewTelevision(),
      PreviewTelevision(on = false),
      PreviewTelevision(stance = TelevisionStance.Tall),
      PreviewTelevision(on = false, stance = TelevisionStance.Tall),
    ) + DeckStyle.entries.asSequence().map { PreviewTelevision(style = it, playing = true) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TelevisionPreview(
  @PreviewParameter(TelevisionProvider::class) television: PreviewTelevision,
) {
  PreviewTheme(fillWindow = false) { PreviewTelevisionView(television, Modifier) }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun TelevisionLandscapePreview(
  @PreviewParameter(TelevisionProvider::class) television: PreviewTelevision,
) {
  PreviewTheme { PreviewTelevisionView(television, Modifier.fillMaxHeight().padding(Theme.spacing.md)) }
}

@Composable
private fun PreviewTelevisionView(
  television: PreviewTelevision,
  modifier: Modifier,
) {
  CompositionLocalProvider(LocalHardwareSet provides television.style.hardware) {
    Television(
      modifier = modifier,
      on = television.on,
      playing = television.playing,
      stance = television.stance,
      tips = false,
    ) {
      BlueScreen(Modifier.matchParentSize())
    }
  }
}
