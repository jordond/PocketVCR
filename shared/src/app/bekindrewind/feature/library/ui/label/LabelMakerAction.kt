package app.bekindrewind.feature.library.ui.label

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface LabelMakerAction {
  data object Back : LabelMakerAction

  data class SetName(
    val name: String,
  ) : LabelMakerAction

  data object StickItOn : LabelMakerAction

  data object UseTheDate : LabelMakerAction
}
