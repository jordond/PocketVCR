package app.bekindrewind.feature.library.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.bekindrewind.core.domain.export.ExportState
import app.bekindrewind.core.domain.tape.ShelfOrder
import app.bekindrewind.core.domain.tape.ShelfSticker
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.platform.files.rememberPhotoSelection
import app.bekindrewind.core.platform.files.rememberVideoLibraryPermission
import app.bekindrewind.core.platform.files.rememberVideoPicker
import app.bekindrewind.feature.library.ui.components.MissingDialog
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_settings
import app.bekindrewind.resources.shelf_add
import app.bekindrewind.resources.shelf_empty_body
import app.bekindrewind.resources.shelf_empty_title
import app.bekindrewind.resources.shelf_failed_body
import app.bekindrewind.resources.shelf_failed_retry
import app.bekindrewind.resources.shelf_failed_title
import app.bekindrewind.resources.shelf_kit_gallery
import app.bekindrewind.resources.shelf_loading
import app.bekindrewind.resources.shelf_order_date_shot
import app.bekindrewind.resources.shelf_order_name
import app.bekindrewind.resources.shelf_order_recently_played
import app.bekindrewind.resources.shelf_removed
import app.bekindrewind.resources.shelf_removed_undo
import app.bekindrewind.resources.shelf_sticker_be_kind_rewind
import app.bekindrewind.resources.shelf_sticker_new
import app.bekindrewind.resources.shelf_title
import app.bekindrewind.resources.shelf_unreadable
import app.bekindrewind.resources.tape_action_export
import app.bekindrewind.resources.tape_action_play
import app.bekindrewind.resources.tape_action_remove
import app.bekindrewind.resources.tape_action_remove_note
import app.bekindrewind.resources.tape_action_rename
import app.bekindrewind.ui.components.ExportTag
import app.bekindrewind.ui.components.TapeSleeve
import app.bekindrewind.ui.components.date
import app.bekindrewind.ui.components.moment
import app.bekindrewind.ui.components.tapeLength
import app.bekindrewind.ui.components.toTapeDate
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Dialog
import app.bekindrewind.ui.kit.DropdownMenu
import app.bekindrewind.ui.kit.DropdownMenuItem
import app.bekindrewind.ui.kit.EmptyState
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.Sheet
import app.bekindrewind.ui.kit.Spinner
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.kit.snackbar.SnackbarDuration
import app.bekindrewind.ui.kit.snackbar.SnackbarHostState
import app.bekindrewind.ui.kit.snackbar.SnackbarMessage
import app.bekindrewind.ui.kit.snackbar.SnackbarProvider
import app.bekindrewind.ui.locals.LocalAppNavigator
import app.bekindrewind.ui.navigation.PlayerEntry
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ShelfScreen(model: ShelfModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val picker = rememberVideoPicker(model::add)
  val permission = rememberVideoLibraryPermission(model::addVideo)
  val photoSelection = rememberPhotoSelection(model::recheck)
  val snackbars = remember { SnackbarHostState() }
  val zone = remember { TimeZone.currentSystemDefault() }
  var playOrigin by remember { mutableStateOf<Rect?>(null) }
  val removed = stringResource(Res.string.shelf_removed)
  val undo = stringResource(Res.string.shelf_removed_undo)
  val unreadable = stringResource(Res.string.shelf_unreadable)

  LifecycleResumeEffect(model) {
    model.resume()
    onPauseOrDispose { }
  }

  HandleEvents(model) { event ->
    when (event) {
      is ShelfModel.Event.Play -> {
        navigator.toPlayer(event.tape, event.entry, playOrigin.takeIf { event.entry == PlayerEntry.FromShelf })
        playOrigin = null
      }
      ShelfModel.Event.OpenGrid -> {
        navigator.toVideoGrid()
      }
      ShelfModel.Event.OpenPicker -> {
        picker.pick()
      }
      ShelfModel.Event.Unreadable -> {
        snackbars.show(SnackbarMessage(text = unreadable))
      }
      is ShelfModel.Event.Removed -> {
        snackbars.show(
          SnackbarMessage(
            text = removed,
            actionLabel = undo,
            onAction = { model.restore(event.tape) },
            duration = SnackbarDuration.Long,
            onLapse = { model.discard(event.tape) },
          ),
        )
      }
    }
  }

  val dispatcher =
    rememberDispatcher<ShelfAction> { action ->
      when (action) {
        ShelfAction.AddVideo -> {
          if (model.beginAddVideo()) permission.request()
        }
        ShelfAction.OpenSettings -> {
          navigator.toSettings()
        }
        ShelfAction.OpenGallery -> {
          navigator.toKitGallery()
        }
        is ShelfAction.Play -> {
          playOrigin = action.origin
          model.play(action.id)
        }
        is ShelfAction.OpenActions -> {
          model.openActions(action.id)
        }
        ShelfAction.CloseActions -> {
          model.closeActions()
        }
        is ShelfAction.Remove -> {
          model.remove(action.id)
        }
        is ShelfAction.Rename -> {
          model.closeActions()
          navigator.toLabelMaker(action.id)
        }
        is ShelfAction.Export -> {
          model.closeActions()
          navigator.toExport(action.id)
        }
        is ShelfAction.SetOrder -> {
          model.setOrder(action.order)
        }
        ShelfAction.KeepMissing -> {
          model.keepMissing()
        }
        ShelfAction.ChoosePhotos -> {
          photoSelection?.invoke()
        }
        ShelfAction.Retry -> {
          model.retry()
        }
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    ShelfScreen(
      content =
        when {
          state.phase == ShelfModel.Phase.Failed -> ShelfContent.Failed
          state.spinner -> ShelfContent.Spinner
          state.phase == ShelfModel.Phase.Loading -> ShelfContent.Blank
          state.tapes.isEmpty() -> ShelfContent.Empty
          else -> ShelfContent.Tapes
        },
      tapes = state.tapes,
      pictures = state.pictures,
      actionsFor = state.actionsFor,
      order = state.order,
      missing = state.missing,
      asking = state.asking,
      askingOutside = state.asking?.id in state.outside,
      sticker = state.sticker,
      export = state.export,
      zone = zone,
      dispatcher = dispatcher,
    )
  }
}

/** What fills the shelf under its header (screens.md section 3, "States"). */
internal enum class ShelfContent { Blank, Spinner, Empty, Tapes, Failed }

/** The shelf: the stored tapes in their [order], with stickers and the missing state. */
@Composable
internal fun ShelfScreen(
  content: ShelfContent,
  tapes: List<Tape>,
  pictures: Map<TapeId, ImageBitmap>,
  actionsFor: Tape?,
  order: ShelfOrder,
  missing: Set<TapeId>,
  asking: Tape?,
  askingOutside: Boolean,
  sticker: Pair<TapeId, ShelfSticker>?,
  export: ExportState.Running?,
  zone: TimeZone,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Paper, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
      Header(export, dispatcher)
      if (content == ShelfContent.Tapes) SortControl(order, dispatcher)
      Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (content) {
          ShelfContent.Blank -> Unit
          ShelfContent.Spinner -> Spinner(contentDescription = stringResource(Res.string.shelf_loading))
          ShelfContent.Empty -> EmptyShelf(dispatcher)
          ShelfContent.Tapes -> TapeGrid(tapes, pictures, missing, sticker, zone, dispatcher)
          ShelfContent.Failed -> FailedShelf(dispatcher)
        }
      }
    }
    TapeActionsSheet(actionsFor, zone, dispatcher)
    MissingDialog(asking, askingOutside, dispatcher)
  }
}

