package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.layout.FootStrip
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contents.TapeContentsAction
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_add
import com.pocketvcr.resources.contents_guest_full
import com.pocketvcr.resources.contents_over_limit
import com.pocketvcr.resources.contents_tape_full
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.ui.membership.MemberChip
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ContentsStrip(
  note: TapeContentsModel.Note?,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  FootStrip(modifier) {
    Box(Modifier.padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md)) {
      ContentsAddVideos(note, dispatcher)
    }
  }
}

@Composable
internal fun ContentsAddVideos(
  note: TapeContentsModel.Note?,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  val membersOnly = stringResource(Res.string.picture_members_only)
  val gated = note is TapeContentsModel.Note.GuestFull || note is TapeContentsModel.Note.OverLimit
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    if (note != null) Text(note.text(), style = Theme.typography.label)
    Button(
      text = Res.string.contents_action_add,
      onClick = dispatcher.rememberRelay(TapeContentsAction.AddVideos),
      modifier = (if (gated) Modifier.semantics { stateDescription = membersOnly } else Modifier).fillMaxWidth(),
      size = ButtonSize.Large,
      enabled = note !is TapeContentsModel.Note.TapeFull,
      leadingIcon = Icons.Add,
      trailing = if (gated) ({ MemberChip() }) else null,
    )
  }
}

@Composable
private fun TapeContentsModel.Note.text(): String =
  when (this) {
    is TapeContentsModel.Note.TapeFull -> stringResource(Res.string.contents_tape_full, most)
    is TapeContentsModel.Note.GuestFull -> stringResource(Res.string.contents_guest_full, limit, videos)
    is TapeContentsModel.Note.OverLimit -> stringResource(Res.string.contents_over_limit, videos, limit)
  }

// Each sample's line above "Add videos": none, a full tape, a guest's full shelf, one over its limit.
private class ContentsStripProvider : PreviewParameterProvider<ContentsSample> {
  override val values =
    sequenceOf(ContentsSample.Several, ContentsSample.Full, ContentsSample.GuestFull, ContentsSample.OverLimit)
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsStripPreview(
  @PreviewParameter(ContentsStripProvider::class) sample: ContentsSample,
) {
  PreviewTheme(fillWindow = false) { ContentsStrip(note = contentsState(sample).note, dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun ContentsStripLargeTextPreview() {
  PreviewTheme(fillWindow = false) {
    ContentsStrip(note = contentsState(ContentsSample.OverLimit).note, dispatcher = {})
  }
}
