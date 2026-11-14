package com.pocketvcr.feature.deck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeSound
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.feature.deck.ui.label
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.picture_reset
import com.pocketvcr.resources.picture_shape
import com.pocketvcr.resources.picture_sound
import com.pocketvcr.resources.picture_title
import com.pocketvcr.resources.picture_tv_glass
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.SegmentedControl
import com.pocketvcr.ui.kit.Sheet
import com.pocketvcr.ui.kit.Switch
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The picture controls that are not on the television itself (screens.md section 7, D138). It
 * covers less than the lower half of the player and does not dim it, so each change shows on the
 * television above it as it is made.
 */
@Composable
internal fun PictureControlsSheet(
  visible: Boolean,
  tvGlass: Boolean,
  shape: PictureShape,
  sound: TapeSound,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  Sheet(
    visible = visible,
    onDismiss = dispatcher.rememberRelay(PlayerAction.PictureControls(false)),
    modifier = modifier,
    scrim = false,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      Text(Res.string.picture_title, style = Theme.typography.title)
      Control(Res.string.picture_shape) {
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

/** The label takes this share of a row and its control the rest, so the sheet stays short. */
private const val LabelShare = 0.3f

@Composable
private fun Control(
  label: StringResource,
  content: @Composable ColumnScope.() -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, modifier = Modifier.weight(LabelShare), style = Theme.typography.label)
    Column(Modifier.weight(1f - LabelShare), content = content)
  }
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
        sound = look.sound,
        dispatcher = {},
      )
    }
  }
}
