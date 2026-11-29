package com.pocketvcr.ui.hardware.remote

import kotlin.test.Test
import kotlin.test.assertEquals

private const val Tolerance = 0.0001f

class RemoteStepsTest {
  @Test
  fun stepTracking_fromCentre_movesAQuarterEachPress() {
    assertEquals(0.25f, RemoteSteps.stepTracking(0f, up = true), Tolerance)
    assertEquals(-0.25f, RemoteSteps.stepTracking(0f, up = false), Tolerance)
    assertEquals(0.5f, RemoteSteps.stepTracking(0.25f, up = true), Tolerance)
  }

  @Test
  fun stepTracking_ontoTheCentrePosition_isExactlyZero() {
    assertEquals(0f, RemoteSteps.stepTracking(-0.25f, up = true))
    assertEquals(0f, RemoteSteps.stepTracking(0.25f, up = false))
  }

  @Test
  fun stepTracking_acrossTheWholeRange_hasNinePositions() {
    val positions = generateSequence(-1f) { RemoteSteps.stepTracking(it, up = true) }.take(12).distinct().toList()
    assertEquals(RemoteSteps.TrackingPositions, positions.size)
    assertEquals(1f, positions.last(), Tolerance)
    assertEquals((0 until RemoteSteps.TrackingPositions).toList(), positions.map(RemoteSteps::trackingPosition))
  }

  @Test
  fun stepTracking_atAnEnd_staysThere() {
    assertEquals(1f, RemoteSteps.stepTracking(1f, up = true), Tolerance)
    assertEquals(-1f, RemoteSteps.stepTracking(-1f, up = false), Tolerance)
  }

  @Test
  fun stepWear_acrossTheWholeRange_hasElevenPositions() {
    val positions = generateSequence(0f) { RemoteSteps.stepWear(it, up = true) }.take(14).distinct().toList()
    assertEquals(RemoteSteps.WearPositions, positions.size)
    assertEquals(1f, positions.last(), Tolerance)
    assertEquals(0.7f, positions[7], Tolerance)
  }

  @Test
  fun stepWear_atAnEnd_staysThere() {
    assertEquals(0f, RemoteSteps.stepWear(0f, up = false), Tolerance)
    assertEquals(1f, RemoteSteps.stepWear(1f, up = true), Tolerance)
  }

  @Test
  fun step_fromASavedValueBetweenTwoPositions_movesToTheNextPositionInTheKeysDirection() {
    assertEquals(0.5f, RemoteSteps.stepWear(0.43f, up = true), Tolerance)
    assertEquals(0.4f, RemoteSteps.stepWear(0.43f, up = false), Tolerance)
    assertEquals(0.25f, RemoteSteps.stepTracking(0.1f, up = true), Tolerance)
    assertEquals(0f, RemoteSteps.stepTracking(0.1f, up = false), Tolerance)
  }

  @Test
  fun position_ofASavedValueBetweenTwoPositions_isTheNearest() {
    assertEquals(4, RemoteSteps.wearPosition(0.43f))
    assertEquals(5, RemoteSteps.wearPosition(0.46f))
    assertEquals(4, RemoteSteps.trackingPosition(0.1f))
    assertEquals(5, RemoteSteps.trackingPosition(0.2f))
  }

  @Test
  fun position_atTheEndsAndTheCentre_isTheFirstTheLastAndTheMiddleSegment() {
    assertEquals(0, RemoteSteps.trackingPosition(-1f))
    assertEquals(RemoteSteps.TrackingPositions / 2, RemoteSteps.trackingPosition(0f))
    assertEquals(RemoteSteps.TrackingPositions - 1, RemoteSteps.trackingPosition(1f))
    assertEquals(0, RemoteSteps.wearPosition(0f))
    assertEquals(RemoteSteps.WearPositions - 1, RemoteSteps.wearPosition(1f))
  }

  @Test
  fun step_ofAValueAHairOffAPosition_doesNotStopOnThatPosition() {
    val nearlyHalf = 0.5f - 0.00001f
    assertEquals(0.6f, RemoteSteps.stepWear(nearlyHalf, up = true), Tolerance)
    assertEquals(0.4f, RemoteSteps.stepWear(nearlyHalf, up = false), Tolerance)
  }
}
