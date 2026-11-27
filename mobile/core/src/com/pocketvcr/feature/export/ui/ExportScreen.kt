package com.pocketvcr.feature.export.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.StoreDoor
import com.pocketvcr.core.domain.config.Placement
import com.pocketvcr.core.domain.config.Shown
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.core.platform.background.rememberNotificationPermission
import com.pocketvcr.core.platform.display.KeepAwakeEffect
import com.pocketvcr.core.platform.display.PaleSystemBarIconsEffect
import com.pocketvcr.core.platform.files.Destination
import com.pocketvcr.core.platform.files.SaveResult
import com.pocketvcr.core.platform.files.rememberExportDestination
import com.pocketvcr.feature.export.ui.components.ExportDialogs
import com.pocketvcr.feature.export.ui.components.ExportPreview
import com.pocketvcr.feature.export.ui.components.ExportStepContent
import com.pocketvcr.feature.export.ui.components.StepButton
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.export_count
import com.pocketvcr.resources.export_count_of
import com.pocketvcr.resources.export_done
import com.pocketvcr.resources.export_downloaded
import com.pocketvcr.resources.export_recording_tag
import com.pocketvcr.resources.export_save_cancelled
import com.pocketvcr.resources.export_save_failed
import com.pocketvcr.resources.export_saved_file
import com.pocketvcr.resources.export_saved_gallery
import com.pocketvcr.resources.export_title
import com.pocketvcr.resources.export_title_done
import com.pocketvcr.resources.export_title_recording
import com.pocketvcr.ui.components.Cassette
import com.pocketvcr.ui.components.CassetteView
import com.pocketvcr.ui.components.DubbingDecks
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAnalytics
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import com.pocketvcr.ui.locals.LocalWindowClass
import com.pocketvcr.ui.locals.WindowClass
import com.pocketvcr.ui.navigation.toStoreTarget
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private const val RecordingTagTiltDegrees = 4f

@Composable
internal fun ExportScreen(
  tape: TapeId,
  model: ExportModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val analytics = LocalAnalytics.current
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val destination = rememberExportDestination(model::saved)
  val step = state.step
  val currentStep by rememberUpdatedState(step)
  val askNotifications by rememberUpdatedState(rememberNotificationPermission(model::start))

  LaunchedEffect(model, tape) { model.open(tape) }
  // The done step's offer came into view: counted once for each promo.
  val promoted = (state.offer as? Shown.Promoted)?.promo?.takeIf { step is ExportModel.Step.Done }
  LaunchedEffect(promoted) {
    promoted?.let { analytics.track(AnalyticsEvent.PromoShown(it.value, Placement.CopyReady.key)) }
  }
  PaleSystemBarIconsEffect()

  val messages =
    SaveMessages(
      gallery = stringResource(Res.string.export_saved_gallery),
      file = stringResource(Res.string.export_saved_file),
      downloaded = stringResource(Res.string.export_downloaded),
      cancelled = stringResource(Res.string.export_save_cancelled),
      failed = stringResource(Res.string.export_save_failed),
    )

  val openGate = LocalGate.current
  HandleEvents(model) { event ->
    when (event) {
      ExportModel.Event.Close -> {
        navigator.back()
      }
      is ExportModel.Event.Rename -> {
        navigator.toLabelMaker(event.tape)
      }
      is ExportModel.Event.Saved -> {
        if (event.result == SaveResult.Saved) {
          analytics.track(
            if (event.destination ==
              Destination.Share
            ) {
              AnalyticsEvent.CopyShared
            } else {
              AnalyticsEvent.CopySaved
            },
          )
        }
        messages
          .of(
            event.destination,
            event.result,
          )?.let { snackbars.show(SnackbarMessage(it)) }
      }
      is ExportModel.Event.OpenGate -> {
        openGate(event.gate)
      }
      is ExportModel.Event.OpenOffer -> {
        (model.state.value.offer as? Shown.Promoted)?.let {
          analytics.track(AnalyticsEvent.PromoTapped(it.promo.value, Placement.CopyReady.key))
        }
        analytics.track(AnalyticsEvent.StoreOpened(StoreDoor.DoneOffer))
        navigator.toStoreTarget(event.target)
      }
    }
  }

  val dispatcher =
    rememberDispatcher<ExportAction> { action ->
      when (action) {
        ExportAction.Back -> {
          model.back()
        }
        ExportAction.Rename -> {
          model.rename()
        }
        is ExportAction.SetQuality -> {
          model.setQuality(action.quality)
        }
        is ExportAction.SetOnScreenText -> {
          model.setText(action.text)
        }
        ExportAction.AskAboutWatermark -> {
          model.askAboutWatermark()
        }
        ExportAction.Start -> {
          askNotifications()
        }
        ExportAction.AskCancel -> {
          model.askCancel()
        }
        ExportAction.ConfirmCancel -> {
          model.confirmCancel()
        }
        ExportAction.DismissCancel -> {
          model.dismissCancel()
        }
        is ExportAction.Save -> {
          (currentStep as? ExportModel.Step.Done)?.let {
            model.save()
            destination.save(it.output, it.name, action.destination)
          }
        }
        ExportAction.Retry -> {
          model.retry()
        }
        ExportAction.OpenOffer -> {
          model.openOffer()
        }
      }
    }

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    onBackCompleted = model::back,
  )
  if (step is ExportModel.Step.Progress) KeepAwakeEffect()

  val loaded = state.tape ?: return
  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    ExportScreen(
      tape = loaded,
      step = step,
      destinations = destination.offered,
      dispatcher = dispatcher,
    )
  }
}

