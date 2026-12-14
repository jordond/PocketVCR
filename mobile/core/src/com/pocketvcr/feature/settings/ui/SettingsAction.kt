package com.pocketvcr.feature.settings.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.look.TapeSpeed

@Immutable
internal sealed interface SettingsAction {
  data object Back : SettingsAction

  data class SetAutoPlay(
    val on: Boolean,
  ) : SettingsAction

  data class SetAutoRewind(
    val on: Boolean,
  ) : SettingsAction

  data class SetTapeSpeed(
    val speed: TapeSpeed,
  ) : SettingsAction

  data class SetWear(
    val wear: Float,
  ) : SettingsAction

  data class SetDeckSounds(
    val on: Boolean,
  ) : SettingsAction

  data class SetVibration(
    val on: Boolean,
  ) : SettingsAction

  data class SetCrashReports(
    val on: Boolean,
  ) : SettingsAction

  data class SetUsageCounts(
    val on: Boolean,
  ) : SettingsAction

  data class SetTvGlass(
    val on: Boolean,
  ) : SettingsAction

  data class SetHolidayTheme(
    val on: Boolean,
  ) : SettingsAction

  data object ChooseVideos : SettingsAction

  data object AskToClearShelf : SettingsAction

  data object ConfirmClearShelf : SettingsAction

  data object KeepShelf : SettingsAction

  data object ShowIntro : SettingsAction

  data object ShowLicences : SettingsAction

  data object ShowAppIcon : SettingsAction

  data object ShowDeckStyle : SettingsAction

  data object ShowInternal : SettingsAction

  data object OpenStore : SettingsAction

  data object Restore : SettingsAction

  data object DismissRestoreNotice : SettingsAction

  data object OpenPrivacyPolicy : SettingsAction

  data object OpenTerms : SettingsAction

  data object OpenSourceCode : SettingsAction

  data object RateApp : SettingsAction

  data object CopySupportId : SettingsAction

  data object RequestDataDeletion : SettingsAction
}
