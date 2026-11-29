package com.pocketvcr.ui.hardware.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.LocalHardwareSet

private const val TallMeter = 1.5f

@Composable
internal fun TrackingMeter(position: Int) {
  Row(
    modifier = Modifier.fillMaxWidth().height(meterHeight()),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(RemoteSteps.TrackingPositions) { index ->
      val centre = index == RemoteSteps.TrackingPositions / 2
      Segment(lit = index == position, tall = centre)
    }
  }
}

/**
 * Draws ten segments for eleven positions: none lit at the lowest and all at the highest.
 */
@Composable
internal fun WearMeter(position: Int) {
  Row(
    modifier = Modifier.fillMaxWidth().height(meterHeight()),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(RemoteSteps.WearPositions - 1) { index ->
      Segment(lit = index < position, tall = false)
    }
  }
}

@Composable
private fun meterHeight(): Dp {
  val mark = Theme.sizes.remoteMeterMark
  return if (LocalHardwareSet.current.remote.tallMeter) mark * TallMeter else mark
}

@Composable
private fun Segment(
  lit: Boolean,
  tall: Boolean,
) {
  val skin = LocalHardwareSet.current.remote
  val height =
    when {
      skin.tallMeter && tall -> Theme.sizes.remoteMeterMark * TallMeter
      skin.tallMeter -> Theme.sizes.remoteMeterMark
      tall -> Theme.sizes.remoteMeterMark
      else -> Theme.spacing.xs
    }
  Spacer(
    Modifier
      .size(width = Theme.sizes.remoteMeterSegment, height = height)
      .background(
        color = if (lit) skin.meterOn else skin.meterOff,
        shape = if (skin.tallMeter) Theme.shapes.xs else Theme.shapes.pill,
      ).then(
        if (skin.tallMeter) Modifier.border(Theme.borders.thin / 2, skin.outline, Theme.shapes.xs) else Modifier,
      ),
  )
}