private class SaveMessages(
  private val gallery: String,
  private val file: String,
  private val downloaded: String,
  private val cancelled: String,
  private val failed: String,
) {
  /**
   * Null for a share: it is reported once the sheet is asked for, which on iOS is before the sheet
   * is even up, and nothing says what the user did with it, so the sheet is the only answer.
   */
  fun of(
    destination: Destination,
    result: SaveResult,
  ): String? =
    when (result) {
      SaveResult.Saved -> {
        when (destination) {
          Destination.Gallery -> gallery
          Destination.File -> file
          Destination.Share -> null
          Destination.Download -> downloaded
        }
      }
      SaveResult.Cancelled -> {
        cancelled
      }
      is SaveResult.Failed -> {
        failed
      }
    }
}

/** The export screen (screens.md section 9): the step the export is at, under the tape's cassette. */
@Composable
internal fun ExportScreen(
  tape: Tape,
  step: ExportModel.Step,
  destinations: List<Destination>,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
) {
  // The reels read the fraction while drawing, so a step of progress does not recompose the cassette.
  val currentStep by rememberUpdatedState(step)
  val played = remember { { (currentStep as? ExportModel.Step.Progress)?.fraction ?: 0f } }
  val window = LocalWindowClass.current
  Ground(Ground.Night, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          icon = Icons.Back,
          contentDescription = stringResource(Res.string.action_back),
          onClick = dispatcher.rememberRelay(ExportAction.Back),
        )
        ScreenTitle(step.title(), style = Theme.typography.title)
      }
      if (window.twoPane) {
        ExportPanes(tape, step, destinations, played, dispatcher, Modifier.weight(1f))
      } else {
        Column(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = Theme.spacing.screenSide),
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(Modifier.weight(1f)) {
              TapeCassette(tape, step.mark(), played, dispatcher, Theme.sizes.dialogMaxWidth)
            }
            (step as? ExportModel.Step.Options)?.contents?.let { ContentsTags(it) }
          }
          ExportStepContent(
            step = step,
            destinations = destinations,
            dispatcher = dispatcher,
            modifier = Modifier.widthIn(max = Theme.sizes.dialogMaxWidth).fillMaxWidth(),
          )
        }
        StepButton(
          step = step,
          dispatcher = dispatcher,
          modifier =
            Modifier
              .align(Alignment.CenterHorizontally)
              .widthIn(max = if (window.large) Theme.sizes.dialogMaxWidth else Dp.Unspecified)
              .fillMaxWidth()
              .padding(Theme.spacing.screenSide),
        )
      }
    }
    ExportDialogs(
      confirmCancel = step is ExportModel.Step.Progress && step.confirmCancel,
      failure = (step as? ExportModel.Step.Failed)?.error,
      dispatcher = dispatcher,
    )
  }
}

