package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pocketvcr.designsystem.kit.holiday.HolidayLights
import com.pocketvcr.designsystem.kit.holiday.HolidayLightsSize
import com.pocketvcr.designsystem.kit.holiday.HolidayTag
import com.pocketvcr.designsystem.kit.holiday.SnowDots
import com.pocketvcr.designsystem.kit.holiday.Snowbank
import com.pocketvcr.designsystem.kit.holiday.SnowbankSize
import com.pocketvcr.designsystem.kit.holiday.snowbankHeight
import com.pocketvcr.designsystem.kit.layout.bottomBarInset
import com.pocketvcr.designsystem.theme.LocalHoliday
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.holiday_tag_player
import org.jetbrains.compose.resources.stringResource

/**
 * Draws the holiday print on the player's night ground, behind everything: snow dots, the lights along the top and
 * the snowbank with its "Snowed in" tag. The television, the deck and the picture are drawn over it and never get
 * any. Fullscreen has none.
 */
@Composable
internal fun BoxScope.PlayerHoliday() {
  if (!LocalHoliday.current) return
  val under = bottomBarInset()
  SnowDots()
  Snowbank(
    Modifier.align(Alignment.BottomCenter).height(snowbankHeight(SnowbankSize.High) + under),
    size = SnowbankSize.High,
  )
  HolidayTag(
    text = stringResource(Res.string.holiday_tag_player),
    modifier =
      Modifier
        .align(Alignment.BottomEnd)
        .padding(end = Theme.spacing.screenSide + Theme.spacing.huge, bottom = under + Theme.spacing.xl),
  )
  HolidayLights(Modifier.align(Alignment.TopCenter), size = HolidayLightsSize.Tall)
}