@Composable
private fun Header(
  export: ExportState.Running?,
  dispatcher: Dispatcher<ShelfAction>,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(Res.string.shelf_title, modifier = Modifier.weight(1f), style = Theme.typography.display)
    if (export != null) {
      ExportTag(fraction = export.fraction, onClick = { dispatcher(ShelfAction.Export(export.tape)) })
    }
    IconButton(
      icon = Icons.Settings,
      contentDescription = stringResource(Res.string.action_settings),
      onClick = dispatcher.rememberRelay(ShelfAction.OpenSettings),
    )
  }
}

@Composable
private fun SortControl(
  order: ShelfOrder,
  dispatcher: Dispatcher<ShelfAction>,
) {
  var expanded by remember { mutableStateOf(false) }
  Box(Modifier.padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xs)) {
    DropdownMenu(
      expanded = expanded,
      onExpandedChange = { expanded = it },
      anchor = {
        Button(
          text = order.label(),
          onClick = { expanded = true },
          variant = ButtonVariant.Outline,
          size = ButtonSize.Small,
        )
      },
    ) {
      ShelfOrder.entries.forEach { choice ->
        DropdownMenuItem(
          text = stringResource(choice.label()),
          onClick = {
            expanded = false
            dispatcher(ShelfAction.SetOrder(choice))
          },
        )
      }
    }
  }
}

private fun ShelfOrder.label() =
  when (this) {
    ShelfOrder.RecentlyPlayed -> Res.string.shelf_order_recently_played
    ShelfOrder.DateShot -> Res.string.shelf_order_date_shot
    ShelfOrder.Name -> Res.string.shelf_order_name
  }

/** It also leads to the kit gallery, which has no other way in. */
@Composable
private fun EmptyShelf(dispatcher: Dispatcher<ShelfAction>) {
  Column(
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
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
    Button(
      text = Res.string.shelf_kit_gallery,
      onClick = dispatcher.rememberRelay(ShelfAction.OpenGallery),
      variant = ButtonVariant.Outline,
      size = ButtonSize.Small,
    )
  }
}

