package com.pocketvcr.feature.trim.ui

import kotlin.test.Test
import kotlin.test.assertEquals

internal class TrimPhaseTest {
  @Test
  fun preparedTo_aWaitingStepFirst_isPreparingWithNothingKnown() {
    assertEquals(Phase.Preparing(null), Phase.Opening.preparedTo(null, null))
  }

  @Test
  fun preparedTo_aWaitingStepAfterProgress_keepsTheStageAndTheFraction() {
    val phase = Phase.Preparing(0.5f, Stage.Download)

    assertEquals(phase, phase.preparedTo(null, null))
  }

  @Test
  fun preparedTo_aSmallerFractionInTheSameStage_isIgnored() {
    assertEquals(Phase.Preparing(0.6f, Stage.Copy), Phase.Preparing(0.6f, Stage.Copy).preparedTo(Stage.Copy, 0.2f))
    assertEquals(
      Phase.Preparing(0.8f, Stage.Download),
      Phase.Preparing(0.5f, Stage.Download).preparedTo(Stage.Download, 0.8f),
    )
  }

  @Test
  fun preparedTo_theDownloadGivingWayToTheCopy_startsTheBarAgain() {
    val phase = Phase.Preparing(1f, Stage.Download).preparedTo(Stage.Copy, 0f)

    assertEquals(Phase.Preparing(0f, Stage.Copy), phase)
  }

  @Test
  fun preparedTo_aDownloadAfterTheCopyMadeProgress_isIgnored() {
    val phase = Phase.Preparing(0.4f, Stage.Copy)

    assertEquals(phase, phase.preparedTo(Stage.Download, 0.9f))
  }

  @Test
  fun preparedTo_aDownloadWhileOnlyWaiting_isShown() {
    assertEquals(Phase.Preparing(0.1f, Stage.Download), Phase.Preparing(null).preparedTo(Stage.Download, 0.1f))
  }

  @Test
  fun preparedTo_aPhaseThatIsNotPreparing_stays() {
    assertEquals(Phase.Ready, Phase.Ready.preparedTo(Stage.Copy, 0.5f))
  }
}
