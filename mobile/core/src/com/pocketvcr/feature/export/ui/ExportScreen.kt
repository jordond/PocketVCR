package com.pocketvcr.feature.export.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.background.rememberNotificationPermission
import com.pocketvcr.core.platform.display.KeepAwakeEffect
import com.pocketvcr.core.platform.display.PaleSystemBarIconsEffect
import com.pocketvcr.core.platform.export.GalleryName
import com.pocketvcr.core.platform.export.SaveDestination
import com.pocketvcr.core.platform.export.SaveOutcome
import com.pocketvcr.core.platform.export.galleryName
import com.pocketvcr.core.platform.export.rememberExportDestination
import com.pocketvcr.core.platform.media.PictureScale
import com.pocketvcr.core.platform.media.TapePicture
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarProvider
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.window.LocalWindowClass
import com.pocketvcr.designsystem.window.WindowWidth
import com.pocketvcr.feature.export.ui.components.ExportDialogs
import com.pocketvcr.feature.export.ui.components.ExportStepContent
import com.pocketvcr.feature.export.ui.components.NotificationsSheet
import com.pocketvcr.feature.export.ui.components.StepButton
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.toStoreTarget
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_downloaded
import com.pocketvcr.resources.export_preview_failed
import com.pocketvcr.resources.export_rename
import com.pocketvcr.resources.export_save_cancelled
import com.pocketvcr.resources.export_save_failed
import com.pocketvcr.resources.export_saved_camera_roll
import com.pocketvcr.resources.export_saved_file
import com.pocketvcr.resources.export_saved_gallery
import com.pocketvcr.resources.export_title
import com.pocketvcr.resources.export_title_done
import com.pocketvcr.resources.export_title_recording
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.hardware.deck.TapeToTape
import com.pocketvcr.ui.print.BackButton
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes

// The most of a large window's height, under the header and over the step's button, that the hero takes.
private const val StageShare = 0.45f
private const val TapesShare = 0.6f

