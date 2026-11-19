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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.platform.files.rememberPhotoSelection
import com.pocketvcr.feature.library.ui.TapeSummary
import com.pocketvcr.feature.library.ui.secondLine
import com.pocketvcr.feature.library.ui.secondLineDanger
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.contents_action_add
import com.pocketvcr.resources.contents_all_missing
import com.pocketvcr.resources.contents_count
import com.pocketvcr.resources.contents_count_all_missing
import com.pocketvcr.resources.contents_count_ready
import com.pocketvcr.resources.contents_guest_full
import com.pocketvcr.resources.contents_label_old
import com.pocketvcr.resources.contents_label_update
import com.pocketvcr.resources.contents_line
import com.pocketvcr.resources.contents_order_changed
import com.pocketvcr.resources.contents_over_limit
import com.pocketvcr.resources.contents_put_back_already
import com.pocketvcr.resources.contents_put_back_already_many
import com.pocketvcr.resources.contents_put_back_full
import com.pocketvcr.resources.contents_put_back_full_many
import com.pocketvcr.resources.contents_put_back_shelf_full
import com.pocketvcr.resources.contents_put_back_shelf_full_many
import com.pocketvcr.resources.contents_taken_off
import com.pocketvcr.resources.contents_taken_off_many
import com.pocketvcr.resources.contents_tape_full
import com.pocketvcr.resources.contents_title
import com.pocketvcr.resources.contents_undo
import com.pocketvcr.resources.label_failed
import com.pocketvcr.resources.label_picture_old
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.ui.components.BandedCard
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.components.PrintedSleeve
import com.pocketvcr.ui.components.SleeveHeightForWidth
import com.pocketvcr.ui.components.contents.ContentsEntry
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.FootStrip
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.kit.snackbar.SnackbarHost
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import com.pocketvcr.ui.theme.colors
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

@Composable
internal fun TapeContentsScreen(
  tape: TapeId,
  model: TapeContentsModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val zone = remember { TimeZone.currentSystemDefault() }
  val openGate = LocalGate.current
  val photoSelection = rememberPhotoSelection(model::refresh)
  val takenOff = stringResource(Res.string.contents_taken_off)
  val orderChanged = stringResource(Res.string.contents_order_changed)
  val undo = stringResource(Res.string.contents_undo)
  val labelOldStart = stringResource(Res.string.contents_label_old)
  val labelOldFirst = stringResource(Res.string.label_picture_old)
  val labelUpdate = stringResource(Res.string.contents_label_update)
  val labelFailed = stringResource(Res.string.label_failed)
  val already = stringResource(Res.string.contents_put_back_already)
  val full = stringResource(Res.string.contents_put_back_full)
  val alreadyMany = stringResource(Res.string.contents_put_back_already_many)
  val takenOffMany = (2..TapeLimits.MostVideos).map { stringResource(Res.string.contents_taken_off_many, it) }
  val fullMany = (2..TapeLimits.MostVideos).map { stringResource(Res.string.contents_put_back_full_many, it) }
  val shelfFull = stringResource(Res.string.contents_put_back_shelf_full)
  val shelfFullMany =
    (2..TapeLimits.MostVideos).map { stringResource(Res.string.contents_put_back_shelf_full_many, it) }

  LaunchedEffect(model, tape) { model.open(tape) }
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
  )
  Offered(
    snackbars,
    TakenOffKey,
    text =
      when (val count = offers.takenOff.size) {
        0 -> null
        1 -> takenOff
        else -> takenOffMany.counted(count)
      },
    actionLabel = undo,
    onAction = model::putBack,
  )
  Offered(
    snackbars,
    LabelKey,
    text =
      when (offers.label) {
        LabelOffer.OldStart -> labelOldStart
        LabelOffer.OldFirst -> labelOldFirst
        null -> null
      },
    actionLabel = labelUpdate,
    onAction = model::updateLabel,
  )

  HandleEvents(model) { event ->
    when (event) {
      is TapeContentsModel.Event.NotPutBack -> {
        val text =
          when (event.reason) {
            TapeContentsModel.Event.NotPutBack.Reason.AlreadyBack -> {
              if (event.count == 1) already else alreadyMany
            }
            TapeContentsModel.Event.NotPutBack.Reason.TapeFull -> {
              if (event.count == 1) full else fullMany.counted(event.count)
            }
            TapeContentsModel.Event.NotPutBack.Reason.ShelfFull -> {
              if (event.count == 1) shelfFull else shelfFullMany.counted(event.count)
            }
          }
        snackbars.show(SnackbarMessage(text = text))
      }
      TapeContentsModel.Event.LabelNotUpdated -> {
        snackbars.show(SnackbarMessage(text = labelFailed))
      }
      is TapeContentsModel.Event.OpenGate -> {
        openGate(event.gate)
      }
      is TapeContentsModel.Event.AddVideos -> {
        navigator.toVideoGrid(addTo = event.tape)
      }
      TapeContentsModel.Event.Left -> {
        navigator.back()
      }
    }
  }

  val dispatcher =
    rememberDispatcher<TapeContentsAction> { action ->
      when (action) {
        TapeContentsAction.Back -> navigator.back()
        is TapeContentsAction.Move -> model.move(action.part, action.to)
        is TapeContentsAction.Trim -> navigator.toTrim(tape, action.part)
        is TapeContentsAction.TakeOff -> model.takeOff(action.part)
        is TapeContentsAction.Dismiss -> model.dismiss(action.part)
        is TapeContentsAction.Retry -> model.retry(action.part)
        TapeContentsAction.AddVideos -> model.addVideos()
        TapeContentsAction.ChoosePhotos -> photoSelection?.invoke()
      }
    }

  TapeContentsScreen(
    tape = state.tape,
    summary = state.summary,
    rows = state.rows,
    pictures = state.pictures,
    band = state.band,
    allGone = state.allGone,
    note = state.note,
    zone = zone,
    dispatcher = dispatcher,
    snackbars = snackbars,
  )
}

