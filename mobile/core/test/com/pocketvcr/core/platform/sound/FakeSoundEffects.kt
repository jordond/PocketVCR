package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.model.settings.SoundSet

internal sealed interface SoundCall {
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

  data class Used(
    val set: SoundSet,
  ) : SoundCall

  data class Auditioned(
    val set: SoundSet,
    val sample: SoundDemo,
  ) : SoundCall

  data class Heard(
    val set: SoundSet,
    val demos: List<SoundDemo>,
  ) : SoundCall
}

internal class FakeSoundEffects(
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

  override suspend fun use(set: SoundSet) {
    calls += SoundCall.Used(set)
  }

  override fun audition(
    set: SoundSet,
    sample: SoundDemo,
  ) {
    calls += SoundCall.Auditioned(set, sample)
  }

  override suspend fun hear(
    set: SoundSet,
    demos: List<SoundDemo>,
  ) {
    calls += SoundCall.Heard(set, demos)
  }
}
