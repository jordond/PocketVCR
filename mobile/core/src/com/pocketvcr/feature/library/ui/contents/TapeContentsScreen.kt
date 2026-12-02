package com.pocketvcr.feature.library.ui.contents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.library.rememberPhotoSelection
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHost
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contents.components.ContentsAddVideos
import com.pocketvcr.feature.library.ui.contents.components.ContentsDropStrip
import com.pocketvcr.feature.library.ui.contents.components.ContentsDropTarget
import com.pocketvcr.feature.library.ui.contents.components.ContentsPickedCard
import com.pocketvcr.feature.library.ui.contents.components.ContentsPickedStrip
import com.pocketvcr.feature.library.ui.contents.components.ContentsPictureCard
import com.pocketvcr.feature.library.ui.contents.components.ContentsPicturePreview
import com.pocketvcr.feature.library.ui.contents.components.ContentsPictureStrip
import com.pocketvcr.feature.library.ui.contents.components.ContentsPreview
import com.pocketvcr.feature.library.ui.contents.components.ContentsStrip
import com.pocketvcr.feature.library.ui.contents.components.ContentsTrimCard
import com.pocketvcr.feature.library.ui.contents.components.ContentsTrimStrip
import com.pocketvcr.feature.library.ui.contents.components.StripBlock
import com.pocketvcr.feature.library.ui.contents.components.StripDrag
import com.pocketvcr.feature.library.ui.contents.components.StripTrimLane
import com.pocketvcr.feature.library.ui.contents.components.TapeOverview
import com.pocketvcr.feature.library.ui.contents.components.TapeStrip
import com.pocketvcr.feature.library.ui.contents.components.rememberTapeStripState
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.PlayerEntry
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.change_failed
import com.pocketvcr.resources.contents_all_missing
import com.pocketvcr.resources.contents_count_all_missing
import com.pocketvcr.resources.contents_count_ready
import com.pocketvcr.resources.contents_hint
import com.pocketvcr.resources.contents_label_old
import com.pocketvcr.resources.contents_label_turned
import com.pocketvcr.resources.contents_label_update
import com.pocketvcr.resources.contents_line
import com.pocketvcr.resources.contents_order_changed
import com.pocketvcr.resources.contents_picture_hint
import com.pocketvcr.resources.contents_put_back_already
import com.pocketvcr.resources.contents_put_back_full
import com.pocketvcr.resources.contents_put_back_shelf_full
import com.pocketvcr.resources.contents_room
import com.pocketvcr.resources.contents_taken_off
import com.pocketvcr.resources.contents_title
import com.pocketvcr.resources.contents_trim_hint
import com.pocketvcr.resources.contents_trimmed
import com.pocketvcr.resources.contents_undo
import com.pocketvcr.resources.contents_videos
import com.pocketvcr.resources.label_failed
import com.pocketvcr.resources.label_picture_old
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.print.BackButton
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