@Composable
private fun FailedShelf(dispatcher: Dispatcher<ShelfAction>) {
  EmptyState(
    title = stringResource(Res.string.shelf_failed_title),
    body = stringResource(Res.string.shelf_failed_body),
    action = {
      Button(text = Res.string.shelf_failed_retry, onClick = dispatcher.rememberRelay(ShelfAction.Retry))
    },
  )
}

/** Where a sleeve was last laid out. It is read when the sleeve is tapped, so it is not state and never redraws. */
private class SleeveBounds {
  var rect: Rect? = null
}

@Composable
private fun TapeGrid(
  tapes: List<Tape>,
  pictures: Map<TapeId, ImageBitmap>,
  missing: Set<TapeId>,
  sticker: Pair<TapeId, ShelfSticker>?,
  zone: TimeZone,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val stickerNew = stringResource(Res.string.shelf_sticker_new)
  val stickerRewind = stringResource(Res.string.shelf_sticker_be_kind_rewind)
  val side = Theme.spacing.screenSide
  val underButton = Theme.sizes.controlLarge + Theme.spacing.md + Theme.spacing.xl

  BoxWithConstraints(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(shelfColumns(maxWidth)),
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = side, top = Theme.spacing.xs, end = side, bottom = underButton),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
    ) {
      items(tapes, key = { tape -> tape.id.value }) { tape ->
        val made = remember(tape.shotAt, zone) { tape.shotAt.toTapeDate(zone) }
        val openActions = { dispatcher(ShelfAction.OpenActions(tape.id)) }
        val bounds = remember { SleeveBounds() }
        TapeSleeve(
          modifier = Modifier.onGloballyPositioned { bounds.rect = it.boundsInRoot() },
          name = tape.name ?: made.date(),
          secondLine = if (tape.name == null) made.moment() else made.date(),
          duration = tape.duration.tapeLength(),
          sleeveColor = tape.sleeve.color,
          onClick = { dispatcher(ShelfAction.Play(tape.id, bounds.rect)) },
          onLongClick = openActions,
          onMoreClick = openActions,
          available = tape.id !in missing,
          sticker =
            sticker?.takeIf { it.first == tape.id }?.let { (_, kind) ->
              if (kind == ShelfSticker.New) stickerNew else stickerRewind
            },
          thumbnail = pictures[tape.id]?.let { picture -> { LabelPicture(picture) } },
        )
      }
    }
    Box(
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .background(Brush.verticalGradient(listOf(Color.Transparent, Theme.colors.ground)))
          .padding(start = side, top = Theme.spacing.xl, end = side, bottom = Theme.spacing.md),
    ) {
      Button(
        text = Res.string.shelf_add,
        onClick = dispatcher.rememberRelay(ShelfAction.AddVideo),
        size = ButtonSize.Large,
        fullWidth = true,
        leadingIcon = Icons.Add,
      )
    }
  }
}

@Composable
private fun shelfColumns(width: Dp): Int =
  when {
    width >= Theme.sizes.shelfFourColumns -> WideColumns
    width >= Theme.sizes.shelfThreeColumns -> MediumColumns
    else -> NarrowColumns
  }

private const val NarrowColumns = 2
private const val MediumColumns = 3
private const val WideColumns = 4

@Composable
private fun TapeActionsSheet(
  tape: Tape?,
  zone: TimeZone,
  dispatcher: Dispatcher<ShelfAction>,
) {
  // The sheet keeps showing the tape it was opened for while it slides away.
  var shown by remember { mutableStateOf(tape) }
  if (tape != null) shown = tape

  Sheet(visible = tape != null, onDismiss = dispatcher.rememberRelay(ShelfAction.CloseActions)) {
    val current = shown ?: return@Sheet
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      Text(current.name ?: current.shotAt.toTapeDate(zone).date(), style = Theme.typography.title)
      Button(
        text = Res.string.tape_action_play,
        onClick = { dispatcher(ShelfAction.Play(current.id)) },
        fullWidth = true,
        leadingIcon = Icons.Play,
      )
      Button(
        text = Res.string.tape_action_rename,
        onClick = { dispatcher(ShelfAction.Rename(current.id)) },
        variant = ButtonVariant.Outline,
        fullWidth = true,
        leadingIcon = Icons.Rename,
      )
      Button(
        text = Res.string.tape_action_export,
        onClick = { dispatcher(ShelfAction.Export(current.id)) },
        variant = ButtonVariant.Outline,
        fullWidth = true,
      )
      Button(
        text = Res.string.tape_action_remove,
        onClick = { dispatcher(ShelfAction.Remove(current.id)) },
        variant = ButtonVariant.Outline,
        fullWidth = true,
      )
      Text(
        Res.string.tape_action_remove_note,
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    }
  }
}

@Composable
private fun LabelPicture(picture: ImageBitmap) {
  Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Crop)
}
