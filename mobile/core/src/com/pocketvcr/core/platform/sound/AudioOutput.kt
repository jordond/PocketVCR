package com.pocketvcr.core.platform.sound

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

internal interface AudioOutput {
  /**
   * Warms the voice so its first [OneShotVoice.start] is not slow.
   */
  suspend fun createVoice(clip: PcmClip): OneShotVoice

  /**
   * Returns when the flow completes. Cancelling the caller stops the sound.
   */
  suspend fun playStream(
    sampleRate: SampleRate,
    chunks: Flow<ShortArray>,
  )
}

internal interface OneShotVoice {
  /**
   * Restarts it if it is already sounding.
   */
  suspend fun start()

  /**
   * Also ends a [start] that has not reached the engine yet.
   */
  fun stop()

  fun release()
}

internal val SoundLog = Logger.withTag("Sound")

/**
 * Logs a warning that [operation] failed and gives null if [block] throws.
 */
internal inline fun <T> attempt(
  operation: String,
  block: () -> T,
): T? =
  try {
    block()
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (failure: Throwable) {
    SoundLog.w(failure) { "Could not $operation" }
    null
  }