@Composable
internal fun TapeContentsScreen(
  tape: TapeId,
  navigator: AppNavigator,
  model: TapeContentsModel = assistedMetroViewModel<TapeContentsModel, TapeContentsModel.Factory> { create(tape) },
) {
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val zone = remember { TimeZone.currentSystemDefault() }
  val photoSelection = rememberPhotoSelection(model::refresh)
  val orderChanged = stringResource(Res.string.contents_order_changed)
  val undo = stringResource(Res.string.contents_undo)
  val labelOldStart = stringResource(Res.string.contents_label_old)
  val labelOldFirst = stringResource(Res.string.label_picture_old)
  val labelOldPicture = stringResource(Res.string.contents_label_turned)
  val labelUpdate = stringResource(Res.string.contents_label_update)
  val labelFailed = stringResource(Res.string.label_failed)
  val trimmed = stringResource(Res.string.contents_trimmed)
  val changeFailed = stringResource(Res.string.change_failed)

  LifecycleResumeEffect(model) {
    model.refresh()
    onPauseOrDispose { }
  }

  val offers = state.offers
  Offered(
    snackbars,
    MovedKey,
    text = orderChanged.takeIf { offers.moved != null },
    actionLabel = undo,
    onAction = model::undoMove,
    offeredAgain = offers.again,
  )
  Offered(
    snackbars,
    TakenOffKey,
    text =
      offers.takenOff.size
        .takeIf { it > 0 }
        ?.let { pluralStringResource(Res.plurals.contents_taken_off, it, it) },
    actionLabel = undo,
    onAction = model::putBack,
    offeredAgain = offers.again,
  )
  Offered(
    snackbars,
    TrimmedKey,
    text = trimmed.takeIf { offers.trimmed != null },
    actionLabel = undo,
    onAction = model::undoTrim,
    offeredAgain = offers.again,
  )
  Offered(
    snackbars,
    LabelKey,
    text =
      when (offers.label) {
        LabelOffer.OldStart -> labelOldStart
        LabelOffer.OldFirst -> labelOldFirst
        LabelOffer.OldPicture -> labelOldPicture
        null -> null
      },
    actionLabel = labelUpdate,
    onAction = model::updateLabel,
  )

  HandleEvents(model) { event ->
    when (event) {
      is TapeContentsModel.Event.NotPutBack -> {
        val words =
          when (event.reason) {
            TapeContentsModel.Event.NotPutBack.Reason.AlreadyBack -> Res.plurals.contents_put_back_already
            TapeContentsModel.Event.NotPutBack.Reason.TapeFull -> Res.plurals.contents_put_back_full
            TapeContentsModel.Event.NotPutBack.Reason.ShelfFull -> Res.plurals.contents_put_back_shelf_full
          }
        snackbars.show(SnackbarMessage(text = getPluralString(words, event.count, event.count)))
      }
      TapeContentsModel.Event.LabelNotUpdated -> {
        snackbars.show(SnackbarMessage(text = labelFailed))
      }
      TapeContentsModel.Event.Failed -> {
        snackbars.show(SnackbarMessage(text = changeFailed))
      }
      is TapeContentsModel.Event.OpenGate -> {
        model.openGate(event.gate)
      }
      is TapeContentsModel.Event.AddVideos -> {
        navigator.toVideoGrid(addTo = event.tape)
      }
      TapeContentsModel.Event.Left -> {
        navigator.back()
      }
      is TapeContentsModel.Event.FineTrim -> {
        navigator.toTrim(event.tape, event.part, at = null, from = TrimOrigin.Shelf)
      }
    }
  }

  val dispatcher =
    rememberDispatcher<TapeContentsAction> { action ->
      when (action) {
        TapeContentsAction.Back -> navigator.back()
        is TapeContentsAction.Move -> model.move(action.part, action.to)
        is TapeContentsAction.Play -> navigator.toPlayer(tape, PlayerEntry.AtPart(action.part))
        is TapeContentsAction.Look -> model.look(action.part, action.into)
        is TapeContentsAction.Trim -> model.trim(action.part)
        is TapeContentsAction.TrimMove -> model.moveTrim(action.tab, action.at)
        TapeContentsAction.TrimUndo -> model.resetTrim()
        TapeContentsAction.TrimDone -> model.keepTrim()
        TapeContentsAction.TrimFine -> model.keepTrim(thenFine = true)
        TapeContentsAction.TrimLeave -> model.leaveTrim()
        is TapeContentsAction.Turn -> model.turn(action.part)
        is TapeContentsAction.Flip -> model.flip(action.part)
        is TapeContentsAction.Zoom -> model.zoom(action.part, action.cut)
        is TapeContentsAction.ResetPicture -> model.resetPicture(action.part)
        is TapeContentsAction.TakeOff -> model.takeOff(action.part)
        is TapeContentsAction.Dismiss -> model.dismiss(action.part)
        is TapeContentsAction.Retry -> model.retry(action.part)
        TapeContentsAction.AddVideos -> model.addVideos()
        TapeContentsAction.ChoosePhotos -> photoSelection?.invoke()
      }
    }

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = state.trim != null,
    onBackCompleted = model::leaveTrim,
  )

  TapeContentsScreen(
    state = state,
    zone = zone,
    dispatcher = dispatcher,
    snackbars = snackbars,
  )
}

// Each kind of offer has its own message: a newer one replaces an older of its kind, and the others stay.
private const val MovedKey = "contents-moved"
private const val TakenOffKey = "contents-taken-off"
private const val LabelKey = "contents-label"
private const val TrimmedKey = "contents-trimmed"

/**
 * Keeps the message up while [text] is not null. The Model keeps its time, so the message has none
 * of its own and a screen made anew shows it again. A change of [offeredAgain] pins it again, since
 * a failed undo may be offered again before the screen saw it go.
 */
@Composable
private fun Offered(
  snackbars: SnackbarHostState,
  key: String,
  text: String?,
  actionLabel: String,
  onAction: () -> Unit,
  offeredAgain: Int = 0,
) {
  LaunchedEffect(snackbars, key, text, offeredAgain) {
    if (text == null) {
      snackbars.drop(key)
    } else {
      snackbars.pin(
        SnackbarMessage(
          text = text,
          actionLabel = actionLabel,
          onAction = onAction,
          key = key,
          timeout = Duration.INFINITE,
        ),
      )
    }
  }
}

