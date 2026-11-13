package app.bekindrewind.core.platform.sound

import app.bekindrewind.resources.Res

internal enum class LoopSegment { Start, Body, End }

internal interface SoundSamples {
  /** Null when the sample is missing or unreadable. */
  suspend fun clip(sound: DeckSound): PcmClip?

  /** Null when the sample is missing or unreadable. */
  suspend fun clip(
    loop: DeckLoop,
    segment: LoopSegment,
  ): PcmClip?
}

private const val SoundsDirectory = "files/sounds"

/** The master level of every deck sound, about -9 dB. The recordings are cut loud (tools/sounds/cut_sounds.py), so this sets them under the video without re-cutting. */
internal const val DeckSoundGain = 0.35f

internal val DeckSound.fileName: String
  get() =
    when (this) {
      DeckSound.CassetteInsert -> "cassette_insert"
      DeckSound.LoadingMotor -> "loading_motor"
      DeckSound.DrumSpinUp -> "drum_spin_up"
      DeckSound.PlayEngage -> "play_engage"
      DeckSound.PauseClick -> "pause_click"
      DeckSound.StopClunk -> "stop_clunk"
      DeckSound.TapeEndClunk -> "tape_end_clunk"
      DeckSound.Eject -> "eject"
    }

private val DeckLoop.fileStem: String
  get() =
    when (this) {
      DeckLoop.SearchMotor -> "search_motor"
      DeckLoop.WindWhine -> "wind_whine"
    }

private val LoopSegment.fileSuffix: String
  get() =
    when (this) {
      LoopSegment.Start -> "start"
      LoopSegment.Body -> "body"
      LoopSegment.End -> "end"
    }

internal fun DeckLoop.fileName(segment: LoopSegment): String = "${fileStem}_${segment.fileSuffix}"

internal val SoundFileNames: List<String> =
  DeckSound.entries.map { it.fileName } +
    DeckLoop.entries.flatMap { loop -> LoopSegment.entries.map { loop.fileName(it) } }

internal object ResourceSoundSamples : SoundSamples {
  override suspend fun clip(sound: DeckSound): PcmClip? = read(sound.fileName)

  override suspend fun clip(
    loop: DeckLoop,
    segment: LoopSegment,
  ): PcmClip? = read(loop.fileName(segment))

  private suspend fun read(name: String): PcmClip? {
    val bytes = attempt("read the sample $name.wav") { Res.readBytes("$SoundsDirectory/$name.wav") } ?: return null
    return try {
      parseWav(bytes).scaled(DeckSoundGain)
    } catch (rejected: WavException) {
      SoundLog.w { "Rejected the sample $name.wav: ${rejected.reason}" }
      null
    }
  }
}
