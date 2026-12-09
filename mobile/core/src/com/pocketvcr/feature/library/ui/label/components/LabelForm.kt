package com.pocketvcr.feature.library.ui.label.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.designsystem.kit.input.SwatchPicker
import com.pocketvcr.designsystem.kit.input.TextField
import com.pocketvcr.designsystem.kit.input.TextFieldVariant
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.label.LabelMakerAction
import com.pocketvcr.feature.library.ui.label.LabelMakerModel
import com.pocketvcr.feature.library.ui.previewSeveralTapes
import com.pocketvcr.feature.library.ui.previewTapes
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.label_field
import com.pocketvcr.resources.label_made
import com.pocketvcr.resources.label_made_one
import com.pocketvcr.resources.label_sleeve
import com.pocketvcr.resources.sleeve_color_ink
import com.pocketvcr.resources.sleeve_color_lime
import com.pocketvcr.resources.sleeve_color_magenta
import com.pocketvcr.resources.sleeve_color_orange
import com.pocketvcr.resources.sleeve_color_teal
import com.pocketvcr.resources.sleeve_color_yellow
import com.pocketvcr.resources.sleeve_videos
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Lays out each field as a child of the column it is called in.
 */
@Composable
internal fun LabelForm(
  tape: Tape,
  name: String,
  shot: String,
  sleeve: Sleeve,
  dispatcher: Dispatcher<LabelMakerAction>,
) {
  LabelNameField(name = name, placeholder = shot, onNameChange = { dispatcher(LabelMakerAction.SetName(it)) })
  Text(
    if (tape.parts.size == 1) {
      stringResource(Res.string.label_made_one, shot, tape.parts.runtime().tapeLength())
    } else {
      stringResource(
        Res.string.label_made,
        shot,
        stringResource(Res.string.sleeve_videos, tape.parts.size),
        tape.parts.runtime().tapeLength(),
      )
    },
    color = Theme.colors.contentMuted,
    style = Theme.typography.caption,
  )
  SleeveSwatches(sleeve = sleeve, onSleeveChange = { dispatcher(LabelMakerAction.SetSleeve(it)) })
}

/**
 * Picks the tape colour under its caption.
 */
@Composable
internal fun SleeveSwatches(
  sleeve: Sleeve,
  onSleeveChange: (Sleeve) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Text(Res.string.label_sleeve, style = Theme.typography.caption)
    SwatchPicker(
      value = sleeve,
      onValueChange = onSleeveChange,
      options = Sleeve.entries,
      swatchColor = { it.color.fill },
      swatchDescription = { stringResource(it.label) },
      contentDescription = stringResource(Res.string.label_sleeve),
    )
  }
}

/**
 * Holds the text itself and reports each change. The caller's copy is never written back: it arrives
 * a frame late, and writing it back drops the letters typed in between.
 */
@Composable
internal fun LabelNameField(
  name: String,
  placeholder: String,
  onNameChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  label: String = stringResource(Res.string.label_field),
) {
  val field = rememberTextFieldState(name)
  val report by rememberUpdatedState(onNameChange)
  LaunchedEffect(field) {
    snapshotFlow { field.text.toString() }.collect { text ->
      if (text.length > LabelMakerModel.MaxNameLength) {
        field.edit { replace(LabelMakerModel.MaxNameLength, length, "") }
      } else {
        report(text)
      }
    }
  }
  TextField(
    state = field,
    modifier = modifier.fillMaxWidth(),
    label = label,
    placeholder = placeholder,
    variant = TextFieldVariant.Hand,
  )
}

private val Sleeve.label: StringResource
  get() =
    when (this) {
      Sleeve.Magenta -> Res.string.sleeve_color_magenta
      Sleeve.Teal -> Res.string.sleeve_color_teal
      Sleeve.Yellow -> Res.string.sleeve_color_yellow
      Sleeve.InkSoft -> Res.string.sleeve_color_ink
      Sleeve.Orange -> Res.string.sleeve_color_orange
      Sleeve.Lime -> Res.string.sleeve_color_lime
    }

private class PreviewLabelForm(
  val several: Boolean,
  val name: String,
)

private class LabelFormProvider : PreviewParameterProvider<PreviewLabelForm> {
  override val values =
    sequenceOf(
      PreviewLabelForm(several = false, name = ""),
      PreviewLabelForm(several = false, name = "Beach day"),
      PreviewLabelForm(several = true, name = "Grandma's 80th birthday party at the lake house"),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun LabelFormPreview(
  @PreviewParameter(LabelFormProvider::class) form: PreviewLabelForm,
) {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    Column {
      LabelForm(
        if (form.several) previewSeveralTapes().first() else previewTapes(1).single(),
        form.name,
        shot = "Jul 16, 1994",
        sleeve = Sleeve.Magenta,
        dispatcher = {},
      )
    }
  }
}

@LargeTextPreview
@Composable
private fun LabelFormLargeTextPreview() {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    Column {
      LabelForm(previewTapes(1).single(), "Beach day", shot = "Jul 16, 1994", sleeve = Sleeve.Teal, dispatcher = {})
    }
  }
}
