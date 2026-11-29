package com.pocketvcr.ui.hardware.cassette

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path

internal class CassetteTopArt {
  val shadow: Path =
    Path().apply {
      addRoundRect(
        RoundRect(
          Rect(0f, 0f, CassetteTopUnits.Width, CassetteTopUnits.Height),
          CornerRadius(CassetteTopUnits.Corner + CassetteTopUnits.Outline / 2),
        ),
      )
    }
  val body: Path =
    Path().apply {
      val inset = CassetteTopUnits.Outline / 2
      addRoundRect(
        RoundRect(
          Rect(inset, inset, CassetteTopUnits.Width - inset, CassetteTopUnits.Height - inset),
          CornerRadius(CassetteTopUnits.Corner),
        ),
      )
    }
  val label: Path =
    Path().apply { addRoundRect(RoundRect(CassetteTopUnits.Label, CornerRadius(CassetteTopUnits.LabelCorner))) }
  val supplyWindow: Path = reelWindow(CassetteTopUnits.SupplyWindow, outerAtLeft = true, grow = 0f)
  val supplyRing: Path =
    reelWindow(
      CassetteTopUnits.SupplyWindow,
      outerAtLeft = true,
      grow =
        CassetteTopUnits.WindowRing / 2,
    )
  val takeUpWindow: Path = reelWindow(CassetteTopUnits.TakeUpWindow, outerAtLeft = false, grow = 0f)
  val takeUpRing: Path =
    reelWindow(
      CassetteTopUnits.TakeUpWindow,
      outerAtLeft = false,
      grow =
        CassetteTopUnits.WindowRing / 2,
    )
  val door: Path =
    Path().apply {
      addRoundRect(
        RoundRect(
          rect = CassetteTopUnits.Door,
          bottomLeft = CornerRadius(CassetteTopUnits.DoorCorner),
          bottomRight = CornerRadius(CassetteTopUnits.DoorCorner),
        ),
      )
    }
  val arrow: Path = polygon(CassetteTopUnits.DoorArrow)
}

internal fun reelWindow(
  rect: Rect,
  outerAtLeft: Boolean,
  grow: Float,
): Path {
  val outer = CornerRadius(CassetteTopUnits.WindowOuterCorner + grow)
  val inner = CornerRadius(CassetteTopUnits.WindowInnerCorner + grow)
  val left = if (outerAtLeft) outer else inner
  val right = if (outerAtLeft) inner else outer
  return Path().apply {
    addRoundRect(
      RoundRect(rect = rect.inflate(grow), topLeft = left, topRight = right, bottomRight = right, bottomLeft = left),
    )
  }
}

private fun polygon(points: List<Offset>): Path =
  Path().apply {
    moveTo(points.first().x, points.first().y)
    points.drop(1).forEach { lineTo(it.x, it.y) }
    close()
  }
