package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.feedback.EmptyState
import com.pocketvcr.designsystem.kit.input.SegmentedControl
import com.pocketvcr.designsystem.kit.overlay.DropdownMenu
import com.pocketvcr.designsystem.kit.overlay.DropdownMenuItem
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.shelf.ShelfAction
import com.pocketvcr.feature.library.ui.shelf.ShelfModel
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_settings
import com.pocketvcr.resources.shelf_failed_body
import com.pocketvcr.resources.shelf_failed_retry
import com.pocketvcr.resources.shelf_failed_title
import com.pocketvcr.resources.shelf_guest_count
import com.pocketvcr.resources.shelf_guest_count_description
import com.pocketvcr.resources.shelf_order_date_shot
import com.pocketvcr.resources.shelf_order_name
import com.pocketvcr.resources.shelf_order_recently_played
import com.pocketvcr.resources.shelf_title
import com.pocketvcr.resources.shelf_view
import com.pocketvcr.resources.shelf_view_grid
import com.pocketvcr.resources.shelf_view_shelf
import com.pocketvcr.resources.shelf_view_sleeves
import com.pocketvcr.ui.membership.MemberChip
import com.pocketvcr.ui.print.ColourBar
import com.pocketvcr.ui.sleeve.ExportTag
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ShelfHeader(
  export: ExportState.Running?,
  order: ShelfOrder?,
  view: ShelfView?,
  guestCount: ShelfModel.GuestCount?,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ScreenTitle(Res.string.shelf_title, modifier = Modifier.weight(1f), style = Theme.typography.display)
      if (export != null) {
        ExportTag(fraction = export.fraction, onClick = { dispatcher(ShelfAction.Export(export.tape)) })
      }
      if (guestCount !=
        null
      ) {
        GuestCountLink(guestCount, dispatcher.rememberRelay(ShelfAction.OpenStore(StoreDoor.ShelfCount)))
      }
      if (order != null) SortMenu(order, dispatcher)
      if (view != null) ViewSwitcher(view, dispatcher)
      IconButton(
        icon = Icons.Settings,
        contentDescription = stringResource(Res.string.action_settings),
        onClick = dispatcher.rememberRelay(ShelfAction.OpenSettings),
        elevation = Theme.elevation.sm,
      )
    }
    ColourBar()
  }
}

/**
 * Gives way with the sort control's label before the switcher. With no [order], on an empty shelf,
 * the switcher stays at the row's end and the row as high, so nothing moves when the first tape lands.
 */
@Composable
internal fun SortControl(
  order: ShelfOrder?,
  view: ShelfView,
  guestCount: ShelfModel.GuestCount?,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xs),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (order != null) {
        SortMenu(order, dispatcher, Modifier.weight(1f, fill = false).padding(end = Theme.spacing.md))
      } else {
        Spacer(Modifier.weight(1f))
      }
      ViewSwitcher(view, dispatcher)
    }
    if (guestCount !=
      null
    ) {
      GuestCountLink(guestCount, dispatcher.rememberRelay(ShelfAction.OpenStore(StoreDoor.ShelfCount)))
    }
  }
}

@Composable
private fun ViewSwitcher(
  view: ShelfView,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val group = stringResource(Res.string.shelf_view)
  SegmentedControl(
    value = view,
    onValueChange = { dispatcher(ShelfAction.SetView(it)) },
    options = ShelfView.entries,
    icon = { it.icon },
    description = { stringResource(it.label) },
    modifier = Modifier.width(Theme.sizes.shelfViewSwitcher).semantics { contentDescription = group },
    elevation = Theme.elevation.sm,
  )
}

private val ShelfView.icon
  get() =
    when (this) {
      ShelfView.Sleeves -> Icons.ViewSleeves
      ShelfView.Shelf -> Icons.ViewShelf
      ShelfView.Grid -> Icons.ViewGrid
    }

private val ShelfView.label
  get() =
    when (this) {
      ShelfView.Sleeves -> Res.string.shelf_view_sleeves
      ShelfView.Shelf -> Res.string.shelf_view_shelf
      ShelfView.Grid -> Res.string.shelf_view_grid
    }

