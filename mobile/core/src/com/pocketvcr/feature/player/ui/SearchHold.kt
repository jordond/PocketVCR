package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.ui.hardware.deck.TransportButton

internal class SearchHold(
  val beganSearch: Boolean,
)

internal val TransportButton.search: Transport?
  get() =
    when (this) {
      TransportButton.FastForward -> Transport.Cue
      TransportButton.Rewind -> Transport.Review
      TransportButton.PlayPause -> null
    }
