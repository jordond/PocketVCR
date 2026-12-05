package com.pocketvcr.feature.library.ui.label.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.input.SegmentedControl
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.label.LabelMakerAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.label_case
import com.pocketvcr.resources.label_case_back
import com.pocketvcr.resources.label_case_clamshell
import com.pocketvcr.resources.label_case_get_card
import com.pocketvcr.resources.label_case_members_only
import com.pocketvcr.resources.label_case_note_body
import com.pocketvcr.resources.label_case_note_title
import com.pocketvcr.resources.label_case_sleeve
import com.pocketvcr.ui.membership.MemberChip
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Picks the sleeve or the members' case. A guest can pick the case to try it on, and it carries the member chip.
 */
@Composable
internal fun CasePicker(
  case: TapeCase,
  guest: Boolean,
  dispatcher: Dispatcher<LabelMakerAction>,
  modifier: Modifier = Modifier,
) {
  val membersOnly = stringResource(Res.string.label_case_members_only)
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Text(Res.string.label_case, style = Theme.typography.caption)
    SegmentedControl(
      value = case,
      onValueChange = { dispatcher(LabelMakerAction.SetCase(it)) },
      options = TapeCase.entries,
      modifier = Modifier.fillMaxWidth(),
      trailing =
        if (guest) {
          { option ->
            if (option == TapeCase.Clamshell) MemberChip(Modifier.semantics { contentDescription = membersOnly })
          }
        } else {
          null
        },
      label = { stringResource(it.label) },
    )
  }
}

/**
 * Says the case is only tried on, with the card or the sleeve as the ways on. Where the store is closed, only the
 * sleeve is offered.
 */
@Composable
internal fun CaseNote(
  storeOpen: Boolean,
  dispatcher: Dispatcher<LabelMakerAction>,
  modifier: Modifier = Modifier,
) {
  ProvideGround(Ground.Paper) {
    Surface(
      modifier = modifier.fillMaxWidth(),
      color = Theme.colors.highlight,
      elevation = Theme.elevation.sm,
      shadowColor = Theme.colors.primary,
    ) {
      Column(
        Modifier.padding(Theme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
          Text(Res.string.label_case_note_title, style = Theme.typography.cardTitle)
          Text(Res.string.label_case_note_body, style = Theme.typography.body)
        }
        if (storeOpen) {
          Button(
            text = Res.string.label_case_get_card,
            onClick = dispatcher.rememberRelay(LabelMakerAction.GetTheCard),
            modifier = Modifier.fillMaxWidth(),
            size = ButtonSize.Small,
          )
        }
        Button(
          text = Res.string.label_case_back,
          onClick = dispatcher.rememberRelay(LabelMakerAction.SetCase(TapeCase.Sleeve)),
          modifier = Modifier.fillMaxWidth(),
          variant = ButtonVariant.Outline,
          size = ButtonSize.Small,
        )
      }
    }
  }
}

private val TapeCase.label: StringResource
  get() =
    when (this) {
      TapeCase.Sleeve -> Res.string.label_case_sleeve
      TapeCase.Clamshell -> Res.string.label_case_clamshell
    }

private class PreviewCasePicker(
  val case: TapeCase,
  val guest: Boolean,
)

private class CasePickerProvider : PreviewParameterProvider<PreviewCasePicker> {
  override val values =
    sequenceOf(
      PreviewCasePicker(TapeCase.Sleeve, guest = true),
      PreviewCasePicker(TapeCase.Clamshell, guest = true),
      PreviewCasePicker(TapeCase.Clamshell, guest = false),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun CasePickerPreview(
  @PreviewParameter(CasePickerProvider::class) picker: PreviewCasePicker,
) {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    Column(Modifier.padding(Theme.spacing.lg), verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg)) {
      CasePicker(picker.case, picker.guest, dispatcher = {})
      if (picker.guest && picker.case == TapeCase.Clamshell) CaseNote(storeOpen = true, dispatcher = {})
    }
  }
}

@LargeTextPreview
@Composable
private fun CasePickerLargeTextPreview() {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    Column(Modifier.padding(Theme.spacing.lg), verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg)) {
      CasePicker(TapeCase.Clamshell, guest = true, dispatcher = {})
      CaseNote(storeOpen = true, dispatcher = {})
    }
  }
}
