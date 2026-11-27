package com.pocketvcr.feature.intro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.feature.intro.ui.IntroCard
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.intro_pick_sticker
import com.pocketvcr.resources.intro_sticker
import com.pocketvcr.ui.components.taping.starPath
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.rememberSkipMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.offsetShadow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.sign
import com.pocketvcr.ui.kit.Ground as GroundBox

private const val SunburstLoop = 36_000
private const val TwinkleLoop = 2200
private const val WobbleLoop = 3200
private const val BadgeBobLoop = 3000

private const val FullTurnDegrees = 360f
private const val Rays = 12
private const val RayDegrees = FullTurnDegrees / (Rays * 2)

private const val TwinklePoints = 4
private const val TwinkleInnerRatio = 0.35f
private const val TwinkleTurnDegrees = 45f

/** The room the illustration is given inside the disc, in diameters. */
private const val IllustrationWidth = 0.85f
private const val IllustrationHeight = 0.95f

/** A disc narrower than this many stickers has no badge, which would cover the illustration. */
private const val BadgeRoom = 2.5f

private const val WobbleDegrees = 8f
private const val PickStickerTilt = -12f
private const val CopyStickerTilt = 10f
private const val BadgeArrivalScale = 0.6f
private val PickStickerPlace = BiasAbsoluteAlignment(0.89f, -1f)
private val PlayBadgePlace = BiasAbsoluteAlignment(0.92f, -0.96f)
private val CopyStickerPlace = BiasAbsoluteAlignment(0.92f, 0.79f)

/**
 * The picture of one card: a sunburst disc that turns slowly, the card's illustration on it, a few
 * stars that twinkle and, where there is room, one badge. The disc is as large as the stage allows, with room
 * left for its shadow, and stays inside it. It is decoration, so it says nothing to a screen reader. [active] is whether the
 * card is the one showing, which is when its badge arrives.
 */
@Composable
internal fun IntroStage(
  card: IntroCard,
  look: IntroLook,
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val shadow = Theme.elevation.lg
  BoxWithConstraints(modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
    val diameter = minOf(maxWidth - shadow, maxHeight - shadow).coerceAtLeast(Dp.Hairline)
    Box(Modifier.requiredSize(diameter), contentAlignment = Alignment.Center) {
      Sunburst(look, Modifier.matchParentSize())
      val room = Modifier.size(width = diameter * IllustrationWidth, height = diameter * IllustrationHeight)
      when (card) {
        IntroCard.PickVideo -> PickVideoIllustration(room)
        IntroCard.PopItIn -> PopItInIllustration(room)
        IntroCard.MakeACopy -> MakeACopyIllustration(room)
      }
      Twinkles(look.twinkles, Modifier.matchParentSize())
      if (diameter >= Theme.sizes.sticker * BadgeRoom) Badge(card, active)
    }
  }
}

@Composable
private fun Sunburst(
  look: IntroLook,
  modifier: Modifier = Modifier,
) {
  val turn = rememberIntroLoop(SunburstLoop, label = "IntroSunburst")
  val outline = Theme.colors.outline
  val shadow = Theme.colors.shadow
  val border = Theme.borders.regular
  val elevation = Theme.elevation.lg
  val direction = if (look.raysClockwise) 1f else -1f

  Spacer(
    modifier.drawWithCache {
      val centre = Offset(size.width / 2f, size.height / 2f)
      val radius = size.minDimension / 2f
      val rays =
        Path().apply {
          repeat(Rays) { ray ->
            moveTo(centre.x, centre.y)
            arcTo(
              rect = Rect(centre, radius),
              startAngleDegrees = ray * RayDegrees * 2,
              sweepAngleDegrees = RayDegrees,
              forceMoveTo = false,
            )
            close()
          }
        }
      onDrawBehind {
        drawCircle(shadow, radius, centre + Offset(elevation.toPx(), elevation.toPx()))
        drawCircle(look.disc, radius, centre)
        rotate(turn.value * direction * FullTurnDegrees, centre) { drawPath(rays, look.rays) }
        drawCircle(outline, radius - border.toPx() / 2f, centre, style = Stroke(border.toPx()))
      }
    },
  )
}

