package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.add.LeftOffFacts
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.overlay.Dialog
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.grid.OverLimit
import com.pocketvcr.feature.library.ui.grid.OverLimitProceed
import com.pocketvcr.feature.library.ui.grid.PickBound
import com.pocketvcr.feature.library.ui.previewLeftOffs
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.grid_over_body_many
import com.pocketvcr.resources.grid_over_body_none
import com.pocketvcr.resources.grid_over_body_one
import com.pocketvcr.resources.grid_over_item
import com.pocketvcr.resources.grid_over_item_unknown
import com.pocketvcr.resources.grid_over_ok
import com.pocketvcr.resources.grid_over_title_shelf
import com.pocketvcr.resources.grid_over_title_tape
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Comes from the Model, so the screen holds no reader.
 */
@Immutable
internal class LeftOffRows(
  val facts: suspend (VideoRef) -> LeftOffFacts,
  // Returns the first frame at a height in pixels, or null when it cannot be read.
  val picture: suspend (VideoRef, Int) -> ImageBitmap?,
)

/**
 * Names what did not fit, since the system picker cannot be held to the room left.
 */
@Composable
internal fun OverLimitDialog(
  over: OverLimit?,
  zone: TimeZone,
  reader: LeftOffRows,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // The last dialog is kept while it fades, so that its text does not vanish first.
  val shown = remember { Holder() }.also { holder -> over?.let { holder.over = it } }.over ?: return
  val title =
    if (shown.bound == PickBound.Shelf) {
      stringResource(Res.string.grid_over_title_shelf, shown.limit)
    } else {
      stringResource(Res.string.grid_over_title_tape, shown.limit)
    }
  val left = shown.leftOff.size
  val body =
    when (shown.fit) {
      0 -> pluralStringResource(Res.plurals.grid_over_body_none, left, left)
      1 -> pluralStringResource(Res.plurals.grid_over_body_one, left, left)
      else -> pluralStringResource(Res.plurals.grid_over_body_many, left, shown.fit, left)
    }
  Dialog(
    visible = over != null,
    onDismiss = onDismiss,
    title = title,
    body = body,
    modifier = modifier,
    content = {
      LazyColumn(
        modifier = Modifier.weight(1f, fill = false).heightIn(max = Theme.sizes.leftOffListMax),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      ) {
        items(shown.leftOff) { LeftOffRow(it, zone, reader) }
      }
    },
  ) {
    Button(text = Res.string.grid_over_ok, onClick = onDismiss)
  }
}

private sealed interface Loaded {
  data object Reading : Loaded

  data object Missing : Loaded

  class Made(
    val image: ImageBitmap,
  ) : Loaded
}

private class Holder {
  var over: OverLimit? = null
}

@Composable
private fun LeftOffRow(
  video: VideoRef,
  zone: TimeZone,
  reader: LeftOffRows,
) {
  val size = Theme.sizes.leftOffThumb
  val heightPx = with(LocalDensity.current) { size.height.roundToPx() }
  // Read when the row is shown, so a long list reads only what is on screen.
  val facts by produceState<LeftOffFacts?>(null, video) { value = reader.facts(video) }
  val loaded by produceState<Loaded>(Loaded.Reading, video, heightPx) {
    value = reader.picture(video, heightPx)?.let(Loaded::Made) ?: Loaded.Missing
  }
  val date = facts?.recordedAt?.toTapeDate(zone)?.date()
  val length = facts?.length?.tapeLength()
  val text =
    when {
      facts == null -> ""
      date != null && length != null -> stringResource(Res.string.grid_over_item, date, length)
      date != null -> date
      length != null -> length
      else -> stringResource(Res.string.grid_over_item_unknown)
    }
  Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    when (val state = loaded) {
      Loaded.Missing -> {}
      Loaded.Reading -> {
        Box(Modifier.size(size).background(Theme.colors.contentMuted, Theme.shapes.xs))
      }
      is Loaded.Made -> {
        Image(
          bitmap = state.image,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier
              .size(size)
              .clip(Theme.shapes.xs)
              .border(Theme.borders.regular, Theme.colors.outline, Theme.shapes.xs),
        )
      }
    }
    Text(text, style = Theme.typography.label)
  }
}

private class OverLimitDialogProvider : PreviewParameterProvider<OverLimit> {
  private val left = List(3) { VideoRef.Uri("content://left/$it") }

  override val values =
    sequenceOf(
      OverLimit(PickBound.Tape, 12, 12, left.take(2), OverLimitProceed.Nothing),
      OverLimit(PickBound.Shelf, 6, 2, left, OverLimitProceed.Nothing),
      OverLimit(PickBound.Tape, 12, 0, left.take(1), OverLimitProceed.Nothing),
      OverLimit(PickBound.Tape, 12, 12, List(40) { VideoRef.Uri("content://left/$it") }, OverLimitProceed.Nothing),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun OverLimitDialogPreview(
  @PreviewParameter(OverLimitDialogProvider::class) over: OverLimit,
) {
  PreviewTheme { OverLimitDialog(over = over, zone = TimeZone.UTC, reader = previewLeftOffs(), onDismiss = {}) }
}

@LargeTextPreview
@Composable
private fun OverLimitDialogLargeTextPreview() {
  val over = OverLimit(PickBound.Shelf, 6, 2, List(3) { VideoRef.Uri("content://left/$it") }, OverLimitProceed.Nothing)
  PreviewTheme {
    OverLimitDialog(over = over, zone = TimeZone.UTC, reader = previewLeftOffs(), onDismiss = {})
  }
}