@Composable
private fun SortMenu(
  order: ShelfOrder,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  Box(modifier) {
    DropdownMenu(
      expanded = expanded,
      onExpandedChange = { expanded = it },
      anchor = {
        Button(
          onClick = { expanded = true },
          variant = ButtonVariant.Outline,
          size = ButtonSize.Small,
          elevation = Theme.elevation.sm,
        ) {
          Text(stringResource(order.label()), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      },
    ) {
      ShelfOrder.entries.forEach { choice ->
        DropdownMenuItem(
          text = stringResource(choice.label()),
          selected = choice == order,
          onClick = {
            expanded = false
            dispatcher(ShelfAction.SetOrder(choice))
          },
        )
      }
    }
  }
}

@Composable
private fun GuestCountLink(
  count: ShelfModel.GuestCount,
  onClick: () -> Unit,
) {
  val text = stringResource(Res.string.shelf_guest_count, count.videos, count.limit)
  val description = stringResource(Res.string.shelf_guest_count_description, text, count.limit)
  Row(
    modifier =
      Modifier
        .heightIn(min = Theme.sizes.controlSmall)
        .clickable(role = Role.Button, onClick = onClick)
        .clearAndSetSemantics { contentDescription = description },
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text, style = Theme.typography.label)
    MemberChip()
  }
}

private fun ShelfOrder.label() =
  when (this) {
    ShelfOrder.RecentlyPlayed -> Res.string.shelf_order_recently_played
    ShelfOrder.DateShot -> Res.string.shelf_order_date_shot
    ShelfOrder.Name -> Res.string.shelf_order_name
  }

@Composable
internal fun FailedShelf(
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  EmptyState(
    title = stringResource(Res.string.shelf_failed_title),
    modifier = modifier,
    body = stringResource(Res.string.shelf_failed_body),
    action = {
      Button(text = Res.string.shelf_failed_retry, onClick = dispatcher.rememberRelay(ShelfAction.Retry))
    },
  )
}

private class PreviewShelfHeader(
  val order: ShelfOrder?,
  val view: ShelfView?,
  val export: ExportState.Running? = null,
  val guestCount: ShelfModel.GuestCount? = null,
)

private class ShelfHeaderProvider : PreviewParameterProvider<PreviewShelfHeader> {
  override val values =
    sequenceOf(
      PreviewShelfHeader(order = ShelfOrder.RecentlyPlayed, view = ShelfView.Sleeves),
      PreviewShelfHeader(order = null, view = ShelfView.Shelf),
      PreviewShelfHeader(order = null, view = null),
      PreviewShelfHeader(
        order = ShelfOrder.RecentlyPlayed,
        view = ShelfView.Grid,
        export = ExportState.Running(tape = TapeId("tape"), fraction = 0.4f, remaining = null),
      ),
      PreviewShelfHeader(
        order = ShelfOrder.RecentlyPlayed,
        view = ShelfView.Sleeves,
        guestCount = ShelfModel.GuestCount(videos = 6, limit = 6),
      ),
    )
}

@Composable
private fun PreviewHeader(header: PreviewShelfHeader) {
  Column {
    ShelfHeader(
      export = header.export,
      order = header.order,
      view = header.view,
      guestCount = header.guestCount,
      dispatcher = {},
    )
    if (header.view != null) {
      SortControl(order = header.order, view = header.view, guestCount = header.guestCount, dispatcher = {})
    }
  }
}

@WindowPreviews
@Composable
private fun ShelfHeaderPreview(
  @PreviewParameter(ShelfHeaderProvider::class) header: PreviewShelfHeader,
) {
  PreviewTheme { PreviewHeader(header) }
}

@LargeTextPreview
@Composable
private fun ShelfHeaderLargeTextPreview() {
  PreviewTheme {
    PreviewHeader(
      PreviewShelfHeader(
        order = ShelfOrder.RecentlyPlayed,
        view = ShelfView.Sleeves,
        guestCount = ShelfModel.GuestCount(videos = 5, limit = 6),
      ),
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun FailedShelfPreview() {
  PreviewTheme { FailedShelf(dispatcher = {}) }
}
