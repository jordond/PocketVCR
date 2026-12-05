package com.pocketvcr.feature.library.ui.label

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.model.store.item
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import com.pocketvcr.core.platform.display.PaleSystemBarIconsEffect
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarProvider
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.window.LocalWindowClass
import com.pocketvcr.feature.library.ui.label.components.CaseNote
import com.pocketvcr.feature.library.ui.label.components.CasePicker
import com.pocketvcr.feature.library.ui.label.components.LabelForm
import com.pocketvcr.feature.library.ui.label.components.LabelPictureRow
import com.pocketvcr.feature.library.ui.label.components.StickerTray
import com.pocketvcr.feature.library.ui.label.components.StylePicker
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.label_case_trying
import com.pocketvcr.resources.label_failed
import com.pocketvcr.resources.label_stick_it_on
import com.pocketvcr.resources.label_tag
import com.pocketvcr.resources.label_title
import com.pocketvcr.resources.label_use_the_date
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.cassette.CassetteView
import com.pocketvcr.ui.print.BackButton
import com.pocketvcr.ui.sleeve.ClamshellAspectRatio
import com.pocketvcr.ui.sleeve.ClamshellCase
import com.pocketvcr.ui.sleeve.SleeveMore
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@Composable
internal fun LabelMakerScreen(
  tape: TapeId,
  navigator: AppNavigator,
  model: LabelMakerModel = assistedMetroViewModel<LabelMakerModel, LabelMakerModel.Factory> { create(tape) },
) {
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val failed = stringResource(Res.string.label_failed)
  val zone = remember { TimeZone.currentSystemDefault() }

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
        is LabelMakerAction.SetCase -> model.setCase(action.case)
        LabelMakerAction.GetTheCard -> navigator.toCard()
        is LabelMakerAction.ToggleSticker -> model.toggleSticker(action.sticker)
        LabelMakerAction.StickItOn -> model.save()
        LabelMakerAction.UseTheDate -> model.useTheDate()
        LabelMakerAction.UseFirstPicture -> model.useFirstPicture()
      }
    }

  val density = LocalDensity.current
  val ime = WindowInsets.ime
  val keyboardOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    LabelMakerScreen(
      state = state,
      keyboardOpen = keyboardOpen,
      zone = zone,
      dispatcher = dispatcher,
    )
  }
}

@Composable
internal fun LabelMakerScreen(
  state: LabelMakerModel.State,
  keyboardOpen: Boolean,
  zone: TimeZone,
  dispatcher: Dispatcher<LabelMakerAction>,
  modifier: Modifier = Modifier,
) {
  val tape = state.tape
  val name = state.name
  val sleeve = state.sleeve
  val window = LocalWindowClass.current
  val shot = tape?.let { remember(it.shotAt, zone) { it.shotAt.toTapeDate(zone) }.date() }
  val label = name.trim().ifEmpty { shot.orEmpty() }
  val form: @Composable () -> Unit = {
    if (tape != null && shot != null) {
      LabelForm(tape, name, shot, sleeve, dispatcher)
      if (state.showsCase) {
        CasePicker(case = state.case, guest = !state.standing.owns(Pack.MembersCase), dispatcher = dispatcher)
        if (state.caseLocked) CaseNote(storeOpen = state.storeOpen, dispatcher = dispatcher)
      }
      if (state.pictureRow) LabelPictureRow(state.picture, state.pictureOutdated, state.remaking, dispatcher)
      // The plain style alone is no choice, so the row shows once there is another to pick or to buy.
      if (state.styles.size > 1) {
        StylePicker(style = state.style, sleeve = sleeve, styles = state.styles, dispatcher = dispatcher)
      }
      if (state.tray.isNotEmpty()) StickerTray(stickers = state.stickers, tray = state.tray, dispatcher = dispatcher)
    }
    LabelButtons(state.canSave, state.canUseTheDate, state.caseLocked, dispatcher)
  }
  GroundSurface(Ground.Night, modifier = modifier.fillMaxSize()) {
    if (window.twoPane) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        LabelHeader(dispatcher)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Theme.sizes.paneSpacer)) {
          Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            // The keyboard covers neither pane's top, so the cassette keeps its face.
            if (tape != null && shot != null) {
              LabelPreview(state, label, shot, spine = false, Modifier.widthIn(max = Theme.sizes.labelCassetteMax))
            }
          }
          Column(
            modifier =
              Modifier
                .width(Theme.sizes.paneWidth)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl, Alignment.CenterVertically),
          ) {
            ScreenTitle(Res.string.label_title)
            form()
          }
        }
      }
    } else {
      val widest = if (window.large) Theme.sizes.formMaxWidth + Theme.spacing.screenSide * 2 else Dp.Unspecified
      Column(
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .widthIn(max = widest)
            .scrollUnderBars(rememberScrollState())
            .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
      ) {
        LabelHeader(dispatcher)
        ScreenTitle(Res.string.label_title)
        if (tape != null && shot != null) LabelPreview(state, label, shot, spine = keyboardOpen)
        form()
      }
    }
  }
}

