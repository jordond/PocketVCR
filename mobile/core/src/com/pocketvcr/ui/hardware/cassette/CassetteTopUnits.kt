package com.pocketvcr.ui.hardware.cassette

import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * Gives the face label of the top view in fractions of the cassette's width and height.
 */
internal val CassetteFaceLabel: Rect =
  Rect(
    CassetteTopUnits.Label.left / CassetteTopUnits.Width,
    CassetteTopUnits.Label.top / CassetteTopUnits.Height,
    CassetteTopUnits.Label.right / CassetteTopUnits.Width,
    CassetteTopUnits.Label.bottom / CassetteTopUnits.Height,
  )

/**
 * Gives the centres of the top view's two hubs in fractions of the cassette's width and height.
 */
internal val CassetteHubs: Pair<Offset, Offset> =
  Offset(
    CassetteTopUnits.SupplyCenter.x / CassetteTopUnits.Width,
    CassetteTopUnits.SupplyCenter.y / CassetteTopUnits.Height,
  ) to
    Offset(
      CassetteTopUnits.TakeUpCenter.x / CassetteTopUnits.Width,
      CassetteTopUnits.TakeUpCenter.y / CassetteTopUnits.Height,
    )

/**
 * Gives the radius of the top view's corner as a fraction of the cassette's width.
 */
internal const val CassetteCorner: Float = CassetteTopUnits.Corner / CassetteTopUnits.Width

/**
 * Lays the top view out on a grid of two units per millimetre, 374 by 206. The app icons are drawn on it too.
 */
internal object CassetteTopUnits {
  const val Width = 374f
  const val Height = 206f
  const val Corner = 13f
  const val Outline = 4f

  const val BevelY = 9f
  const val BevelInset = 16f
  const val BevelWidth = 2f

  val Label = Rect(108f, 40f, 266f, 134f)
  const val LabelCorner = 3f
  const val PrintRow = 13f
  const val PrintInset = 10f
  const val PrintSize = 8f
  const val SleeveLine = 1.5f
  const val NameLeft = 12f
  const val NameTop = 22f
  const val NameWidth = 136f
  val NameSizes = listOf(22f, 19f, 16f)
  const val NameLineRatio = 24f / 22f
  const val NameLines = 2
  const val RuleY = 45.5f
  const val RuleInset = 10f
  const val RuleWidth = 1f
  const val RuleAlpha = 0.25f
  const val AccentTop = 72f
  const val AccentHeight = 4f
  const val StripeTop = 76f
  const val StripeGap = 2f
  const val GlyphSize = 16f
  const val GlyphGap = 6f
  const val GlyphCenterY = 34f

  val SupplyWindow = Rect(12f, 40f, 96f, 134f)
  val TakeUpWindow = Rect(278f, 40f, 362f, 134f)
  const val WindowOuterCorner = 28f
  const val WindowInnerCorner = 5f
  const val WindowRing = 2f
  val SupplyCenter = Offset(80f, 87f)
  val TakeUpCenter = Offset(294f, 87f)
  const val HubRadius = 19f
  const val UnitsPerMm = 66f / TapeReels.FullRadiusMm
  const val PackEdgeWidth = 1.5f
  val SupplyTicks = listOf(19f, 24f, 29f, 34f)
  val TakeUpTicks = listOf(338.5f, 343.5f, 348.5f, 353.5f)
  const val TickWidth = 1.5f
  const val TickHeight = 6f
  const val GlareWidth = 14f
  val GlareReach = Offset(37.6f, -70.6f)
  val SupplyGlare = Offset(35f, 90f)
  val TakeUpGlare = Offset(329f, 90f)

  val Ribs = listOf(142f, 147f, 152f, 157f, 162f)
  const val RibLeft = 15f
  const val RibRight = 359f
  const val RibWidth = 2f

  val Door = Rect(4f, 168f, 370f, 202f)
  const val DoorCorner = 8f
  const val DoorSeamWidth = 2f
  const val DoorLineY = 174.75f
  const val DoorLineInset = 12f
  const val DoorLineWidth = 1.5f
  val DoorArrow = listOf(Offset(187f, 198f), Offset(175f, 180f), Offset(199f, 180f))
}
