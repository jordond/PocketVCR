package app.bekindrewind.core.platform.sound

sealed interface SoundCall {
  data object Prepared : SoundCall

  data class Played(
    val sound: DeckSound,
  ) : SoundCall

  data class LoopStarted(
    val loop: DeckLoop,
  ) : SoundCall

  data class LoopStopped(
    val loop: DeckLoop,
    val cut: Boolean,
  ) : SoundCall

  data object Silenced : SoundCall
}

class FakeSoundEffects(
  override var available: Boolean = true,
) : SoundEffects {
  val calls = mutableListOf<SoundCall>()

  override suspend fun prepare() {
    calls += SoundCall.Prepared
  }

  override fun play(sound: DeckSound) {
    calls += SoundCall.Played(sound)
  }

  override fun startLoop(loop: DeckLoop) {
    calls += SoundCall.LoopStarted(loop)
  }

  override fun stopLoop(
    loop: DeckLoop,
    cut: Boolean,
  ) {
    calls += SoundCall.LoopStopped(loop, cut)
  }

  override fun silence() {
    calls += SoundCall.Silenced
  }
}
