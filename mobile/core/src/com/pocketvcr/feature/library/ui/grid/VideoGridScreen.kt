package com.pocketvcr.feature.library.ui.grid

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.library.rememberVideoLibraryPermission
import com.pocketvcr.core.platform.media.PictureScale
import com.pocketvcr.core.platform.media.TapePicture
import com.pocketvcr.core.platform.picker.rememberVideoPicker
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarProvider
import com.pocketvcr.feature.library.ui.grid.components.PreviewSheet
import com.pocketvcr.feature.library.ui.grid.components.SelectionBarState
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.cannot_play_sent
import com.pocketvcr.resources.taping_all_failed
import com.pocketvcr.ui.cannotplay.CannotPlayDialog
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.locals.LocalTapingSession
import com.pocketvcr.ui.taping.SeveralActions
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

// The sheet's shape for a video whose own shape is not known.
private const val PreviewPictureRatio = 16f / 9f

@Immutable
internal data class GridTarget(
  val name: String,
  val held: Int,
)

@Immutable
internal data class GridSelection(
  val selecting: Boolean = false,
  val picked: List<DeviceVideoId> = emptyList(),
  val onTape: Set<DeviceVideoId> = emptySet(),
  val bar: SelectionBarState? = null,
  val target: GridTarget? = null,
) {
  companion object {
    val Idle = GridSelection()
  }
}

