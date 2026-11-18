package com.pocketvcr.feature.gallery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.feature.library.ui.contents.ContentsRows
import com.pocketvcr.feature.library.ui.contents.ContentsSample
import com.pocketvcr.feature.library.ui.contents.ContentsSheetBody
import com.pocketvcr.feature.library.ui.contents.RowAction
import com.pocketvcr.feature.library.ui.contents.contentsState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_down
import com.pocketvcr.resources.contents_action_take_off
import com.pocketvcr.resources.contents_action_trim
import com.pocketvcr.resources.contents_action_up
import com.pocketvcr.resources.gallery_contents_actions
import com.pocketvcr.resources.gallery_contents_actions_dead
import com.pocketvcr.resources.gallery_contents_rows
import com.pocketvcr.resources.gallery_contents_sheet
import com.pocketvcr.resources.gallery_contents_sleeve
import com.pocketvcr.resources.gallery_contents_sleeve_duration
import com.pocketvcr.resources.gallery_contents_sleeve_name
import com.pocketvcr.resources.gallery_section_contents
import com.pocketvcr.ui.components.BandedCard
import com.pocketvcr.ui.components.SleeveBlock
import com.pocketvcr.ui.components.TapeSleeve
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes

private val GallerySamples =
  listOf(
    ContentsSample.Trimmed,
    ContentsSample.Preparing,
    ContentsSample.Gone,
    ContentsSample.Failed,
    ContentsSample.Uncopied,
    ContentsSample.Stopped,
  )

private val CutSleeves =
  listOf(
    List(5) { SleeveBlock.Ready },
    listOf(SleeveBlock.Ready, SleeveBlock.Ready, SleeveBlock.NotReady, SleeveBlock.NotReady, SleeveBlock.NotReady),
    listOf(SleeveBlock.Ready, SleeveBlock.Missing, SleeveBlock.Ready, SleeveBlock.Ready, SleeveBlock.Ready),
  )

/** The list of what is on a tape: its rows, its actions, the sleeve cut into blocks, and the player's list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ContentsSamples() {
  Ground(Ground.Aisle, modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xxl),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      Text(Res.string.gallery_section_contents, style = Theme.typography.screenTitle)
      SampleGroup(Res.string.gallery_contents_rows) {
        GallerySamples.forEach { sample ->
          val state = contentsState(sample)
          val tape = state.tape ?: return@forEach
          BandedCard(stringResource(Res.string.gallery_section_contents), tape.sleeve.color) {
            ContentsRows(state.rows, state.videos, emptyMap(), TimeZone.UTC, dispatcher = {})
          }
        }
      }
      SampleGroup(Res.string.gallery_contents_actions) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          RowAction(stringResource(Res.string.contents_action_trim), onClick = {})
          RowAction(stringResource(Res.string.contents_action_up), onClick = {}, icon = Icons.ArrowUp)
          RowAction(stringResource(Res.string.contents_action_down), onClick = {}, icon = Icons.ArrowDown)
          RowAction(stringResource(Res.string.contents_action_take_off), onClick = {})
        }
        Text(Res.string.gallery_contents_actions_dead, style = Theme.typography.caption)
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          RowAction(stringResource(Res.string.contents_action_up), onClick = {}, icon = Icons.ArrowUp, enabled = false)
          RowAction(stringResource(Res.string.contents_action_take_off), onClick = {}, enabled = false)
        }
      }
      SampleGroup(Res.string.gallery_contents_sleeve) {
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap)) {
          CutSleeves.forEachIndexed { index, blocks ->
            TapeSleeve(
              name = stringResource(Res.string.gallery_contents_sleeve_name),
              secondLine = blocks.size.toString(),
              duration = stringResource(Res.string.gallery_contents_sleeve_duration),
              sleeveColor = SleeveColor.Teal,
              onClick = {},
              modifier = Modifier.weight(1f),
              style = if (index == 2) SleeveStyle.Action else SleeveStyle.Plain,
              blocks = blocks,
              secondLineDanger = SleeveBlock.Missing in blocks,
            )
          }
        }
      }
    }
  }
  Ground(Ground.Night, modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = Theme.spacing.xxl),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
      Text(
        Res.string.gallery_contents_sheet,
        modifier = Modifier.padding(horizontal = Theme.spacing.screenSide),
        style = Theme.typography.cardTitle,
      )
      val state = contentsState(ContentsSample.Gone)
      ContentsSheetBody(
        entries = state.rows,
        pictures = emptyMap(),
        running = 14.minutes,
        playing = state.rows[2].id,
        zone = TimeZone.UTC,
        onChoose = {},
        onTrim = {},
      )
    }
  }
}
