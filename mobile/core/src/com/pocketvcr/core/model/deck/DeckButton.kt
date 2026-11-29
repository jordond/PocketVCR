package com.pocketvcr.core.model.deck

internal enum class DeckButton {
  Play,
  Pause,
  Stop,
  FastForward,
  Rewind,
  Eject,

  // Winds to the next index mark and plays.
  IndexForward,

  // Winds to the start of this video, or to the previous one when near its start.
  IndexBack,
}
