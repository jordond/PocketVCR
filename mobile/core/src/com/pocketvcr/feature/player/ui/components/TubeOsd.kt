package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.feature.player.ui.indexWord
import com.pocketvcr.feature.player.ui.osd
import com.pocketvcr.feature.player.ui.searchRateLabel
import com.pocketvcr.feature.player.ui.trackingGraph
import com.pocketvcr.feature.player.ui.windLabel
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.osd_auto_tracking
import com.pocketvcr.resources.osd_format_betamax
import com.pocketvcr.resources.osd_format_broadcast
import com.pocketvcr.resources.osd_format_cctv
import com.pocketvcr.resources.osd_format_hi8
import com.pocketvcr.resources.osd_no_signal
import com.pocketvcr.resources.osd_tracking
import com.pocketvcr.resources.osd_zoom
import com.pocketvcr.resources.osd_zoom_off
import com.pocketvcr.ui.copy.osd
import com.pocketvcr.ui.copy.toTimecode
import com.pocketvcr.ui.hardware.CounterStyle
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.television.OsdOverlay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val AutoTrackingFlashes = 3

/**
 * Lays the on-screen display over [TubePicture]. It is apart from the picture so the counter does not recompose it.
 */
@Composable
internal fun BoxScope.TubeOsd(
  tube: PlayerTube,
  osd: PlayerOsd,
) {
  val mode = tube.transport.osd
  val whole = osd.visible && mode != null
  val zoom = (if (osd.zoomOn) Res.string.osd_zoom else Res.string.osd_zoom_off).takeIf { osd.zoomShown }
  when {
    tube.failed -> {
      OsdOverlay(Modifier.matchParentSize(), topLeft = stringResource(Res.string.osd_no_signal))
    }
    // The key pressed last is the one the display answers, and with the display down ZOOM is written alone.
    zoom != null && !whole -> {
      OsdOverlay(Modifier.matchParentSize(), topLeft = stringResource(zoom))
    }
    osd.trackingShown && zoom == null && tube.showsPicture -> {
      OsdOverlay(
        modifier = Modifier.matchParentSize(),
        topLeft = stringResource(Res.string.osd_tracking),
        belowTopLeft = trackingGraph(osd.tracking),
      )
    }
    whole -> {
      val rate = osd.searchRate?.takeIf { tube.transport.searching }?.let(::searchRateLabel)
      val index = indexWord(tube.transport, osd.indexing)
      val word = index ?: rate
      val set = LocalHardwareSet.current
      OsdOverlay(
        modifier = Modifier.matchParentSize(),
        topLeft =
          when {
            zoom != null -> stringResource(zoom)
            word != null -> stringResource(word.first, word.second)
            else -> stringResource(mode)
          },
        belowTopLeft = secondLine(tube, osd.format.osd?.let { stringResource(it) }),
        topRight = stringResource(osd.tapeSpeed.osd),
        bottomLeft = if (set.deck.counter == CounterStyle.Timecode) timecode(osd) else osd.readout(),
        centre = tube.transport.windLabel?.let { stringResource(it) },
        battery = set.television.viewfinder,
        // A camera stamps the picture, so there is no date on the blue screen.
        stamp = osd.stamp.takeIf { set.television.viewfinder && tube.showsPicture },
      )
    }
    osd.speedShown -> {
      OsdOverlay(Modifier.matchParentSize(), topRight = stringResource(osd.tapeSpeed.osd))
    }
  }
}

@Composable
private fun secondLine(
  tube: PlayerTube,
  format: String?,
): String? {
  if (!tube.lockingIn || LocalHardwareSet.current.television.viewfinder) return format
  val progress = rememberSettleProgress(tube.settleStartedAt, tube.settleLength, active = true)
  val lit by remember(progress) { derivedStateOf { autoTrackingLit(progress()) } }
  return stringResource(Res.string.osd_auto_tracking).takeIf { lit }
}

/**
 * Gives whether the flashing word is lit [progress] of the way through the lock-in. It begins lit.
 */
internal fun autoTrackingLit(progress: Float): Boolean = (progress * AutoTrackingFlashes * 2).toInt() % 2 == 0

@Composable
private fun timecode(osd: PlayerOsd): String {
  val frame by remember(osd.frame) { derivedStateOf(osd.frame) }
  return osd.readout().toTimecode(frame)
}

// The house format writes none: the deck's own display is its text.
private val TapeFormat.osd: StringResource?
  get() =
    when (this) {
      TapeFormat.Vhs -> null
      TapeFormat.Betamax -> Res.string.osd_format_betamax
      TapeFormat.Hi8 -> Res.string.osd_format_hi8
      TapeFormat.Cctv -> Res.string.osd_format_cctv
      TapeFormat.Broadcast -> Res.string.osd_format_broadcast
    }
