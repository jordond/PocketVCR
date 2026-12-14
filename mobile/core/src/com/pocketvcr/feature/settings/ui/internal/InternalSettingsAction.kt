package com.pocketvcr.feature.settings.ui.internal

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.holiday.HolidaySeasonOverride
import com.pocketvcr.core.model.membership.ItemHolding
import com.pocketvcr.core.model.membership.StandingPreset
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.TapeCase

@Immutable
internal sealed interface InternalSettingsAction {
  data object Back : InternalSettingsAction

  data class SetOverriding(
    val on: Boolean,
  ) : InternalSettingsAction

  /**
   * On for RevenueCat's Test Store, off for Google Play or the App Store, from the next launch.
   */
  data class SetTestStore(
    val on: Boolean,
  ) : InternalSettingsAction

  data class UsePreset(
    val preset: StandingPreset,
  ) : InternalSettingsAction

  data class SetHolding(
    val item: StoreItem,
    val holding: ItemHolding,
  ) : InternalSettingsAction

  data class UseStoreDisplay(
    val preset: StoreDisplayPreset,
  ) : InternalSettingsAction

  data object ForgetFlyers : InternalSettingsAction

  data class UseHolidaySeason(
    val override: HolidaySeasonOverride,
  ) : InternalSettingsAction

  data object FetchNow : InternalSettingsAction

  /**
   * Null for production.
   */
  data class ChooseServer(
    val typed: String?,
  ) : InternalSettingsAction

  data object CopyInstallId : InternalSettingsAction

  data object ResetSettings : InternalSettingsAction

  data object ReplayFirstLaunch : InternalSettingsAction

  /**
   * Puts every tape on the shelf in [case], with no gate, so the case can be seen before a guest can pick it.
   */
  data class PutEveryTapeIn(
    val case: TapeCase,
  ) : InternalSettingsAction

  data object CopyDiagnostics : InternalSettingsAction

  data class SetCrashReportsInDebugBuilds(
    val on: Boolean,
  ) : InternalSettingsAction

  data object SendTestEvent : InternalSettingsAction

  data class SetUsageCountsInDebugBuilds(
    val on: Boolean,
  ) : InternalSettingsAction

  data object SendUsageCountsNow : InternalSettingsAction

  data object CopyAnalyticsId : InternalSettingsAction

  /**
   * Throws on the main thread, so a crash report can be checked end to end.
   */
  data object CrashNow : InternalSettingsAction
}
