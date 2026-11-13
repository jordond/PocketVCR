package com.pocketvcr.feature.library.ui.label

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.Sleeve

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