@Composable
private fun LabelHeader(dispatcher: Dispatcher<LabelMakerAction>) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BackButton(onClick = dispatcher.rememberRelay(LabelMakerAction.Back), elevation = Theme.elevation.none)
    Tag(Res.string.label_tag)
  }
}

/**
 * Shows the tape in the members' case while it is picked, tagged as tried on for a guest, and the cassette otherwise.
 */
@Composable
private fun LabelPreview(
  state: LabelMakerModel.State,
  label: String,
  shot: String,
  spine: Boolean,
  modifier: Modifier = Modifier,
) {
  if (state.case != TapeCase.Clamshell || spine) {
    LabelCassette(label, state.sleeve, spine, modifier)
    return
  }
  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Box {
      ClamshellCase(
        name = label,
        secondLine = shot,
        duration =
          state.tape
            ?.parts
            ?.runtime()
            ?.tapeLength()
            .orEmpty(),
        sleeveColor = state.sleeve.color,
        modifier =
          Modifier
            .padding(end = Theme.elevation.md, bottom = Theme.elevation.md)
            .height(Theme.sizes.labelCase)
            .aspectRatio(ClamshellAspectRatio),
        more = SleeveMore.None,
        style = state.style,
        stickers = state.stickers,
      )
      if (state.caseLocked) {
        Tag(
          Res.string.label_case_trying,
          modifier = Modifier.align(Alignment.TopStart).offset(x = -Theme.spacing.lg, y = -Theme.spacing.xs),
          tiltDegrees = TryingTagTiltDegrees,
        )
      }
    }
  }
}

private const val TryingTagTiltDegrees = -6f

// Only the spine is left while the keyboard is open on a phone.
@Composable
private fun LabelCassette(
  label: String,
  sleeve: Sleeve,
  spine: Boolean,
  modifier: Modifier = Modifier,
) {
  if (spine) {
    Cassette(
      label = label,
      sleeveColor = sleeve.color,
      modifier = modifier.fillMaxWidth(),
      view = CassetteView.Spine,
    )
  } else {
    Cassette(
      label = label,
      sleeveColor = sleeve.color,
      modifier =
        modifier
          .fillMaxWidth()
          .padding(end = Theme.elevation.lg, bottom = Theme.elevation.lg)
          .rotate(CassetteTiltDegrees),
      elevation = Theme.elevation.lg,
      shadowColor = Theme.colors.primary,
    )
  }
}

