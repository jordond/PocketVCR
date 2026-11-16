package com.pocketvcr.feature.deck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSound
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.feature.deck.ui.label
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.pack_betamax_name
import com.pocketvcr.resources.pack_broadcast_name
import com.pocketvcr.resources.pack_cctv_name
import com.pocketvcr.resources.pack_vhs_name
import com.pocketvcr.resources.picture_format
import com.pocketvcr.resources.picture_format_hi8
import com.pocketvcr.resources.picture_format_priced
import com.pocketvcr.resources.picture_format_unpriced
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.resources.picture_reset
import com.pocketvcr.resources.picture_shape
import com.pocketvcr.resources.picture_sound
import com.pocketvcr.resources.picture_title
import com.pocketvcr.resources.picture_tv_glass
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.components.PackSwatch
import com.pocketvcr.ui.components.PackThumb
import com.pocketvcr.ui.kit.AdaptiveSheet
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.kit.PanelSide
import com.pocketvcr.ui.kit.SegmentedControl
import com.pocketvcr.ui.kit.Switch
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.rememberPanelAnchor
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The picture controls that are not on the television itself (screens.md section 7, D138). It
 * covers less than the lower half of the player and does not dim it, so each change shows on the
 * television above it as it is made. On a large window it is a panel over the button at [anchor]
 * that opened it.
 */
@Composable
internal fun PictureControlsSheet(
  visible: Boolean,
  tvGlass: Boolean,
  shape: PictureShape,
  lockedShapes: Set<PictureShape>,
  format: TapeFormat,
  formats: List<PackChoice<TapeFormat>>,
  sound: TapeSound,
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
      if (formats.size > 1) FormatPicker(format = format, formats = formats, dispatcher = dispatcher)
      Control(Res.string.picture_shape, membersOnly = lockedShapes.isNotEmpty()) {
        SegmentedControl(
          value = shape,
          onValueChange = { dispatcher(PlayerAction.SetShape(it)) },
          options = PictureShape.entries,
          modifier = Modifier.fillMaxWidth(),
          locked = lockedShapes,
          onLockedClick = { dispatcher(PlayerAction.SetShape(it)) },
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
      Control(Res.string.picture_sound) {
        SegmentedControl(
          value = sound,
          onValueChange = { dispatcher(PlayerAction.SetSound(it)) },
          options = TapeSound.entries,
          modifier = Modifier.fillMaxWidth(),
          label = { stringResource(it.label) },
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

/** The formats in a row that scrolls. One that is not owned has its price and opens its pack's page. */
@Composable
private fun FormatPicker(
  format: TapeFormat,
  formats: List<PackChoice<TapeFormat>>,
  dispatcher: Dispatcher<PlayerAction>,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(Res.string.picture_format, style = Theme.typography.label)
    Row(
      modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      formats.forEach { choice ->
        val name = stringResource(choice.value.label)
        PackSwatch(
          name = name,
          description =
            when {
              choice.usable -> name
              choice.price != null -> stringResource(Res.string.picture_format_priced, name, choice.price.formatted)
              else -> stringResource(Res.string.picture_format_unpriced, name)
            },
          selected = choice.value == format,
          onClick = { dispatcher(PlayerAction.SetFormat(choice.value)) },
          price = choice.price?.formatted,
        ) {
          PackThumb(choice.value.pack, Modifier.size(Theme.sizes.storeThumb))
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

/** The label takes this share of a row and its control the rest, so the sheet stays short. */
private const val LabelShare = 0.3f

@Composable
private fun Control(
  label: StringResource,
  membersOnly: Boolean = false,
  content: @Composable ColumnScope.() -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(LabelShare), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
      Text(label, style = Theme.typography.label)
      if (membersOnly) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          MemberChip()
          Text(Res.string.picture_members_only, color = Theme.colors.contentMuted, style = Theme.typography.caption)
        }
      }
    }
    Column(Modifier.weight(1f - LabelShare), content = content)
  }
}

/** A customer with one format bought sees it, the house format, and the rest for sale. */
private val PreviewFormats =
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
      VhsLook(tvGlass = false, shape = PictureShape.FourByThree, sound = TapeSound.Mono),
    )
}

@Preview
@Composable
private fun PictureControlsSheetPreview(
  @PreviewParameter(PictureLookProvider::class) look: VhsLook,
) {
  Theme(ground = Ground.Night) {
    Box(Modifier.fillMaxSize().background(Theme.colors.ground)) {
      PictureControlsSheet(
        visible = true,
        tvGlass = look.tvGlass,
        shape = look.shape,
        lockedShapes = PictureShape.entries.filterTo(mutableSetOf()) { it.crop != null && it != look.shape },
        format = look.format,
        formats = PreviewFormats,
        sound = look.sound,
        anchor = rememberPanelAnchor(),
        dispatcher = {},
      )
    }
  }
}
