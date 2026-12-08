package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackChoice
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.input.SegmentedControl
import com.pocketvcr.designsystem.kit.input.Switch
import com.pocketvcr.designsystem.kit.layout.ScrollingRow
import com.pocketvcr.designsystem.kit.overlay.AdaptiveSheet
import com.pocketvcr.designsystem.kit.overlay.PanelAnchor
import com.pocketvcr.designsystem.kit.overlay.PanelSide
import com.pocketvcr.designsystem.kit.overlay.rememberPanelAnchor
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.PlayerAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_chooser_title
import com.pocketvcr.resources.pack_betamax_name
import com.pocketvcr.resources.pack_broadcast_name
import com.pocketvcr.resources.pack_cctv_name
import com.pocketvcr.resources.pack_vhs_name
import com.pocketvcr.resources.picture_format
import com.pocketvcr.resources.picture_format_hi8
import com.pocketvcr.resources.picture_format_priced
import com.pocketvcr.resources.picture_format_unpriced
import com.pocketvcr.resources.picture_reset
import com.pocketvcr.resources.picture_shape
import com.pocketvcr.resources.picture_tape_hiss
import com.pocketvcr.resources.picture_tape_hiss_note
import com.pocketvcr.resources.picture_title
import com.pocketvcr.resources.picture_tv_glass
import com.pocketvcr.resources.segment_members_only
import com.pocketvcr.ui.copy.label
import com.pocketvcr.ui.copy.title
import com.pocketvcr.ui.sleeve.PackSwatch
import com.pocketvcr.ui.store.PackThumb
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Does not dim the player, so each change shows on the television as it is made. On a large window it is a panel over
 * the button at [anchor].
 */
@Composable
internal fun PictureControlsSheet(
  visible: Boolean,
  tvGlass: Boolean,
  tapeHiss: Boolean,
  shape: PictureShape,
  format: TapeFormat,
  formats: List<PackChoice<TapeFormat>>,
  deck: DeckStyle,
  decks: List<PackChoice<DeckStyle>>,
  anchor: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  AdaptiveSheet(
    visible = visible,
    onDismiss = dispatcher.rememberRelay(PlayerAction.PictureControls(false)),
    anchor = anchor.bounds,
    modifier = modifier,
    scrim = false,
    side = PanelSide.Above,
    panelWidth = Theme.sizes.paneWidth,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      Text(Res.string.picture_title, style = Theme.typography.title)
      // The house format alone is no choice, so the row shows once there is another to pick or to buy.
      if (formats.size > 1) {
        PackPicker(Res.string.picture_format, format, formats, { it.label }, TapeFormat::pack) {
          dispatcher(PlayerAction.SetFormat(it))
        }
      }
      if (decks.size > 1) {
        PackPicker(Res.string.deck_chooser_title, deck, decks, { it.pack.title }, DeckStyle::pack) {
          dispatcher(PlayerAction.SetDeck(it))
        }
      }
      // Five shapes do not fit beside a label on a narrow phone, so this row's label sits above it.
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
        Text(Res.string.picture_shape, style = Theme.typography.label)
        SegmentedControl(
          value = shape,
          onValueChange = { dispatcher(PlayerAction.SetShape(it)) },
          options = PictureShape.entries,
          modifier = Modifier.fillMaxWidth(),
          label = { stringResource(it.label) },
        )
      }
      Control(Res.string.picture_tv_glass) {
        Switch(
          checked = tvGlass,
          onCheckedChange = { dispatcher(PlayerAction.SetTvGlass(it)) },
          contentDescription = stringResource(Res.string.picture_tv_glass),
        )
      }
      Control(Res.string.picture_tape_hiss, note = Res.string.picture_tape_hiss_note) {
        Switch(
          checked = tapeHiss,
          onCheckedChange = { dispatcher(PlayerAction.SetTapeHiss(it)) },
          contentDescription = stringResource(Res.string.picture_tape_hiss),
        )
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Button(
          text = Res.string.picture_reset,
          onClick = dispatcher.rememberRelay(PlayerAction.ResetLook),
          variant = ButtonVariant.Outline,
          size = ButtonSize.Small,
        )
      }
    }
  }
}

@Composable
private fun <T> PackPicker(
  title: StringResource,
  value: T,
  choices: List<PackChoice<T>>,
  label: (T) -> StringResource,
  packOf: (T) -> Pack,
  onPick: (T) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(title, style = Theme.typography.label)
    ScrollingRow(modifier = Modifier.selectableGroup()) {
      choices.forEach { choice ->
        val name = stringResource(label(choice.value))
        PackSwatch(
          name = name,
          description =
            when {
              choice.usable -> name
              choice.membersOnly -> stringResource(Res.string.segment_members_only, name)
              choice.price != null -> stringResource(Res.string.picture_format_priced, name, choice.price.formatted)
              else -> stringResource(Res.string.picture_format_unpriced, name)
            },
          selected = choice.value == value,
          onClick = { onPick(choice.value) },
          price = choice.price?.formatted,
          membersOnly = choice.membersOnly,
        ) {
          PackThumb(packOf(choice.value), Modifier.size(Theme.sizes.storeThumb))
        }
      }
    }
  }
}

private val TapeFormat.label: StringResource
  get() =
    when (this) {
      TapeFormat.Vhs -> Res.string.pack_vhs_name
      TapeFormat.Betamax -> Res.string.pack_betamax_name
      TapeFormat.Hi8 -> Res.string.picture_format_hi8
      TapeFormat.Cctv -> Res.string.pack_cctv_name
      TapeFormat.Broadcast -> Res.string.pack_broadcast_name
    }

private const val LabelShare = 0.3f

/**
 * Lays [note], when there is one, under the whole row, since the label's share is too narrow for a sentence.
 */
@Composable
private fun Control(
  label: StringResource,
  note: StringResource? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, modifier = Modifier.weight(LabelShare), style = Theme.typography.label)
      Column(Modifier.weight(1f - LabelShare), content = content)
    }
    if (note != null) Text(note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
  }
}

// A customer with one format bought sees it, the house format, and the rest for sale.
private fun previewFormats(): List<PackChoice<TapeFormat>> =
  TapeFormat.entries.map { format ->
    PackChoice(
      value = format,
      usable = format <= TapeFormat.Betamax,
      price = DisplayPrice("$1.99").takeIf { format > TapeFormat.Betamax },
    )
  }

private class PictureLookProvider : PreviewParameterProvider<VhsLook> {
  override val values =
    sequenceOf(
      VhsLook(),
      VhsLook(tvGlass = false, tapeHiss = false, shape = PictureShape.FourByThree),
    )
}

@Composable
private fun PreviewSheet(look: VhsLook) {
  PictureControlsSheet(
    visible = true,
    tvGlass = look.tvGlass,
    tapeHiss = look.tapeHiss,
    shape = look.shape,
    format = look.format,
    formats = previewFormats(),
    deck = DeckStyle.Rental,
    decks =
      DeckStyle.entries.map {
        PackChoice(it, usable = it <= DeckStyle.RecRoom, membersOnly = it.pack.members)
      },
    anchor = rememberPanelAnchor(),
    dispatcher = {},
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun PictureControlsSheetPreview(
  @PreviewParameter(PictureLookProvider::class) look: VhsLook,
) {
  PreviewTheme(ground = Ground.Night) { PreviewSheet(look) }
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun PictureControlsSheetSmallPreview() {
  PreviewTheme(ground = Ground.Night) { PreviewSheet(VhsLook()) }
}

@LargeTextPreview
@Composable
private fun PictureControlsSheetLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) { PreviewSheet(VhsLook()) }
}