/**
 * Each kind of message that makes an offer is shown on its own, and a newer one of its kind
 * supersedes an older, since it offers the same of both. The others stay beside it, so each can be
 * taken up for the whole of its time.
 */
private const val MovedKey = "contents-moved"
private const val TakenOffKey = "contents-taken-off"
private const val LabelKey = "contents-label"

/**
 * Keeps the message of one offer up for as long as the Model has the offer, which is as long as
 * [text] is not null. The Model keeps its time, so the message has none of its own, and a screen
 * that is made anew shows it again.
 */
@Composable
private fun Offered(
  snackbars: SnackbarHostState,
  key: String,
  text: String?,
  actionLabel: String,
  onAction: () -> Unit,
) {
  LaunchedEffect(snackbars, key, text) {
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
 * What is on a tape, from the shelf: a card in the tape's colour whose band counts its videos
 * against the limit, a row for each video with its actions as words, and "Add videos" fixed at the
 * bottom. In a wide window the tape and "Add videos" stand at the start and the list at the end.
 * Messages show over the list and not over "Add videos" and what it says.
 */
@Composable
internal fun TapeContentsScreen(
  tape: Tape?,
  summary: TapeSummary?,
  rows: List<ContentsEntry>,
  pictures: Map<PartId, ImageBitmap>,
  band: TapeContentsModel.BandEnd,
  allGone: Boolean,
  note: TapeContentsModel.Note?,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
  snackbars: SnackbarHostState = remember { SnackbarHostState() },
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Aisle, modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Horizontal)) {
      val wide = maxWidth >= Theme.sizes.contentsBeside
      val tall = maxHeight >= Theme.sizes.contentsBeside
      var hostHeight by remember { mutableIntStateOf(0) }
      val list: @Composable () -> Unit = {
        if (tape != null) ContentsCard(tape, rows, pictures, band, zone, dispatcher)
        RoomUnderMessages(snackbars, hostHeight)
      }
      val host = Modifier.onSizeChanged { hostHeight = it.height }
      // The wide list pane runs the full height, so a message at its foot keeps clear of the bottom bar only.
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
              .safePadding(WindowInsetsSides.Vertical)
              .padding(vertical = Theme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            Header(tape, allGone, zone, dispatcher)
            if (tall && tape != null && summary != null) {
              CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
                PrintedSleeve(
                  name = tape.name ?: tape.shotAt.toTapeDate(zone).date(),
                  secondLine = summary.secondLine(tape, tape.shotAt.toTapeDate(zone)),
                  duration = summary.running.tapeLength(),
                  sleeveColor = tape.sleeve.color,
                  modifier = Modifier.size(Theme.sizes.sleeveSample, Theme.sizes.sleeveSample * SleeveHeightForWidth),
                  style = tape.sleeveStyle,
                  stickers = tape.stickers,
                  blocks = summary.blocks,
                  secondLineDanger = summary.secondLineDanger,
                )
              }
            }
            Box(Modifier.weight(1f))
            AddVideos(note, dispatcher)
          }
          Box(Modifier.width(Theme.sizes.contentsPane).fillMaxHeight()) {
            Column(
              Modifier.fillMaxSize().scrollUnderBars(rememberScrollState()).padding(vertical = Theme.spacing.md),
            ) { list() }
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
              Header(tape, allGone, zone, dispatcher)
              list()
            }
            SnackbarHost(snackbars, host.align(Alignment.BottomCenter).consumeWindowInsets(WindowInsets.safeDrawing))
          }
          Strip(note, dispatcher)
        }
      }
    }
  }
}

