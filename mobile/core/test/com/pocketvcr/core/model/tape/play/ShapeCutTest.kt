package com.pocketvcr.core.model.tape.play

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.TallTube
import com.pocketvcr.core.model.look.WideTube
import kotlin.test.Test
import kotlin.test.assertEquals

class ShapeCutTest {
  private val wide = IntSize(1920, 1080)
  private val upright = IntSize(1080, 1920)

  @Test
  fun shapeCut_noRatio_cutsNothing() {
    assertEquals(ShapeCut.None, shapeCut(null, listOf(wide)))
  }

  @Test
  fun shapeCut_aTapeOfOne_isCutByAspectWhetherOrNotItsSizeIsKnown() {
    assertEquals(ShapeCut.ByAspect, shapeCut(TallTube, listOf(upright)))
    assertEquals(ShapeCut.ByAspect, shapeCut(TallTube, listOf(null)))
  }

  @Test
  fun shapeCut_partsOfOneSize_areCutByAspect() {
    assertEquals(ShapeCut.ByAspect, shapeCut(WideTube, listOf(wide, wide)))
  }

  @Test
  fun shapeCut_partsThatDifferInSize_areCutExactly() {
    assertEquals(ShapeCut.Exact, shapeCut(TallTube, listOf(wide, upright)))
  }

  @Test
  fun shapeCut_severalPartsWithASizeUnknown_cannotBeCut() {
    assertEquals(ShapeCut.None, shapeCut(TallTube, listOf(wide, null)))
  }

  @Test
  fun shapeCut_aPartTooSmallForOneUnit_cannotBeCut() {
    assertEquals(ShapeCut.None, shapeCut(PictureRatio(16, 9), listOf(wide, IntSize(30, 16))))
  }

  @Test
  fun cutUnits_countsTheWholeUnitsOfTwiceTheRatio() {
    assertEquals(180, cutUnits(wide, WideTube))
    assertEquals(0, cutUnits(IntSize(7, 100), WideTube))
  }
}