/**
 * The two panes of an expanded window. The first has what the copy is of: the preview with
 * the tape under it while the copy is set up, and the tape alone, as the main object with its tag
 * or sticker, once it is being made. The second has the step's choices and its buttons.
 */
@Composable
private fun ExportPanes(
  tape: Tape,
  step: ExportModel.Step,
  destinations: List<Destination>,
  played: () -> Float,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
) {
  val options = step as? ExportModel.Step.Options
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = Theme.spacing.screenSide),
    horizontalArrangement = Arrangement.spacedBy(Theme.sizes.paneSpacer),
  ) {
    // The preview gives up height before the cassette under it leaves a short window.
    Column(
      modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (options != null) {
        ExportPreview(
          options.preview,
          Modifier.weight(1f, fill = false).widthIn(max = Theme.sizes.exportPreviewMax),
        )
      }
      // While the copy is made, the tape plays in one deck and records in the other.
      if (step is ExportModel.Step.Progress) {
        DubbingDecks(
          label = tape.displayName(),
          sleeveColor = tape.sleeve.color,
          played = played,
          modifier = Modifier.widthIn(max = Theme.sizes.exportPreviewMax).fillMaxWidth(),
        )
      } else {
        Row(
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(Modifier.weight(1f, fill = false)) {
            TapeCassette(
              tape = tape,
              mark = step.mark(),
              played = played,
              dispatcher = dispatcher,
              widest = if (options != null) Theme.sizes.exportTapeBeside else Theme.sizes.exportPreviewMax,
            )
          }
          options?.contents?.let { ContentsTags(it) }
        }
      }
    }
    Column(
      modifier =
        Modifier
          .width(Theme.sizes.paneWidth)
          .fillMaxHeight()
          .verticalScroll(rememberScrollState())
          .padding(vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl, Alignment.CenterVertically),
    ) {
      ExportStepContent(
        step = step,
        destinations = destinations,
        dispatcher = dispatcher,
        modifier = Modifier.fillMaxWidth(),
        preview = false,
      )
      StepButton(
        step,
        dispatcher,
        Modifier.fillMaxWidth().padding(end = Theme.elevation.sm, bottom = Theme.elevation.sm),
      )
    }
  }
}

private fun ExportModel.Step.title(): StringResource =
  when (this) {
    is ExportModel.Step.Options, is ExportModel.Step.Failed -> Res.string.export_title
    is ExportModel.Step.Progress -> Res.string.export_title_recording
    is ExportModel.Step.Done -> Res.string.export_title_done
  }

/** What the cassette carries for the step: nothing, the recording tag or the done sticker. */
private enum class CassetteMark { Renamable, Recording, Done, None }

private fun ExportModel.Step.mark(): CassetteMark =
  when (this) {
    is ExportModel.Step.Options -> CassetteMark.Renamable
    is ExportModel.Step.Progress -> CassetteMark.Recording
    is ExportModel.Step.Done -> CassetteMark.Done
    is ExportModel.Step.Failed -> CassetteMark.None
  }

@Composable
private fun TapeCassette(
  tape: Tape,
  mark: CassetteMark,
  played: () -> Float,
  dispatcher: Dispatcher<ExportAction>,
  widest: Dp,
) {
  val rename = dispatcher.rememberRelay(ExportAction.Rename)
  Box(
    Modifier
      .widthIn(max = widest)
      .fillMaxWidth()
      .padding(end = Theme.elevation.lg, bottom = Theme.elevation.lg),
  ) {
    Cassette(
      label = tape.displayName(),
      sleeveColor = tape.sleeve.color,
      view = CassetteView.Top,
      played = played,
      modifier = Modifier.fillMaxWidth(),
      elevation = Theme.elevation.lg,
      shadowColor = Theme.colors.primary,
      onLabelClick = rename.takeIf { mark == CassetteMark.Renamable },
    )
    when (mark) {
      CassetteMark.Recording -> {
        Tag(
          text = Res.string.export_recording_tag,
          modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.xs, y = -Theme.spacing.sm),
          tiltDegrees = RecordingTagTiltDegrees,
        )
      }
      CassetteMark.Done -> {
        Sticker(
          text = stringResource(Res.string.export_done),
          modifier = Modifier.align(Alignment.TopEnd),
        )
      }
      CassetteMark.Renamable, CassetteMark.None -> {}
    }
  }
}

