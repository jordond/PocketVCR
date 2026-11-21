package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.domain.settings.SoundSet

enum class DeckSound {
  CassetteInsert,
  LoadingMotor,
  DrumSpinUp,
  PlayEngage,
  PauseClick,
  StopClunk,
  TapeEndClunk,
  Eject,

  /** The television switching on: its relay, the degauss coil and static on the glass. */
  TubeOn,
  TubeOff,
}

/** Each loop is three clips: a start, a body that repeats, and an end. */
enum class DeckLoop {
  SearchMotor,
  WindWhine,
}

/** What a deck does that a customer can ask to hear, each made of the sounds the deck plays for it. */
enum class SoundSample {
  TapeIn,
  Play,
  Pause,
  Search,
  Wind,
  Stop,
  Eject,
}

interface SoundEffects {
  /** False where the platform plays no sound, which is desktop and web. */
  val available: Boolean

  /** Loads every sound and warms the output. Safe to call again. */
  suspend fun prepare()

  /** Plays [sound] from any thread, restarting it if it is already sounding. Dropped until [prepare] has finished. */
  fun play(sound: DeckSound)

  /** Does nothing when [loop] is already running. */
  fun startLoop(loop: DeckLoop)

  /** Ends [loop] after the current pass of its body with its end clip, or at once without it when [cut] is true, unless it is already ending. */
  fun stopLoop(
    loop: DeckLoop,
    cut: Boolean = false,
  )

  /** Stops every sound and loop at once. */
  fun silence()

  /**
   * Makes [set] the sounds the deck plays, in place of the ones in use. It does nothing when [set]
   * is already in use, and before [prepare] it only says which set to load.
   */
  suspend fun use(set: SoundSet)

  /** Plays [sample] of [set] once, without changing the set in use, ending one that is still sounding. */
  fun audition(
    set: SoundSet,
    sample: SoundSample,
  )

  /**
   * Plays [samples] of [set] end to end, without changing the set in use, ending one that is still
   * sounding as [audition] does. Returns once they have been heard; cancelling the caller stops them.
   */
  suspend fun hear(
    set: SoundSet,
    samples: List<SoundSample>,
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
    sample: SoundSample,
  ) = Unit

  override suspend fun hear(
    set: SoundSet,
    samples: List<SoundSample>,
  ) = Unit
}
