package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.grid_month
import com.pocketvcr.resources.grid_month_april
import com.pocketvcr.resources.grid_month_august
import com.pocketvcr.resources.grid_month_december
import com.pocketvcr.resources.grid_month_february
import com.pocketvcr.resources.grid_month_january
import com.pocketvcr.resources.grid_month_july
import com.pocketvcr.resources.grid_month_june
import com.pocketvcr.resources.grid_month_march
import com.pocketvcr.resources.grid_month_may
import com.pocketvcr.resources.grid_month_november
import com.pocketvcr.resources.grid_month_october
import com.pocketvcr.resources.grid_month_september
import com.pocketvcr.ui.components.Band
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** "August 2024" and the count of its videos, as a band in a sleeve colour. */
@Composable
internal fun MonthHeading(
  month: Month,
  year: Int,
  count: Int,
  color: SleeveColor,
  modifier: Modifier = Modifier,
) {
  // The background covers the rows that pass under the copy stuck over the grid's top edge, and
  // the end and bottom padding leave room for the band's shadow.
  Box(
    modifier
      .fillMaxWidth()
      .background(Theme.colors.ground)
      .padding(top = Theme.spacing.sm, end = Theme.elevation.sm, bottom = Theme.spacing.sm + Theme.elevation.sm),
  ) {
    Band(
      heading = stringResource(Res.string.grid_month, stringResource(month.label), year),
      color = color,
      trailing = count.toString(),
    )
  }
}

private val Month.label: StringResource
  get() =
    when (this) {
      Month.JANUARY -> Res.string.grid_month_january
      Month.FEBRUARY -> Res.string.grid_month_february
      Month.MARCH -> Res.string.grid_month_march
      Month.APRIL -> Res.string.grid_month_april
      Month.MAY -> Res.string.grid_month_may
      Month.JUNE -> Res.string.grid_month_june
      Month.JULY -> Res.string.grid_month_july
      Month.AUGUST -> Res.string.grid_month_august
      Month.SEPTEMBER -> Res.string.grid_month_september
      Month.OCTOBER -> Res.string.grid_month_october
      Month.NOVEMBER -> Res.string.grid_month_november
      Month.DECEMBER -> Res.string.grid_month_december
    }

@Preview
@Composable
private fun MonthHeadingPreview() {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      MonthHeading(month = Month.AUGUST, year = 2024, count = 12, color = SleeveColor.Magenta)
    }
  }
}
