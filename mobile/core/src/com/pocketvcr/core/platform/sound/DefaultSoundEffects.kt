package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.settings.SoundSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

@SingleIn(AppScope::class)
@Inject
internal class DefaultSoundEffects(
  private val output: AudioOutput,
  private val samples: SoundSamples,
  private val scope: CoroutineScope,
  timeSource: TimeSource.WithComparableMarks,
) : SoundEffects {
  override val available = true

  private class LoopClips(
    val sampleRate: SampleRate,
    val start: ShortArray,
    val body: ShortArray,
    val end: ShortArray,
  )

  private class Prepared(
    val set: SoundSet,
    val voices: Map<DeckSound, OneShotVoice>,
    val loops: Map<DeckLoop, LoopClips>,
  )

  private class RunningLoop(
    val sequencer: LoopSequencer,
    val job: Job,
  )

  private val pacer = LoopPacer(timeSource)
  private val prepareLock = Mutex()
  private val prepared = MutableStateFlow<Prepared?>(null)
  private val running = MutableStateFlow<Map<DeckLoop, RunningLoop>>(emptyMap())
  private val silences = MutableStateFlow(0)
  private val wanted = MutableStateFlow(SoundSet.Rental)
  private val auditioned = MutableStateFlow<OneShotVoice?>(null)

  override suspend fun prepare() {
    scope.launch { load() }.join()
  }

  override suspend fun use(set: SoundSet) {
    wanted.value = set
    if (prepared.value == null) return
    scope.launch { load() }.join()
  }

  /** Loads the set that is wanted, unless it is the one loaded. The sounds of the one it replaces are let go. */
  private suspend fun load() {
    prepareLock.withLock {
      val set = wanted.value
      val before = prepared.value
      if (before?.set == set) return
      val voices = DeckSound.entries.mapNotNull { sound -> createVoice(sound, set)?.let { sound to it } }.toMap()
      val loops = DeckLoop.entries.mapNotNull { loop -> clips(loop, set)?.let { loop to it } }.toMap()
      if (voices.isEmpty() && loops.isEmpty()) {
        SoundLog.w { "Prepared no sounds: no sample of ${set.name} could be loaded" }
        return
      }
      if (before != null) silence()
      prepared.value = Prepared(set, voices, loops)
      before?.voices?.values?.forEach { attempt("release a voice") { it.release() } }
    }
  }

  override fun audition(
    set: SoundSet,
    sample: SoundSample,
  ) {
    scope.launch {
      val clip =
        attempt("load the ${sample.name} sample of ${set.name}") { joined(parts(sample, set)) } ?: return@launch
      val voice = attempt("create a voice to hear ${sample.name}") { output.createVoice(clip) } ?: return@launch
      replaceAudition(voice)
      attempt("play a sample") { voice.start() }
    }
  }

  override suspend fun hear(
    set: SoundSet,
    samples: List<SoundSample>,
  ) {
    // The work runs in the sound scope, as every other sound does, and is cancelled with the caller.
    val job =
      scope.launch {
        val clip =
          attempt("load ${samples.joinToString { it.name }} of ${set.name}") {
            joined(samples.flatMap { parts(it, set) })
          } ?: return@launch
        val voice = attempt("create a voice to hear ${set.name}") { output.createVoice(clip) } ?: return@launch
        replaceAudition(voice)
        try {
          attempt("play a sample") { voice.start() }
          delay(clip.sampleRate.durationOf(clip.samples.size))
        } finally {
          if (auditioned.compareAndSet(voice, null)) {
            attempt("stop a voice") { voice.stop() }
            attempt("release a voice") { voice.release() }
          }
        }
      }
    try {
      job.join()
    } finally {
      job.cancel()
    }
  }

  /** Makes [voice] the one being heard, ending and letting go of the one before it. */
  private fun replaceAudition(voice: OneShotVoice) {
    auditioned.getAndUpdate { voice }?.let { previous ->
      attempt("stop a voice") { previous.stop() }
      attempt("release a voice") { previous.release() }
    }
  }

  /** The sounds a deck plays for [sample]. A loop is its start, its body a few times and its end. */
  private suspend fun parts(
    sample: SoundSample,
    set: SoundSet,
  ): List<PcmClip?> =
    when (sample) {
      SoundSample.TapeIn -> listOf(samples.clip(DeckSound.CassetteInsert, set))
      SoundSample.Play -> listOf(samples.clip(DeckSound.LoadingMotor, set), samples.clip(DeckSound.PlayEngage, set))
      SoundSample.Pause -> listOf(samples.clip(DeckSound.PauseClick, set))
      SoundSample.Stop -> listOf(samples.clip(DeckSound.StopClunk, set))
      SoundSample.Eject -> listOf(samples.clip(DeckSound.Eject, set))
      SoundSample.Search -> loopParts(DeckLoop.SearchMotor, set)
      SoundSample.Wind -> loopParts(DeckLoop.WindWhine, set)
    }

  /** [parts] end to end, leaving out any that is missing or at another rate than the first. */
  private fun joined(parts: List<PcmClip?>): PcmClip? {
    val present = parts.filterNotNull()
    val rate = present.firstOrNull()?.sampleRate ?: return null
    val matching = present.filter { it.sampleRate == rate }
    val joined = ShortArray(matching.sumOf { it.samples.size })
    var at = 0
    matching.forEach { part ->
      part.samples.copyInto(joined, at)
      at += part.samples.size
    }
    return PcmClip(joined, rate)
  }

  private suspend fun loopParts(
    loop: DeckLoop,
    set: SoundSet,
  ): List<PcmClip?> {
    val body = samples.clip(loop, LoopSegment.Body, set)
    return listOf(samples.clip(loop, LoopSegment.Start, set)) +
      List(AuditionBodyPasses) { body } +
      samples.clip(loop, LoopSegment.End, set)
  }

  override fun play(sound: DeckSound) {
    val voice = prepared.value?.voices?.get(sound) ?: return
    val issued = silences.value
    scope.launch { if (silences.value == issued) attempt("play a sound") { voice.start() } }
  }

  override fun startLoop(loop: DeckLoop) {
    val clips = prepared.value?.loops?.get(loop) ?: return
    val sequencer = LoopSequencer(clips.start, clips.body, clips.end)
    val job = scope.launch(start = CoroutineStart.LAZY) { streamLoop(loop, clips, sequencer) }
    val entry = RunningLoop(sequencer, job)
    var replaced: RunningLoop?
    do {
      val current = running.value
      replaced = current[loop]
      if (replaced != null && !replaced.sequencer.ending) {
        job.cancel()
        return
      }
    } while (!running.compareAndSet(current, current + (loop to entry)))
    replaced?.job?.cancel()
    job.start()
  }

  override fun stopLoop(
    loop: DeckLoop,
    cut: Boolean,
  ) {
    val entry = running.value[loop] ?: return
    if (cut) {
      if (entry.sequencer.ending) return
      remove(loop, entry)
      entry.job.cancel()
    } else {
      entry.sequencer.requestStop()
    }
  }

  override fun silence() {
    silences.update { it + 1 }
    var stopped: Map<DeckLoop, RunningLoop>
    do {
      stopped = running.value
    } while (!running.compareAndSet(stopped, emptyMap()))
    stopped.values.forEach { it.job.cancel() }
    prepared.value
      ?.voices
      ?.values
      ?.forEach { attempt("stop a voice") { it.stop() } }
  }

  private suspend fun createVoice(
    sound: DeckSound,
    set: SoundSet,
  ): OneShotVoice? =
    attempt("create the ${sound.name} voice") {
      samples.clip(sound, set)?.let { output.createVoice(it) }
    }

  private suspend fun clips(
    loop: DeckLoop,
    set: SoundSet,
  ): LoopClips? = attempt("load the ${loop.name} loop") { loadLoop(loop, set) }

  private suspend fun loadLoop(
    loop: DeckLoop,
    set: SoundSet,
  ): LoopClips? {
    val start = samples.clip(loop, LoopSegment.Start, set) ?: return null
    val body = samples.clip(loop, LoopSegment.Body, set) ?: return null
    val end = samples.clip(loop, LoopSegment.End, set) ?: return null
    if (body.sampleRate != start.sampleRate || end.sampleRate != start.sampleRate) return null
    return LoopClips(start.sampleRate, start.samples, body.samples, end.samples)
  }

  private suspend fun streamLoop(
    loop: DeckLoop,
    clips: LoopClips,
    sequencer: LoopSequencer,
  ) {
    try {
      attempt("stream the ${loop.name} loop") {
        output.playStream(clips.sampleRate, pacer.pace(clips.sampleRate, sequencer::next))
      }
    } finally {
      removeIfSame(loop, sequencer)
    }
  }

  private fun removeIfSame(
    loop: DeckLoop,
    sequencer: LoopSequencer,
  ) {
    val entry = running.value[loop] ?: return
    if (entry.sequencer === sequencer) remove(loop, entry)
  }

  private fun remove(
    loop: DeckLoop,
    entry: RunningLoop,
  ) {
    running.update { if (it[loop] === entry) it - loop else it }
  }
}

/** How many times a loop's body is heard when a customer asks to hear it: about a second and a half of motor. */
private const val AuditionBodyPasses = 3
