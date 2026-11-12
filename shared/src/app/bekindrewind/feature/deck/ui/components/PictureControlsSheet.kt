package app.bekindrewind.feature.deck.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.feature.deck.ui.PlayerAction
import app.bekindrewind.feature.deck.ui.label
import app.bekindrewind.feature.deck.ui.osd
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.picture_reset
import app.bekindrewind.resources.picture_shape
import app.bekindrewind.resources.picture_tape_speed
import app.bekindrewind.resources.picture_title
import app.bekindrewind.resources.picture_tracking
import app.bekindrewind.resources.picture_tv_glass
import app.bekindrewind.resources.picture_wear
import app.bekindrewind.resources.picture_wear_fresh
import app.bekindrewind.resources.picture_wear_worn
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.SegmentedControl
import app.bekindrewind.ui.kit.Sheet
import app.bekindrewind.ui.kit.Slider
import app.bekindrewind.ui.kit.Switch
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * How the tape looks (screens.md section 7). It covers the lower part of the player, so each
 * change shows on the television above it as it is made.
 */
@Composable
internal fun PictureControlsSheet(
  visible: Boolean,
  wear: Float,
  tapeSpeed: TapeSpeed,
  tvGlass: Boolean,
  tracking: Float,
  shape: PictureShape,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  Sheet(
    visible = visible,
    onDismiss = dispatcher.rememberRelay(PlayerAction.PictureControls(false)),
    modifier = modifier,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
      Text(Res.string.picture_title, style = Theme.typography.title)
      Control(Res.string.picture_tracking) {
        Slider(
          value = tracking,
          onValueChange = { dispatcher(PlayerAction.SetTracking(it)) },
          modifier = Modifier.fillMaxWidth(),
          valueRange = TrackingRange,
          contentDescription = stringResource(Res.string.picture_tracking),
        )
      }
      Control(Res.string.picture_tape_speed) {
        SegmentedControl(
          value = tapeSpeed,
          onValueChange = { dispatcher(PlayerAction.SetTapeSpeed(it)) },
          options = TapeSpeed.entries,
          modifier = Modifier.fillMaxWidth(),
          label = { stringResource(it.osd) },
        )
      }
      Control(Res.string.picture_wear) {
        Slider(
          value = wear,
          onValueChange = { dispatcher(PlayerAction.SetWear(it)) },
          modifier = Modifier.fillMaxWidth(),
          contentDescription = stringResource(Res.string.picture_wear),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(Res.string.picture_wear_fresh, style = Theme.typography.caption)
          Text(Res.string.picture_wear_worn, style = Theme.typography.caption)
        }
      }
      Control(Res.string.picture_shape) {
        SegmentedControl(
          value = shape,
          onValueChange = { dispatcher(PlayerAction.SetShape(it)) },
          options = PictureShape.entries,
          modifier = Modifier.fillMaxWidth(),
          label = { stringResource(it.label) },
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(Res.string.picture_tv_glass, style = Theme.typography.label)
        Switch(
          checked = tvGlass,
          onCheckedChange = { dispatcher(PlayerAction.SetTvGlass(it)) },
          contentDescription = stringResource(Res.string.picture_tv_glass),
        )
      }
      Button(
        text = Res.string.picture_reset,
        onClick = dispatcher.rememberRelay(PlayerAction.ResetLook),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
      )
    }
  }
}

private val TrackingRange = -1f..1f

@Composable
private fun Control(
  label: StringResource,
  content: @Composable () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    Text(label, style = Theme.typography.label)
    content()
  }
}
