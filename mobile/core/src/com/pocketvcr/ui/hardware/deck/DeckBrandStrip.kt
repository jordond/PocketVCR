package com.pocketvcr.ui.hardware.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.rememberLoopPhase
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.ui.hardware.DeckSkin
import com.pocketvcr.ui.hardware.DeckStrip
import com.pocketvcr.ui.hardware.HardwareColors
import kotlin.math.PI
import kotlin.math.sin

private const val CameraControlHeight = 14f / 6f
private const val ZoomRockerWidth = 44f / 14f
private const val MeterWidth = 14f
private const val MeterGap = 0.2f
private const val MeterOffset = 0.37f
private const val MeterRipple = 3f
private const val MeterRest = 0.55f
private const val MeterSwing = 0.25f
private const val MeterJitter = 0.15f

@Composable
internal fun DeckBrandStrip(
  lit: Boolean,
  playing: Boolean,
  skin: DeckSkin,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = Res.string.hardware_brand,
      modifier = Modifier.weight(1f),
      color = skin.print,
      style = Theme.typography.caption,
      maxLines = 1,
    )
    when (skin.strip) {
      DeckStrip.Plain -> Unit
      DeckStrip.Camera -> CameraControls(skin)
      DeckStrip.Meters -> LevelMeters(playing, skin)
    }
    Spacer(
      Modifier
        .size(Theme.sizes.deckLight)
        .background(if (lit) skin.lightOn else skin.lightOff, Theme.shapes.circle),
    )
  }
}

@Composable
private fun CameraControls(skin: DeckSkin) {
  val height = Theme.sizes.deckLight * CameraControlHeight
  Spacer(
    Modifier
      .size(width = height * ZoomRockerWidth, height = height)
      .background(HardwareColors.shell, Theme.shapes.pill)
      .border(Theme.borders.thin, skin.keys.outline, Theme.shapes.pill),
  )
  Spacer(
    Modifier
      .size(height)
      .background(HardwareColors.lampRed, Theme.shapes.circle)
      .border(Theme.borders.thin, skin.keys.outline, Theme.shapes.circle),
  )
}

// Follows the shared clock and not the sound, which the deck does not measure.
@Composable
private fun LevelMeters(
  playing: Boolean,
  skin: DeckSkin,
) {
  val phase = rememberLoopPhase(Motion.BlinkLoop, label = "LevelMeters")
  val height = Theme.sizes.deckLight
  val pad = Theme.borders.thin
  Spacer(
    Modifier
      .size(width = height * MeterWidth, height = height * 2 + pad * 2)
      .background(skin.displayGround, Theme.shapes.xs)
      .padding(pad)
      .drawBehind {
        val gap = size.height * MeterGap
        val bar = (size.height - gap) / 2
        repeat(2) { meter ->
          val top = meter * (bar + gap)
          drawRect(HardwareColors.meterTrack, topLeft = Offset(0f, top), size = Size(size.width, bar))
          val level = if (playing) meterLevel(phase.value, meter) else 0f
          drawRect(skin.lightOn, topLeft = Offset(0f, top), size = Size(size.width * level, bar))
        }
      },
  )
}

private fun meterLevel(
  phase: Float,
  meter: Int,
): Float {
  val wave = sin((phase + meter * MeterOffset) * 2f * PI.toFloat())
  val ripple = sin((phase * MeterRipple + meter) * 2f * PI.toFloat())
  return (MeterRest + MeterSwing * wave + MeterJitter * ripple).coerceIn(0f, 1f)
}
