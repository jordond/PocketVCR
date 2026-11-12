package app.bekindrewind.feature.export.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.platform.background.rememberNotificationPermission
import app.bekindrewind.core.platform.display.KeepAwakeEffect
import app.bekindrewind.core.platform.display.PaleSystemBarIconsEffect
import app.bekindrewind.core.platform.files.Destination
import app.bekindrewind.core.platform.files.SaveResult
import app.bekindrewind.core.platform.files.rememberExportDestination
import app.bekindrewind.feature.export.ui.components.ExportDialogs
import app.bekindrewind.feature.export.ui.components.ExportStepContent
import app.bekindrewind.feature.export.ui.components.StepButton
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_back
import app.bekindrewind.resources.export_done
import app.bekindrewind.resources.export_save_cancelled
import app.bekindrewind.resources.export_save_failed
import app.bekindrewind.resources.export_saved_file
import app.bekindrewind.resources.export_saved_gallery
import app.bekindrewind.resources.export_saved_share
import app.bekindrewind.resources.export_title
import app.bekindrewind.ui.components.Cassette
import app.bekindrewind.ui.components.CassetteView
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.Sticker
import app.bekindrewind.ui.kit.Surface
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.kit.snackbar.SnackbarHostState
import app.bekindrewind.ui.kit.snackbar.SnackbarMessage
import app.bekindrewind.ui.kit.snackbar.SnackbarProvider
import app.bekindrewind.ui.locals.LocalAppNavigator
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ExportScreen(
  tape: TapeId,
  model: ExportModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val destination = rememberExportDestination(model::saved)
  val step = state.step
  val currentStep by rememberUpdatedState(step)
  val askNotifications by rememberUpdatedState(rememberNotificationPermission(model::start))

  LaunchedEffect(model, tape) { model.open(tape) }
  PaleSystemBarIconsEffect()

  val messages =
    SaveMessages(
      gallery = stringResource(Res.string.export_saved_gallery),
      file = stringResource(Res.string.export_saved_file),
      share = stringResource(Res.string.export_saved_share),
      cancelled = stringResource(Res.string.export_save_cancelled),
      failed = stringResource(Res.string.export_save_failed),
    )

  HandleEvents(model) { event ->
    when (event) {
      ExportModel.Event.Close -> navigator.back()
      is ExportModel.Event.Saved -> snackbars.show(SnackbarMessage(messages.of(event.destination, event.result)))
    }
  }

  val dispatcher =
    rememberDispatcher<ExportAction> { action ->
      when (action) {
        ExportAction.Back -> {
          model.back()
        }
        is ExportAction.SetQuality -> {
          model.setQuality(action.quality)
        }
        is ExportAction.SetOnScreenText -> {
          model.setText(action.text)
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
  private val share: String,
  private val cancelled: String,
  private val failed: String,
) {
  fun of(
    destination: Destination,
    result: SaveResult,
  ): String =
    when (result) {
      SaveResult.Saved -> {
        when (destination) {
          Destination.Gallery -> gallery
          Destination.File -> file
          Destination.Share -> share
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
        Text(Res.string.export_title, style = Theme.typography.screenTitle)
      }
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
        TapeCassette(tape, step)
        Surface(Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(Theme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
          ) {
            ExportStepContent(step, destinations, dispatcher)
          }
        }
      }
      StepButton(
        step = step,
        dispatcher = dispatcher,
        modifier = Modifier.fillMaxWidth().padding(Theme.spacing.screenSide),
      )
    }
    ExportDialogs(step, dispatcher)
  }
}

@Composable
private fun TapeCassette(
  tape: Tape,
  step: ExportModel.Step,
) {
  Box(Modifier.widthIn(max = Theme.sizes.dialogMaxWidth).fillMaxWidth()) {
    Cassette(
      label = tape.displayName(),
      sleeveColor = tape.sleeve.color,
      view = CassetteView.Top,
      played = { (step as? ExportModel.Step.Progress)?.fraction ?: 0f },
      modifier = Modifier.fillMaxWidth(),
    )
    if (step is ExportModel.Step.Done) {
      Sticker(
        text = stringResource(Res.string.export_done),
        modifier = Modifier.align(Alignment.TopEnd),
      )
    }
  }
}