@Composable
internal fun VideoGridScreen(
  addTo: TapeId? = null,
  navigator: AppNavigator,
  model: VideoGridModel = assistedMetroViewModel<VideoGridModel, VideoGridModel.Factory> { create(addTo) },
) {
  val tapingSession = LocalTapingSession.current
  val state by model.collectAsState()
  val cells = remember { CellRegistry() }
  val pending = remember { PendingCells() }
  // The picked videos go on the same tape, before the ones the picker brought, so their pictures fly first.
  val browsed = { videos: List<VideoRef>, fromShelf: Boolean ->
    if (state.target != null) pending.set(cells.originsOf(state.picked))
    model.browsed(videos, fromShelf)
  }
  val picker = rememberVideoPicker { browsed(it, false) }
  val permission = rememberVideoLibraryPermission(model::resume)
  val snackbars = remember { SnackbarHostState() }
  val zone = remember { TimeZone.currentSystemDefault() }
  val reportSent = stringResource(Res.string.cannot_play_sent)
  val allFailed = stringResource(Res.string.taping_all_failed)
  val targetName = state.targetName(zone)
  val readers = remember(model) { GridReaders(model.thumbnail, model.inCloud) }

  // Tapes what the picker brought to the shelf. The shelf sent it here to be taped the way the grid
  // tapes several videos.
  LaunchedEffect(navigator) {
    model.awaitShelf()
    navigator.takeBrowsed().takeIf { it.isNotEmpty() }?.let { browsed(it, true) }
  }
  val actions =
    remember(model) {
      SeveralActions(
        cancel = model::cancelTaping,
        keepBrowsing = {
          model.keepBrowsing()
          tapingSession.release()
        },
      )
    }
  GridTapingEffects(state, pending, targetName, zone, onBegun = model::begun, actions = actions)
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.pausePreview() }
  LifecycleResumeEffect(model) {
    model.resume()
    onPauseOrDispose { model.leave() }
  }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = state.selecting && state.target == null && state.preview == null,
    onBackCompleted = model::stopSelecting,
  )
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = state.preview != null,
    onBackCompleted = model::closePreview,
  )

  HandleEvents(model) { event ->
    when (event) {
      is VideoGridModel.Event.Play -> {
        tapingSession.clear()
        navigator.toPlayer(event.tape)
      }
      is VideoGridModel.Event.Taped -> {
        navigator.shelveNewTape(event.tape)
      }
      is VideoGridModel.Event.Shelved -> {
        // The card goes as it does for "Keep browsing", and the shelf shows the tape as it is, with nothing played.
        tapingSession.release()
        navigator.leaveGrid()
      }
      VideoGridModel.Event.Unreadable -> {
        tapingSession.rewind()
        model.couldNotRead()
      }
      VideoGridModel.Event.ReportSent -> {
        snackbars.show(SnackbarMessage(text = reportSent))
      }
      VideoGridModel.Event.AllFailed -> {
        tapingSession.rewind()
        snackbars.show(SnackbarMessage(text = allFailed))
      }
      VideoGridModel.Event.Cancelled -> {
        tapingSession.rewind()
      }
      VideoGridModel.Event.OpenPicker -> {
        picker.pick(several = true)
      }
      VideoGridModel.Event.Back -> {
        navigator.back()
      }
      VideoGridModel.Event.Leave -> {
        // A finished add to a tape ends with the taping's own closing motion, over the screen it goes back to.
        navigator.leaveGrid()
      }
    }
  }

  val dispatcher =
    rememberDispatcher<VideoGridAction> { action ->
      when (action) {
        VideoGridAction.Back -> {
          navigator.back()
        }
        VideoGridAction.Browse -> {
          model.browse()
        }
        VideoGridAction.ChooseMore -> {
          permission.chooseMore()
        }
        VideoGridAction.OpenSettings -> {
          permission.openSettings()
        }
        is VideoGridAction.Open -> {
          model.open(action.id)
        }
        VideoGridAction.NearEnd -> {
          model.nearEnd()
        }
        VideoGridAction.Retry -> {
          model.retry()
        }
        VideoGridAction.Select -> {
          model.startSelecting()
        }
        VideoGridAction.StopSelecting -> {
          model.stopSelecting()
        }
        is VideoGridAction.Pick -> {
          model.toggle(action.id)
        }
        is VideoGridAction.Sweep -> {
          model.sweep(action.id)
        }
        VideoGridAction.Confirm -> {
          if (state.target != null) pending.set(cells.originsOf(state.picked))
          model.confirm()
        }
        is VideoGridAction.ShowPick -> {
          model.showPick(action.index, action.at)
        }
        is VideoGridAction.SeekPreview -> {
          model.seekPreview(action.at)
        }
        is VideoGridAction.RemovePick -> {
          model.removePick(action.index)
        }
        is VideoGridAction.SetPreviewName -> {
          model.setPreviewName(action.name)
        }
        is VideoGridAction.SetPreviewSleeve -> {
          model.setPreviewSleeve(action.sleeve)
        }
        VideoGridAction.TogglePreviewPlay -> {
          model.togglePreviewPlay()
        }
        VideoGridAction.ClosePreview -> {
          model.closePreview()
        }
        VideoGridAction.TapePreview -> {
          // The cells the picks came from, in play order, so their pictures fly as a tap's did.
          state.preview?.let { preview -> pending.set(preview.picks.map { pick -> cells.originOf(pick.id) }) }
          model.tapePreview()
        }
      }
    }

  CompositionLocalProvider(LocalCellRegistry provides cells) {
    SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
      VideoGridScreen(
        state = state,
        readers = readers,
        zone = zone,
        dispatcher = dispatcher,
      )
    }
    val position = model.previewPosition.collectAsStateWithLifecycle()
    val player by model.player.collectAsStateWithLifecycle()
    PreviewSheet(
      preview = state.preview,
      position = { position.value },
      picture = { modifier, aspect ->
        player?.let {
          // A known shape fills the sheet's box of that shape. An unknown one is shown whole.
          if (aspect != null) {
            TapePicture(it, aspect, modifier, PictureScale.Crop)
          } else {
            TapePicture(it, PreviewPictureRatio, modifier, PictureScale.Fit)
          }
        }
      },
      pickPicture = model.pickPicture,
      zone = zone,
      dispatcher = dispatcher,
    )
    // Over the sheet, which a pick that will not play is shown in.
    CannotPlayDialog(
      cannotPlay = state.cannotPlay,
      canSend = model.canSendReports,
      onSend = model::sendCannotPlay,
      onDismiss = model::dismissCannotPlay,
    )
  }
}

@Composable
internal fun VideoGridModel.State.targetName(zone: TimeZone): String? =
  target?.tape?.let { it.name ?: it.shotAt.toTapeDate(zone).date() }
