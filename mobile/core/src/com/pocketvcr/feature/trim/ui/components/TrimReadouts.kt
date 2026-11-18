package com.pocketvcr.feature.trim.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.trim_readout_end
import com.pocketvcr.resources.trim_readout_length
import com.pocketvcr.resources.trim_readout_place
import com.pocketvcr.resources.trim_readout_start
import com.pocketvcr.resources.trim_readout_tape
import com.pocketvcr.resources.trim_readouts_description
import com.pocketvcr.ui.TestTags
import com.pocketvcr.ui.components.clock
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val Columns = 4
private const val ColumnsAtLargeText = 2

/**
 * The display, as text in a card and in the video's own time: where the picture is, the
 * start, the end and the length. Opened from the player, [tapeTime] adds where the picture is on
 * the tape. The words scale with the system's text size, and at the largest size the four go in two
 * columns ([largeText]).
 */
@Composable
internal fun TrimReadouts(
  place: Duration,
  start: Duration,
  end: Duration,
  length: Duration,
  tapeTime: Duration?,
  largeText: Boolean,
  modifier: Modifier = Modifier,
) {
  val description = stringResource(Res.string.trim_readouts_description)
  val cells =
    listOf(
      Cell(
        Res.string.trim_readout_place,
        place.clock(),
        tapeTime?.let {
          stringResource(Res.string.trim_readout_tape, it.clock())
        },
      ),
      Cell(Res.string.trim_readout_start, start.clock(), tag = TestTags.TrimReadoutStart),
      Cell(Res.string.trim_readout_end, end.clock(), tag = TestTags.TrimReadoutEnd),
      Cell(Res.string.trim_readout_length, shownLength(start, length).clock()),
    )
  Surface(
    modifier.fillMaxWidth().semantics { contentDescription = description },
    shape = Theme.shapes.xs,
    borderWidth = Theme.borders.thin,
  ) {
    Column(
      Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      cells.chunked(if (largeText) ColumnsAtLargeText else Columns).forEach { row ->
        Row(
          Modifier.fillMaxWidth().height(IntrinsicSize.Min),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        ) {
          row.forEach { cell -> Reading(cell, Modifier.weight(1f)) }
        }
      }
    }
  }
}

/**
 * The length as the display writes it: from the whole second the Start shows to the whole second
 * the part ends in. Each readout drops what is under a second, so the length's own seconds dropped
 * on their own would not add up with the Start and End beside it (1:54, 2:06 and 0:11).
 */
internal fun shownLength(
  start: Duration,
  length: Duration,
): Duration = ((start + length).inWholeSeconds - start.inWholeSeconds).seconds

private class Cell(
  val label: StringResource,
  val value: String,
  val note: String? = null,
  val tag: String? = null,
)

@Composable
private fun Reading(
  cell: Cell,
  modifier: Modifier = Modifier,
) {
  Column(modifier.then(if (cell.tag != null) Modifier.testTag(cell.tag) else Modifier)) {
    Text(cell.label, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    Text(cell.value, style = Theme.typography.button)
    cell.note?.let { Text(it, color = Theme.colors.contentMuted, style = Theme.typography.caption) }
  }
}

@Preview(widthDp = 360)
@Composable
private fun TrimReadoutsPreview() {
  Theme {
    Ground(Ground.Night) {
      TrimReadouts(126.seconds, 114.seconds, 126.seconds, 12.seconds, tapeTime = null, largeText = false)
    }
  }
}
