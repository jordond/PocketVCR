package com.pocketvcr.feature.trim.ui

import kotlin.test.Test
import kotlin.test.assertEquals

internal class TrimPhaseTest {
  @Test
  fun preparedTo_aWaitingStepFirst_isPreparingWithNothingKnown() {
    assertEquals(TrimPhase.Preparing(null), TrimPhase.Opening.preparedTo(null, null))
  }

  @Test
  fun preparedTo_aWaitingStepAfterProgress_keepsTheStageAndTheFraction() {
    val phase = TrimPhase.Preparing(0.5f, PrepareStage.Download)

    assertEquals(phase, phase.preparedTo(null, null))
  }

  @Test
  fun preparedTo_aSmallerFractionInTheSameStage_isIgnored() {
    assertEquals(
      TrimPhase.Preparing(0.6f, PrepareStage.Copy),
      TrimPhase.Preparing(0.6f, PrepareStage.Copy).preparedTo(PrepareStage.Copy, 0.2f),
    )
    assertEquals(
      TrimPhase.Preparing(0.8f, PrepareStage.Download),
      TrimPhase.Preparing(0.5f, PrepareStage.Download).preparedTo(PrepareStage.Download, 0.8f),
    )
  }

  @Test
  fun preparedTo_theDownloadGivingWayToTheCopy_startsTheBarAgain() {
    val phase = TrimPhase.Preparing(1f, PrepareStage.Download).preparedTo(PrepareStage.Copy, 0f)

    assertEquals(TrimPhase.Preparing(0f, PrepareStage.Copy), phase)
  }

  @Test
  fun preparedTo_aDownloadAfterTheCopyMadeProgress_isIgnored() {
    val phase = TrimPhase.Preparing(0.4f, PrepareStage.Copy)

    assertEquals(phase, phase.preparedTo(PrepareStage.Download, 0.9f))
  }

  @Test
  fun preparedTo_aDownloadWhileOnlyWaiting_isShown() {
    assertEquals(
      TrimPhase.Preparing(0.1f, PrepareStage.Download),
      TrimPhase.Preparing(null).preparedTo(PrepareStage.Download, 0.1f),
    )
  }

  @Test
  fun preparedTo_aPhaseThatIsNotPreparing_stays() {
    assertEquals(TrimPhase.Ready, TrimPhase.Ready.preparedTo(PrepareStage.Copy, 0.5f))
  }
}
