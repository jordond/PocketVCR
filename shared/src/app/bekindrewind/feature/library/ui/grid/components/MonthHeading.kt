package app.bekindrewind.feature.library.ui.grid.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.grid_month
import app.bekindrewind.resources.grid_month_april
import app.bekindrewind.resources.grid_month_august
import app.bekindrewind.resources.grid_month_december
import app.bekindrewind.resources.grid_month_february
import app.bekindrewind.resources.grid_month_january
import app.bekindrewind.resources.grid_month_july
import app.bekindrewind.resources.grid_month_june
import app.bekindrewind.resources.grid_month_march
import app.bekindrewind.resources.grid_month_may
import app.bekindrewind.resources.grid_month_november
import app.bekindrewind.resources.grid_month_october
import app.bekindrewind.resources.grid_month_september
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.Theme
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** "August 2024" */
@Composable
internal fun MonthHeading(
  month: Month,
  year: Int,
  modifier: Modifier = Modifier,
) {
  Text(
    text = stringResource(Res.string.grid_month, stringResource(month.label), year),
    modifier =
      modifier
        .fillMaxWidth()
        .background(Theme.colors.ground)
        .padding(vertical = Theme.spacing.xs),
    style = Theme.typography.label,
  )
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
