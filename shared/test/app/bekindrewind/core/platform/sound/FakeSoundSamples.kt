package app.bekindrewind.core.platform.sound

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

  override suspend fun clip(sound: DeckSound): PcmClip? = if (sound in missing) null else clipOf(sound)

  override suspend fun clip(
    loop: DeckLoop,
    segment: LoopSegment,
  ): PcmClip? {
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
