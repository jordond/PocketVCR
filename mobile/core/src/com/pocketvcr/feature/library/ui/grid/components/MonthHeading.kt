package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** "August 2024", then a rule to the end of the row. */
@Composable
internal fun MonthHeading(
  month: Month,
  year: Int,
  modifier: Modifier = Modifier,
) {
  // The background covers the rows that pass under the copy stuck over the grid's top edge.
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .background(Theme.colors.ground)
        .padding(vertical = Theme.spacing.sm),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = stringResource(Res.string.grid_month, stringResource(month.label), year),
      color = Theme.colors.primaryText,
      style = Theme.typography.cardTitle,
    )
    Box(Modifier.weight(1f).height(Theme.borders.thin).background(Theme.colors.outline))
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
      MonthHeading(month = Month.AUGUST, year = 2024)
    }
  }
}
