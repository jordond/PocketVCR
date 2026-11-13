package app.bekindrewind.core.platform.sound

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private const val PcmCode = 1
private const val FloatCode = 3
private const val BitsPerByte = 8
private const val RiffOverhead = 4 + 8 + 8

private fun ByteArray.plus16(value: Int): ByteArray = this + byteArrayOf(value.toByte(), (value shr 8).toByte())

private fun ByteArray.plus32(value: Int): ByteArray = plus16(value).plus16(value shr 16)

private fun wav(
  code: Int = PcmCode,
  channels: Int = 1,
  bits: Int = 16,
  rate: Int = 22_050,
  data: ByteArray,
  before: ByteArray = ByteArray(0),
): ByteArray {
  val blockAlign = channels * bits / BitsPerByte
  val format =
    ByteArray(0)
      .plus16(code)
      .plus16(channels)
      .plus32(rate)
      .plus32(rate * blockAlign)
      .plus16(blockAlign)
      .plus16(bits)
  return "RIFF".encodeToByteArray().plus32(RiffOverhead + format.size + before.size + data.size) +
    "WAVE".encodeToByteArray() +
    "fmt ".encodeToByteArray().plus32(format.size) + format + before +
    "data".encodeToByteArray().plus32(data.size) + data
}

class WavTest {
  @Test
  fun parseWav_sixteenBitMono_returnsSamplesAndRate() {
    val data = ByteArray(0).plus16(1).plus16(-2).plus16(32_767)

    val clip = parseWav(wav(data = data))

    assertContentEquals(shortArrayOf(1, -2, 32_767), clip.samples)
    assertEquals(SampleRate(22_050), clip.sampleRate)
  }

  @Test
  fun parseWav_rateAboveSixteenBits_isReadWhole() {
    val clip = parseWav(wav(rate = 44_100, data = ByteArray(2)))

    assertEquals(SampleRate(44_100), clip.sampleRate)
  }

  @Test
  fun parseWav_stereoOrEightBit_isRejected() {
    val data = ByteArray(4)

    val stereo = assertFailsWith<WavException> { parseWav(wav(channels = 2, data = data)) }
    val eightBit = assertFailsWith<WavException> { parseWav(wav(bits = 8, data = data)) }

    assertEquals(WavRejection.NotMono, stereo.reason)
    assertEquals(WavRejection.NotSixteenBit, eightBit.reason)
  }

  @Test
  fun parseWav_floatEncoding_isRejected() {
    val error = assertFailsWith<WavException> { parseWav(wav(code = FloatCode, data = ByteArray(4))) }

    assertEquals(WavRejection.NotPcm, error.reason)
  }

  @Test
  fun parseWav_notRiff_isRejected() {
    val error = assertFailsWith<WavException> { parseWav("not a wav file at all".encodeToByteArray()) }

    assertEquals(WavRejection.NotWav, error.reason)
  }

  @Test
  fun parseWav_listChunkBeforeData_isSkipped() {
    val list = "LIST".encodeToByteArray().plus32(4) + "INFO".encodeToByteArray()

    val clip = parseWav(wav(before = list, data = ByteArray(0).plus16(7)))

    assertContentEquals(shortArrayOf(7), clip.samples)
  }

  @Test
  fun parseWav_oddSizedChunk_isPadded() {
    val odd = "junk".encodeToByteArray().plus32(3) + byteArrayOf(1, 2, 3, 0)

    val clip = parseWav(wav(before = odd, data = ByteArray(0).plus16(9)))

    assertContentEquals(shortArrayOf(9), clip.samples)
  }

  @Test
  fun parseWav_truncatedData_readsWhatIsThere() {
    val whole = wav(data = ByteArray(0).plus16(1).plus16(2).plus16(3))

    val clip = parseWav(whole.copyOf(whole.size - 2))

    assertContentEquals(shortArrayOf(1, 2), clip.samples)
  }

  @Test
  fun parseWav_zeroRate_isRejected() {
    val error = assertFailsWith<WavException> { parseWav(wav(rate = 0, data = ByteArray(2))) }

    assertEquals(WavRejection.NoSampleRate, error.reason)
  }

  @Test
  fun scaled_byAGain_multipliesEverySample() {
    val clip = PcmClip(shortArrayOf(1000, -1000, 0), SampleRate(22_050))

    val scaled = clip.scaled(0.5f)

    assertContentEquals(shortArrayOf(500, -500, 0), scaled.samples)
    assertEquals(SampleRate(22_050), scaled.sampleRate)
  }

  @Test
  fun scaled_byAGainAboveOne_clipsAtSixteenBits() {
    val clip = PcmClip(shortArrayOf(30_000, -30_000), SampleRate(22_050))

    val scaled = clip.scaled(2f)

    assertContentEquals(shortArrayOf(Short.MAX_VALUE, Short.MIN_VALUE), scaled.samples)
  }
}
