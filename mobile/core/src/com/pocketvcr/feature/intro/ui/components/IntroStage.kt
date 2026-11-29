package com.pocketvcr.feature.intro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAbsoluteAlignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.util.lerp
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.feature.intro.ui.IntroCard
import com.pocketvcr.feature.intro.ui.IntroGroundBox
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.intro_pick_sticker
import com.pocketvcr.resources.intro_sticker
import com.pocketvcr.ui.taping.starPath
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.sign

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

// In disc diameters.
private const val IllustrationWidth = 0.85f
private const val IllustrationHeight = 0.95f

// A disc narrower than this many stickers has no badge, which would cover the illustration.
private const val BadgeRoom = 2.5f

private const val WobbleDegrees = 8f
private const val PickStickerTilt = -12f
private const val CopyStickerTilt = 10f
private const val BadgeArrivalScale = 0.6f
private val PickStickerPlace = BiasAbsoluteAlignment(0.89f, -1f)
private val PlayBadgePlace = BiasAbsoluteAlignment(0.92f, -0.96f)
private val CopyStickerPlace = BiasAbsoluteAlignment(0.92f, 0.79f)

/**
 * Decoration, silent to a screen reader. [active] marks the card showing, which is when its badge arrives.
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
      Twinkles(look.stars, Modifier.matchParentSize())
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
  stars: List<SunburstStar>,
  modifier: Modifier = Modifier,
) {
  val still = skipMotion()
  val phase = rememberIntroLoop(TwinkleLoop, label = "IntroTwinkle")
  val outline = Theme.colors.shadow
  val outlineWidth = Theme.borders.thin

  Spacer(
    modifier.drawWithCache {
      val star = starPath(Offset.Zero, radius = 1f, points = TwinklePoints, innerRatio = TwinkleInnerRatio)
      val centre = Offset(size.width / 2f, size.height / 2f)
      val radius = size.minDimension / 2f
      onDrawBehind {
        stars.forEach { sunStar ->
          val grown = if (still) 1f else loopSwing(staggeredPhase(phase.value, sunStar.behind))
          val reach = sunStar.radius * radius * grown
          if (reach > 0f) {
            val at = centre + Offset(sunStar.x, sunStar.y) * radius
            withTransform({
              translate(at.x, at.y)
              rotate((1f - grown) * TwinkleTurnDegrees, Offset.Zero)
              scale(reach, reach, Offset.Zero)
            }) {
              drawPath(star, sunStar.fill)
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

@Composable
private fun WobblingSticker(
  text: StringResource,
  color: Color,
  tiltDegrees: Float,
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val shown = active || skipMotion()
  if (!shown) return
  val wobble = rememberIntroLoop(WobbleLoop, label = "IntroStickerWobble")
  Sticker(
    text = stringResource(text),
    color = color,
    tiltDegrees = tiltDegrees,
    elevation = Theme.elevation.sm,
    modifier =
      modifier
        .graphicsLayer { rotationZ = -tiltDegrees.sign * loopSwing(wobble.value) * WobbleDegrees },
  )
}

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
          translationY = -loopSwing(bob.value) * lift.toPx()
        }.offsetShadow(Theme.elevation.sm, shape, Theme.colors.shadow, ShadowCast.Below)
        .background(Theme.colors.highlight, shape)
        .border(Theme.borders.regular, Theme.colors.outline, shape),
    contentAlignment = Alignment.Center,
  ) {
    Icon(Icons.Play, tint = Theme.colors.onHighlight, size = Theme.sizes.iconPlay)
  }
}

private class IntroStageProvider : PreviewParameterProvider<IntroCard> {
  override val values = IntroCard.entries.asSequence()
}

// Freezes motion so the stage is drawn at rest, not at the start of its loops.
@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun IntroStagePreview(
  @PreviewParameter(IntroStageProvider::class) card: IntroCard,
) {
  PreviewTheme {
    IntroGroundBox(card.ground, Modifier.fillMaxSize()) {
      CompositionLocalProvider(LocalMotionFrozen provides true) {
        IntroStage(card = card, look = card.look(), active = true, modifier = Modifier.fillMaxSize())
      }
    }
  }
}
