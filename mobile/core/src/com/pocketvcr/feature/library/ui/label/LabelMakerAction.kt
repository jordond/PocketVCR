package com.pocketvcr.feature.library.ui.label

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle

@Immutable
internal sealed interface LabelMakerAction {
  data object Back : LabelMakerAction

  data class SetName(
    val name: String,
  ) : LabelMakerAction

  data class SetSleeve(
    val sleeve: Sleeve,
  ) : LabelMakerAction

  data class SetStyle(
    val style: SleeveStyle,
  ) : LabelMakerAction

  data class ToggleSticker(
    val sticker: LabelSticker,
  ) : LabelMakerAction

  data object StickItOn : LabelMakerAction

  data object UseTheDate : LabelMakerAction

  data object UseFirstPicture : LabelMakerAction
}