@Composable
private fun LabelButtons(
  canSave: Boolean,
  canUseTheDate: Boolean,
  locked: Boolean,
  dispatcher: Dispatcher<LabelMakerAction>,
) {
  val lockedSave = stringResource(Res.string.picture_members_only)
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Button(
      text = Res.string.label_stick_it_on,
      onClick = dispatcher.rememberRelay(LabelMakerAction.StickItOn),
      modifier =
        Modifier
          .fillMaxWidth()
          .then(if (locked) Modifier.semantics { stateDescription = lockedSave } else Modifier),
      variant = ButtonVariant.Highlight,
      size = ButtonSize.Large,
      enabled = canSave,
      leadingIcon = if (locked) Icons.Lock else null,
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

private const val CassetteTiltDegrees = 3f

// The guest owns the plain sleeve and the horror pack, and the rest are for sale.
private fun previewLabel(
  name: String,
  stored: String? = name.ifEmpty { null },
  sleeve: Sleeve = Sleeve.Magenta,
  loaded: Boolean = true,
  style: SleeveStyle = SleeveStyle.Plain,
  stickers: List<LabelSticker> = emptyList(),
  pictureOutdated: Boolean = false,
  case: TapeCase = TapeCase.Sleeve,
  member: Boolean = false,
): LabelMakerModel.State {
  val tape =
    Tape(
      id = TapeId("tape"),
      name = stored,
      parts = listOf(wholeVideo(PartId("part"), VideoRef.Kept("tape.mp4"), 12.minutes)),
      frame = DefaultTapeFrame,
      addedAt = Instant.parse("2026-11-13T16:05:00Z"),
      sleeve = sleeve,
      recordedAt = Instant.parse("1994-07-16T15:30:00Z"),
    )
  val forSale = SleeveStyle.entries.filter { it > SleeveStyle.Horror }.map { it.pack }
  return LabelMakerModel.State(
    tape = tape.takeIf { loaded },
    name = name,
    sleeve = sleeve,
    style = style,
    stickers = stickers,
    pictureRow = pictureOutdated,
    pictureOutdated = pictureOutdated,
    case = case,
    standing =
      Standing(hasCard = member, ownership = Ownership(packs = setOf(SleeveStyle.Horror.pack))),
    storeOpen = true,
    selling = SleeveStyle.entries.mapTo(mutableSetOf()) { it.pack },
    prices = StorePrices(forSale.mapNotNull { it.item }.associateWith { DisplayPrice("$0.99") }),
  )
}

private class PreviewLabel(
  val state: LabelMakerModel.State,
  val keyboardOpen: Boolean = false,
)

private class LabelMakerProvider : PreviewParameterProvider<PreviewLabel> {
  override val values =
    sequenceOf(
      PreviewLabel(previewLabel(name = "")),
      PreviewLabel(previewLabel(name = "Beach day", stored = null, sleeve = Sleeve.Teal)),
      PreviewLabel(
        previewLabel(name = "Grandma's 80th birthday party", stored = null, sleeve = Sleeve.Yellow),
        keyboardOpen = true,
      ),
      PreviewLabel(previewLabel(name = "", loaded = false)),
      PreviewLabel(previewLabel(name = "Lake weekend", pictureOutdated = true)),
      PreviewLabel(
        previewLabel(
          name = "Cabin, night 2",
          stored = null,
          style = SleeveStyle.Horror,
          stickers = listOf(LabelSticker.LightsOff),
        ),
      ),
      PreviewLabel(previewLabel(name = "Lake weekend", sleeve = Sleeve.Teal, case = TapeCase.Clamshell)),
      PreviewLabel(
        previewLabel(name = "Lake weekend", sleeve = Sleeve.Teal, case = TapeCase.Clamshell, member = true),
      ),
    )
}

@WindowPreviews
@Composable
private fun LabelMakerScreenPreview(
  @PreviewParameter(LabelMakerProvider::class) label: PreviewLabel,
) {
  PreviewTheme {
    LabelMakerScreen(state = label.state, keyboardOpen = label.keyboardOpen, zone = TimeZone.UTC, dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun LabelMakerScreenLargeTextPreview() {
  PreviewTheme {
    LabelMakerScreen(
      state = previewLabel(name = "Beach day", stored = null, sleeve = Sleeve.Teal),
      keyboardOpen = false,
      zone = TimeZone.UTC,
      dispatcher = {},
    )
  }
}
