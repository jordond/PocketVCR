package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.model.settings.SoundSet

internal enum class DeckSound {
  CassetteInsert,
  LoadingMotor,
  DrumSpinUp,
  PlayEngage,
  PauseClick,
  StopClunk,
  TapeEndClunk,
  Eject,

  // The relay, the degauss coil and static on the glass.
  TubeOn,
  TubeOff,
}

/**
 * Each loop is a start, a body that repeats, and an end.
 */
internal enum class DeckLoop {
  SearchMotor,
  WindWhine,
}

internal enum class SoundDemo {
  TapeIn,
  Play,
  Pause,
  Search,
  Wind,
  Stop,
  Eject,
}

internal interface SoundEffects {
  /**
   * False on desktop and web.
   */
  val available: Boolean

  /**
   * Safe to call again.
   */
  suspend fun prepare()

  /**
   * Plays [sound] from any thread, restarting it if it is sounding. Dropped until [prepare] has finished.
   */
  fun play(sound: DeckSound)

  /**
   * Does nothing when [loop] is already running.
   */
  fun startLoop(loop: DeckLoop)

  /**
   * Ends after the current pass with the end clip, or at once without it when [cut]. Does nothing when ending.
   */
  fun stopLoop(
    loop: DeckLoop,
    cut: Boolean = false,
  )

  fun silence()

  /**
   * Does nothing when [set] is in use. Before [prepare] it only names the set to load.
   */
  suspend fun use(set: SoundSet)

  /**
   * Leaves the set in use alone, and ends a sample still sounding.
   */
  fun audition(
    set: SoundSet,
    sample: SoundDemo,
  )

  /**
   * Returns once they have been heard. Cancelling the caller stops them.
   */
  suspend fun hear(
    set: SoundSet,
    demos: List<SoundDemo>,
  )
}

internal object NoSoundEffects : SoundEffects {
  override val available = false

  override suspend fun prepare() = Unit

  override fun play(sound: DeckSound) = Unit

  override fun startLoop(loop: DeckLoop) = Unit

  override fun stopLoop(
    loop: DeckLoop,
    cut: Boolean,
  ) = Unit

  override fun silence() = Unit

  override suspend fun use(set: SoundSet) = Unit

  override fun audition(
    set: SoundSet,
    sample: SoundDemo,
  ) = Unit

  override suspend fun hear(
    set: SoundSet,
    demos: List<SoundDemo>,
  ) = Unit
}
