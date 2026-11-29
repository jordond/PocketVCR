package com.pocketvcr.core.platform.haptics

import kotlin.test.Test
import kotlin.test.assertEquals

class HapticPlanTest {
  private fun plan(
    pattern: HapticPattern,
    sdk: Int,
    amplitude: Boolean = true,
    primitives: Set<HapticPrimitive> = HapticPrimitive.entries.toSet(),
  ) = hapticPlan(pattern, sdk, amplitude) { it in primitives }

  @Test
  fun tick_onApi29_isThePredefinedTick() =
    assertEquals(HapticPlan.Predefined(PredefinedEffect.Tick), plan(HapticPattern.Tick, 29))

  @Test
  fun tick_onApi26WithoutAmplitudeControl_isAOneShotAtTheDefaultAmplitude() =
    assertEquals(HapticPlan.OneShot(10, null), plan(HapticPattern.Tick, 26, amplitude = false))

  @Test
  fun tick_onApi28WithAmplitudeControl_isAOneShotAt80() =
    assertEquals(HapticPlan.OneShot(10, 80), plan(HapticPattern.Tick, 28))

  @Test
  fun clunk_onApi31WithPrimitives_isAClickThenAThud() =
    assertEquals(
      HapticPlan.Composition(
        listOf(PrimitiveStep(HapticPrimitive.Click, 1f), PrimitiveStep(HapticPrimitive.Thud, 0.6f, 25)),
      ),
      plan(HapticPattern.Clunk, 31),
    )

  @Test
  fun clunk_onApi31WithoutAThud_isTheHeavyClick() =
    assertEquals(
      HapticPlan.Predefined(PredefinedEffect.HeavyClick),
      plan(HapticPattern.Clunk, 31, primitives = setOf(HapticPrimitive.Click)),
    )

  @Test
  fun clunk_onApi28_isAOneShotAtFullAmplitude() =
    assertEquals(HapticPlan.OneShot(30, 255), plan(HapticPattern.Clunk, 28))

  @Test
  fun thud_onApi33WithAThud_isAComposedThud() =
    assertEquals(
      HapticPlan.Composition(listOf(PrimitiveStep(HapticPrimitive.Thud, 0.8f))),
      plan(HapticPattern.Thud, 33),
    )

  @Test
  fun thud_onApi30_isThePredefinedClick() =
    assertEquals(HapticPlan.Predefined(PredefinedEffect.Click), plan(HapticPattern.Thud, 30))

  @Test
  fun thud_onApi26_isAOneShotAt120() = assertEquals(HapticPlan.OneShot(40, 120), plan(HapticPattern.Thud, 26))

  @Test
  fun doubleTick_onApi29_isThePredefinedDoubleClick() =
    assertEquals(HapticPlan.Predefined(PredefinedEffect.DoubleClick), plan(HapticPattern.DoubleTick, 29))

  @Test
  fun doubleTick_onApi26_isAWaveformOfTwoPulses() =
    assertEquals(HapticPlan.Waveform(listOf(0L, 15L, 60L, 15L)), plan(HapticPattern.DoubleTick, 26))

  @Test
  fun clunk_onApi30_doesNotAskAboutPrimitives() =
    assertEquals(
      HapticPlan.Predefined(PredefinedEffect.HeavyClick),
      hapticPlan(HapticPattern.Clunk, 30, true) { error("asked") },
    )
}
