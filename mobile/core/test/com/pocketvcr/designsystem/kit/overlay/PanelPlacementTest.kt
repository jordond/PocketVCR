package com.pocketvcr.designsystem.kit.overlay

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

private val Window = IntSize(820, 1180)
private val Panel = IntSize(300, 400)
private const val Gap = 8
private const val Margin = 16

class PanelPlacementTest {
  private fun place(
    anchor: IntRect?,
    side: PanelSide = PanelSide.Beside,
    rightToLeft: Boolean = false,
    fold: IntRect? = null,
    window: IntSize = Window,
  ) = placePanel(anchor, Panel, window, side, Gap, Margin, rightToLeft, fold)

  @Test
  fun beside_roomAfterTheAnchor_goesAfterItAtItsTop() {
    assertEquals(IntOffset(152, 260), place(IntRect(100, 260, 144, 304)))
  }

  @Test
  fun beside_noRoomAfterTheAnchor_goesBeforeIt() {
    assertEquals(IntOffset(392, 260), place(IntRect(700, 260, 744, 304)))
  }

  @Test
  fun beside_rightToLeft_goesBeforeTheAnchorFirst() {
    assertEquals(IntOffset(392, 260), place(IntRect(700, 260, 744, 304), rightToLeft = true))
  }

  @Test
  fun beside_roomOnNeitherSide_staysInsideTheWindow() {
    val offset = place(IntRect(150, 260, 194, 304), window = IntSize(400, 1180))

    assertEquals(IntOffset(84, 260), offset)
  }

  @Test
  fun beside_anchorNearTheBottom_isMovedUpToFit() {
    assertEquals(764, place(IntRect(100, 1100, 144, 1144)).y)
  }

  @Test
  fun above_roomOverTheAnchor_endsInLineWithIt() {
    assertEquals(IntOffset(444, 592), place(IntRect(700, 1000, 744, 1044), PanelSide.Above))
  }

  @Test
  fun above_noRoomOverTheAnchor_goesUnderIt() {
    assertEquals(IntOffset(444, 152), place(IntRect(700, 100, 744, 144), PanelSide.Above))
  }

  @Test
  fun noAnchor_isCentred() {
    assertEquals(IntOffset(260, 390), place(anchor = null))
  }

  @Test
  fun fold_keepsThePanelUnderIt() {
    val window = IntSize(841, 1100)
    val fold = IntRect(0, 342, 841, 359)

    val offset = place(IntRect(700, 100, 744, 144), fold = fold, window = window)

    assertEquals(375, offset.y)
  }
}
