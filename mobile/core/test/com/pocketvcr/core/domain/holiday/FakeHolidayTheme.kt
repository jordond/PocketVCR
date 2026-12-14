package com.pocketvcr.core.domain.holiday

import com.pocketvcr.core.model.holiday.HolidaySeasonOverride
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Out of season until a test sets [season]. [shown] follows [setOn] only, with no stored settings behind it.
 */
internal class FakeHolidayTheme(
  season: Int? = null,
  shown: Boolean = season != null,
) : HolidayTheme {
  override val season = MutableStateFlow(season)
  override val shown = MutableStateFlow(shown)
  override val override = MutableStateFlow(HolidaySeasonOverride.Auto)

  var automation = false

  override fun setAutomation(on: Boolean) {
    automation = on
  }

  override fun setOverride(override: HolidaySeasonOverride) {
    this.override.value = override
  }

  override suspend fun setOn(on: Boolean) {
    shown.value = on
  }
}
