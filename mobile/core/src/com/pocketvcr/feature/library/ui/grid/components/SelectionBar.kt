package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.layout.FootStrip
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.grid.PickAction
import com.pocketvcr.feature.library.ui.grid.PickBound
import com.pocketvcr.feature.library.ui.grid.PickLimits
import com.pocketvcr.feature.library.ui.grid.PickNote
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.grid_action_add
import com.pocketvcr.resources.grid_action_none
import com.pocketvcr.resources.grid_action_put_many
import com.pocketvcr.resources.grid_action_put_one
import com.pocketvcr.resources.grid_count_of
import com.pocketvcr.resources.grid_left
import com.pocketvcr.resources.grid_note_cloud
import com.pocketvcr.resources.grid_note_none
import com.pocketvcr.resources.grid_note_shelf_full
import com.pocketvcr.resources.grid_note_tape_full
import com.pocketvcr.resources.grid_unit_shelf
import com.pocketvcr.resources.grid_unit_tape
import com.pocketvcr.ui.membership.MemberChip
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Puts the bar as a Strip on a phone, Float in a wide window, Row on a phone on its side.
 */
internal enum class BarLayout { Strip, Float, Row }

@Immutable
internal data class SelectionBarState(
  val count: Int,
  val limit: Int,
  val bound: PickBound,
  val left: Int,
  val note: PickNote,
  val cloud: Int,
  val action: PickAction,
) {
  companion object {
    fun of(
      limits: PickLimits,
      note: PickNote,
      cloud: Int,
      action: PickAction,
    ) = SelectionBarState(limits.count, limits.limit, limits.bound, limits.left, note, cloud, action)
  }
}

/**
 * Announces the line under the count when it appears.
 */
@Composable
internal fun SelectionBar(
  state: SelectionBarState,
  layout: BarLayout,
  onAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val info = @Composable { Info(state, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
  val action = @Composable { Action(state.action, onAction) }
  when (layout) {
    BarLayout.Strip -> {
      FootStrip(modifier) {
        Column(
          modifier = Modifier.padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.sm),
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
          info()
          action()
        }
      }
    }
    BarLayout.Float -> {
      Surface(
        modifier =
          modifier
            .safePadding(WindowInsetsSides.Bottom)
            .widthIn(
              max = Theme.sizes.selectionBarFloat,
            ).padding(end = Theme.elevation.md, bottom = Theme.elevation.md),
        shape = Theme.shapes.xs,
        color = Theme.colors.footStrip,
        elevation = Theme.elevation.md,
      ) {
        Column(
          modifier = Modifier.padding(Theme.spacing.md),
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
          info()
          action()
        }
      }
    }
    BarLayout.Row -> {
      FootStrip(modifier) {
        Row(
          modifier = Modifier.padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xs),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(Modifier.weight(1f)) { info() }
          action()
        }
      }
    }
  }
}

@Composable
private fun Info(
  state: SelectionBarState,
  modifier: Modifier = Modifier,
) {
  val unit =
    stringResource(
      if (state.bound ==
        PickBound.Shelf
      ) {
        Res.string.grid_unit_shelf
      } else {
        Res.string.grid_unit_tape
      },
    )
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
      itemVerticalAlignment = Alignment.CenterVertically,
    ) {
      Text(stringResource(Res.string.grid_count_of, state.count, state.limit), style = Theme.typography.button)
      Text(unit, style = Theme.typography.label)
      Text(stringResource(Res.string.grid_left, state.left), style = Theme.typography.label)
      if (state.bound == PickBound.Shelf) MemberChip()
    }
    noteText(state)?.let { Text(it, style = Theme.typography.caption) }
  }
}

@Composable
private fun noteText(state: SelectionBarState): String? =
  when (state.note) {
    PickNote.None -> null
    PickNote.Tap -> stringResource(Res.string.grid_note_none)
    PickNote.TapeFull -> stringResource(Res.string.grid_note_tape_full, TapeLimits.MostVideos)
    PickNote.ShelfFull -> stringResource(Res.string.grid_note_shelf_full, GuestLimits.ShelfVideos)
    PickNote.InCloud -> pluralStringResource(Res.plurals.grid_note_cloud, state.cloud, state.cloud)
  }

@Composable
private fun Action(
  action: PickAction,
  onClick: () -> Unit,
) {
  val text =
    when (action) {
      PickAction.None -> {
        stringResource(Res.string.grid_action_none)
      }
      is PickAction.Put -> {
        if (action.count == 1) {
          stringResource(Res.string.grid_action_put_one)
        } else {
          stringResource(Res.string.grid_action_put_many, action.count)
        }
      }
      is PickAction.Add -> {
        pluralStringResource(Res.plurals.grid_action_add, action.count, action.count)
      }
    }
  Button(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    enabled = action.enabled,
    variant = ButtonVariant.Primary,
  ) {
    Text(text, maxLines = 2)
  }
}

private class PreviewBar(
  val layout: BarLayout = BarLayout.Strip,
  val limits: PickLimits,
  val note: PickNote,
  val cloud: Int = 0,
  val action: PickAction,
)

private class SelectionBarProvider : PreviewParameterProvider<PreviewBar> {
  override val values =
    sequenceOf(
      PreviewBar(limits = PickLimits(0, 0, null), note = PickNote.Tap, action = PickAction.None),
      PreviewBar(limits = PickLimits(0, 3, null), note = PickNote.None, action = PickAction.Put(3)),
      PreviewBar(limits = PickLimits(0, 1, null), note = PickNote.None, action = PickAction.Put(1)),
      PreviewBar(limits = PickLimits(0, 12, null), note = PickNote.TapeFull, action = PickAction.Put(12)),
      PreviewBar(limits = PickLimits(0, 2, 4), note = PickNote.ShelfFull, action = PickAction.Put(2)),
      PreviewBar(limits = PickLimits(0, 3, null), note = PickNote.InCloud, cloud = 1, action = PickAction.Put(3)),
      PreviewBar(limits = PickLimits(4, 2, null), note = PickNote.None, action = PickAction.Add(2)),
      PreviewBar(BarLayout.Float, PickLimits(0, 3, null), PickNote.None, action = PickAction.Put(3)),
      PreviewBar(BarLayout.Row, PickLimits(0, 3, null), PickNote.None, action = PickAction.Put(3)),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun SelectionBarPreview(
  @PreviewParameter(SelectionBarProvider::class) bar: PreviewBar,
) {
  PreviewTheme(fillWindow = false) {
    SelectionBar(SelectionBarState.of(bar.limits, bar.note, bar.cloud, bar.action), bar.layout, onAction = {})
  }
}

@LargeTextPreview
@Composable
private fun SelectionBarLargeTextPreview() {
  PreviewTheme(fillWindow = false) {
    SelectionBar(
      SelectionBarState.of(PickLimits(0, 2, 4), PickNote.ShelfFull, 0, PickAction.Put(2)),
      BarLayout.Strip,
      onAction = {},
    )
  }
}
