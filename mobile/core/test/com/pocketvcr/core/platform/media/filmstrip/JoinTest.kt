package com.pocketvcr.core.platform.media.filmstrip

import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.motion.Easing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration

class JoinTest {
  private fun look(
    headFrames: Int = Join.HeadFrames,
    rolls: Boolean = true,
  ): Vhs = Join.look(headFrames, seed = 1, rolls = rolls).single() as Vhs

  @Test
  fun look_bandStartsAtTheTopOfTheJoinAndCrossesOnceOverIt() {
    listOf(Join.HeadFrames, 15, 1).forEach { frames ->
      val band = assertIs<Tracking.Rolling>(look(frames).tracking, "a join of $frames frames")

      assertEquals(Duration.ZERO, band.at)
      assertEquals(Join.head(frames), band.period)
    }
  }

  @Test
  fun look_settlesFromFullStrengthToNoneOverTheJoin() {
    listOf(Join.HeadFrames, 15).forEach { frames ->
      val look = look(frames)
      val settle = checkNotNull(look.settle)

      assertEquals(1f, settle.from)
      assertEquals(Join.head(frames), settle.over)
      assertEquals(Easing.EaseIn, settle.easing)
      assertEquals(0f, look.intensity)
    }
  }

  @Test
  fun look_reducedMotion_keepsTheSettlingTintWithNoBand() {
    val still = look(rolls = false)

    assertEquals(Tracking.Off, still.tracking)
    assertEquals(look().settle, still.settle)
  }
}