/**
 * While a message is up the list can scroll on by its height, so the rows it covers, such as the
 * one just moved with its Up, Down and Take off, can be brought out from under it.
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
private fun Header(
  tape: Tape?,
  allGone: Boolean,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        icon = Icons.Back,
        contentDescription = stringResource(Res.string.action_back),
        onClick = dispatcher.rememberRelay(TapeContentsAction.Back),
        elevation = Theme.elevation.sm,
      )
      ScreenTitle(Res.string.contents_title)
    }
    if (tape != null) {
      val name = tape.name ?: tape.shotAt.toTapeDate(zone).date()
      Text(stringResource(Res.string.contents_line, name), style = Theme.typography.body)
    }
    ColourBar()
    if (allGone) {
      CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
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

@Composable
private fun ContentsCard(
  tape: Tape,
  rows: List<ContentsEntry>,
  pictures: Map<PartId, ImageBitmap>,
  band: TapeContentsModel.BandEnd,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  val end =
    when (band) {
      is TapeContentsModel.BandEnd.Length -> band.running.tapeLength()
      is TapeContentsModel.BandEnd.Ready -> stringResource(Res.string.contents_count_ready, band.ready, band.of)
      TapeContentsModel.BandEnd.AllMissing -> stringResource(Res.string.contents_count_all_missing)
    }
  BandedCard(
    heading = stringResource(Res.string.contents_count, tape.parts.size, TapeLimits.MostVideos),
    color = tape.sleeve.color,
    trailing = end,
  ) {
    ContentsRows(rows, videos = tape.parts.size, pictures = pictures, zone = zone, dispatcher = dispatcher)
  }
}

/** "Add videos" and the line that says why it will not add, fixed under the list. */
@Composable
private fun Strip(
  note: TapeContentsModel.Note?,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  FootStrip {
    Box(Modifier.padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md)) {
      AddVideos(note, dispatcher)
    }
  }
}

@Composable
private fun AddVideos(
  note: TapeContentsModel.Note?,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  val membersOnly = stringResource(Res.string.picture_members_only)
  val gated = note is TapeContentsModel.Note.GuestFull || note is TapeContentsModel.Note.OverLimit
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    if (note != null) Text(note.text(), style = Theme.typography.label)
    Button(
      text = Res.string.contents_action_add,
      onClick = dispatcher.rememberRelay(TapeContentsAction.AddVideos),
      modifier = if (gated) Modifier.semantics { stateDescription = membersOnly } else Modifier,
      size = ButtonSize.Large,
      enabled = note !is TapeContentsModel.Note.TapeFull,
      fullWidth = true,
      leadingIcon = Icons.Add,
      trailing = if (gated) ({ MemberChip() }) else null,
    )
  }
}

@Composable
private fun TapeContentsModel.Note.text(): String =
  when (this) {
    is TapeContentsModel.Note.TapeFull -> stringResource(Res.string.contents_tape_full, most)
    is TapeContentsModel.Note.GuestFull -> stringResource(Res.string.contents_guest_full, limit, videos)
    is TapeContentsModel.Note.OverLimit -> stringResource(Res.string.contents_over_limit, videos, limit)
  }

/** The text for [count] videos, from those made for 2 up to the most a tape holds. */
private fun List<String>.counted(count: Int): String = this[(count - 2).coerceIn(indices)]
