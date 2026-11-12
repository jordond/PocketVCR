package app.bekindrewind.core.platform.sound

enum class DeckSound {
  CassetteInsert,
  LoadingMotor,
  DrumSpinUp,
  PlayEngage,
  PauseClick,
  StopClunk,
  TapeEndClunk,
  Eject,
}

/** Each loop is three clips: a start, a body that repeats, and an end. */
enum class DeckLoop {
  SearchMotor,
  WindWhine,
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
}
