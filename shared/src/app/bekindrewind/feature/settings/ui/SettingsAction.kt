package app.bekindrewind.feature.settings.ui

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.look.TapeSpeed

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

  data class SetTvGlass(
    val on: Boolean,
  ) : SettingsAction
}
