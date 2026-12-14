package com.pocketvcr.designsystem.kit.holiday

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.StickerSize
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalHoliday
import com.pocketvcr.designsystem.theme.Theme

private const val StickerTiltDegrees = -12f

/**
 * Slaps a round magenta sticker on the print, as the shelf's "Holiday hours". Draws nothing while the holiday theme
 * is off.
 */
@Composable
internal fun HolidaySticker(
  text: String,
  modifier: Modifier = Modifier,
) {
  if (!LocalHoliday.current) return
  Sticker(
    text = text,
    // Decoration: a screen reader passes it by.
    modifier = modifier.clearAndSetSemantics {},
    color = Theme.colors.primary,
    tiltDegrees = StickerTiltDegrees,
    size = StickerSize.Small,
    elevation = Theme.elevation.sm,
  )
}

private class HolidayStickerProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Aisle, Ground.Paper)
}

@Preview
@Composable
private fun HolidayStickerPreview(
  @PreviewParameter(HolidayStickerProvider::class) ground: Ground,
) {
  PreviewTheme(ground, fillWindow = false, holiday = true) {
    // Frozen, so the sticker is drawn where it comes to rest and not at the start of its arrival.
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      HolidaySticker("Holiday hours")
    }
  }
}