/**
 * Shows messages over the strip and not over the bar at the foot. The picked video and the place of the tape under
 * the head are the screen's own: [picked] starts it with a video picked.
 */
@Composable
internal fun TapeContentsScreen(
  state: TapeContentsModel.State,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
  snackbars: SnackbarHostState = remember { SnackbarHostState() },
  modifier: Modifier = Modifier,
  picked: PartId? = null,
) {
  val tape = state.tape
  val rows = state.rows
  val note = state.note
  val drag = remember { StripDrag() }
  var pickedId by rememberSaveable { mutableStateOf(picked?.value) }
  val strip = rememberTapeStripState()
  val scope = rememberCoroutineScope()
  val reduced = LocalReducedMotion.current
  val pickedIndex = rows.indexOfFirst { it.id.value == pickedId }
  val pickedEntry = rows.getOrNull(pickedIndex)
  val total = rows.filter { it.plays }.fold(Duration.ZERO) { sum, entry -> sum + entry.length }
  val playhead = strip.playhead.coerceIn(Duration.ZERO, total)
  val playing =
    rows.lastOrNull { entry -> entry.start?.let { it <= playhead } == true } ?: rows.firstOrNull { it.plays }
  val holding = drag.lifted != null && state.videos > 1
  val seek: (Duration, Boolean) -> Unit = { time, animate ->
    scope.launch { strip.seek(time, animate = animate && !reduced) }
  }
  // A video already under the head stays where it is looked at.
  val pick: (PartId) -> Unit = { id ->
    pickedId = id.value.takeIf { it != pickedId }
    if (playing?.id != id) rows.firstOrNull { it.id == id }?.start?.let { seek(it, true) }
  }
  val done = { pickedId = null }
  // The video whose picture is being turned. It stays picked, so Done goes back to its bar.
  var pictureId by rememberSaveable { mutableStateOf<String?>(null) }
  val pictureEntry = pickedEntry?.takeIf { it.id.value == pictureId && it.plays }
  val picturePart = tape?.parts?.firstOrNull { it.id == pictureEntry?.id }
  val pictureTurn = picturePart?.turn ?: PictureTurn.None
  // What the fingers and the slider have made of the cut, until it is kept and the tape gives it back.
  val storedCut = picturePart?.let(PictureCut::of) ?: PictureCut()
  val pictureCut = remember(pictureEntry?.id, storedCut) { mutableStateOf(storedCut) }
  val openPicture = { pictureId = pickedId }
  val closePicture = { pictureId = null }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = pictureEntry != null && state.trim == null,
    onBackCompleted = closePicture,
  )
  val numbered = rows.count { it.number != null }
  val lane = state.trim
  val laneIndex = rows.indexOfFirst { it.id == lane?.part }
  val laneEntry = rows.getOrNull(laneIndex)

  val looked = playing?.takeIf { lane == null }
  val into = looked?.start?.let { playhead - it }
  LaunchedEffect(looked?.id, into) {
    if (looked != null &&
      into != null
    ) {
      dispatcher(TapeContentsAction.Look(looked.id, into.coerceAtLeast(Duration.ZERO)))
    }
  }

  val preview: @Composable (Modifier) -> Unit = { place ->
    if (lane != null) {
      ContentsPreview(
        picture = lane.frame ?: state.pictures[lane.part],
        at = lane.place,
        onPlay = { dispatcher(TapeContentsAction.Play(lane.part)) },
        modifier = place,
        trimming = true,
      )
    } else if (pictureEntry != null) {
      val id = pictureEntry.id
      ContentsPicturePreview(
        picture = state.still?.takeIf { it.part == id && playing?.id == id }?.picture ?: state.pictures[id],
        number = pictureEntry.number ?: 1,
        at = playhead,
        shape =
          tape
            ?.look
            ?.shape
            ?.crop
            ?.aspect,
        cut = pictureCut,
        onSettle = { dispatcher(TapeContentsAction.Zoom(id, pictureCut.value)) },
        modifier = place,
      )
    } else {
      ContentsPreview(
        picture = playing?.let { at -> state.still?.takeIf { it.part == at.id }?.picture ?: state.pictures[at.id] },
        at = playhead,
        onPlay = playing?.let { { dispatcher(TapeContentsAction.Play(it.id)) } },
        modifier = place,
      )
    }
  }
  val timeline: @Composable (Modifier) -> Unit = { place ->
    if (lane != null && laneEntry != null) {
      StripTrimLane(
        entry = laneEntry,
        lane = lane,
        before = rows.getOrNull(laneIndex - 1),
        after = rows.getOrNull(laneIndex + 1),
        pictures = state.pictures,
        dispatcher = dispatcher,
      )
      Text(
        Res.string.contents_trim_hint,
        modifier = Modifier.padding(top = Theme.spacing.xs),
        style = Theme.typography.body,
      )
    } else {
      TapeStrip(
        rows = rows,
        videos = state.videos,
        pictures = state.pictures,
        picked = pickedEntry?.id,
        state = strip,
        drag = drag,
        zone = zone,
        onPick = pick,
        dispatcher = dispatcher,
        modifier = place,
      )
      TapeOverview(rows, playhead, strip.inView, seek)
      if (pictureEntry != null) {
        Text(
          Res.string.contents_picture_hint,
          modifier = Modifier.padding(top = Theme.spacing.xs),
          style = Theme.typography.body,
        )
      } else if (pickedEntry == null) {
        ContentsWords(note == null, state.room)
      }
    }
  }

  GroundSurface(Ground.Aisle, modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Horizontal)) {
      val wide = maxWidth >= Theme.sizes.contentsBeside
      var hostHeight by remember { mutableIntStateOf(0) }
      val host = Modifier.onSizeChanged { hostHeight = it.height }
      // The wide pane runs the full height, so a message at its foot keeps clear of the bottom bar only.
      val statusBar = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
      if (wide) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = Theme.spacing.screenSide),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
        ) {
          Column(
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .scrollUnderBars(rememberScrollState())
              .padding(vertical = Theme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            ContentsHeader(state, zone, dispatcher)
            if (tape != null) preview(Modifier)
          }
          Box(Modifier.weight(1f).fillMaxHeight()) {
            Column(
              Modifier.fillMaxSize().safePadding(WindowInsetsSides.Vertical).padding(vertical = Theme.spacing.md),
              verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            ) {
              Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
              ) {
                if (tape != null) timeline(Modifier)
                RoomUnderMessages(snackbars, hostHeight)
              }
              when {
                lane != null && laneEntry != null -> {
                  ContentsTrimCard(laneEntry, lane, dispatcher)
                }
                holding -> {
                  ContentsDropTarget(drag)
                }
                pictureEntry != null -> {
                  ContentsPictureCard(pictureEntry, pictureTurn, pictureCut, closePicture, dispatcher)
                }
                pickedEntry != null -> {
                  ContentsPickedCard(
                    pickedEntry,
                    pickedIndex,
                    state.videos,
                    numbered,
                    state.pictures[pickedEntry.id],
                    zone,
                    done,
                    openPicture,
                    dispatcher,
                  )
                }
                else -> {
                  ContentsAddVideos(note, dispatcher)
                }
              }
            }
            SnackbarHost(snackbars, host.align(Alignment.BottomCenter).consumeWindowInsets(statusBar))
          }
        }
      } else {
        Column(Modifier.fillMaxSize()) {
          Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
              modifier =
                Modifier
                  .fillMaxSize()
                  .scrollUnderBars(rememberScrollState(), WindowInsetsSides.Top)
                  .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
              verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            ) {
              ContentsHeader(state, zone, dispatcher)
              if (tape != null) {
                preview(Modifier.widthIn(max = Theme.sizes.formMaxWidth))
                // The tape runs off both edges of the screen.
                timeline(Modifier.bleed(Theme.spacing.screenSide))
              }
              RoomUnderMessages(snackbars, hostHeight)
            }
            SnackbarHost(snackbars, host.align(Alignment.BottomCenter).consumeWindowInsets(WindowInsets.safeDrawing))
          }
          when {
            lane != null && laneEntry != null -> {
              ContentsTrimStrip(laneEntry, lane, dispatcher)
            }
            holding -> {
              ContentsDropStrip(drag)
            }
            pictureEntry != null -> {
              ContentsPictureStrip(pictureEntry, pictureTurn, pictureCut, closePicture, dispatcher)
            }
            pickedEntry != null -> {
              ContentsPickedStrip(
                pickedEntry,
                pickedIndex,
                state.videos,
                numbered,
                state.pictures[pickedEntry.id],
                zone,
                done,
                openPicture,
                dispatcher,
              )
            }
            else -> {
              ContentsStrip(note, dispatcher)
            }
          }
        }
      }
      HeldBlock(drag, state.pictures)
    }
  }
}

