package app.bekindrewind.feature.library.ui.label

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.tape.Sleeve

@Immutable
internal sealed interface LabelMakerAction {
  data object Back : LabelMakerAction

  data class SetName(
    val name: String,
  ) : LabelMakerAction

  data class SetSleeve(
    val sleeve: Sleeve,
  ) : LabelMakerAction

  data object StickItOn : LabelMakerAction

  data object UseTheDate : LabelMakerAction
}
