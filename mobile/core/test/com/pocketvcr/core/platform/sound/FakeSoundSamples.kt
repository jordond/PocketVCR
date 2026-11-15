package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.domain.settings.SoundSet

internal val FakeSampleRate = SampleRate(1_000)
internal val FakeLoopStart = ShortArray(100) { 1 }
internal val FakeLoopBody = ShortArray(200) { 2 }
internal val FakeLoopEnd = ShortArray(100) { 3 }

internal class FakeSoundSamples(
  var missing: Set<DeckSound> = emptySet(),
  var loopsMissing: Boolean = false,
) : SoundSamples {
  private val clips = DeckSound.entries.associateWith { PcmClip(shortArrayOf(it.ordinal.toShort()), FakeSampleRate) }

  fun clipOf(sound: DeckSound): PcmClip = clips.getValue(sound)

  /** The sets that were asked for, one entry per sample read. */
  val read = mutableListOf<SoundSet>()

  override suspend fun clip(
    sound: DeckSound,
    set: SoundSet,
  ): PcmClip? {
    read += set
    return if (sound in missing) null else clipOf(sound)
  }

  override suspend fun clip(
    loop: DeckLoop,
    segment: LoopSegment,
    set: SoundSet,
  ): PcmClip? {
    read += set
    if (loopsMissing) return null
    val samples =
      when (segment) {
        LoopSegment.Start -> FakeLoopStart
        LoopSegment.Body -> FakeLoopBody
        LoopSegment.End -> FakeLoopEnd
      }
    return PcmClip(samples, FakeSampleRate)
  }
}
