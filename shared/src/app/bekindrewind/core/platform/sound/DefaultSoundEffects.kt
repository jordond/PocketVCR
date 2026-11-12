package app.bekindrewind.core.platform.sound

import app.bekindrewind.core.di.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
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

  override suspend fun prepare() {
    scope.launch { load() }.join()
  }

  private suspend fun load() {
    prepareLock.withLock {
      if (prepared.value != null) return
      val voices = DeckSound.entries.mapNotNull { sound -> createVoice(sound)?.let { sound to it } }.toMap()
      val loops = DeckLoop.entries.mapNotNull { loop -> clips(loop)?.let { loop to it } }.toMap()
      if (voices.isEmpty() && loops.isEmpty()) {
        SoundLog.w { "Prepared no sounds: no sample could be loaded" }
        return
      }
      prepared.value = Prepared(voices, loops)
    }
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

  private suspend fun createVoice(sound: DeckSound): OneShotVoice? =
    attempt("create the ${sound.name} voice") { samples.clip(sound)?.let { output.createVoice(it) } }

  private suspend fun clips(loop: DeckLoop): LoopClips? = attempt("load the ${loop.name} loop") { loadLoop(loop) }

  private suspend fun loadLoop(loop: DeckLoop): LoopClips? {
    val start = samples.clip(loop, LoopSegment.Start) ?: return null
    val body = samples.clip(loop, LoopSegment.Body) ?: return null
    val end = samples.clip(loop, LoopSegment.End) ?: return null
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
