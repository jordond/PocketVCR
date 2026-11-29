package com.pocketvcr.feature.intro.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.feature.intro.ui.IntroCard

private const val TagTilt = 3f

/**
 * Places a star beside the sunburst: [x], [y] and [radius] are in disc radii from its centre, and [behind]
 * is the share of the twinkle's cycle it runs behind the first star.
 */
@Immutable
internal data class SunburstStar(
  val x: Float,
  val y: Float,
  val radius: Float,
  val fill: Color,
  val behind: Float = 0f,
)

@Immutable
internal data class IntroLook(
  val text: Color,
  val titleShadow: Color,
  val tag: Color,
  val tagTilt: Float,
  val tickerBand: Color,
  val tickerText: Color,
  val disc: Color,
  val rays: Color,
  val raysClockwise: Boolean,
  val stars: List<SunburstStar>,
  val button: ButtonVariant,
)

/**
 * Read inside the card's ground, whose colours it is made from.
 */
@Composable
internal fun IntroCard.look(): IntroLook {
  val colors = Theme.colors
  return remember(this, colors) {
    val lightTeal = Ground.Night.colors.secondary
    when (this) {
      IntroCard.PickVideo -> {
        IntroLook(
          text = colors.content,
          titleShadow = colors.titleEcho,
          tag = colors.surface,
          tagTilt = -TagTilt,
          tickerBand = colors.outline,
          tickerText = colors.highlight,
          disc = colors.secondary,
          rays = lightTeal,
          raysClockwise = true,
          stars =
            listOf(
              SunburstStar(x = -0.78f, y = -0.8f, radius = 0.085f, fill = colors.surface),
              SunburstStar(x = -0.69f, y = 0.7f, radius = 0.065f, fill = colors.primary, behind = 0.32f),
              SunburstStar(x = 0.71f, y = 0.68f, radius = 0.075f, fill = colors.surface, behind = 0.64f),
            ),
          button = ButtonVariant.Primary,
        )
      }
      IntroCard.PopItIn -> {
        IntroLook(
          text = colors.onPrimary,
          titleShadow = colors.shadow,
          tag = colors.highlight,
          tagTilt = TagTilt,
          tickerBand = colors.outline,
          tickerText = lightTeal,
          disc = colors.highlight,
          rays = Ground.Paper.colors.ground,
          raysClockwise = false,
          stars =
            listOf(
              SunburstStar(x = -0.81f, y = 0.82f, radius = 0.075f, fill = colors.surface, behind = 0.23f),
              SunburstStar(x = -0.5f, y = -1.05f, radius = 0.06f, fill = colors.highlight, behind = 0.55f),
            ),
          button = ButtonVariant.Highlight,
        )
      }
      IntroCard.MakeACopy -> {
        IntroLook(
          text = colors.content,
          titleShadow = colors.titleEcho,
          tag = colors.highlight,
          tagTilt = -TagTilt,
          tickerBand = colors.primary,
          tickerText = colors.onPrimary,
          disc = colors.secondary,
          rays = colors.surface,
          raysClockwise = true,
          stars =
            listOf(
              SunburstStar(x = -0.8f, y = -0.95f, radius = 0.08f, fill = colors.highlight),
              SunburstStar(x = 0.77f, y = -0.88f, radius = 0.065f, fill = colors.primaryText, behind = 0.36f),
              SunburstStar(x = -0.75f, y = 0.88f, radius = 0.07f, fill = colors.content, behind = 0.68f),
            ),
          button = ButtonVariant.Primary,
        )
      }
    }
  }
}
