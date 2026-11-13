package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.MechanismStep
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeSound
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_readout_tape_in
import com.pocketvcr.resources.osd_eject
import com.pocketvcr.resources.osd_fast_forward
import com.pocketvcr.resources.osd_loading
import com.pocketvcr.resources.osd_pause
import com.pocketvcr.resources.osd_play
import com.pocketvcr.resources.osd_rate_forward
import com.pocketvcr.resources.osd_rate_reverse
import com.pocketvcr.resources.osd_rewind
import com.pocketvcr.resources.osd_stop
import com.pocketvcr.resources.osd_wind_forward
import com.pocketvcr.resources.osd_wind_reverse
import com.pocketvcr.resources.picture_shape_4_3
import com.pocketvcr.resources.picture_shape_original
import com.pocketvcr.resources.picture_sound_mono
import com.pocketvcr.resources.picture_sound_stereo
import com.pocketvcr.ui.components.TransportButton
import org.jetbrains.compose.resources.StringResource
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration

private const val CounterFieldWidth = 2
private const val TrackingPlaces = 11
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

/** What the deck's own display says in place of the counter while the mechanism works. */
internal val MechanismStep.readout: StringResource?
  get() = takeoverStage().readout

internal val PictureShape.label: StringResource
  get() =
    when (this) {
      PictureShape.Original -> Res.string.picture_shape_original
      PictureShape.FourByThree -> Res.string.picture_shape_4_3
    }

internal val TapeSound.label: StringResource
  get() =
    when (this) {
      TapeSound.Stereo -> Res.string.picture_sound_stereo
      TapeSound.Mono -> Res.string.picture_sound_mono
    }

/** The key that stays down while the deck is in this mode. A stopped deck has none, because it has no stop key. */
internal val Transport.activeButton: TransportButton?
  get() =
    when (this) {
      Transport.Playing, Transport.Paused -> TransportButton.PlayPause
      Transport.Cue, Transport.FastForward -> TransportButton.FastForward
      Transport.Review, Transport.Rewind -> TransportButton.Rewind
      Transport.Stopped, Transport.Empty, Transport.Loading, Transport.Ejecting -> null
    }

/** The reels blur whenever the tape runs fast, in picture search as well as in full-speed winding. */
internal val Transport.blursReels: Boolean
  get() = winding || searching

/** What the blue screen says while the tape winds with no picture. */
internal val Transport.windLabel: StringResource?
  get() =
    when (this) {
      Transport.FastForward -> Res.string.osd_wind_forward
      Transport.Rewind -> Res.string.osd_wind_reverse
      else -> null
    }

/** The picture search speed as the display writes it, for example `▶▶ x3`. */
internal fun searchRateLabel(rate: Float): Pair<StringResource, Int> =
  (if (rate < 0f) Res.string.osd_rate_reverse else Res.string.osd_rate_forward) to abs(rate).roundToInt()

internal val DeckButton.transportButton: TransportButton?
  get() =
    when (this) {
      DeckButton.Play, DeckButton.Pause -> TransportButton.PlayPause
      DeckButton.FastForward -> TransportButton.FastForward
      DeckButton.Rewind -> TransportButton.Rewind
      DeckButton.Stop, DeckButton.Eject -> null
    }

/**
 * The tracking bar graph of the on-screen display, for example `- ....|.... +` when centred. The
 * marker moves across the eleven places as [tracking] goes from -1 to 1.
 */
internal fun trackingGraph(tracking: Float): String {
  val marker = ((tracking.coerceIn(-1f, 1f) + 1f) / 2f * (TrackingPlaces - 1)).roundToInt()
  val scale = CharArray(TrackingPlaces) { if (it == marker) TrackingMarker else TrackingPlace }.concatToString()
  return "- $scale +"
}

/** The tape counter as a VCR shows it, for example 0:01:24. It is the same in every language. */
internal fun Duration.toCounter(): String =
  toComponents { hours, minutes, seconds, _ ->
    val mm = minutes.toString().padStart(CounterFieldWidth, '0')
    val ss = seconds.toString().padStart(CounterFieldWidth, '0')
    "$hours:$mm:$ss"
  }
