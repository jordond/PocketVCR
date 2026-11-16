package com.pocketvcr.feature.library.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.rememberPhotoSelection
import com.pocketvcr.core.platform.files.rememberVideoLibraryPermission
import com.pocketvcr.core.platform.files.rememberVideoPicker
import com.pocketvcr.feature.library.ui.components.MissingDialog
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_settings
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.resources.purchase_arrived
import com.pocketvcr.resources.purchase_arrived_action
import com.pocketvcr.resources.purchase_arrived_pack
import com.pocketvcr.resources.shelf_add
import com.pocketvcr.resources.shelf_empty_body
import com.pocketvcr.resources.shelf_empty_title
import com.pocketvcr.resources.shelf_failed_body
import com.pocketvcr.resources.shelf_failed_retry
import com.pocketvcr.resources.shelf_failed_title
import com.pocketvcr.resources.shelf_guest_count
import com.pocketvcr.resources.shelf_guest_count_description
import com.pocketvcr.resources.shelf_kit_gallery
import com.pocketvcr.resources.shelf_loading
import com.pocketvcr.resources.shelf_order_date_shot
import com.pocketvcr.resources.shelf_order_name
import com.pocketvcr.resources.shelf_order_recently_played
import com.pocketvcr.resources.shelf_removed
import com.pocketvcr.resources.shelf_removed_undo
import com.pocketvcr.resources.shelf_sticker_new
import com.pocketvcr.resources.shelf_title
import com.pocketvcr.resources.shelf_unreadable
import com.pocketvcr.resources.tape_action_export
import com.pocketvcr.resources.tape_action_play
import com.pocketvcr.resources.tape_action_remove
import com.pocketvcr.resources.tape_action_remove_note
import com.pocketvcr.resources.tape_action_rename
import com.pocketvcr.ui.components.ExportTag
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.components.SleeveLayout
import com.pocketvcr.ui.components.SleeveMeasures
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.TapeSleeve
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.moment
import com.pocketvcr.ui.components.rememberShelfGrid
import com.pocketvcr.ui.components.rememberSleeveMeasures
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.AdaptiveSheet
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.kit.DropdownMenu
import com.pocketvcr.ui.kit.DropdownMenuItem
import com.pocketvcr.ui.kit.EmptyState
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.rememberPanelAnchor
import com.pocketvcr.ui.kit.snackbar.SnackbarDuration
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.locals.LocalWindowClass
import com.pocketvcr.ui.locals.WindowClass
import com.pocketvcr.ui.navigation.PlayerEntry
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@Composable
internal fun ShelfScreen(model: ShelfModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val picker = rememberVideoPicker(model::add)
  val permission = rememberVideoLibraryPermission(model::addVideo)
  val photoSelection = rememberPhotoSelection(model::recheck)
  val snackbars = remember { SnackbarHostState() }
  val zone = remember { TimeZone.currentSystemDefault() }
  val taping = navigator.taping
  val reducedMotion = LocalReducedMotion.current
  var tapped by remember { mutableStateOf<TappedSleeve?>(null) }
  val removed = stringResource(Res.string.shelf_removed)
  val undo = stringResource(Res.string.shelf_removed_undo)
  val unreadable = stringResource(Res.string.shelf_unreadable)
  val arrived = stringResource(Res.string.purchase_arrived)
  val packArrived = stringResource(Res.string.purchase_arrived_pack)
  val seeIt = stringResource(Res.string.purchase_arrived_action)
  val openGate = LocalGate.current

  LifecycleResumeEffect(model) {
    model.resume()
    onPauseOrDispose { }
  }

  HandleEvents(model) { event ->
    when (event) {
      is ShelfModel.Event.Play -> {
        val origin = tapped?.takeIf { it.tape == event.tape }?.origin
        navigator.toPlayer(event.tape, event.entry, origin)
        tapped = null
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
      is ShelfModel.Event.OpenGate -> {
        openGate(event.gate)
      }
      is ShelfModel.Event.Arrived -> {
        val isPack = event.item is StoreItem.OfPack
        snackbars.show(
          SnackbarMessage(
            text = if (isPack) packArrived else arrived,
            actionLabel = seeIt,
            onAction = if (isPack) navigator::toStore else navigator::toCard,
            duration = SnackbarDuration.Long,
          ),
        )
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
        ShelfAction.OpenStore -> {
          navigator.toStore()
        }
        is ShelfAction.Play -> {
          tapped = action.origin?.let { TappedSleeve(action.id, it) }
          model.play(action.id, action.entry)
        }
        is ShelfAction.Arrived -> {
          val incoming = model.state.value.incoming
          if (!taping.showing && incoming?.tape == action.id && incoming.ready) {
            taping.begin(action.origin.print, cell = null, tape = action.id)
            model.shelved()
          }
          taping.land(action.id, action.origin)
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

  val requested = taping.requested
  LaunchedEffect(requested) {
    if (requested != null) {
      model.shelve(requested)
      taping.accept()
    }
  }

  val finished = taping.run?.takeIf { it.finished }
  LaunchedEffect(finished) {
    if (finished != null) {
      finished.tape?.let { dispatcher(ShelfAction.Play(it, finished.landing, PlayerEntry.NewTape)) }
      taping.clear()
    }
  }

  val run = taping.run?.takeIf { !it.finished }
  val landing = run?.tape
  val waiting = state.incoming?.tape ?: requested
  val arrival =
    when {
      run != null && landing != null -> {
        ShelfArrival(
          landing,
          concealed = !run.stage.onShelf(reducedMotion),
          reports = true,
          picture = run.print.picture,
        )
      }
      waiting != null -> {
        ShelfArrival(waiting, concealed = true, reports = state.incoming?.ready == true, picture = null)
      }
      else -> {
        null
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
      arrival = arrival,
      guestCount = state.guestCount,
      full = state.full,
      zone = zone,
      dispatcher = dispatcher,
    )
  }
}

/** What fills the shelf under its header (screens.md section 3, "States"). */
internal enum class ShelfContent { Blank, Spinner, Empty, Tapes, Failed }

/**
 * A new [tape] that is on its way to the shelf. Its sleeve is [concealed] until the taping
 * has landed on it, and [reports] where it is laid out once the taping needs to know. Until the
 * tape plays its sleeve shows the [picture] the taping carried, so the two do not differ.
 */
@Immutable
internal data class ShelfArrival(
  val tape: TapeId,
  val concealed: Boolean,
  val reports: Boolean,
  val picture: ImageBitmap?,
)

/**
 * The shelf: the stored tapes in their [order], with stickers and the missing state. The slot of a
 * tape in [arrival] is scrolled into view.
 */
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
  sticker: TapeId?,
  export: ExportState.Running?,
  arrival: ShelfArrival?,
  guestCount: ShelfModel.GuestCount?,
  full: Boolean,
  zone: TimeZone,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  val large = LocalWindowClass.current.large
  val sorted = order.takeIf { content == ShelfContent.Tapes }
  val anchor = rememberPanelAnchor()
  Ground(Ground.Paper, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
      Header(export, sorted.takeIf { large }, guestCount.takeIf { large && sorted != null }, dispatcher)
      if (sorted != null && !large) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xs),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          SortControl(sorted, dispatcher)
          if (guestCount != null) GuestCountLink(guestCount, dispatcher.rememberRelay(ShelfAction.OpenStore))
        }
      }
      Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (content) {
          ShelfContent.Blank -> Unit
          ShelfContent.Spinner -> Spinner(contentDescription = stringResource(Res.string.shelf_loading))
          ShelfContent.Empty -> EmptyShelf(dispatcher)
          ShelfContent.Tapes -> TapeGrid(tapes, pictures, missing, sticker, arrival, full, zone, anchor, dispatcher)
          ShelfContent.Failed -> FailedShelf(dispatcher)
        }
      }
    }
    TapeActionsSheet(actionsFor, zone, anchor, dispatcher)
    MissingDialog(asking, askingOutside, dispatcher)
  }
}

