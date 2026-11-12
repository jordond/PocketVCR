package app.bekindrewind.core.platform.sound

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

internal interface AudioOutput {
  /** Loads [clip] and warms the voice so that its first [OneShotVoice.start] is not slow. */
  suspend fun createVoice(clip: PcmClip): OneShotVoice

  /** Plays [chunks] until the flow completes, then returns. Cancelling the caller stops the sound. */
  suspend fun playStream(
    sampleRate: SampleRate,
    chunks: Flow<ShortArray>,
  )
}

internal interface OneShotVoice {
  /** Plays the clip from its beginning, restarting it if it is already sounding. */
  suspend fun start()

  /** Ends the sound, and also a [start] that has not reached the engine yet. */
  fun stop()

  fun release()
}

internal inline fun <T> attempt(block: () -> T): T? =
  try {
    block()
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (_: Throwable) {
    null
  }
