package com.pocketvcr.feature.library.ui.label

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.core.platform.display.PaleSystemBarIconsEffect
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.label_failed
import com.pocketvcr.resources.label_field
import com.pocketvcr.resources.label_made
import com.pocketvcr.resources.label_sleeve
import com.pocketvcr.resources.label_stick_it_on
import com.pocketvcr.resources.label_stickers
import com.pocketvcr.resources.label_stickers_hint
import com.pocketvcr.resources.label_style
import com.pocketvcr.resources.label_style_action
import com.pocketvcr.resources.label_style_description
import com.pocketvcr.resources.label_style_horror
import com.pocketvcr.resources.label_style_plain
import com.pocketvcr.resources.label_style_priced
import com.pocketvcr.resources.label_style_unpriced
import com.pocketvcr.resources.label_style_wedding
import com.pocketvcr.resources.label_style_workout
import com.pocketvcr.resources.label_tag
import com.pocketvcr.resources.label_title
import com.pocketvcr.resources.label_use_the_date
import com.pocketvcr.resources.sleeve_color_ink
import com.pocketvcr.resources.sleeve_color_magenta
import com.pocketvcr.resources.sleeve_color_teal
import com.pocketvcr.resources.sleeve_color_yellow
import com.pocketvcr.ui.components.Cassette
import com.pocketvcr.ui.components.CassetteView
import com.pocketvcr.ui.components.LabelStickerDot
import com.pocketvcr.ui.components.SleeveSwatch
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.tapeLength
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.SwatchPicker
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.TextField
import com.pocketvcr.ui.kit.TextFieldVariant
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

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
      is LabelMakerModel.Event.OpenPack -> navigator.toPack(event.pack)
    }
  }

  val dispatcher =
    rememberDispatcher<LabelMakerAction> { action ->
      when (action) {
        LabelMakerAction.Back -> navigator.back()
        is LabelMakerAction.SetName -> model.setName(action.name)
        is LabelMakerAction.SetSleeve -> model.setSleeve(action.sleeve)
        is LabelMakerAction.SetStyle -> model.setStyle(action.style)
        is LabelMakerAction.ToggleSticker -> model.toggleSticker(action.sticker)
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
      style = state.style,
      styles = state.styles,
      stickers = state.stickers,
      tray = state.tray,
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
  style: SleeveStyle,
  styles: List<PackChoice<SleeveStyle>>,
  stickers: List<LabelSticker>,
  tray: List<LabelSticker>,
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
        // The plain style alone is no choice, so the row shows once there is another to pick or to buy.
        if (styles.size > 1) StylePicker(style = style, sleeve = sleeve, styles = styles, dispatcher = dispatcher)
        if (tray.isNotEmpty()) StickerTray(stickers = stickers, tray = tray, dispatcher = dispatcher)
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

/** The sleeve styles in a row that scrolls. One that is not owned has its price and opens its pack's page. */
@Composable
private fun StylePicker(
  style: SleeveStyle,
  sleeve: Sleeve,
  styles: List<PackChoice<SleeveStyle>>,
  dispatcher: Dispatcher<LabelMakerAction>,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Text(Res.string.label_style, style = Theme.typography.caption)
    Row(
      modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      styles.forEach { choice ->
        val name = stringResource(choice.value.label)
        SleeveSwatch(
          style = choice.value,
          color = sleeve.color,
          name = name,
          description =
            when {
              choice.usable -> stringResource(Res.string.label_style_description, name)
              choice.price != null -> stringResource(Res.string.label_style_priced, name, choice.price.formatted)
              else -> stringResource(Res.string.label_style_unpriced, name)
            },
          selected = choice.value == style,
          onClick = { dispatcher(LabelMakerAction.SetStyle(choice.value)) },
          price = choice.price?.formatted,
        )
      }
    }
  }
}

@Composable
private fun StickerTray(
  stickers: List<LabelSticker>,
  tray: List<LabelSticker>,
  dispatcher: Dispatcher<LabelMakerAction>,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Text(Res.string.label_stickers, style = Theme.typography.caption)
    Row(
      modifier = Modifier.horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      tray.forEach { sticker ->
        val on = sticker in stickers
        val ring = Theme.shapes.circle
        Box(
          Modifier
            .toggleable(value = on, role = Role.Checkbox) { dispatcher(LabelMakerAction.ToggleSticker(sticker)) }
            .then(if (on) Modifier.border(Theme.borders.regular, Theme.colors.focusRing, ring) else Modifier)
            .padding(Theme.borders.regular + Theme.spacing.xxs),
        ) {
          LabelStickerDot(sticker)
        }
      }
    }
    Text(
      stringResource(Res.string.label_stickers_hint, LabelSticker.MostOnATape),
      color = Theme.colors.contentMuted,
      style = Theme.typography.caption,
    )
  }
}

private val SleeveStyle.label: StringResource
  get() =
    when (this) {
      SleeveStyle.Plain -> Res.string.label_style_plain
      SleeveStyle.Horror -> Res.string.label_style_horror
      SleeveStyle.Action -> Res.string.label_style_action
      SleeveStyle.Workout -> Res.string.label_style_workout
      SleeveStyle.Wedding -> Res.string.label_style_wedding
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

private class PreviewLabel(
  val name: String,
  val sleeve: Sleeve = Sleeve.Magenta,
  val loaded: Boolean = true,
  val keyboardOpen: Boolean = false,
  val canSave: Boolean = false,
  val style: SleeveStyle = SleeveStyle.Plain,
  val stickers: List<LabelSticker> = emptyList(),
)

/** A guest sees the plain sleeve, the one genre they own, and the rest for sale. */
private val PreviewStyles =
  SleeveStyle.entries.map { style ->
    PackChoice(
      value = style,
      usable = style <= SleeveStyle.Horror,
      price = DisplayPrice("$0.99").takeIf { style > SleeveStyle.Horror },
    )
  }

private class LabelMakerProvider : PreviewParameterProvider<PreviewLabel> {
  override val values =
    sequenceOf(
      PreviewLabel(name = ""),
      PreviewLabel(name = "Beach day", sleeve = Sleeve.Teal, canSave = true),
      PreviewLabel(name = "Grandma's 80th birthday party", sleeve = Sleeve.Yellow, keyboardOpen = true, canSave = true),
      PreviewLabel(name = "", loaded = false),
      PreviewLabel(
        name = "Cabin, night 2",
        style = SleeveStyle.Horror,
        stickers = listOf(LabelSticker.LightsOff),
        canSave = true,
      ),
    )
}

@Preview
@Composable
private fun LabelMakerScreenPreview(
  @PreviewParameter(LabelMakerProvider::class) label: PreviewLabel,
) {
  Theme {
    LabelMakerScreen(
      tape =
        if (label.loaded) {
          Tape(
            id = TapeId("tape"),
            name = label.name.ifEmpty { null },
            video = VideoRef.Kept("tape.mp4"),
            duration = 12.minutes,
            addedAt = Instant.parse("2026-11-13T16:05:00Z"),
            sleeve = label.sleeve,
            recordedAt = Instant.parse("1994-07-16T15:30:00Z"),
          )
        } else {
          null
        },
      name = label.name,
      sleeve = label.sleeve,
      style = label.style,
      styles = PreviewStyles,
      stickers = label.stickers,
      tray = LabelSticker.of(SleeveStyle.Horror),
      keyboardOpen = label.keyboardOpen,
      canSave = label.canSave,
      canUseTheDate = label.loaded,
      dispatcher = {},
    )
  }
}
