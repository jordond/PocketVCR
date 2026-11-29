package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.MechanismStep
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.osd_eject
import com.pocketvcr.resources.osd_fast_forward
import com.pocketvcr.resources.osd_index
import com.pocketvcr.resources.osd_loading
import com.pocketvcr.resources.osd_pause
import com.pocketvcr.resources.osd_play
import com.pocketvcr.resources.osd_rate_forward
import com.pocketvcr.resources.osd_rate_reverse
import com.pocketvcr.resources.osd_rewind
import com.pocketvcr.resources.osd_stop
import com.pocketvcr.resources.osd_wind_forward
import com.pocketvcr.resources.osd_wind_reverse
import com.pocketvcr.ui.hardware.deck.TransportButton
import org.jetbrains.compose.resources.StringResource
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TrackingPlaces = 9
private const val TrackingMarker = '|'
private const val TrackingPlace = '.'

internal val Transport.osd: StringResource?
  get() =
    when (this) {
      Transport.Empty -> null
      Transport.Loading -> Res.string.osd_loading
      Transport.Stopped -> Res.string.osd_stop
      Transport.Playing -> Res.string.osd_play
      Transport.Paused -> Res.string.osd_pause
      Transport.Cue, Transport.FastForward -> Res.string.osd_fast_forward
      Transport.Review, Transport.Rewind -> Res.string.osd_rewind
      Transport.Ejecting -> Res.string.osd_eject
    }

internal val MechanismStep.readout: StringResource?
  get() = takeoverStage().readout

/**
 * A stopped deck has none, because it has no stop key.
 */
internal val Transport.activeButton: TransportButton?
  get() =
    when (this) {
      Transport.Playing, Transport.Paused -> TransportButton.PlayPause
      Transport.Cue, Transport.FastForward -> TransportButton.FastForward
      Transport.Review, Transport.Rewind -> TransportButton.Rewind
      Transport.Stopped, Transport.Empty, Transport.Loading, Transport.Ejecting -> null
    }

internal val Transport.windLabel: StringResource?
  get() =
    when (this) {
      Transport.FastForward -> Res.string.osd_wind_forward
      Transport.Rewind -> Res.string.osd_wind_reverse
      else -> null
    }

internal fun searchRateLabel(rate: Float): Pair<StringResource, Int> =
  (if (rate < 0f) Res.string.osd_rate_reverse else Res.string.osd_rate_forward) to abs(rate).roundToInt()

internal fun indexLabel(target: Int): Pair<StringResource, Int> = Res.string.osd_index to target + 1

internal fun indexWord(
  transport: Transport,
  indexing: Int?,
): Pair<StringResource, Int>? = indexing?.takeIf { transport.winding }?.let(::indexLabel)

internal val DeckButton.transportButton: TransportButton?
  get() =
    when (this) {
      DeckButton.Play, DeckButton.Pause -> TransportButton.PlayPause
      DeckButton.FastForward -> TransportButton.FastForward
      DeckButton.Rewind -> TransportButton.Rewind
      DeckButton.Stop, DeckButton.Eject, DeckButton.IndexForward, DeckButton.IndexBack -> null
    }

internal fun trackingGraph(tracking: Float): String {
  val marker = ((tracking.coerceIn(-1f, 1f) + 1f) / 2f * (TrackingPlaces - 1)).roundToInt()
  val scale = CharArray(TrackingPlaces) { if (it == marker) TrackingMarker else TrackingPlace }.concatToString()
  return "- $scale +"
}
