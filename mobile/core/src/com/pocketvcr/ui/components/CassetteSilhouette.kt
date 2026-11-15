package com.pocketvcr.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType

/**
 * The top view of a cassette as one even-odd shape on the [TopUnits] grid, 374 by 206: the body
 * with the label, the two reel windows, a hub ring in each and the line above the door cut out.
 * It is the mark the membership card wears on its band, in one colour.
 */
internal object CassetteSilhouette {
  private const val HubOuter = 21f
  private const val HubInner = 9f
  private const val SeamTop = 166f
  private const val SeamHeight = 5f

  val path: Path =
    Path().apply {
      fillType = PathFillType.EvenOdd
      addRoundRect(
        RoundRect(Rect(0f, 0f, TopUnits.Width, TopUnits.Height), CornerRadius(TopUnits.Corner)),
      )
      addRect(TopUnits.Label)
      addPath(window(TopUnits.SupplyWindow, outerAtLeft = true, grow = 0f))
      addPath(window(TopUnits.TakeUpWindow, outerAtLeft = false, grow = 0f))
      listOf(TopUnits.SupplyCenter, TopUnits.TakeUpCenter).forEach { centre ->
        addOval(Rect(centre, HubOuter))
        addOval(Rect(centre, HubInner))
      }
      addRect(Rect(0f, SeamTop, TopUnits.Width, SeamTop + SeamHeight))
    }
}