/**
 * Draws the block being held over the whole screen, so it can leave the strip for the drop target.
 */
@Composable
private fun HeldBlock(
  drag: StripDrag,
  pictures: Map<PartId, ImageBitmap>,
) {
  val entry = drag.lifted ?: return
  var corner by remember { mutableStateOf(Offset.Zero) }
  Box(Modifier.fillMaxSize().onGloballyPositioned { corner = it.positionInWindow() }.clearAndSetSemantics { }) {
    StripBlock(
      entry = entry,
      picture = pictures[entry.id],
      width = with(LocalDensity.current) { drag.size.width.toDp() },
      modifier = Modifier.offset { (drag.at - corner).round() },
      elevation = Theme.elevation.lg,
    )
  }
}

/**
 * Widens what it is on by [side] each way, into the padding of the column it stands in.
 */
private fun Modifier.bleed(side: Dp): Modifier =
  layout { measurable, constraints ->
    val extra = side.roundToPx() * 2
    val placed =
      measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra),
      )
    layout(placed.width - extra, placed.height) { placed.place(-side.roundToPx(), 0) }
  }

/**
 * Says how the strip works and how many more videos fit. [canAdd] is false when the bar at the foot already says why
 * nothing more fits.
 */
@Composable
private fun ContentsWords(
  canAdd: Boolean,
  room: Int,
) {
  Text(Res.string.contents_hint, style = Theme.typography.body)
  if (canAdd && room > 0) {
    Tag(
      text = pluralStringResource(Res.plurals.contents_room, room, room),
      modifier = Modifier.padding(top = Theme.spacing.xxs),
      tiltDegrees = RoomTagTilt,
    )
  }
}

