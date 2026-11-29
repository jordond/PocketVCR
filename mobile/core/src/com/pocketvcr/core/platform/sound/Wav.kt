package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.platform.sound.Pcm16.ByteBits
import com.pocketvcr.core.platform.sound.Pcm16.ByteMask
import com.pocketvcr.core.platform.sound.Pcm16.BytesPerSample
import kotlin.jvm.JvmInline
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@JvmInline
internal value class SampleRate(
  val hertz: Int,
) {
  fun durationOf(sampleCount: Int): Duration = sampleCount.toDouble().div(hertz).seconds
}

internal class PcmClip(
  val samples: ShortArray,
  val sampleRate: SampleRate,
)

/**
 * Clipped to 16 bits.
 */
internal fun PcmClip.scaled(gain: Float): PcmClip =
  PcmClip(
    ShortArray(samples.size) {
      (samples[it] * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    },
    sampleRate,
  )

internal enum class WavRejection {
  NotWav,
  MissingFormat,
  MissingData,
  NotPcm,
  NotMono,
  NotSixteenBit,
  NoSampleRate,
}

internal class WavException(
  val reason: WavRejection,
) : Exception("Unsupported WAV: $reason")

private const val RiffTag = "RIFF"
private const val WaveTag = "WAVE"
private const val FormatTag = "fmt "
private const val DataTag = "data"
private const val TagLength = 4
private const val RiffHeaderLength = 12
private const val ChunkHeaderLength = 8
private const val FormatChunkMinLength = 16
private const val ChannelsOffset = 2
private const val SampleRateOffset = 4
private const val BitsOffset = 14
private const val PcmFormatCode = 1
private const val MonoChannelCount = 1
private const val SixteenBits = 16
private const val UnsignedIntMask = 0xFFFFFFFFL

/**
 * Throws [WavException] for anything but 16-bit PCM mono.
 */
internal fun parseWav(bytes: ByteArray): PcmClip {
  if (bytes.size < RiffHeaderLength || bytes.tag(0) != RiffTag || bytes.tag(ChunkHeaderLength) != WaveTag) {
    throw WavException(WavRejection.NotWav)
  }
  var format: WavFormat? = null
  var offset = RiffHeaderLength
  while (offset + ChunkHeaderLength <= bytes.size) {
    val tag = bytes.tag(offset)
    val body = offset + ChunkHeaderLength
    val declared = bytes.int32(offset + TagLength).toLong() and UnsignedIntMask
    val length = minOf(declared, (bytes.size - body).toLong()).toInt()
    when (tag) {
      FormatTag -> {
        if (length < FormatChunkMinLength) throw WavException(WavRejection.MissingFormat)
        format =
          WavFormat(
            code = bytes.int16(body),
            channels = bytes.int16(body + ChannelsOffset),
            rate = bytes.int32(body + SampleRateOffset),
            bits = bytes.int16(body + BitsOffset),
          )
      }
      DataTag -> {
        val found = format ?: throw WavException(WavRejection.MissingFormat)
        return found.toClip(bytes, body, length)
      }
    }
    offset = body + length + (length and 1)
  }
  throw WavException(if (format == null) WavRejection.MissingFormat else WavRejection.MissingData)
}

private class WavFormat(
  val code: Int,
  val channels: Int,
  val rate: Int,
  val bits: Int,
) {
  fun toClip(
    bytes: ByteArray,
    start: Int,
    length: Int,
  ): PcmClip {
    if (code != PcmFormatCode) throw WavException(WavRejection.NotPcm)
    if (channels != MonoChannelCount) throw WavException(WavRejection.NotMono)
    if (bits != SixteenBits) throw WavException(WavRejection.NotSixteenBit)
    if (rate <= 0) throw WavException(WavRejection.NoSampleRate)
    val samples = ShortArray(length / BytesPerSample) { bytes.int16(start + it * BytesPerSample).toShort() }
    return PcmClip(samples, SampleRate(rate))
  }
}

private fun ByteArray.tag(at: Int): String = decodeToString(at, at + TagLength)

private fun ByteArray.int16(at: Int): Int =
  (this[at].toInt() and ByteMask) or ((this[at + 1].toInt() and ByteMask) shl ByteBits)

private fun ByteArray.int32(at: Int): Int = int16(at) or (int16(at + 2) shl (ByteBits * 2))
