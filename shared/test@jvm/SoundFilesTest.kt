package app.bekindrewind

import app.bekindrewind.core.domain.deck.DeckTimings
import app.bekindrewind.core.platform.sound.DeckLoop
import app.bekindrewind.core.platform.sound.DeckSound
import app.bekindrewind.core.platform.sound.LoopSegment
import app.bekindrewind.core.platform.sound.PcmClip
import app.bekindrewind.core.platform.sound.SoundFileNames
import app.bekindrewind.core.platform.sound.fileName
import app.bekindrewind.core.platform.sound.parseWav
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SharedModule = "shared"
private const val SampleRate = 44_100
private const val SoundFileCount = 14

class SoundFilesTest {
  @Test
  fun soundFiles_allFourteen_areSixteenBitMono44k() {
    assertEquals(SoundFileCount, SoundFileNames.size)
    SoundFileNames.forEach { name ->
      val clip = read(name)
      assertEquals(SampleRate, clip.sampleRate.hertz, name)
      assertTrue(clip.samples.isNotEmpty(), name)
    }
  }

  @Test
  fun soundFiles_everySoundAndLoopSegment_parses() {
    val names =
      DeckSound.entries.map { it.fileName } +
        DeckLoop.entries.flatMap { loop -> LoopSegment.entries.map { loop.fileName(it) } }

    assertEquals(SoundFileNames, names)
    names.forEach { assertTrue(read(it).samples.isNotEmpty(), it) }
  }

  @Test
  fun soundFiles_phaseClips_fitTheirDeckPhase() {
    val timings = DeckTimings()

    assertFits("cassette_insert", timings.loadSeat.inWholeMilliseconds)
    assertFits("loading_motor", timings.loadThread.inWholeMilliseconds)
    assertFits("drum_spin_up", timings.loadThread.inWholeMilliseconds)
    assertFits("eject", (timings.ejectUnthread + timings.ejectUnseat).inWholeMilliseconds)
  }

  @Test
  fun soundFiles_loopBodies_wrapWithoutAJump() {
    listOf("search_motor_body", "wind_whine_body").forEach { name ->
      val body = read(name).pcm

      assertTrue(step(body.last(), body.first()) <= largestStep(body), name)
    }
  }

  @Test
  fun soundFiles_loopSeams_haveNoJump() {
    listOf("search_motor", "wind_whine").forEach { prefix ->
      val start = read("${prefix}_start").pcm
      val body = read("${prefix}_body").pcm
      val end = read("${prefix}_end").pcm
      val limit = largestStep(body)

      assertTrue(step(start.last(), body.first()) <= limit, "$prefix start to body")
      assertTrue(step(body.last(), end.first()) <= limit, "$prefix body to end")
    }
  }

  private fun assertFits(
    name: String,
    limitMillis: Long,
  ) {
    val millis = millisOf(name)
    assertTrue(millis <= limitMillis, "$name is $millis ms, the phase is $limitMillis ms")
  }

  private fun step(
    from: Int,
    to: Int,
  ) = abs(to - from)

  private fun largestStep(samples: IntArray) = (1 until samples.size).maxOf { step(samples[it - 1], samples[it]) }

  private fun read(name: String): PcmClip = parseWav(File(soundsDirectory(), "$name.wav").readBytes())

  private fun millisOf(name: String): Double = read(name).let { it.samples.size * 1000.0 / it.sampleRate.hertz }

  private val PcmClip.pcm: IntArray get() = IntArray(samples.size) { samples[it].toInt() }

  private fun soundsDirectory(): File {
    val start = File(System.getProperty("user.dir").orEmpty()).absoluteFile
    val module =
      generateSequence(start) { it.parentFile }
        .flatMap { sequenceOf(it, File(it, SharedModule)) }
        .firstOrNull { it.name == SharedModule && File(it, "module.yaml").isFile }
    requireNotNull(module) { "no $SharedModule module above $start" }
    return File(module, "composeResources/files/sounds")
  }
}