/**
 * [order] is the shelf's order where the sort control is in the title row, which is on a large
 * window, and [guestCount] is beside it there.
 */
@Composable
private fun Header(
  export: ExportState.Running?,
  order: ShelfOrder?,
  guestCount: ShelfModel.GuestCount?,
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
    if (guestCount != null) GuestCountLink(guestCount, dispatcher.rememberRelay(ShelfAction.OpenStore))
    if (order != null) SortControl(order, dispatcher)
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
  val text = stringResource(Res.string.shelf_guest_count, count.tapes, count.limit)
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

/** The sleeve that was tapped last, kept until the player opens for its tape. */
private class TappedSleeve(
  val tape: TapeId,
  val origin: SleeveOrigin,
)

/**
 * Where a sleeve is laid out. Its origin is worked out when the sleeve is tapped, so scrolling the
 * shelf costs each sleeve nothing, and it is not state and never redraws.
 */
private class SleevePlace {
  var coordinates: LayoutCoordinates? = null
  var more: LayoutCoordinates? = null

  /** The position is not clipped to the screen, so a sleeve that is partly scrolled away keeps its size. */
  fun origin(
    measures: SleeveMeasures,
    print: SleevePrint,
  ): SleeveOrigin? =
    coordinates?.takeIf { it.isAttached }?.let {
      SleeveLayout.of(it.size.width.toFloat(), measures).origin(it.positionInRoot(), print)
    }
}

@Composable
private fun TapeGrid(
  tapes: List<Tape>,
  pictures: Map<TapeId, ImageBitmap>,
  missing: Set<TapeId>,
  sticker: TapeId?,
  arrival: ShelfArrival?,
  full: Boolean,
  zone: TimeZone,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val gridState = rememberLazyGridState()
  val slot = remember(arrival?.tape, tapes) { tapes.indexOfFirst { it.id == arrival?.tape } }
  LaunchedEffect(gridState, slot) {
    if (slot < 0) return@LaunchedEffect
    snapshotFlow { gridState.layoutInfo.totalItemsCount }.first { it > slot }
    if (!gridState.showsWhole(slot)) gridState.scrollToItem(slot)
  }
  val side = Theme.spacing.screenSide
  val underButton = Theme.sizes.controlLarge + Theme.spacing.md + Theme.spacing.xl
  val ground = Theme.colors.ground
  val fade = remember(ground) { Brush.verticalGradient(listOf(Color.Transparent, ground)) }

  val grid = rememberShelfGrid()

  BoxWithConstraints(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(grid.columns(constraints.maxWidth.toFloat())),
      state = gridState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = side, top = Theme.spacing.xs, end = side, bottom = underButton),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap),
    ) {
      items(tapes, key = { tape -> tape.id.value }) { tape ->
        ShelfSleeve(
          tape = tape,
          picture = pictures[tape.id],
          available = tape.id !in missing,
          new = sticker == tape.id,
          arrival = arrival?.takeIf { it.tape == tape.id },
          zone = zone,
          actionsAnchor = actionsAnchor,
          dispatcher = dispatcher,
        )
      }
    }
    // A button across a large window is a bar, so there it is as wide as its label, in the end corner.
    val large = LocalWindowClass.current.large
    Box(
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .background(fade)
          .padding(start = side, top = Theme.spacing.xl, end = side, bottom = Theme.spacing.md),
      contentAlignment = Alignment.BottomEnd,
    ) {
      val membersOnly = stringResource(Res.string.picture_members_only)
      Button(
        text = Res.string.shelf_add,
        onClick = dispatcher.rememberRelay(ShelfAction.AddVideo),
        modifier = if (full) Modifier.semantics { stateDescription = membersOnly } else Modifier,
        size = ButtonSize.Large,
        fullWidth = !large,
        leadingIcon = Icons.Add,
        trailing = if (full) ({ MemberChip() }) else null,
      )
    }
  }
}

