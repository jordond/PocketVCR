package com.pocketvcr.feature.gallery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.feature.library.ui.grid.OverLimit
import com.pocketvcr.feature.library.ui.grid.PickAction
import com.pocketvcr.feature.library.ui.grid.PickBound
import com.pocketvcr.feature.library.ui.grid.PickLimits
import com.pocketvcr.feature.library.ui.grid.PickNote
import com.pocketvcr.feature.library.ui.grid.PreviewLeftOffs
import com.pocketvcr.feature.library.ui.grid.Proceed
import com.pocketvcr.feature.library.ui.grid.components.BarLayout
import com.pocketvcr.feature.library.ui.grid.components.OverLimitDialog
import com.pocketvcr.feature.library.ui.grid.components.SelectionBar
import com.pocketvcr.feature.library.ui.grid.components.SelectionBarState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.gallery_mixtape_order_mark
import com.pocketvcr.resources.gallery_mixtape_over_limit
import com.pocketvcr.resources.gallery_mixtape_selection_bar
import com.pocketvcr.resources.gallery_mixtape_show_dialog
import com.pocketvcr.resources.gallery_mixtape_taping_progress
import com.pocketvcr.ui.components.OrderMark
import com.pocketvcr.ui.components.OrderMarkKind
import com.pocketvcr.ui.components.taping.TapingCount
import com.pocketvcr.ui.components.taping.TapingProgress
import com.pocketvcr.ui.components.taping.TapingStep
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.theme.Theme
import kotlinx.datetime.TimeZone

private const val MostMarks = 12

/** The pieces of picking several videos and taping them, each in the states the boards draw. */
@Composable
internal fun MixtapeGridSamples() {
  var showing by remember { mutableStateOf(false) }
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xxl),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
  ) {
    SampleGroup(Res.string.gallery_mixtape_order_mark) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          listOf(1, 2, 3, 12).forEach { OrderMark(OrderMarkKind.Numbered(it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          OrderMark(OrderMarkKind.Empty)
          OrderMark(OrderMarkKind.NotReady(MostMarks / 3))
          OrderMark(OrderMarkKind.Gone)
        }
      }
    }
    SampleGroup(Res.string.gallery_mixtape_selection_bar) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        Bar(PickLimits(0, 0, null), PickNote.Tap, PickAction.None)
        Bar(PickLimits(0, 3, null), PickNote.None, PickAction.Put(3))
        Bar(PickLimits(4, 2, null), PickNote.None, PickAction.Add(2))
        Bar(PickLimits(0, 2, 4), PickNote.ShelfFull, PickAction.Put(2))
        Bar(PickLimits(0, 3, null), PickNote.InCloud, PickAction.Put(3), cloud = 1)
        Bar(PickLimits(0, 3, null), PickNote.None, PickAction.Put(3), BarLayout.Row)
      }
    }
    SampleGroup(Res.string.gallery_mixtape_taping_progress) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        TapingProgress(TapingCount(3, 5, 2, 5, 0.5f, TapingStep.Copying, 0), onCancel = {}, onKeepBrowsing = {})
        TapingProgress(TapingCount(3, 5, 2, 5, 0.45f, TapingStep.Downloading, 0), onCancel = {}, onKeepBrowsing = {})
        TapingProgress(TapingCount(3, 4, 2, 4, 0.55f, TapingStep.Copying, 1), onCancel = {}, onKeepBrowsing = {})
      }
    }
    SampleGroup(Res.string.gallery_mixtape_over_limit) {
      Button(
        text = Res.string.gallery_mixtape_show_dialog,
        onClick = { showing = true },
        variant = ButtonVariant.Outline,
      )
      OverLimitDialog(
        over = if (showing) SampleOver else null,
        zone = TimeZone.UTC,
        reader = PreviewLeftOffs,
        onDismiss = { showing = false },
      )
    }
  }
}

@Composable
private fun Bar(
  limits: PickLimits,
  note: PickNote,
  action: PickAction,
  layout: BarLayout = BarLayout.Strip,
  cloud: Int = 0,
) {
  SelectionBar(SelectionBarState.of(limits, note, cloud, action), layout, onAction = {})
}

private val SampleOver =
  OverLimit(
    bound = PickBound.Tape,
    limit = 12,
    fit = 12,
    leftOff = List(2) { VideoRef.Uri("content://gallery/$it") },
    proceed = Proceed.Nothing,
  )
