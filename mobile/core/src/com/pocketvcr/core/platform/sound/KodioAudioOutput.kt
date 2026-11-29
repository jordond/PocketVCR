package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.platform.sound.Pcm16.ByteBits
import com.pocketvcr.core.platform.sound.Pcm16.ByteMask
import com.pocketvcr.core.platform.sound.Pcm16.BytesPerSample
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import space.kodio.core.AudioFlow
import space.kodio.core.AudioFormat
import space.kodio.core.AudioRecording
import space.kodio.core.Channels
import space.kodio.core.Endianness
import space.kodio.core.IntBitDepth
import space.kodio.core.Kodio
import space.kodio.core.Player
import space.kodio.core.SampleEncoding
import space.kodio.core.SampleLayout
import kotlin.time.Duration.Companion.seconds

private const val WarmUpPartsPerSecond = 100
private val WarmUpTimeout = 2.seconds

internal class KodioAudioOutput : AudioOutput {
  init {
    initAudioPlatform()
  }

  override suspend fun createVoice(clip: PcmClip): OneShotVoice {
    val player = Kodio.player()
    var prepared = false
    try {
      val real = recording(clip.samples, clip.sampleRate)
      // The iOS engine takes 20 to 260 ms to start the first time, so the player plays silence once before it is used.
      val silence = recording(ShortArray(clip.sampleRate.hertz / WarmUpPartsPerSecond), clip.sampleRate)
      player.load(silence)
      player.start()
      withTimeoutOrNull(WarmUpTimeout) { player.awaitComplete() }
      player.load(real)
      val voice = KodioVoice(player)
      prepared = true
      return voice
    } finally {
      if (!prepared) attempt("release a voice that failed to prepare") { player.release() }
    }
  }

  override suspend fun playStream(
    sampleRate: SampleRate,
    chunks: Flow<ShortArray>,
  ) {
    val player = Kodio.player()
    try {
      player.loadAudioFlow(AudioFlow(format(sampleRate), chunks.map { it.toPcmBytes() }))
      player.start()
      player.awaitComplete()
    } finally {
      attempt("release the loop player") { player.release() }
    }
  }

  private fun recording(
    samples: ShortArray,
    sampleRate: SampleRate,
  ): AudioRecording = AudioRecording.fromBytes(format(sampleRate), samples.toPcmBytes())

  private fun format(sampleRate: SampleRate): AudioFormat =
    AudioFormat(
      sampleRate = sampleRate.hertz,
      channels = Channels.Mono,
      encoding = SampleEncoding.PcmInt(IntBitDepth.Sixteen, Endianness.Little, SampleLayout.Interleaved, signed = true),
    )

  private fun ShortArray.toPcmBytes(): ByteArray {
    val bytes = ByteArray(size * BytesPerSample)
    for (index in indices) {
      val sample = this[index].toInt()
      bytes[index * BytesPerSample] = (sample and ByteMask).toByte()
      bytes[index * BytesPerSample + 1] = ((sample shr ByteBits) and ByteMask).toByte()
    }
    return bytes
  }
}

private class KodioVoice(
  private val player: Player,
) : OneShotVoice {
  private val lock = Mutex()
  private val stops = MutableStateFlow(0)

  // stop() cannot wait for the lock, so it counts itself and a start that it overtook undoes its own work.
  override suspend fun start() {
    lock.withLock {
      val seen = stops.value
      player.stop()
      if (stops.value != seen) return
      player.start()
      if (stops.value != seen) player.stop()
    }
  }

  override fun stop() {
    stops.update { it + 1 }
    attempt("stop a voice") { player.stop() }
  }

  override fun release() {
    attempt("release a voice") { player.release() }
  }
}
