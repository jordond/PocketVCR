package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.model.settings.SoundSet
import com.pocketvcr.resources.Res

internal enum class LoopSegment { Start, Body, End }

internal interface SoundSamples {
  /**
   * Null when missing or unreadable. A sample [set] does not have is the Rental's.
   */
  suspend fun clip(
    sound: DeckSound,
    set: SoundSet,
  ): PcmClip?

  /**
   * Null when missing or unreadable. A sample [set] does not have is the Rental's.
   */
  suspend fun clip(
    loop: DeckLoop,
    segment: LoopSegment,
    set: SoundSet,
  ): PcmClip?
}

/**
 * Under the sounds directory, where the Rental's are themselves.
 */
internal val SoundSet.directory: String?
  get() =
    when (this) {
      SoundSet.Rental -> null
      SoundSet.TopLoader -> "top_loader"
      SoundSet.Combo -> "combo"
      SoundSet.Camcorder -> "camcorder"
      SoundSet.EditBay -> "edit_bay"
    }

private const val SoundsDirectory = "files/sounds"

// About -9 dB. The recordings are cut loud (tools/sounds/cut_sounds.py), so this sets them under the video.
private const val DeckSoundGain = 0.35f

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
      DeckSound.TubeOn -> "tube_on"
      DeckSound.TubeOff -> "tube_off"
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

internal object ResourceSoundSamples : SoundSamples {
  override suspend fun clip(
    sound: DeckSound,
    set: SoundSet,
  ): PcmClip? = read(sound.fileName, set)

  override suspend fun clip(
    loop: DeckLoop,
    segment: LoopSegment,
    set: SoundSet,
  ): PcmClip? = read(loop.fileName(segment), set)

  private suspend fun read(
    name: String,
    set: SoundSet,
  ): PcmClip? = set.directory?.let { read("$it/$name") } ?: read(name)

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
