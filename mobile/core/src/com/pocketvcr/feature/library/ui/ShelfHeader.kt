package com.pocketvcr.feature.library.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_settings
import com.pocketvcr.resources.shelf_add
import com.pocketvcr.resources.shelf_empty_body
import com.pocketvcr.resources.shelf_empty_title
import com.pocketvcr.resources.shelf_failed_body
import com.pocketvcr.resources.shelf_failed_retry
import com.pocketvcr.resources.shelf_failed_title
import com.pocketvcr.resources.shelf_guest_count
import com.pocketvcr.resources.shelf_guest_count_description
import com.pocketvcr.resources.shelf_order_date_shot
import com.pocketvcr.resources.shelf_order_name
import com.pocketvcr.resources.shelf_order_recently_played
import com.pocketvcr.resources.shelf_title
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.ExportTag
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.DropdownMenu
import com.pocketvcr.ui.kit.DropdownMenuItem
import com.pocketvcr.ui.kit.EmptyState
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.collectAsState
import org.jetbrains.compose.resources.stringResource

/**
 * [order] is the shelf's order where the sort control is in the title row, which is on a large
 * window, and [guestCount] is beside it there.
 */
@Composable
internal fun ShelfHeader(
  export: ExportState.Running?,
  order: ShelfOrder?,
  guestCount: ShelfModel.GuestCount?,
  dispatcher: Dispatcher<ShelfAction>,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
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
      if (guestCount != null) GuestCountLink(guestCount, dispatcher.rememberRelay(ShelfAction.OpenStore))
      if (order != null) SortMenu(order, dispatcher)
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

/** The sort control and the guest count in their own row under the header, on a phone or small window. */
@Composable
internal fun SortControl(
  order: ShelfOrder,
  guestCount: ShelfModel.GuestCount?,
  dispatcher: Dispatcher<ShelfAction>,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xs),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    SortMenu(order, dispatcher)
    if (guestCount != null) GuestCountLink(guestCount, dispatcher.rememberRelay(ShelfAction.OpenStore))
  }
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
          text = order.label(),
          onClick = { expanded = true },
          variant = ButtonVariant.Outline,
          size = ButtonSize.Small,
          elevation = Theme.elevation.sm,
        )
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

/** How much of a guest's shelf is used, with the lock chip. It leads to the store. */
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
internal fun EmptyShelf(dispatcher: Dispatcher<ShelfAction>) {
  EmptyState(
    title = stringResource(Res.string.shelf_empty_title),
    body = stringResource(Res.string.shelf_empty_body),
    action = {
      Button(
        text = Res.string.shelf_add,
        onClick = dispatcher.rememberRelay(ShelfAction.AddVideo),
        size = ButtonSize.Large,
        leadingIcon = Icons.Add,
      )
    },
  )
}

@Composable
internal fun FailedShelf(dispatcher: Dispatcher<ShelfAction>) {
  EmptyState(
    title = stringResource(Res.string.shelf_failed_title),
    body = stringResource(Res.string.shelf_failed_body),
    action = {
      Button(text = Res.string.shelf_failed_retry, onClick = dispatcher.rememberRelay(ShelfAction.Retry))
    },
  )
}
