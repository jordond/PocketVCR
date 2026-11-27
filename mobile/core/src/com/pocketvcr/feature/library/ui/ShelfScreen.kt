package com.pocketvcr.feature.library.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pocketvcr.core.domain.analytics.StoreDoor
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.ShelfView
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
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
import com.pocketvcr.resources.shelf_failed_body
import com.pocketvcr.resources.shelf_failed_retry
import com.pocketvcr.resources.shelf_failed_title
import com.pocketvcr.resources.shelf_guest_count
import com.pocketvcr.resources.shelf_guest_count_description
import com.pocketvcr.resources.shelf_loading
import com.pocketvcr.resources.shelf_order_date_shot
import com.pocketvcr.resources.shelf_order_name
import com.pocketvcr.resources.shelf_order_recently_played
import com.pocketvcr.resources.shelf_removed
import com.pocketvcr.resources.shelf_removed_undo
import com.pocketvcr.resources.shelf_restore_shelf_full
import com.pocketvcr.resources.shelf_sticker_new
import com.pocketvcr.resources.shelf_title
import com.pocketvcr.resources.shelf_unreadable
import com.pocketvcr.resources.shelf_usage_counts_notice
import com.pocketvcr.resources.shelf_usage_counts_settings
import com.pocketvcr.resources.sleeve_not_added
import com.pocketvcr.resources.taping_all_failed
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.ExportTag
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.components.SleeveLayout
import com.pocketvcr.ui.components.SleeveMeasures
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.TapeSleeve
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.rememberShelfGrid
import com.pocketvcr.ui.components.rememberSleeveMeasures
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.kit.DropdownMenu
import com.pocketvcr.ui.kit.DropdownMenuItem
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.rememberPanelAnchor
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.snackbar.SnackbarDuration
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.locals.LocalWindowClass
import com.pocketvcr.ui.navigation.toStoreTarget
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Motion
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@Composable
internal fun ShelfScreen(model: ShelfModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val picker = rememberVideoPicker(model::picked)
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
  val notRestored = stringResource(Res.string.shelf_restore_shelf_full)
  val noneCouldBePlayed = stringResource(Res.string.taping_all_failed)
  val arrived = stringResource(Res.string.purchase_arrived)
  val packArrived = stringResource(Res.string.purchase_arrived_pack)
  val seeIt = stringResource(Res.string.purchase_arrived_action)
  val usageCountsNotice = stringResource(Res.string.shelf_usage_counts_notice)
  val usageCountsSettings = stringResource(Res.string.shelf_usage_counts_settings)
  val openGate = LocalGate.current

  RemovedOffers(state.removed, snackbars, removed, undo, model::restore)
  LaunchedEffect(state.flyer?.promo) { model.flyerShown() }
  LifecycleResumeEffect(model) {
    model.resume()
    model.visit()
    onPauseOrDispose { }
  }

  HandleEvents(model) { event ->
    when (event) {
      is ShelfModel.Event.Play -> {
        val origin = tapped?.takeIf { it.tape == event.tape }?.origin
        navigator.toPlayer(event.tape, origin = origin)
        tapped = null
      }
      ShelfModel.Event.OpenGrid -> {
        navigator.toVideoGrid()
      }
      is ShelfModel.Event.OpenGridFor -> {
        navigator.toVideoGrid(addTo = event.tape)
      }
      is ShelfModel.Event.OpenTrim -> {
        navigator.toTrim(event.tape, event.part)
      }
      is ShelfModel.Event.OpenPicker -> {
        picker.pick(event.limit)
      }
      is ShelfModel.Event.TapeSeveral -> {
        navigator.toVideoGrid(browsed = event.videos)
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
            onAction = {
              model.storeOpened(StoreDoor.Snackbar)
              if (isPack) navigator.toStore() else navigator.toCard()
            },
            duration = SnackbarDuration.Long,
          ),
        )
      }
      ShelfModel.Event.NotRestored -> {
        snackbars.show(SnackbarMessage(text = notRestored))
      }
      is ShelfModel.Event.Noticed -> {
        val text =
          when (event.notice) {
            ShelfNotice.NoneCouldBePlayed -> noneCouldBePlayed
            ShelfNotice.VideoCouldNotBePlayed -> unreadable
          }
        snackbars.show(SnackbarMessage(text = text))
      }
      ShelfModel.Event.UsageCountsNotice -> {
        snackbars.show(
          SnackbarMessage(
            text = usageCountsNotice,
            actionLabel = usageCountsSettings,
            onAction = navigator::toSettings,
            duration = SnackbarDuration.Long,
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
        is ShelfAction.OpenStore -> {
          model.storeOpened(action.door)
          navigator.toStore()
        }
        ShelfAction.OpenFlyer -> {
          model.openFlyer()?.let(navigator::toStoreTarget)
        }
        ShelfAction.DismissFlyer -> {
          model.dismissFlyer()
        }
        is ShelfAction.Play -> {
          tapped = action.origin?.let { TappedSleeve(action.id, it) }
          model.play(action.id)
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
        is ShelfAction.OpenContents -> {
          model.seeFailures(action.id)
          navigator.toTapeContents(action.id)
        }
        is ShelfAction.AddVideos -> {
          model.addVideos(action.id)
        }
        is ShelfAction.Trim -> {
          model.trim(action.id)
        }
        is ShelfAction.Remove -> {
          model.remove(action.id)
        }
        is ShelfAction.Edit -> {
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
        is ShelfAction.Pull -> {
          model.pull(action.id, action.spine, action.tilt)
        }
        ShelfAction.PutBack -> {
          model.putBack()
        }
        is ShelfAction.SetView -> {
          model.setView(action.view)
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

  val summaries =
    remember(state.tapes, state.goneParts, state.adds) {
      state.tapes.associate { it.id to state.summaryOf(it) }
    }

  val requested = taping.requested
  LaunchedEffect(requested) {
    if (requested != null) {
      model.shelve(requested)
      taping.accept()
    }
  }

  val run = taping.run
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
      summaries = summaries,
      pictures = state.pictures,
      actionsFor = state.actionsFor,
      order = state.order,
      view = state.view,
      pulled = state.pulled,
      missing = state.missing,
      asking = state.asking,
      askingOutside = state.asking?.id in state.outside,
      sticker = state.sticker,
      export = state.export,
      arrival = arrival,
      guestCount = state.guestCount,
      full = state.full,
      storeButton = state.storeButton,
      // A taping lands on a place in the list, which the flyer going would move.
      flyer = state.flyer.takeIf { arrival == null },
      zone = zone,
      dispatcher = dispatcher,
    )
  }
}

/**
 * Keeps an Undo up for each tape in [offered] for as long as the Model offers it. The Model keeps
 * the time, so the message has none of its own, and a shelf that is come back to shows it again.
 */
@Composable
private fun RemovedOffers(
  offered: List<Tape>,
  snackbars: SnackbarHostState,
  text: String,
  actionLabel: String,
  onUndo: (Tape) -> Unit,
) {
  val shown = remember(snackbars) { mutableSetOf<TapeId>() }
  LaunchedEffect(snackbars, offered) {
    val ids = offered.mapTo(mutableSetOf()) { it.id }
    (shown - ids).forEach { snackbars.drop(RemovedKey(it)) }
    offered.filter { it.id !in shown }.forEach { tape ->
      snackbars.pin(
        SnackbarMessage(
          text = text,
          actionLabel = actionLabel,
          onAction = { onUndo(tape) },
          key = RemovedKey(tape.id),
          timeout = Duration.INFINITE,
        ),
      )
    }
    shown.clear()
    shown += ids
  }
}

private data class RemovedKey(
  val tape: TapeId,
)

/** The share of its width a view of the shelf moves as the switcher swaps it for the next. */
private const val ViewSwitchShare = 0.08f

/**
 * One view of the shelf giving way to another: the new one fades in, moving a little from the side
 * of its segment in the switcher, while the old one fades out the other way. Reduced motion keeps
 * only the fade.
 */
internal fun AnimatedContentTransitionScope<ShelfView>.viewSwitch(reducedMotion: Boolean): ContentTransform {
  val enter = fadeIn(tween(Motion.Base, delayMillis = Motion.Fast / 2, easing = Motion.EaseOut))
  val exit = fadeOut(tween(Motion.Fast, easing = Motion.EaseIn))
  if (reducedMotion) return (enter togetherWith exit).using(null)
  val sign = if (targetState.ordinal > initialState.ordinal) 1 else -1
  val slide = tween<IntOffset>(Motion.Base, easing = Motion.Standard)
  return (enter + slideInHorizontally(slide) { (it * ViewSwitchShare).toInt() * sign })
    .togetherWith(exit + slideOutHorizontally(slide) { -(it * ViewSwitchShare).toInt() * sign })
    .using(null)
}

/** What fills the shelf under its header (screens.md section 3, "States"). */
internal enum class ShelfContent { Blank, Spinner, Empty, Tapes, Failed }

/**
 * A new [tape] that is on its way to the shelf. Its sleeve is [concealed] until the taping
 * has landed on it, and [reports] where it is laid out once the taping needs to know. Until the
 * taping ends its sleeve shows the [picture] the taping carried, so the two do not differ.
 */
@Immutable
internal data class ShelfArrival(
  val tape: TapeId,
  val concealed: Boolean,
  val reports: Boolean,
  val picture: ImageBitmap?,
)

/**
 * The shelf: the stored tapes in their [order], laid out as [view] says, with stickers and
 * the missing state. The slot of a tape in [arrival] is scrolled into view.
 */
@Composable
internal fun ShelfScreen(
  content: ShelfContent,
  tapes: List<Tape>,
  summaries: Map<TapeId, TapeSummary>,
  pictures: Map<TapeId, ImageBitmap>,
  actionsFor: Tape?,
  order: ShelfOrder,
  view: ShelfView,
  pulled: PulledSpine?,
  missing: Set<TapeId>,
  asking: Tape?,
  askingOutside: Boolean,
  sticker: TapeId?,
  export: ExportState.Running?,
  arrival: ShelfArrival?,
  guestCount: ShelfModel.GuestCount?,
  full: Boolean,
  storeButton: StoreButton?,
  flyer: Flyer?,
  zone: TimeZone,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  val large = LocalWindowClass.current.large
  val reducedMotion = LocalReducedMotion.current
  val sorted = order.takeIf { content == ShelfContent.Tapes }
  // The switcher shows on an empty shelf too, so a view can be picked before the first tape.
  val switchable = content == ShelfContent.Tapes || content == ShelfContent.Empty
  val inHand =
    pulled?.takeIf { content == ShelfContent.Tapes && view == ShelfView.Shelf }?.let { spine ->
      tapes.firstOrNull { it.id == spine.tape }?.let { spine to it }
    }
  val anchor = rememberPanelAnchor()
  Ground(Ground.Aisle, modifier = modifier.fillMaxSize()) {
    // The grid runs under the gesture bar and pads its own foot; anything else keeps clear of it.
    Column(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)) {
      ShelfHeader(
        export = export,
        order = sorted.takeIf { large },
        view = view.takeIf { large && switchable },
        guestCount = guestCount.takeIf { large && sorted != null },
        dispatcher = dispatcher,
      )
      if (switchable && !large) SortControl(sorted, view, guestCount.takeIf { sorted != null }, dispatcher)
      Box(
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .then(if (content == ShelfContent.Tapes) Modifier else Modifier.safePadding(WindowInsetsSides.Bottom)),
        contentAlignment = Alignment.Center,
      ) {
        when (content) {
          ShelfContent.Blank -> {}
          ShelfContent.Spinner -> {
            Spinner(contentDescription = stringResource(Res.string.shelf_loading))
          }
          ShelfContent.Empty -> {
            EmptyShelf(view, dispatcher)
          }
          ShelfContent.Tapes -> {
            val shelf = ShelfTapes(tapes, order, summaries, pictures, missing, sticker, arrival, zone, flyer)
            // Each view keeps its own scroll, so a switch starts at the top.
            AnimatedContent(
              targetState = view,
              modifier = Modifier.fillMaxSize(),
              transitionSpec = { viewSwitch(reducedMotion) },
              label = "ShelfView",
            ) { shown ->
              when (shown) {
                ShelfView.Sleeves -> {
                  TapeGrid(shelf, anchor, dispatcher)
                }
                ShelfView.Shelf -> {
                  TapeShelf(
                    shelf,
                    inHand?.first?.tape,
                    { id, spine, tilt -> dispatcher(ShelfAction.Pull(id, spine, tilt)) },
                    anchor,
                    dispatcher,
                  )
                }
                ShelfView.Grid -> {
                  TapePictureGrid(shelf, anchor, dispatcher)
                }
              }
            }
            ShelfFoot(full, storeButton, dispatcher, Modifier.align(Alignment.BottomCenter))
          }
          ShelfContent.Failed -> {
            FailedShelf(dispatcher)
          }
        }
      }
    }
    inHand?.let { (spine, tape) ->
      PulledTape(
        pulled = spine,
        tape = tape,
        summary = summaries[tape.id] ?: tape.summary(),
        picture = pictures[tape.id],
        available = tape.id !in missing,
        zone = zone,
        actionsAnchor = anchor,
        dispatcher = dispatcher,
        onPutBack = dispatcher.rememberRelay(ShelfAction.PutBack),
      )
    }
    TapeActionsSheet(actionsFor, actionsFor?.let { summaries[it.id] }, zone, anchor, dispatcher)
    MissingDialog(asking, askingOutside, dispatcher)
  }
}
