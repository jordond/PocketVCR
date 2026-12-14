package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.pocketvcr.designsystem.kit.holiday.HolidayLights
import com.pocketvcr.designsystem.kit.holiday.HolidaySticker
import com.pocketvcr.designsystem.kit.holiday.SnowDots
import com.pocketvcr.designsystem.kit.holiday.Snowbank
import com.pocketvcr.designsystem.kit.holiday.snowbankHeight
import com.pocketvcr.designsystem.kit.layout.bottomBarInset
import com.pocketvcr.designsystem.theme.LocalHoliday
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.holiday_sticker_shelf
import org.jetbrains.compose.resources.stringResource

/**
 * Draws the holiday print behind the shelf: snow dots, the lights along the top, and the snowbank with its "Holiday
 * hours" sticker at the bottom-start. [raise] is the foot strip's height in pixels, read while placing, so the bank
 * sits on the strip and not behind it. The strip already reaches under the gesture bar, so with a strip the bank
 * takes the bottom inset from it, and without one the bank reaches under the bar itself. The header makes room for
 * the lights with [holidayLightsRoom].
 */
@Composable
internal fun BoxScope.ShelfHoliday(raise: () -> Int) {
  if (!LocalHoliday.current) return
  SnowDots()
  val under = bottomBarInset()
  Box(
    Modifier
      .align(Alignment.BottomCenter)
      .fillMaxWidth()
      .offset {
        val strip = raise()
        IntOffset(0, if (strip > 0) under.roundToPx() - strip else 0)
      },
  ) {
    Snowbank(Modifier.align(Alignment.BottomCenter).height(snowbankHeight() + under))
    HolidaySticker(
      text = stringResource(Res.string.holiday_sticker_shelf),
      modifier =
        Modifier
          .align(Alignment.BottomStart)
          .padding(start = Theme.spacing.screenSide, bottom = under + Theme.spacing.md),
    )
  }
  HolidayLights(Modifier.align(Alignment.TopCenter))
}
