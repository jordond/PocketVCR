package com.pocketvcr.feature.library.ui.grid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.platform.files.rememberVideoLibraryPermission
import com.pocketvcr.core.platform.files.rememberVideoPicker
import com.pocketvcr.feature.library.ui.grid.components.BarLayout
import com.pocketvcr.feature.library.ui.grid.components.CellSelection
import com.pocketvcr.feature.library.ui.grid.components.MonthHeading
import com.pocketvcr.feature.library.ui.grid.components.OverLimitDialog
import com.pocketvcr.feature.library.ui.grid.components.SelectionBar
import com.pocketvcr.feature.library.ui.grid.components.SelectionBarState
import com.pocketvcr.feature.library.ui.grid.components.VideoCell
import com.pocketvcr.feature.library.ui.grid.components.videoPrint
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.grid_browse
import com.pocketvcr.resources.grid_choose_more
import com.pocketvcr.resources.grid_empty_body
import com.pocketvcr.resources.grid_empty_title
import com.pocketvcr.resources.grid_failed
import com.pocketvcr.resources.grid_failed_retry
import com.pocketvcr.resources.grid_loading
import com.pocketvcr.resources.grid_open_settings
import com.pocketvcr.resources.grid_opening
import com.pocketvcr.resources.grid_refused_body
import com.pocketvcr.resources.grid_refused_title
import com.pocketvcr.resources.grid_select
import com.pocketvcr.resources.grid_shared_note
import com.pocketvcr.resources.grid_stop_selecting
import com.pocketvcr.resources.grid_tagline
import com.pocketvcr.resources.grid_tagline_add_to
import com.pocketvcr.resources.grid_tagline_selecting
import com.pocketvcr.resources.grid_title
import com.pocketvcr.resources.grid_title_add_to
import com.pocketvcr.resources.grid_title_selecting
import com.pocketvcr.resources.shelf_unreadable
import com.pocketvcr.resources.taping_all_failed
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.moment
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.taping.FlightCell
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.EmptyState
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Spinner
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import com.pocketvcr.ui.navigation.SeveralActions
import com.pocketvcr.ui.navigation.SeveralRun
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The tape the grid is adding videos to, as the header names it. */
@Immutable
internal data class GridTarget(
  val name: String,
  val held: Int,
)

