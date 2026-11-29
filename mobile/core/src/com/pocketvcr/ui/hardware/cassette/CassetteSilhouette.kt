package com.pocketvcr.ui.hardware.cassette

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType

/**
 * Holds the top view as one even-odd path on the [CassetteTopUnits] grid, for the one-colour mark the membership card
 * wears on its band.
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
        RoundRect(Rect(0f, 0f, CassetteTopUnits.Width, CassetteTopUnits.Height), CornerRadius(CassetteTopUnits.Corner)),
      )
      addRect(CassetteTopUnits.Label)
      addPath(reelWindow(CassetteTopUnits.SupplyWindow, outerAtLeft = true, grow = 0f))
      addPath(reelWindow(CassetteTopUnits.TakeUpWindow, outerAtLeft = false, grow = 0f))
      listOf(CassetteTopUnits.SupplyCenter, CassetteTopUnits.TakeUpCenter).forEach { centre ->
        addOval(Rect(centre, HubOuter))
        addOval(Rect(centre, HubInner))
      }
      addRect(Rect(0f, SeamTop, CassetteTopUnits.Width, SeamTop + SeamHeight))
    }
}
