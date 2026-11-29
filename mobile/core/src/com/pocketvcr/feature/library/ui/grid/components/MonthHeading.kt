package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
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
import com.pocketvcr.ui.print.BandHeading
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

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
    BandHeading(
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

private class MonthHeadingProvider : PreviewParameterProvider<SleeveColor> {
  override val values = SleeveColor.entries.asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun MonthHeadingPreview(
  @PreviewParameter(MonthHeadingProvider::class) color: SleeveColor,
) {
  PreviewTheme(fillWindow = false) {
    MonthHeading(month = Month.SEPTEMBER, year = 2024, count = 1200, color = color)
  }
}

@LargeTextPreview
@Composable
private fun MonthHeadingLargeTextPreview() {
  PreviewTheme(fillWindow = false) {
    MonthHeading(month = Month.SEPTEMBER, year = 2024, count = 12, color = SleeveColor.Magenta)
  }
}
