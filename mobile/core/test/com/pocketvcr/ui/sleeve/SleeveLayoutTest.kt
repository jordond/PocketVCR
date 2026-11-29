package com.pocketvcr.ui.sleeve

import androidx.compose.ui.geometry.Offset
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.drawing.turnedShadowOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val Tolerance = 0.01f
private const val CellWidth = 166f

private val Measures = SleeveMeasures(shadow = 5f, cassetteInset = 8f)
private val CellWidths = listOf(120f, CellWidth, 175f, 240f)
private val Print = SleevePrint("Aug 14, 2024", "Wednesday evening", "2 min", SleeveColor.Teal, picture = null)

class SleeveLayoutTest {
  @Test
  fun sleeve_isAtTheCellsLeft_andTheCellLeavesRoomForItsShadow() {
    val layout = SleeveLayout.of(CellWidth, Measures)
    assertEquals(Offset.Zero, layout.sleeve.topLeft)
    assertEquals(0.76f * CellWidth, layout.sleeve.width, Tolerance)
    assertEquals(1.446f * CellWidth, layout.sleeve.height, Tolerance)
    assertEquals(CellWidth, layout.cell.width, Tolerance)
    assertEquals(layout.sleeve.height + Measures.shadow, layout.cell.height, Tolerance)
  }

  @Test
  fun cassette_keepsItsProportionsStandingOnEnd() {
    CellWidths.forEach { width ->
      val cassette = SleeveLayout.of(width, Measures).cassette
      assertEquals(103f / 187f, cassette.width / cassette.height, Tolerance)
    }
  }

  @Test
  fun cassetteAtRest_isInsideTheCell_centredOnTheSleeve_andMostlyUnderIt() {
    CellWidths.forEach { width ->
      val layout = SleeveLayout.of(width, Measures)
      val cassette = layout.cassetteAt(0f)
      assertEquals(layout.cassette, cassette)
      assertEquals(width * 0.94f, cassette.right, Tolerance)
      assertTrue(cassette.left >= 0f)
      assertTrue(cassette.top >= 0f && cassette.bottom <= layout.cell.height)
      assertEquals(layout.sleeve.center.y, cassette.center.y, Tolerance)
      assertEquals(layout.sleeve.height - 2f * Measures.cassetteInset, cassette.height, Tolerance)
      assertTrue(layout.hidden > cassette.width / 2f)
    }
  }

  @Test
  fun cassettePulledOut_clearsTheSleeve() {
    CellWidths.forEach { width ->
      val layout = SleeveLayout.of(width, Measures)
      assertEquals(layout.sleeve.right, layout.cassetteAt(1f).left, Tolerance)
      assertEquals(layout.cassette.top, layout.cassetteAt(1f).top, Tolerance)
      assertTrue(layout.cassetteAt(0.5f).left < layout.sleeve.right)
    }
  }

  @Test
  fun pullOutsideZeroToOne_isClamped() {
    val layout = SleeveLayout.of(CellWidth, Measures)
    assertEquals(layout.cassetteAt(0f), layout.cassetteAt(-2f))
    assertEquals(layout.cassetteAt(1f), layout.cassetteAt(3f))
  }

  @Test
  fun origin_putsTheSleeveAndTheCassetteWhereTheCellIsOnTheScreen() {
    val layout = SleeveLayout.of(CellWidth, Measures)
    val position = Offset(20f, 300f)
    val origin = layout.origin(position, Print)
    assertEquals(layout.sleeve.translate(position), origin.sleeve)
    assertEquals(layout.cassette.translate(position), origin.cassette)
    assertEquals(Print, origin.print)
  }

  @Test
  fun turnedShadowOffset_fallsDownAndRightOnTheScreen_howeverTheCassetteIsTurned() {
    val flat = turnedShadowOffset(8f, degrees = 0f)
    assertEquals(8f, flat.x, Tolerance)
    assertEquals(8f, flat.y, Tolerance)
    // A layer turned by -90 degrees draws its own (x, y) at (y, -x).
    val onEnd = turnedShadowOffset(8f, CassetteOnEndDegrees)
    assertEquals(8f, onEnd.y, Tolerance)
    assertEquals(8f, -onEnd.x, Tolerance)
  }
}
