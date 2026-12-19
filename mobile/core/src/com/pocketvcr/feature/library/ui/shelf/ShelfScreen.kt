package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.core.platform.library.rememberPhotoSelection
import com.pocketvcr.core.platform.library.rememberVideoLibraryPermission
import com.pocketvcr.core.platform.picker.rememberVideoPicker
import com.pocketvcr.designsystem.kit.feedback.Spinner
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.holiday.holidayLightsRoom
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.overlay.rememberPanelAnchor
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarProvider
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.window.LocalWindowClass
import com.pocketvcr.feature.library.ui.common.summary
import com.pocketvcr.feature.library.ui.shelf.components.EmptyShelf
import com.pocketvcr.feature.library.ui.shelf.components.FailedShelf
import com.pocketvcr.feature.library.ui.shelf.components.MissingDialog
import com.pocketvcr.feature.library.ui.shelf.components.PulledTape
import com.pocketvcr.feature.library.ui.shelf.components.ShelfFoot
import com.pocketvcr.feature.library.ui.shelf.components.ShelfHeader
import com.pocketvcr.feature.library.ui.shelf.components.ShelfTapes
import com.pocketvcr.feature.library.ui.shelf.components.SortControl
import com.pocketvcr.feature.library.ui.shelf.components.TapeActionsSheet
import com.pocketvcr.feature.library.ui.shelf.components.TapeGrid
import com.pocketvcr.feature.library.ui.shelf.components.TapePictureGrid
import com.pocketvcr.feature.library.ui.shelf.components.TapeShelf
import com.pocketvcr.feature.library.ui.shelf.components.TappedSleeve
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.toStoreTarget
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.shelf_loading
import com.pocketvcr.ui.cannotplay.CannotPlayDialog
import com.pocketvcr.ui.locals.LocalLaunchReady
import com.pocketvcr.ui.locals.LocalPlayerOrigin
import com.pocketvcr.ui.locals.LocalTapingSession
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ShelfScreen(
  navigator: AppNavigator,
  model: ShelfModel = metroViewModel(),
) {
  val state by model.collectAsState()
  val picker = rememberVideoPicker(model::picked)
  // Saved, since the process can end while the system picker is in front.
  var finding by rememberSaveable { mutableStateOf<String?>(null) }
  val finder = rememberVideoPicker { videos -> finding?.let { model.foundVideo(TapeId(it), videos) } }
  val permission = rememberVideoLibraryPermission(model::addVideo)
  val photoSelection = rememberPhotoSelection(model::resume)
  val snackbars = remember { SnackbarHostState() }
  val messages = rememberShelfMessages(snackbars)
  val zone = remember { TimeZone.currentSystemDefault() }
  val taping = LocalTapingSession.current
  val playerOrigin = LocalPlayerOrigin.current
  var tapped by remember { mutableStateOf<TappedSleeve?>(null) }

  val launchReady = LocalLaunchReady.current
  val read = state.content != ShelfContent.Blank
  LaunchedEffect(read) { if (read) launchReady() }
  RemovedOffers(state.removed, state.removedAgain, snackbars, model::restore, state.lastCopies)
  LaunchedEffect(state.flyer?.promo) { model.flyerShown() }
  LifecycleResumeEffect(model) {
    model.resume()
    model.visit()
    onPauseOrDispose { }
  }
  val requested = taping.requested
  LaunchedEffect(requested) {
    if (requested != null) {
      model.shelve(requested)
      taping.accept()
    }
  }

  HandleEvents(model) { event ->
    when (event) {
      ShelfModel.Event.AskAccess -> {
        permission.request()
      }
      is ShelfModel.Event.OpenStore -> {
        navigator.toStoreTarget(event.target)
      }
      is ShelfModel.Event.Play -> {
        val origin = tapped?.takeIf { it.tape == event.tape }?.origin
        playerOrigin.give(event.tape, origin)
        navigator.toPlayer(event.tape)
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
      ShelfModel.Event.OpenPicker -> {
        picker.pick(several = true)
      }
      is ShelfModel.Event.FindVideo -> {
        finding = event.tape.value
        finder.pick(several = false)
      }
      ShelfModel.Event.TrimCleared -> {
        messages.trimCleared()
      }
      is ShelfModel.Event.TapeSeveral -> {
        navigator.toVideoGrid(browsed = event.videos)
      }
      ShelfModel.Event.Unreadable -> {
        model.couldNotRead()
      }
      ShelfModel.Event.ReportSent -> {
        messages.reportSent()
      }
      is ShelfModel.Event.Arrived -> {
        messages.arrived(event.item) {
          model.storeOpened(StoreDoor.Snackbar)
          if (event.item is StoreItem.OfPack) navigator.toStore() else navigator.toCard()
        }
      }
      ShelfModel.Event.Failed -> {
        messages.failed()
      }
      is ShelfModel.Event.Noticed -> {
        messages.noticed(event.notice)
      }
      ShelfModel.Event.UsageCountsNotice -> {
        messages.usageCounts(navigator::toSettings)
      }
    }
  }

  val dispatcher =
    rememberDispatcher<ShelfAction> { action ->
      when (action) {
        ShelfAction.AddVideo -> {
          model.beginAddVideo()
        }
        ShelfAction.OpenSettings -> {
          navigator.toSettings()
        }
        is ShelfAction.OpenStore -> {
          model.storeOpened(action.door)
          navigator.toStore()
        }
        ShelfAction.OpenFlyer -> {
          model.openFlyer()
        }
        ShelfAction.DismissFlyer -> {
          model.dismissFlyer()
        }
        is ShelfAction.Play -> {
          tapped = action.origin?.let { TappedSleeve(action.id, it) }
          model.play(action.id)
        }
        is ShelfAction.Arrived -> {
          if (action.begins && !taping.showing) {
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
          model.pull(action.id, action.spine, action.tiltDegrees)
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
        ShelfAction.FindVideo -> {
          model.findVideo()
        }
        ShelfAction.Retry -> {
          model.load()
        }
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    ShelfScreen(
      state = state,
      arrival = rememberShelfArrival(taping, state.incoming),
      zone = zone,
      dispatcher = dispatcher,
    )
  }
  CannotPlayDialog(
    cannotPlay = state.cannotPlay,
    canSend = model.canSendReports,
    onSend = model::sendCannotPlay,
    onDismiss = model::dismissCannotPlay,
  )
}

/**
 * Hides the flyer while a tape in [arrival] is on its way, since the taping lands on a place in the
 * list that the flyer would move.
 */
@Composable
internal fun ShelfScreen(
  state: ShelfModel.State,
  arrival: ShelfArrival?,
  zone: TimeZone,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  val large = LocalWindowClass.current.large
  val reducedMotion = LocalReducedMotion.current
  val content = state.content
  val view = state.view
  val sorted = state.order.takeIf { content == ShelfContent.Tapes }
  // The switcher shows on an empty shelf too, so a view can be picked before the first tape.
  val switchable = content == ShelfContent.Tapes || content == ShelfContent.Empty
  val inHand =
    state.pulled?.takeIf { content == ShelfContent.Tapes && view == ShelfView.Shelf }?.let { spine ->
      state.tapes.firstOrNull { it.id == spine.tape }?.let { spine to it }
    }
  val anchor = rememberPanelAnchor()
  val shown by rememberShown(content != ShelfContent.Blank)
  // Read while placing only, so the foot strip's height moves the snowbank without a recomposition.
  val foot = remember { mutableIntStateOf(0) }
  GroundSurface(Ground.Aisle, modifier = modifier.fillMaxSize()) {
    ShelfHoliday(raise = { if (content == ShelfContent.Tapes) foot.intValue else 0 })
    // The grid runs under the gesture bar and pads its own foot; anything else keeps clear of it.
    Column(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)) {
      ShelfHeader(
        modifier = Modifier.padding(top = holidayLightsRoom()),
        export = state.export,
        order = sorted.takeIf { large },
        view = view.takeIf { large && switchable },
        dispatcher = dispatcher,
      )
      if (switchable && !large) {
        SortControl(
          sorted,
          view,
          dispatcher,
          Modifier.graphicsLayer { alpha = shown },
        )
      }
      Box(
        Modifier
          .weight(1f)
          .graphicsLayer { alpha = shown }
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
            val shelf =
              ShelfTapes(
                state.tapes,
                state.order,
                state.summaries,
                state.pictures,
                state.missing,
                state.sticker,
                arrival,
                zone,
                state.flyer.takeIf { arrival == null },
              )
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
            ShelfFoot(
              state.storeButton,
              dispatcher,
              Modifier.align(Alignment.BottomCenter).onSizeChanged { foot.intValue = it.height },
            )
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
        summary = state.summaries[tape.id] ?: tape.summary(),
        picture = state.pictures[tape.id],
        available = tape.id !in state.missing,
        zone = zone,
        actionsAnchor = anchor,
        dispatcher = dispatcher,
        onPutBack = dispatcher.rememberRelay(ShelfAction.PutBack),
      )
    }
    val actionsFor = state.actionsFor
    TapeActionsSheet(actionsFor, actionsFor?.let { state.summaries[it.id] }, zone, anchor, dispatcher)
    MissingDialog(state.asking, state.askingOutside, dispatcher)
  }
}

/**
 * Fades the shelf's body in once its tapes are read, so they do not pop in under the header. A shelf that
 * is read already when it opens shows at once.
 */
@Composable
private fun rememberShown(read: Boolean): State<Float> {
  val shown = remember { Animatable(if (read) 1f else 0f) }
  LaunchedEffect(read) {
    if (read) shown.animateTo(1f, tween(Motion.Base, easing = Motion.EaseOut))
  }
  return shown.asState()
}
