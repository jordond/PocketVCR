package com.pocketvcr.feature.settings.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.platform.app.Link
import com.pocketvcr.core.platform.app.StoreListing
import com.pocketvcr.core.platform.files.VideoLibraryPermission
import com.pocketvcr.ui.navigation.AppNavigator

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

  data class SetTvGlass(
    val on: Boolean,
  ) : SettingsAction

  data object ChooseVideos : SettingsAction

  data object AskToClearShelf : SettingsAction

  data object ConfirmClearShelf : SettingsAction

  data object KeepShelf : SettingsAction

  data object ShowIntro : SettingsAction

  data object ShowLicences : SettingsAction

  data object ShowAppIcon : SettingsAction

  data object ShowDeck : SettingsAction

  data object ShowInternal : SettingsAction

  data object OpenStore : SettingsAction

  data object Restore : SettingsAction

  data object DismissRestoreNotice : SettingsAction

  data object OpenPrivacyPolicy : SettingsAction

  data object OpenTerms : SettingsAction

  data object RateApp : SettingsAction

  data object CopySupportId : SettingsAction

  data object RequestDataDeletion : SettingsAction
}

/** What Settings asks of the system outside the app: a page, the store, the clipboard, a mail app. */
internal interface SettingsEffects {
  fun open(link: Link)

  fun rate(listing: StoreListing)

  fun copySupportId()

  fun requestDataDeletion()
}

internal fun SettingsAction.perform(
  model: SettingsModel,
  navigator: AppNavigator,
  permission: VideoLibraryPermission,
  effects: SettingsEffects,
) {
  when (this) {
    SettingsAction.Back -> {
      navigator.back()
    }
    is SettingsAction.SetAutoPlay -> {
      model.setAutoPlay(on)
    }
    is SettingsAction.SetAutoRewind -> {
      model.setAutoRewind(on)
    }
    is SettingsAction.SetTapeSpeed -> {
      model.setTapeSpeed(speed)
    }
    is SettingsAction.SetWear -> {
      model.setWear(wear)
    }
    is SettingsAction.SetTvGlass -> {
      model.setTvGlass(on)
    }
    is SettingsAction.SetDeckSounds -> {
      model.setDeckSounds(on)
    }
    is SettingsAction.SetVibration -> {
      model.setVibration(on)
    }
    is SettingsAction.SetCrashReports -> {
      model.setCrashReports(on)
    }
    SettingsAction.ChooseVideos -> {
      permission.chooseMore()
    }
    SettingsAction.AskToClearShelf -> {
      model.askToClearShelf()
    }
    SettingsAction.ConfirmClearShelf -> {
      model.clearShelf()
    }
    SettingsAction.KeepShelf -> {
      model.keepShelf()
    }
    SettingsAction.ShowIntro -> {
      navigator.toIntro()
    }
    SettingsAction.ShowLicences -> {
      navigator.toLicences()
    }
    SettingsAction.ShowAppIcon -> {
      navigator.toAppIcon()
    }
    SettingsAction.ShowDeck -> {
      navigator.toDeck()
    }
    SettingsAction.ShowInternal -> {
      navigator.toInternalSettings()
    }
    SettingsAction.OpenStore -> {
      navigator.toStore()
    }
    SettingsAction.Restore -> {
      model.restore()
    }
    SettingsAction.DismissRestoreNotice -> {
      model.dismissRestoreNotice()
    }
    SettingsAction.OpenPrivacyPolicy -> {
      effects.open(PrivacyPolicyLink)
    }
    SettingsAction.OpenTerms -> {
      effects.open(TermsLink)
    }
    SettingsAction.RateApp -> {
      model.state.value.storeListing
        ?.let(effects::rate)
    }
    SettingsAction.CopySupportId -> {
      effects.copySupportId()
    }
    SettingsAction.RequestDataDeletion -> {
      effects.requestDataDeletion()
    }
  }
}
