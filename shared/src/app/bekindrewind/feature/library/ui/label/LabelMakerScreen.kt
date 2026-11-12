package app.bekindrewind.feature.library.ui.label

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import app.bekindrewind.core.domain.tape.Sleeve
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.platform.display.PaleSystemBarIconsEffect
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_back
import app.bekindrewind.resources.label_failed
import app.bekindrewind.resources.label_field
import app.bekindrewind.resources.label_made
import app.bekindrewind.resources.label_sleeve
import app.bekindrewind.resources.label_stick_it_on
import app.bekindrewind.resources.label_tag
import app.bekindrewind.resources.label_title
import app.bekindrewind.resources.label_use_the_date
import app.bekindrewind.resources.sleeve_color_ink
import app.bekindrewind.resources.sleeve_color_magenta
import app.bekindrewind.resources.sleeve_color_teal
import app.bekindrewind.resources.sleeve_color_yellow
import app.bekindrewind.ui.components.Cassette
import app.bekindrewind.ui.components.CassetteView
import app.bekindrewind.ui.components.date
import app.bekindrewind.ui.components.tapeLength
import app.bekindrewind.ui.components.toTapeDate
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.SwatchPicker
import app.bekindrewind.ui.kit.Tag
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.kit.TextField
import app.bekindrewind.ui.kit.TextFieldVariant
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
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LabelMakerScreen(
  tape: TapeId,
  model: LabelMakerModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val failed = stringResource(Res.string.label_failed)

  LaunchedEffect(model, tape) { model.open(tape) }
  PaleSystemBarIconsEffect()

  HandleEvents(model) { event ->
    when (event) {
      LabelMakerModel.Event.Saved, LabelMakerModel.Event.Close -> navigator.back()
      LabelMakerModel.Event.Failed -> snackbars.show(SnackbarMessage(text = failed))
    }
  }

  val dispatcher =
    rememberDispatcher<LabelMakerAction> { action ->
      when (action) {
        LabelMakerAction.Back -> navigator.back()
        is LabelMakerAction.SetName -> model.setName(action.name)
        is LabelMakerAction.SetSleeve -> model.setSleeve(action.sleeve)
        LabelMakerAction.StickItOn -> model.save()
        LabelMakerAction.UseTheDate -> model.useTheDate()
      }
    }

  val density = LocalDensity.current
  val ime = WindowInsets.ime
  val keyboardOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    LabelMakerScreen(
      tape = state.tape,
      name = state.name,
      sleeve = state.sleeve,
      keyboardOpen = keyboardOpen,
      canSave = state.changed && !state.saving,
      canUseTheDate = state.loaded && !state.saving,
      dispatcher = dispatcher,
    )
  }
}

/**
 * The label maker (screens.md section 8): a cassette that shows the label as it will look, the name
 * field, the sleeve colour, saving both and going back to the date. The cassette shrinks to its
 * spine while the keyboard is open.
 */
@Composable
internal fun LabelMakerScreen(
  tape: Tape?,
  name: String,
  sleeve: Sleeve,
  keyboardOpen: Boolean,
  canSave: Boolean,
  canUseTheDate: Boolean,
  dispatcher: Dispatcher<LabelMakerAction>,
  modifier: Modifier = Modifier,
) {
  val zone = remember { TimeZone.currentSystemDefault() }
  Ground(Ground.Night, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .verticalScroll(rememberScrollState())
          .safeDrawingPadding()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          icon = Icons.Back,
          contentDescription = stringResource(Res.string.action_back),
          onClick = dispatcher.rememberRelay(LabelMakerAction.Back),
        )
        Tag(Res.string.label_tag)
      }
      Text(Res.string.label_title, style = Theme.typography.screenTitle)
      if (tape != null) {
        val shot = remember(tape.shotAt, zone) { tape.shotAt.toTapeDate(zone) }.date()
        if (keyboardOpen) {
          Cassette(
            label = name.trim().ifEmpty { shot },
            sleeveColor = sleeve.color,
            modifier = Modifier.fillMaxWidth(),
            view = CassetteView.Spine,
          )
        } else {
          Cassette(
            label = name.trim().ifEmpty { shot },
            sleeveColor = sleeve.color,
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(end = Theme.elevation.lg, bottom = Theme.elevation.lg)
                .rotate(CassetteTiltDegrees),
            elevation = Theme.elevation.lg,
            shadowColor = Theme.colors.primary,
          )
        }
        NameField(name = name, placeholder = shot, dispatcher = dispatcher)
        Text(
          stringResource(Res.string.label_made, shot, tape.duration.tapeLength()),
          color = Theme.colors.contentMuted,
          style = Theme.typography.caption,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
          Text(Res.string.label_sleeve, style = Theme.typography.caption)
          SwatchPicker(
            value = sleeve,
            onValueChange = { dispatcher(LabelMakerAction.SetSleeve(it)) },
            options = Sleeve.entries,
            swatchColor = { it.color.fill },
            swatchDescription = { stringResource(it.label) },
            contentDescription = stringResource(Res.string.label_sleeve),
          )
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        Button(
          text = Res.string.label_stick_it_on,
          onClick = dispatcher.rememberRelay(LabelMakerAction.StickItOn),
          modifier = Modifier.fillMaxWidth(),
          variant = ButtonVariant.Highlight,
          size = ButtonSize.Large,
          enabled = canSave,
        )
        Button(
          text = Res.string.label_use_the_date,
          onClick = dispatcher.rememberRelay(LabelMakerAction.UseTheDate),
          modifier = Modifier.fillMaxWidth(),
          variant = ButtonVariant.Outline,
          enabled = canUseTheDate,
        )
      }
    }
  }
}

/**
 * The field holds the text and tells the Model. The Model's copy is never written back into it:
 * it arrives a frame late, and writing it back dropped the letters typed in between.
 */
@Composable
private fun NameField(
  name: String,
  placeholder: String,
  dispatcher: Dispatcher<LabelMakerAction>,
) {
  val field = rememberTextFieldState(name)
  LaunchedEffect(field) {
    snapshotFlow { field.text.toString() }.collect { text ->
      if (text.length > LabelMakerModel.MaxNameLength) {
        field.edit { replace(LabelMakerModel.MaxNameLength, length, "") }
      } else {
        dispatcher(LabelMakerAction.SetName(text))
      }
    }
  }
  TextField(
    state = field,
    modifier = Modifier.fillMaxWidth(),
    label = stringResource(Res.string.label_field),
    placeholder = placeholder,
    variant = TextFieldVariant.Hand,
  )
}

private const val CassetteTiltDegrees = 3f

private val Sleeve.label: StringResource
  get() =
    when (this) {
      Sleeve.Magenta -> Res.string.sleeve_color_magenta
      Sleeve.Teal -> Res.string.sleeve_color_teal
      Sleeve.Yellow -> Res.string.sleeve_color_yellow
      Sleeve.InkSoft -> Res.string.sleeve_color_ink
    }