private const val RoomTagTilt = -2f

/**
 * Lets the strip scroll on by the message's height, so what it covers can be brought out from under it.
 */
@Composable
private fun RoomUnderMessages(
  snackbars: SnackbarHostState,
  hostHeight: Int,
) {
  val showing = snackbars.current != null || snackbars.pinned.isNotEmpty()
  if (showing && hostHeight > 0) Spacer(Modifier.height(with(LocalDensity.current) { hostHeight.toDp() }))
}

@Composable
private fun ContentsHeader(
  state: TapeContentsModel.State,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  val tape = state.tape
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BackButton(onClick = dispatcher.rememberRelay(TapeContentsAction.Back))
      ScreenTitle(Res.string.contents_title)
    }
    if (tape != null) {
      val end =
        when (val band = state.band) {
          is TapeContentsModel.BandEnd.Length -> band.running.tapeLength()
          is TapeContentsModel.BandEnd.Ready -> stringResource(Res.string.contents_count_ready, band.ready, band.of)
          TapeContentsModel.BandEnd.AllMissing -> stringResource(Res.string.contents_count_all_missing)
        }
      Text(
        stringResource(
          Res.string.contents_line,
          tape.shotAt.toTapeDate(zone).date(),
          pluralStringResource(Res.plurals.contents_videos, state.videos, state.videos),
          end,
        ),
        style = Theme.typography.body,
      )
    }
    if (state.allGone) {
      ProvideGround(Ground.Paper) {
        Surface(Modifier.fillMaxWidth(), elevation = Theme.elevation.sm) {
          Text(
            Res.string.contents_all_missing,
            modifier = Modifier.padding(Theme.spacing.sm),
            style = Theme.typography.label,
          )
        }
      }
    }
  }
}

private class TapeContentsProvider : PreviewParameterProvider<ContentsSample> {
  override val values = ContentsSample.entries.asSequence()
}

@Composable
private fun SampleScreen(sample: ContentsSample) {
  TapeContentsScreen(state = contentsState(sample), zone = TimeZone.UTC, dispatcher = {})
}

@WindowPreviews
@Composable
private fun TapeContentsScreenPreview(
  @PreviewParameter(TapeContentsProvider::class) sample: ContentsSample,
) {
  PreviewTheme { SampleScreen(sample) }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun TapeContentsScreenLandscapePreview() {
  PreviewTheme { SampleScreen(ContentsSample.Several) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun TapeContentsScreenPickedPreview() {
  val state = contentsState(ContentsSample.Several)
  PreviewTheme {
    TapeContentsScreen(state = state, zone = TimeZone.UTC, dispatcher = {}, picked = state.rows[1].id)
  }
}

@LargeTextPreview
@Composable
private fun TapeContentsScreenLargeTextPreview() {
  PreviewTheme { SampleScreen(ContentsSample.Preparing) }
}