/** Beside the cassette: how many videos are in the copy and how long it is, each cut to its part. */
@Composable
private fun ContentsTags(contents: Contents) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    Tag(
      text =
        if (contents.gone > 0) {
          stringResource(Res.string.export_count_of, contents.videos, contents.of)
        } else {
          stringResource(Res.string.export_count, contents.videos)
        },
      color = Color.Transparent,
      style = Theme.typography.caption,
    )
    Tag(text = contents.length.tapeLength(), color = Color.Transparent, style = Theme.typography.caption)
  }
}

private val PreviewChoices =
  Choices(ExportQuality.P1080, TextChoice.PlayAndCounter, bytes = 412_000_000L)

private val SeveralContents = Contents(videos = 5, of = 5, length = 11.minutes)

private fun previewOptions(
  enoughSpace: Boolean? = true,
  anotherTapeExporting: Boolean = false,
  contents: Contents? = null,
) = ExportModel.Step.Options(
  quality = ExportQuality.P1080,
  shape = PictureShape.Original,
  offered = ExportQuality.entries,
  locked = emptySet(),
  askAboutWatermark = false,
  text = TextChoice.PlayAndCounter,
  preview = null,
  estimateBytes = 412_000_000L,
  enoughSpace = enoughSpace,
  anotherTapeExporting = anotherTapeExporting,
  contents = contents,
)

private class ExportStepProvider : PreviewParameterProvider<ExportModel.Step> {
  override val values =
    sequenceOf(
      previewOptions(),
      previewOptions(enoughSpace = false),
      previewOptions(anotherTapeExporting = true),
      previewOptions(contents = SeveralContents),
      previewOptions(contents = SeveralContents.copy(videos = 4, length = 10.minutes)),
      ExportModel.Step.Progress(
        fraction = 0.42f,
        remaining = 3.minutes,
        confirmCancel = false,
        choices = PreviewChoices,
      ),
      ExportModel.Step.Progress(
        fraction = 0f,
        remaining = null,
        confirmCancel = false,
        waiting = true,
        choices = PreviewChoices,
      ),
      ExportModel.Step.Progress(
        fraction = 0.42f,
        remaining = 3.minutes,
        confirmCancel = true,
        choices = PreviewChoices,
      ),
      ExportModel.Step.Done(
        output = VideoRef.File("summer-1994.mp4"),
        name = "summer-1994",
        choices = PreviewChoices,
      ),
      ExportModel.Step.Done(
        output = VideoRef.File("summer-1994.mp4"),
        name = "summer-1994",
        choices = PreviewChoices,
        offer = CopyOffer(StoreTarget.Card, DisplayPrice("USD 4.99"), member = false),
      ),
      ExportModel.Step.Failed(MediaError.NoSpace),
    )
}

@Preview
@Composable
private fun ExportScreenPreview(
  @PreviewParameter(ExportStepProvider::class) step: ExportModel.Step,
) {
  PreviewScreen(step, WindowClass())
}

@Preview(widthDp = 820, heightDp = 1180)
@Composable
private fun ExportScreenMediumPreview(
  @PreviewParameter(ExportStepProvider::class) step: ExportModel.Step,
) {
  PreviewScreen(step, WindowClass.of(widthDp = 820f, heightDp = 1180f))
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun ExportScreenExpandedPreview(
  @PreviewParameter(ExportStepProvider::class) step: ExportModel.Step,
) {
  PreviewScreen(step, WindowClass.of(widthDp = 1280f, heightDp = 800f))
}

@Composable
private fun PreviewScreen(
  step: ExportModel.Step,
  window: WindowClass,
) {
  Theme(window = window) {
    ExportScreen(
      tape =
        Tape(
          id = TapeId("preview"),
          name = "Summer at the lake, 1994",
          parts = listOf(wholeVideo(PartId("part"), VideoRef.File("summer-1994.mov"), 42.minutes)),
          frame = DefaultTapeFrame,
          addedAt = Instant.fromEpochSeconds(775_000_000L),
          sleeve = Sleeve.Teal,
        ),
      step = step,
      destinations = Destination.entries,
      dispatcher = {},
    )
  }
}