@Composable
private fun Twinkles(
  twinkles: List<Twinkle>,
  modifier: Modifier = Modifier,
) {
  val still = rememberSkipMotion()
  val phase = rememberIntroLoop(TwinkleLoop, label = "IntroTwinkle")
  val outline = Theme.colors.shadow
  val outlineWidth = Theme.borders.thin

  Spacer(
    modifier.drawWithCache {
      val star = starPath(Offset.Zero, radius = 1f, points = TwinklePoints, innerRatio = TwinkleInnerRatio)
      val centre = Offset(size.width / 2f, size.height / 2f)
      val radius = size.minDimension / 2f
      onDrawBehind {
        twinkles.forEach { twinkle ->
          val grown = if (still) 1f else swing(staggered(phase.value, twinkle.behind))
          val reach = twinkle.radius * radius * grown
          if (reach > 0f) {
            val at = centre + Offset(twinkle.x, twinkle.y) * radius
            withTransform({
              translate(at.x, at.y)
              rotate((1f - grown) * TwinkleTurnDegrees, Offset.Zero)
              scale(reach, reach, Offset.Zero)
            }) {
              drawPath(star, twinkle.fill)
              drawPath(star, outline, style = Stroke(outlineWidth.toPx() * grown / reach))
            }
          }
        }
      }
    },
  )
}

@Composable
private fun BoxScope.Badge(
  card: IntroCard,
  active: Boolean,
) {
  when (card) {
    IntroCard.PickVideo -> {
      WobblingSticker(
        text = Res.string.intro_pick_sticker,
        color = Theme.colors.primary,
        tiltDegrees = PickStickerTilt,
        active = active,
        modifier = Modifier.align(PickStickerPlace),
      )
    }
    IntroCard.PopItIn -> {
      PlayBadge(active, Modifier.align(PlayBadgePlace))
    }
    IntroCard.MakeACopy -> {
      WobblingSticker(
        text = Res.string.intro_sticker,
        color = Theme.colors.highlight,
        tiltDegrees = CopyStickerTilt,
        active = active,
        modifier = Modifier.align(CopyStickerPlace),
      )
    }
  }
}

/** A sticker that pops when its card arrives and then rocks back towards level and out again. */
@Composable
private fun WobblingSticker(
  text: StringResource,
  color: Color,
  tiltDegrees: Float,
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val shown = active || rememberSkipMotion()
  if (!shown) return
  val wobble = rememberIntroLoop(WobbleLoop, label = "IntroStickerWobble")
  Sticker(
    text = stringResource(text),
    color = color,
    tiltDegrees = tiltDegrees,
    elevation = Theme.elevation.sm,
    modifier =
      modifier
        .graphicsLayer { rotationZ = -tiltDegrees.sign * swing(wobble.value) * WobbleDegrees },
  )
}

/** The play key as a badge: it pops when its card arrives and then bobs. Nothing happens when it is tapped. */
@Composable
private fun PlayBadge(
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val arrival = rememberArrival(active, Motion.Pop, delayMillis = Motion.Slow)
  val bob = rememberIntroLoop(BadgeBobLoop, label = "IntroPlayBob")
  val lift = Theme.spacing.xs
  val shape = Theme.shapes.circle
  Box(
    modifier =
      modifier
        .size(Theme.sizes.transportPlay)
        .graphicsLayer {
          val scale = lerp(BadgeArrivalScale, 1f, arrival.value)
          scaleX = scale
          scaleY = scale
          alpha = if (arrival.value > 0f) 1f else 0f
          translationY = -swing(bob.value) * lift.toPx()
        }.offsetShadow(Theme.elevation.sm, shape, Theme.colors.shadow, ShadowCast.Below)
        .background(Theme.colors.highlight, shape)
        .border(Theme.borders.regular, Theme.colors.outline, shape),
    contentAlignment = Alignment.Center,
  ) {
    Icon(Icons.Play, tint = Theme.colors.onHighlight, size = Theme.sizes.iconPlay)
  }
}

private class StageCardProvider : PreviewParameterProvider<IntroCard> {
  override val values = IntroCard.entries.asSequence()
}

/** Motion is frozen so the stage is drawn as it rests, and not at the start of its loops. */
@Preview(widthDp = 390)
@Composable
private fun IntroStagePreview(
  @PreviewParameter(StageCardProvider::class) card: IntroCard,
) {
  Theme {
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      GroundBox(if (card == IntroCard.MakeACopy) Ground.Night else Ground.Takeover) {
        IntroStage(
          card = card,
          look = card.look(),
          active = true,
          modifier = Modifier.padding(vertical = Theme.spacing.md).height(420.dp),
        )
      }
    }
  }
}