/** What the grid shows while videos are picked. It is [Idle] otherwise. */
@Immutable
internal data class GridSelection(
  val selecting: Boolean = false,
  val picked: List<DeviceVideoId> = emptyList(),
  val onTape: Set<DeviceVideoId> = emptySet(),
  /** The limit is reached, so a video that is not picked cannot be. */
  val drained: Boolean = false,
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
  model: VideoGridModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val cells = remember { CellRegistry() }
  val pending = remember { PendingCells() }
  // The picked videos go on the same tape, before the ones the picker brought, so their pictures fly first.
  val browsed = { videos: List<VideoRef>, fromShelf: Boolean ->
    pending.set(cells.originsOf(model.state.value.picked))
    if (!model.browsed(videos, fromShelf)) pending.take()
  }
  val picker = rememberVideoPicker { browsed(it, false) }
  val permission = rememberVideoLibraryPermission(model::resume)
  val snackbars = remember { SnackbarHostState() }
  val zone = remember { TimeZone.currentSystemDefault() }
  val unreadable = stringResource(Res.string.shelf_unreadable)
  val allFailed = stringResource(Res.string.taping_all_failed)
  val target = state.target?.tape
  val targetName = target?.let { it.name ?: it.shotAt.toTapeDate(zone).date() }
  val sleeve = state.sleeve
  val targetPrint = target?.let { tapePrint(it, zone, sleeve?.picture) }
  val actions =
    remember(model, navigator) {
      SeveralActions(
        cancel = model::cancelTaping,
        keepBrowsing = {
          model.keepBrowsing()
          navigator.taping.release()
        },
      )
    }

  LaunchedEffect(addTo) { model.addTo(addTo) }
  // What the picker brought to the shelf, which sent it here to be taped as the grid tapes several.
  LaunchedEffect(navigator) {
    model.awaitShelf()
    navigator.takeBrowsed().takeIf { it.isNotEmpty() }?.let { browsed(it, true) }
  }
  LaunchedEffect(state.taping) { state.taping?.let(navigator.taping::progress) }
  val dialogEndsTaping = state.overLimit?.endsTaping == true
  LaunchedEffect(dialogEndsTaping) { if (dialogEndsTaping) navigator.taping.clear() }
  LifecycleResumeEffect(model) {
    model.resume()
    onPauseOrDispose { model.leave() }
  }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = state.selecting && state.target == null,
    onBackCompleted = model::stopSelecting,
  )

  val openGate = LocalGate.current
  // The Model knows the first video and the tape, so the sleeve is theirs also when no cell is on the screen to say it.
  val sleevePrint =
    targetPrint
      ?: sleeve?.first?.let { videoPrint(it, zone, state.nextSleeve.color, sleeve.picture) }
      ?: pickerPrint(state.nextSleeve, zone)
  // Both effects follow the Model's state, so they hold for a tap, the bar and the system picker alike.
  LaunchedEffect(state.taping != null) {
    val taping = state.taping ?: return@LaunchedEffect
    // Where the session survives a rotation it still has the run, and begun again it would start over.
    if (navigator.taping.showing) return@LaunchedEffect
    // Where it does not, as on Android, the Model has what the card was begun with.
    // The cells' bounds are those of the old orientation, so it keeps the print and no flights.
    val kept = model.card
    val origins = if (kept == null) pending.take() else emptyList()
    val first = origins.firstOrNull()
    val drawn = if (targetPrint == null) first?.print?.picture else null
    val print = kept?.print ?: sleevePrint.copy(picture = drawn ?: sleevePrint.picture)
    if (kept == null) model.begun(TapingCard(print))
    val cells = origins.map { origin -> origin?.let { FlightCell(it.bounds, it.print.picture) } }
    val several = SeveralRun(count = taping, videos = taping.of, onto = targetName, cells = cells, actions = actions)
    navigator.taping.beginMany(print, first?.bounds, several)
  }
  // A picture that is read after the card began, as one whose cell was off the screen is, is printed when it arrives.
  LaunchedEffect(sleeve?.picture) {
    val picture = sleeve?.picture ?: return@LaunchedEffect
    model.card?.let { if (it.print.picture == null) model.begun(TapingCard(it.print.copy(picture = picture))) }
    navigator.taping.picture(picture)
  }
  LaunchedEffect(state.opening) {
    if (state.opening != null) pending.take().firstOrNull()?.let { navigator.taping.begin(it.print, it.bounds) }
  }
  HandleEvents(model) { event ->
    when (event) {
      is VideoGridModel.Event.Play -> {
        navigator.taping.clear()
        navigator.toPlayer(event.tape)
      }
      is VideoGridModel.Event.Taped -> {
        navigator.shelveNewTape(event.tape)
      }
      is VideoGridModel.Event.Shelved -> {
        // The card goes as it does for "Keep browsing", and the shelf shows the tape as it is, with nothing played.
        navigator.taping.release()
        navigator.leaveGrid()
      }
      VideoGridModel.Event.Unreadable -> {
        navigator.taping.rewind()
        snackbars.show(SnackbarMessage(text = unreadable))
      }
      is VideoGridModel.Event.OpenGate -> {
        navigator.taping.rewind()
        openGate(event.gate)
      }
      VideoGridModel.Event.AllFailed -> {
        navigator.taping.rewind()
        snackbars.show(SnackbarMessage(text = allFailed))
      }
      VideoGridModel.Event.Cancelled -> {
        navigator.taping.rewind()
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
          model.browse()?.let(picker::pick)
        }
        VideoGridAction.ChooseMore -> {
          permission.chooseMore()
        }
        VideoGridAction.OpenSettings -> {
          permission.openSettings()
        }
        is VideoGridAction.Open -> {
          pending.set(listOf(action.origin))
          if (!model.open(action.id)) pending.take()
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
          if (model.state.value.target == null) model.stopSelecting() else navigator.back()
        }
        is VideoGridAction.Pick -> {
          model.toggle(action.id)
        }
        VideoGridAction.Confirm -> {
          pending.set(cells.originsOf(model.state.value.picked))
          if (!model.confirm()) pending.take()
        }
        VideoGridAction.DismissOverLimit -> {
          model.dismissOverLimit()
        }
      }
    }

  CompositionLocalProvider(LocalCellRegistry provides cells) {
    SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
      VideoGridScreen(
        content = state.content,
        sharedRow = state.showsSharedRow,
        sections = state.sections,
        onShelf = state.onShelf,
        opening = state.opening,
        adding = state.adding,
        nextSleeve = state.nextSleeve,
        selection = state.selection(targetName),
        overLimit = state.overLimit,
        thumbnail = model.thumbnail,
        leftOff = model.leftOffRows,
        inCloud = model.inCloud,
        zone = zone,
        dispatcher = dispatcher,
      )
    }
  }
}

/** The cells a tap or the bar read, held until the effect that starts the taping takes them. */
private class PendingCells {
  private var origins: List<CellOrigin?> = emptyList()

  fun set(cells: List<CellOrigin?>) {
    origins = cells
  }

  fun take(): List<CellOrigin?> = origins.also { origins = emptyList() }
}

private fun VideoGridModel.State.selection(targetName: String?): GridSelection =
  if (!selecting) {
    GridSelection.Idle
  } else {
    GridSelection(
      selecting = true,
      picked = picked,
      onTape = onTape,
      drained = limits.room <= 0,
      bar = SelectionBarState.of(limits, note, inCloud.size, action),
      target = target?.let { GridTarget(targetName.orEmpty(), it.tape.parts.size) },
    )
  }

/** What the sleeve of [tape] says, which the taping prints again while videos are added to it. */
@Composable
internal fun tapePrint(
  tape: Tape,
  zone: TimeZone,
  picture: ImageBitmap?,
): SleevePrint {
  val made = remember(tape.shotAt, zone) { tape.shotAt.toTapeDate(zone) }
  return SleevePrint(
    name = tape.name ?: made.date(),
    secondLine = if (tape.name == null) made.moment() else made.date(),
    duration = tape.parts.runtime().tapeLength(),
    sleeveColor = tape.sleeve.color,
    picture = picture,
    style = tape.sleeveStyle,
    stickers = tape.stickers,
  )
}

/** What a new sleeve says for videos from the system picker, which the grid does not list, so there is no video to read it from. */
@Composable
private fun pickerPrint(
  sleeve: Sleeve,
  zone: TimeZone,
): SleevePrint {
  val made = remember(zone) { Clock.System.now().toTapeDate(zone) }
  return SleevePrint(made.date(), made.moment(), duration = "", sleeveColor = sleeve.color, picture = null)
}
