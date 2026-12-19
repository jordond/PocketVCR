package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.overlay.Dialog
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.feature.library.ui.previewTapes
import com.pocketvcr.feature.library.ui.shelf.ShelfAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_missing_body
import com.pocketvcr.resources.shelf_missing_choose
import com.pocketvcr.resources.shelf_missing_find
import com.pocketvcr.resources.shelf_missing_keep
import com.pocketvcr.resources.shelf_missing_outside_body
import com.pocketvcr.resources.shelf_missing_remove
import com.pocketvcr.resources.shelf_missing_several_body
import com.pocketvcr.resources.shelf_missing_title
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/**
 * Offers Find video for a tape of one only: a tape of several replaces a video from its list. Under a limited
 * selection a deleted video and one left out look the same, so the words cover both and Choose photos shows too.
 */
@Composable
internal fun MissingDialog(
  tape: Tape?,
  outside: Boolean,
  dispatcher: Dispatcher<ShelfAction>,
) {
  // The dialog keeps its words while it fades away.
  var shown by remember { mutableStateOf(tape) }
  var shownOutside by remember { mutableStateOf(outside) }
  if (tape != null) {
    shown = tape
    shownOutside = outside
  }
  val findable = shown?.parts?.size == 1

  Dialog(
    visible = tape != null,
    onDismiss = dispatcher.rememberRelay(ShelfAction.KeepMissing),
    title = stringResource(Res.string.shelf_missing_title),
    body =
      stringResource(
        when {
          shownOutside -> Res.string.shelf_missing_outside_body
          findable -> Res.string.shelf_missing_body
          else -> Res.string.shelf_missing_several_body
        },
      ),
  ) {
    Button(
      text = Res.string.shelf_missing_keep,
      onClick = dispatcher.rememberRelay(ShelfAction.KeepMissing),
      variant = ButtonVariant.Outline,
    )
    if (shownOutside) {
      Button(
        text = Res.string.shelf_missing_choose,
        onClick = dispatcher.rememberRelay(ShelfAction.ChoosePhotos),
        variant = ButtonVariant.Outline,
      )
    }
    if (findable) {
      Button(
        text = Res.string.shelf_missing_find,
        onClick = dispatcher.rememberRelay(ShelfAction.FindVideo),
        variant = ButtonVariant.Outline,
      )
    }
    Button(
      text = Res.string.shelf_missing_remove,
      onClick = { shown?.let { dispatcher(ShelfAction.Remove(it.id)) } },
    )
  }
}

private class PreviewMissing(
  // Whether the missing video may be outside the photos the app may see.
  val outside: Boolean,
  val videos: Int = 1,
)

private fun PreviewMissing.tape(): Tape {
  val tapes = previewTapes(videos)
  return tapes.first().copy(parts = tapes.flatMap { it.parts })
}

// A tape of one, the same under a limited selection, and a tape of several, which has no Find video.
private class MissingDialogProvider : PreviewParameterProvider<PreviewMissing> {
  override val values =
    sequenceOf(
      PreviewMissing(outside = false),
      PreviewMissing(outside = true),
      PreviewMissing(outside = false, videos = 3),
      PreviewMissing(outside = true, videos = 3),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun MissingDialogPreview(
  @PreviewParameter(MissingDialogProvider::class) missing: PreviewMissing,
) {
  PreviewTheme { MissingDialog(tape = missing.tape(), outside = missing.outside, dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun MissingDialogLargeTextPreview() {
  PreviewTheme {
    MissingDialog(tape = previewTapes(1).single(), outside = true, dispatcher = {})
  }
}