/** Whether the whole of item [index] is on the screen, above the content padding that the add button covers. */
private fun LazyGridState.showsWhole(index: Int): Boolean {
  val info = layoutInfo
  val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
  return item.offset.y >= 0 && item.offset.y + item.size.height <= info.viewportEndOffset - info.afterContentPadding
}

/**
 * One tape on the shelf. It is its own composable so that a change to another tape, such as its
 * picture arriving, skips this one. A tape that is on its way to the shelf has an [arrival].
 */
@Composable
private fun ShelfSleeve(
  tape: Tape,
  picture: ImageBitmap?,
  available: Boolean,
  new: Boolean,
  arrival: ShelfArrival?,
  zone: TimeZone,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
) {
  val made = remember(tape.shotAt, zone) { tape.shotAt.toTapeDate(zone) }
  val concealed = arrival?.concealed == true
  val place = remember { SleevePlace() }
  val openActions = {
    if (!concealed) {
      actionsAnchor.anchorTo(place.more)
      dispatcher(ShelfAction.OpenActions(tape.id))
    }
  }
  val measures = rememberSleeveMeasures()
  val shown = arrival?.picture ?: picture
  val print =
    SleevePrint(
      name = tape.name ?: made.date(),
      secondLine = if (tape.name == null) made.moment() else made.date(),
      duration = tape.duration.tapeLength(),
      sleeveColor = tape.sleeve.color,
      picture = shown,
      style = tape.sleeveStyle,
      stickers = tape.stickers,
    )
  val report = { place.origin(measures, print)?.let { dispatcher(ShelfAction.Arrived(tape.id, it)) } }
  // The print can change with nothing moving, which no layout callback reports.
  if (arrival?.reports == true) SideEffect { report() }
  TapeSleeve(
    modifier =
      Modifier
        .onPlaced { place.coordinates = it }
        .then(if (arrival?.reports == true) Modifier.onGloballyPositioned { report() } else Modifier)
        .graphicsLayer { alpha = if (concealed) 0f else 1f },
    name = print.name,
    secondLine = print.secondLine,
    duration = print.duration,
    sleeveColor = print.sleeveColor,
    style = print.style,
    stickers = print.stickers,
    onClick = { if (!concealed) dispatcher(ShelfAction.Play(tape.id, place.origin(measures, print))) },
    onLongClick = openActions,
    onMoreClick = openActions,
    moreModifier = Modifier.onPlaced { place.more = it },
    available = available,
    sticker = if (new && !concealed) stringResource(Res.string.shelf_sticker_new) else null,
    thumbnail = shown?.let { { LabelPicture(it) } },
  )
}

