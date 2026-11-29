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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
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
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.common.secondLine
import com.pocketvcr.feature.library.ui.common.secondLineDanger
import com.pocketvcr.feature.library.ui.contents.components.ContentsAddVideos
import com.pocketvcr.feature.library.ui.contents.components.ContentsRows
import com.pocketvcr.feature.library.ui.contents.components.ContentsStrip
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.change_failed
import com.pocketvcr.resources.contents_all_missing
import com.pocketvcr.resources.contents_count
import com.pocketvcr.resources.contents_count_all_missing
import com.pocketvcr.resources.contents_count_ready
import com.pocketvcr.resources.contents_label_old
import com.pocketvcr.resources.contents_label_update
import com.pocketvcr.resources.contents_line
import com.pocketvcr.resources.contents_order_changed
import com.pocketvcr.resources.contents_put_back_already
import com.pocketvcr.resources.contents_put_back_full
import com.pocketvcr.resources.contents_put_back_shelf_full
import com.pocketvcr.resources.contents_taken_off
import com.pocketvcr.resources.contents_title
import com.pocketvcr.resources.contents_undo
import com.pocketvcr.resources.label_failed
import com.pocketvcr.resources.label_picture_old
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.print.BackButton
import com.pocketvcr.ui.print.BandedCard
import com.pocketvcr.ui.print.ColourBar
import com.pocketvcr.ui.sleeve.PrintedSleeve
import com.pocketvcr.ui.sleeve.SleeveHeightForWidth
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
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
  val labelUpdate = stringResource(Res.string.contents_label_update)
  val labelFailed = stringResource(Res.string.label_failed)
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
 * Shows messages over the list and not over "Add videos" and what it says.
 */
@Composable
internal fun TapeContentsScreen(
  state: TapeContentsModel.State,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
  snackbars: SnackbarHostState = remember { SnackbarHostState() },
  modifier: Modifier = Modifier,
) {
  val tape = state.tape
  val summary = state.summary
  val allGone = state.allGone
  val note = state.note
  GroundSurface(Ground.Aisle, modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Horizontal)) {
      val wide = maxWidth >= Theme.sizes.contentsBeside
      val tall = maxHeight >= Theme.sizes.contentsBeside
      var hostHeight by remember { mutableIntStateOf(0) }
      val list: @Composable () -> Unit = {
        if (tape != null) ContentsCard(tape, state.rows, state.pictures, state.band, zone, dispatcher)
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
            ContentsHeader(tape, allGone, zone, dispatcher)
            if (tall && tape != null && summary != null) {
              ProvideGround(Ground.Paper) {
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
            ContentsAddVideos(note, dispatcher)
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
              ContentsHeader(tape, allGone, zone, dispatcher)
              list()
            }
            SnackbarHost(snackbars, host.align(Alignment.BottomCenter).consumeWindowInsets(WindowInsets.safeDrawing))
          }
          ContentsStrip(note, dispatcher)
        }
      }
    }
  }
}

/**
 * Lets the list scroll on by the message's height, so a row it covers can be brought out from under it.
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
      BackButton(onClick = dispatcher.rememberRelay(TapeContentsAction.Back))
      ScreenTitle(Res.string.contents_title)
    }
    if (tape != null) {
      val name = tape.name ?: tape.shotAt.toTapeDate(zone).date()
      Text(stringResource(Res.string.contents_line, name), style = Theme.typography.body)
    }
    ColourBar()
    if (allGone) {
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

@LargeTextPreview
@Composable
private fun TapeContentsScreenLargeTextPreview() {
  PreviewTheme { SampleScreen(ContentsSample.Preparing) }
}
