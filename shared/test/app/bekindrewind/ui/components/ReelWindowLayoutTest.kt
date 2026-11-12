package app.bekindrewind.ui.components

import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val Tolerance = 0.01f
private val Window = Size(160f, 100f)

class ReelWindowLayoutTest {
  @Test
  fun reelCentres_inAnyWindow_areMirroredAcrossTheMiddle() {
    val supply = ReelWindowLayout.supplyCenter(Window)
    val takeUp = ReelWindowLayout.takeUpCenter(Window)
    assertEquals(Window.width, supply.x + takeUp.x, Tolerance)
    assertEquals(supply.y, takeUp.y, Tolerance)
    assertEquals(Window.height / 2, supply.y, Tolerance)
  }

  @Test
  fun fullPack_inTheWindow_fitsItsHeight() {
    val radius = TapeReels.FullRadiusMm * ReelWindowLayout.pxPerMm(Window)
    assertTrue(ReelWindowLayout.supplyCenter(Window).y - radius >= 0f)
    assertTrue(ReelWindowLayout.supplyCenter(Window).y + radius <= Window.height)
  }

  @Test
  fun packs_atTheirWidestSpread_doNotTouchEachOther() {
    val mm = ReelWindowLayout.pxPerMm(Window)
    val gap = ReelWindowLayout.takeUpCenter(Window).x - ReelWindowLayout.supplyCenter(Window).x
    assertTrue(gap > (TapeReels.FullRadiusMm + TapeReels.HubRadiusMm) * mm)
  }

  @Test
  fun pxPerMm_atDoubleTheHeight_doubles() {
    val doubled = ReelWindowLayout.pxPerMm(Size(Window.width * 2, Window.height * 2))
    assertEquals(ReelWindowLayout.pxPerMm(Window) * 2, doubled, Tolerance)
  }
}
