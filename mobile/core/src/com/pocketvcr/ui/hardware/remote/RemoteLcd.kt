package com.pocketvcr.ui.hardware.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.remote_lcd_date
import com.pocketvcr.resources.remote_lcd_display
import com.pocketvcr.resources.remote_lcd_index
import com.pocketvcr.resources.remote_lcd_index_none
import com.pocketvcr.resources.remote_lcd_off
import com.pocketvcr.resources.remote_lcd_on
import com.pocketvcr.resources.remote_lcd_speed
import com.pocketvcr.resources.remote_lcd_tracking
import com.pocketvcr.resources.remote_lcd_wear
import com.pocketvcr.resources.remote_lcd_zoom
import com.pocketvcr.resources.remote_lcd_zoom_none
import com.pocketvcr.resources.remote_wear_value
import com.pocketvcr.ui.copy.osd
import com.pocketvcr.ui.hardware.LocalHardwareSet
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val Percent = 100

@Composable
internal fun RemoteLcd(
  touched: RemoteControl,
  controls: RemoteControls,
) {
  val skin = LocalHardwareSet.current.remote
  val name =
    when (touched) {
      RemoteControl.Tracking -> Res.string.remote_lcd_tracking
      RemoteControl.Wear -> Res.string.remote_lcd_wear
      RemoteControl.Speed -> Res.string.remote_lcd_speed
      RemoteControl.Index -> Res.string.remote_lcd_index
      RemoteControl.Stamp -> Res.string.remote_lcd_date
      RemoteControl.Display -> Res.string.remote_lcd_display
      RemoteControl.Zoom -> Res.string.remote_lcd_zoom
    }
  val value =
    when (touched) {
      RemoteControl.Tracking -> {
        val offset = RemoteSteps.trackingPosition(controls.tracking) - RemoteSteps.TrackingPositions / 2
        if (offset > 0) "+$offset" else "$offset"
      }
      RemoteControl.Wear -> {
        stringResource(Res.string.remote_wear_value, (controls.wear * Percent).roundToInt())
      }
      RemoteControl.Speed -> {
        stringResource(controls.tapeSpeed.osd)
      }
      RemoteControl.Index -> {
        controls.indexReading?.toString() ?: stringResource(Res.string.remote_lcd_index_none)
      }
      RemoteControl.Stamp -> {
        stringResource(if (controls.dateStamp) Res.string.remote_lcd_on else Res.string.remote_lcd_off)
      }
      RemoteControl.Display -> {
        stringResource(if (controls.displayAlways) Res.string.remote_lcd_on else Res.string.remote_lcd_off)
      }
      RemoteControl.Zoom -> {
        stringResource(
          when {
            !controls.zoomLive -> Res.string.remote_lcd_zoom_none
            controls.zoom -> Res.string.remote_lcd_on
            else -> Res.string.remote_lcd_off
          },
        )
      }
    }
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(Theme.sizes.remoteLcd)
        .background(skin.displayGround, Theme.shapes.xs)
        .padding(horizontal = Theme.spacing.sm)
        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(name, color = skin.displayGlow, style = Theme.typography.readout, maxLines = 1)
    Text(value, color = skin.displayGlow, style = Theme.typography.readout, maxLines = 1)
  }
}
