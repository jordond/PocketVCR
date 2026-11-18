package com.pocketvcr.feature.library.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.feature.library.ui.ShelfAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_missing_body
import com.pocketvcr.resources.shelf_missing_choose
import com.pocketvcr.resources.shelf_missing_keep
import com.pocketvcr.resources.shelf_missing_outside_body
import com.pocketvcr.resources.shelf_missing_remove
import com.pocketvcr.resources.shelf_missing_title
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** [outside] is a video that is not among the photos the app may see, so photos can be chosen. */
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

  Dialog(
    visible = tape != null,
    onDismiss = dispatcher.rememberRelay(ShelfAction.KeepMissing),
    title = stringResource(Res.string.shelf_missing_title),
    body = stringResource(if (shownOutside) Res.string.shelf_missing_outside_body else Res.string.shelf_missing_body),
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
    Button(
      text = Res.string.shelf_missing_remove,
      onClick = { shown?.let { dispatcher(ShelfAction.Remove(it.id)) } },
    )
  }
}

/** Whether the missing video is outside the photos the app may see. */
private class MissingOutsideProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(false, true)
}

@Preview
@Composable
private fun MissingDialogPreview(
  @PreviewParameter(MissingOutsideProvider::class) outside: Boolean,
) {
  Theme {
    MissingDialog(
      tape =
        Tape(
          id = TapeId("tape"),
          name = "Beach day",
          parts = listOf(wholeVideo(PartId("part"), VideoRef.Asset("asset"), 12.minutes)),
          frame = DefaultTapeFrame,
          addedAt = Instant.parse("2026-11-13T16:05:00Z"),
          sleeve = Sleeve.Magenta,
        ),
      outside = outside,
      dispatcher = {},
    )
  }
}