@Composable
internal fun ExportScreen(
  tape: TapeId,
  navigator: AppNavigator,
  model: ExportModel = assistedMetroViewModel<ExportModel, ExportModel.Factory> { create(tape) },
) {
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val destination = rememberExportDestination(model::saved)
  val step = state.step
  val notifications = rememberNotificationPermission(model::start)
  var explaining by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(state.promoted) { if (state.promoted != null) model.offerInView() }
  PaleSystemBarIconsEffect()

  HandleEvents(model) { event ->
    when (event) {
      ExportModel.Event.Close -> {
        navigator.back()
      }
      is ExportModel.Event.Rename -> {
        navigator.toLabelMaker(event.tape)
      }
      is ExportModel.Event.Save -> {
        destination.save(event.output, event.name, event.destination)
      }
      is ExportModel.Event.Saved -> {
        saveMessage(event.destination, event.result)?.let { snackbars.show(SnackbarMessage(getString(it))) }
      }
      ExportModel.Event.PreviewFailed -> {
        snackbars.show(SnackbarMessage(getString(Res.string.export_preview_failed)))
      }
      is ExportModel.Event.OpenOffer -> {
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
        ExportAction.TogglePreview -> {
          model.togglePreview()
        }
        is ExportAction.SetShape -> {
          model.setShape(action.shape)
        }
        is ExportAction.SetQuality -> {
          model.setQuality(action.quality)
        }
        is ExportAction.SetOnScreenText -> {
          model.setText(action.text)
        }
        is ExportAction.SetOwnTitle -> {
          model.setOwnTitle(action.title)
        }
        is ExportAction.StepOwnClock -> {
          model.stepOwnClock(action.field, action.by)
        }
        is ExportAction.SetOwnShowsDate -> {
          model.setOwnShowsDate(action.on)
        }
        is ExportAction.SetLeader -> {
          model.setLeader(action.on)
        }
        is ExportAction.SetHiss -> {
          model.setHiss(action.on)
        }
        ExportAction.AskAboutWatermark -> {
          model.askAboutWatermark()
        }
        ExportAction.Start -> {
          if (notifications.shouldExplain()) explaining = true else model.start()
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
          model.save(action.destination)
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
  if (step is ExportStep.Progress) KeepAwakeEffect()
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.background() }
  // A screen opened over this one takes it out of the composition before it is stopped.
  DisposableEffect(model) { onDispose { model.background() } }

  NotificationsSheet(
    visible = explaining,
    onAllow = {
      explaining = false
      notifications.ask()
    },
    onSkip = {
      explaining = false
      notifications.skip()
    },
    onDismiss = { explaining = false },
  )

  val pictureRound = state.pictureRound
  SideEffect { model.drawnPictures.applied(pictureRound) }
  val loaded = state.tape ?: return
  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    CompositionLocalProvider(LocalDrawnPictures provides model.drawnPictures) {
      ExportScreen(
        tape = loaded,
        step = step,
        destinations = destination.offered,
        dispatcher = dispatcher,
        video = { modifier -> TapePicture(model.picture, step.aspect(), modifier, PictureScale.Crop) },
      )
    }
  }
}

private fun ExportStep.aspect(): Float = (this as? ExportStep.Options)?.aspect ?: 1f

/**
 * Null for a share and for a story: it is reported once the sheet is asked for, which on iOS is before the sheet
 * is even up, and nothing says what the user did with it, so the sheet is the only answer.
 */
private fun saveMessage(
  destination: SaveDestination,
  result: SaveOutcome,
): StringResource? =
  when (result) {
    SaveOutcome.Saved -> {
      when (destination) {
        SaveDestination.Gallery -> {
          when (galleryName) {
            GalleryName.Gallery -> Res.string.export_saved_gallery
            GalleryName.CameraRoll -> Res.string.export_saved_camera_roll
          }
        }
        SaveDestination.File -> {
          Res.string.export_saved_file
        }
        SaveDestination.Share, SaveDestination.Story -> {
          null
        }
        SaveDestination.Download -> {
          Res.string.export_downloaded
        }
      }
    }
    SaveOutcome.Cancelled -> {
      Res.string.export_save_cancelled
    }
    is SaveOutcome.Failed -> {
      Res.string.export_save_failed
    }
  }

@Composable
internal fun ExportScreen(
  tape: Tape,
  step: ExportStep,
  destinations: List<SaveDestination>,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
  video: @Composable (Modifier) -> Unit = {},
) {
  // The reels read the fraction while drawing, so a step of progress does not recompose the cassettes.
  val currentStep by rememberUpdatedState(step)
  val played = remember { { (currentStep as? ExportStep.Progress)?.fraction ?: 0f } }
  val window = LocalWindowClass.current
  GroundSurface(Ground.Night, modifier = modifier.fillMaxSize()) {
    // The keyboard is padded inside the scroll, so it lifts neither the button nor the layout.
    Column(Modifier.fillMaxSize().safePadding(WindowInsetsSides.Bottom)) {
      // A wide window that is not tall, as a phone on its side, has no height for one column under the button.
      if (window.width == WindowWidth.Expanded && step !is ExportStep.Failed) {
        Column(Modifier.weight(1f).safePadding(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)) {
          ExportHeader(tape, step, dispatcher, Modifier.padding(horizontal = Theme.spacing.screenSide))
          ExportPanes(tape, step, destinations, played, dispatcher, Modifier.weight(1f), video)
        }
      } else {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
          // A large window's hero is larger, so in one that is not tall it gives up height to keep what is under it in view.
          val stage =
            if (window.large) {
              minOf(
                Theme.sizes.exportStage,
                maxHeight * StageShare,
              )
            } else {
              Theme.sizes.exportStage
            }
          val tapes = if (window.large) maxHeight * TapesShare else Dp.Unspecified
          Column(
            modifier =
              Modifier
                .fillMaxSize()
                .scrollUnderBars(rememberScrollState())
                .padding(horizontal = Theme.spacing.screenSide),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            // The header scrolls away with the options, which leaves them the whole window.
            ExportHeader(tape, step, dispatcher)
            when (step) {
              // Their hero is the copy's picture, which the step's content shows.
              is ExportStep.Options, is ExportStep.Done -> {}
              is ExportStep.Progress -> {
                TapeToTape(
                  label = tape.displayName(),
                  sleeveColor = tape.sleeve.color,
                  played = played,
                  modifier = Modifier.widthIn(max = Theme.sizes.tapeToTape).heightIn(max = tapes),
                  waiting = step.waiting,
                  picture = step.picture,
                  aspect = step.aspect,
                )
              }
              is ExportStep.Failed -> {
                TapeCassette(tape, played, Theme.sizes.dialogMaxWidth)
              }
            }
            ExportStepContent(
              step = step,
              destinations = destinations,
              dispatcher = dispatcher,
              modifier = Modifier.widthIn(max = Theme.sizes.dialogMaxWidth).fillMaxWidth(),
              tapeName = tape.displayName(),
              stage = stage,
              video = video,
            )
          }
        }
        StepButton(
          step = step,
          dispatcher = dispatcher,
          modifier =
            Modifier
              .align(Alignment.CenterHorizontally)
              .widthIn(max = if (window.large) Theme.sizes.dialogMaxWidth else Dp.Unspecified)
              .fillMaxWidth()
              .safePadding(WindowInsetsSides.Horizontal)
              .padding(Theme.spacing.screenSide),
        )
      }
    }
    ExportDialogs(
      confirmCancel = step is ExportStep.Progress && step.confirmCancel,
      failure = (step as? ExportStep.Failed)?.error,
      dispatcher = dispatcher,
    )
  }
}

@Composable
private fun ExportHeader(
  tape: Tape,
  step: ExportStep,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(vertical = Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BackButton(onClick = dispatcher.rememberRelay(ExportAction.Back), elevation = Theme.elevation.none)
    Column(Modifier.weight(1f)) {
      ScreenTitle(step.title(), style = Theme.typography.title)
      if (step is ExportStep.Options) TapeLine(tape, step, dispatcher)
    }
  }
}

/**
 * Says which tape is copied and how long it runs. The name is the way to the label maker, as the file is written
 * under it.
 */
@Composable
private fun TapeLine(
  tape: Tape,
  step: ExportStep.Options,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier =
        Modifier
          .weight(1f, fill = false)
          .clip(Theme.shapes.xs)
          .clickable(
            onClickLabel = stringResource(Res.string.export_rename),
            role = Role.Button,
            onClick = dispatcher.rememberRelay(ExportAction.Rename),
          ).heightIn(min = Theme.sizes.touchTarget),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = tape.displayName(),
        modifier = Modifier.weight(1f, fill = false),
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
      )
      Icon(Icons.Rename, tint = Theme.colors.contentMuted, size = Theme.sizes.iconSmall)
    }
    step.contents?.let { CountTag(it) }
    Text(
      text = step.length.tapeLength(),
      color = Theme.colors.contentMuted,
      style = Theme.typography.caption,
      maxLines = 1,
    )
  }
}