@Composable
private fun TapeActionsSheet(
  tape: Tape?,
  zone: TimeZone,
  anchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
) {
  // The sheet keeps showing the tape it was opened for while it slides away.
  var shown by remember { mutableStateOf(tape) }
  if (tape != null) shown = tape

  AdaptiveSheet(
    visible = tape != null,
    onDismiss = dispatcher.rememberRelay(ShelfAction.CloseActions),
    anchor = anchor.bounds,
  ) {
    val current = shown ?: return@AdaptiveSheet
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

private class PreviewShelf(
  val content: ShelfContent,
  val tapes: List<Tape> = emptyList(),
  val actionsFor: Tape? = null,
  val missing: Set<TapeId> = emptySet(),
  val asking: Tape? = null,
  val askingOutside: Boolean = false,
  val sticker: TapeId? = null,
  val export: ExportState.Running? = null,
  val guestCount: ShelfModel.GuestCount? = null,
)

private val PreviewTapeNames = listOf("Beach day", null, "Grandma's 80th", "First steps", null, "School play")

private fun previewTapes(count: Int): List<Tape> =
  List(count) { index ->
    Tape(
      id = TapeId("tape-$index"),
      name = PreviewTapeNames[index % PreviewTapeNames.size],
      video = VideoRef.Kept("tape-$index.mp4"),
      duration = 2.minutes * (index + 1) + 34.seconds,
      addedAt = Instant.parse("2026-11-13T16:05:00Z"),
      sleeve = Sleeve.next(index),
      recordedAt = Instant.parse("1994-07-16T15:30:00Z"),
    )
  }

private class ShelfProvider : PreviewParameterProvider<PreviewShelf> {
  override val values =
    sequenceOf(
      PreviewShelf(ShelfContent.Empty),
      previewTapes(3).let { PreviewShelf(ShelfContent.Tapes, tapes = it, sticker = it.first().id) },
      previewTapes(12).let {
        PreviewShelf(
          content = ShelfContent.Tapes,
          tapes = it,
          missing = setOf(it[1].id),
          export = ExportState.Running(tape = it.first().id, fraction = 0.4f, remaining = null),
        )
      },
      previewTapes(3).let { PreviewShelf(ShelfContent.Tapes, tapes = it, actionsFor = it.first()) },
      previewTapes(3).let {
        PreviewShelf(
          content = ShelfContent.Tapes,
          tapes = it,
          missing = setOf(it.first().id),
          asking = it.first(),
          askingOutside = true,
        )
      },
      PreviewShelf(ShelfContent.Tapes, tapes = previewTapes(5), guestCount = ShelfModel.GuestCount(5, 6)),
      PreviewShelf(ShelfContent.Tapes, tapes = previewTapes(6), guestCount = ShelfModel.GuestCount(6, 6)),
      PreviewShelf(ShelfContent.Spinner),
      PreviewShelf(ShelfContent.Failed),
    )
}

@Composable
private fun PreviewScreen(
  shelf: PreviewShelf,
  window: WindowClass,
) {
  Theme(window = window) {
    ShelfScreen(
      content = shelf.content,
      tapes = shelf.tapes,
      pictures = emptyMap(),
      actionsFor = shelf.actionsFor,
      order = ShelfOrder.RecentlyPlayed,
      missing = shelf.missing,
      asking = shelf.asking,
      askingOutside = shelf.askingOutside,
      sticker = shelf.sticker,
      export = shelf.export,
      arrival = null,
      guestCount = shelf.guestCount,
      full = shelf.guestCount?.let { it.tapes >= it.limit } == true,
      zone = TimeZone.UTC,
      dispatcher = {},
    )
  }
}

@Preview
@Composable
private fun ShelfScreenPreview(
  @PreviewParameter(ShelfProvider::class) shelf: PreviewShelf,
) {
  PreviewScreen(shelf, WindowClass())
}

@Preview(widthDp = 820, heightDp = 1180)
@Composable
private fun ShelfScreenMediumPreview(
  @PreviewParameter(ShelfProvider::class) shelf: PreviewShelf,
) {
  PreviewScreen(shelf, WindowClass.of(widthDp = 820f, heightDp = 1180f))
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun ShelfScreenExpandedPreview(
  @PreviewParameter(ShelfProvider::class) shelf: PreviewShelf,
) {
  PreviewScreen(shelf, WindowClass.of(widthDp = 1280f, heightDp = 800f))
}
