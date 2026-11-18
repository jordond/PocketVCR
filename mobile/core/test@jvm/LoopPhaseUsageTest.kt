package com.pocketvcr.ui.ktx

import com.pocketvcr.kotlinSources
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val ClockOwner = "MotionClockProvider.kt"
private val EndlessClocks =
  listOf(
    "rememberInfiniteTransition",
    "withInfiniteAnimationFrameMillis",
    "withInfiniteAnimationFrameNanos",
    "withFrameMillis",
    "withFrameNanos",
  )

class LoopPhaseUsageTest {
  @Test
  fun frameClocks_outsideMotionClockProvider_areNotUsed() {
    val sources = sharedSources()
    assertTrue(sources.any { it.name == ClockOwner }, "the scan did not reach $ClockOwner")

    val offenders =
      sources
        .filter { it.name != ClockOwner }
        .filter { file -> EndlessClocks.any { it in file.readText() } }
        .map { it.name }
        .sorted()

    assertEquals(emptyList(), offenders, "read the MotionClock so it can be frozen")
  }

  private fun sharedSources(): List<File> = kotlinSources()
}
