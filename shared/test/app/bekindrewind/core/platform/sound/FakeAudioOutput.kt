package app.bekindrewind.core.platform.sound

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

internal class FakeAudioError : Error("The audio library failed")

internal class FakeVoice(
  val clip: PcmClip,
) : OneShotVoice {
  var starts = 0
  var stops = 0

  override suspend fun start() {
    starts++
  }

  override fun stop() {
    stops++
  }

  override fun release() = Unit
}

internal class FakeStream {
  val chunks = mutableListOf<ShortArray>()
  var completed = false
  var cancelled = false
}

internal class FakeAudioOutput : AudioOutput {
  val voices = mutableListOf<FakeVoice>()
  val streams = mutableListOf<FakeStream>()
  val failingClips = mutableSetOf<PcmClip>()
  val streamFailures = ArrayDeque<Throwable>()

  override suspend fun createVoice(clip: PcmClip): OneShotVoice {
    if (clip in failingClips) throw FakeAudioError()
    return FakeVoice(clip).also { voices += it }
  }

  override suspend fun playStream(
    sampleRate: SampleRate,
    chunks: Flow<ShortArray>,
  ) {
    val stream = FakeStream().also { streams += it }
    streamFailures.removeFirstOrNull()?.let { throw it }
    try {
      chunks.collect { stream.chunks += it }
      stream.completed = true
    } catch (cancelled: CancellationException) {
      stream.cancelled = true
      throw cancelled
    }
  }
}
