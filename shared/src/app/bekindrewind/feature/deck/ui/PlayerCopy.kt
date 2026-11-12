package app.bekindrewind.feature.deck.ui

import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.osd_eject
import app.bekindrewind.resources.osd_fast_forward
import app.bekindrewind.resources.osd_pause
import app.bekindrewind.resources.osd_play
import app.bekindrewind.resources.osd_rewind
import app.bekindrewind.resources.osd_speed_ep
import app.bekindrewind.resources.osd_speed_lp
import app.bekindrewind.resources.osd_speed_sp
import app.bekindrewind.resources.osd_stop
import app.bekindrewind.ui.components.TransportButton
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Duration

private const val CounterFieldWidth = 2

internal val Transport.osd: StringResource?
  get() =
    when (this) {
      Transport.Empty, Transport.Loading -> null
      Transport.Stopped -> Res.string.osd_stop
      Transport.Playing -> Res.string.osd_play
      Transport.Paused -> Res.string.osd_pause
      Transport.Cue, Transport.FastForward -> Res.string.osd_fast_forward
      Transport.Review, Transport.Rewind -> Res.string.osd_rewind
      Transport.Ejecting -> Res.string.osd_eject
    }

internal val TapeSpeed.osd: StringResource
  get() =
    when (this) {
      TapeSpeed.SP -> Res.string.osd_speed_sp
      TapeSpeed.LP -> Res.string.osd_speed_lp
      TapeSpeed.EP -> Res.string.osd_speed_ep
    }

/** The button that stays down while the deck is in this mode. Stop does not latch. */
internal val Transport.activeButton: TransportButton?
  get() =
    when (this) {
      Transport.Playing -> TransportButton.Play
      Transport.Paused -> TransportButton.Pause
      Transport.Cue, Transport.FastForward -> TransportButton.FastForward
      Transport.Review, Transport.Rewind -> TransportButton.Rewind
      Transport.Empty, Transport.Loading, Transport.Stopped, Transport.Ejecting -> null
    }

internal val DeckButton.transportButton: TransportButton?
  get() =
    when (this) {
      DeckButton.Play -> TransportButton.Play
      DeckButton.Pause -> TransportButton.Pause
      DeckButton.Stop -> TransportButton.Stop
      DeckButton.FastForward -> TransportButton.FastForward
      DeckButton.Rewind -> TransportButton.Rewind
      DeckButton.Eject -> null
    }

/** The tape counter as a VCR shows it, for example 0:01:24. It is the same in every language. */
internal fun Duration.toCounter(): String =
  toComponents { hours, minutes, seconds, _ ->
    val mm = minutes.toString().padStart(CounterFieldWidth, '0')
    val ss = seconds.toString().padStart(CounterFieldWidth, '0')
    "$hours:$mm:$ss"
  }
