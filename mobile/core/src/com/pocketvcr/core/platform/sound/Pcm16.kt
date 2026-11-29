package com.pocketvcr.core.platform.sound

/**
 * Two bytes a sample, low byte first, as the WAV files and the audio output hold it.
 */
internal object Pcm16 {
  const val BytesPerSample = 2
  const val ByteBits = 8
  const val ByteMask = 0xFF
}
