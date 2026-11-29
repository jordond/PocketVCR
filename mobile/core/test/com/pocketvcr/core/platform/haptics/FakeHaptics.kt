package com.pocketvcr.core.platform.haptics

internal class FakeHaptics(
  override val available: Boolean = true,
) : Haptics {
  val played = mutableListOf<HapticPattern>()

  override fun play(pattern: HapticPattern) {
    played += pattern
  }
}