private fun ExportStep.title(): StringResource =
  when (this) {
    is ExportStep.Options, is ExportStep.Failed -> Res.string.export_title
    is ExportStep.Progress -> Res.string.export_title_recording
    is ExportStep.Done -> Res.string.export_title_done
  }

private class ExportStepProvider : PreviewParameterProvider<ExportStep> {
  override val values =
    sequenceOf(
      previewOptions(),
      previewOptions(enoughSpace = false),
      previewOptions(anotherTapeExporting = true),
      previewOptions(contents = ExportContents(videos = 5, of = 5, length = 11.minutes)),
      previewOptions(contents = ExportContents(videos = 4, of = 5, length = 10.minutes)),
      previewOptions(shape = PictureShape.FourByThree),
      previewOptions(shape = PictureShape.Vertical),
      previewOptions(text = TextChoice.Own),
      ExportStep.Progress(
        fraction = 0.42f,
        remaining = 3.minutes,
        confirmCancel = false,
        choices = previewChoices(),
      ),
      ExportStep.Progress(
        fraction = 0f,
        remaining = null,
        confirmCancel = false,
        waiting = true,
        choices = previewChoices(),
      ),
      ExportStep.Progress(
        fraction = 0.42f,
        remaining = 3.minutes,
        confirmCancel = true,
        choices = previewChoices(),
      ),
      previewDone(),
      previewDone(saved = true),
      previewDone(shape = PictureShape.Vertical),
      previewDone(CopyOffer(StoreTarget.Card, DisplayPrice("USD 4.99"), member = false)),
      ExportStep.Failed(MediaError.NoSpace),
    )
}

@WindowPreviews
@Composable
private fun ExportScreenPreview(
  @PreviewParameter(ExportStepProvider::class) step: ExportStep,
) {
  PreviewTheme { PreviewScreen(step) }
}

private class LargeWindowStepProvider : PreviewParameterProvider<ExportStep> {
  override val values =
    sequenceOf(
      previewOptions(shape = PictureShape.Vertical),
      ExportStep.Progress(fraction = 0.42f, remaining = 3.minutes, confirmCancel = false, choices = previewChoices()),
      previewDone(shape = PictureShape.Vertical),
      ExportStep.Failed(MediaError.NoSpace),
    )
}

// Large windows that are not tall, where the hero gives up height, and two panes with large text.
@Preview(name = "Unfolded", widthDp = PreviewSizes.UnfoldedWidth, heightDp = PreviewSizes.UnfoldedHeight)
@Preview(name = "Tabletop", widthDp = PreviewSizes.TabletopWidth, heightDp = PreviewSizes.TabletopHeight)
@Preview(
  name = "Expanded, large text",
  widthDp = PreviewSizes.ExpandedWidth,
  heightDp = PreviewSizes.ExpandedHeight,
  fontScale = PreviewSizes.LargeFontScale,
)
@Composable
private fun ExportScreenLargeWindowPreview(
  @PreviewParameter(LargeWindowStepProvider::class) step: ExportStep,
) {
  PreviewTheme { PreviewScreen(step) }
}

@LargeTextPreview
@Composable
private fun ExportScreenLargeTextPreview() {
  PreviewTheme { PreviewScreen(previewOptions()) }
}

@Composable
private fun PreviewScreen(step: ExportStep) {
  ExportScreen(
    tape = previewTape(),
    step = step,
    destinations = SaveDestination.entries,
    dispatcher = {},
  )
}
