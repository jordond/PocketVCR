package com.pocketvcr.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.ui.theme.SleeveColor

private const val SleeveWidthInCell = 0.76f
private const val SleeveHeightInCell = 1.446f
private const val NotchRadiusInCell = 16f / 166f

/** How much further into the sleeve the cassette sits than flush with the cell's right edge. */
private const val CassetteTuckInCell = 0.06f

/** How many times its width a sleeve is high. */
internal const val SleeveHeightForWidth: Float = SleeveHeightInCell / SleeveWidthInCell

/** The radius of the thumb notch as a fraction of the sleeve's width. */
internal const val SleeveNotchInSleeve: Float = NotchRadiusInCell / SleeveWidthInCell

/** The theme's measures that a sleeve is laid out with, in pixels. */
@Immutable
internal data class SleeveMeasures(
  val shadow: Float,
  val cassetteInset: Float,
)

/**
 * Where a sleeve and the cassette in it are in a shelf cell, in pixels from the cell's top left.
 * The cassette stands on end with its door edge to the right, so its rect is taller than it is
 * wide, and most of it is under the sleeve.
 */
@Immutable
internal data class SleeveLayout(
  val cell: Size,
  val sleeve: Rect,
  val cassette: Rect,
) {
  /** How far the cassette slides to the right before none of it is under the sleeve. */
  val hidden: Float
    get() = sleeve.right - cassette.left

  /** Where the cassette is when [pull] of it has been pulled out, from 0 to 1. */
  fun cassetteAt(pull: Float): Rect = cassette.translate(hidden * pull.coerceIn(0f, 1f), 0f)

  /** This sleeve as the takeover's start, for a cell whose top left is at [position] in the root. */
  fun origin(
    position: Offset,
    print: SleevePrint,
  ): SleeveOrigin = SleeveOrigin(sleeve.translate(position), cassette.translate(position), print)

  companion object {
    fun of(
      cellWidth: Float,
      measures: SleeveMeasures,
    ): SleeveLayout {
      val sleeve = Rect(Offset.Zero, Size(cellWidth * SleeveWidthInCell, cellWidth * SleeveHeightInCell))
      val long = (sleeve.height - 2f * measures.cassetteInset).coerceAtLeast(0f)
      val short = long / CassetteView.Top.aspectRatio
      return SleeveLayout(
        cell = Size(cellWidth, sleeve.height + measures.shadow),
        sleeve = sleeve,
        cassette =
          Rect(
            Offset(cellWidth * (1f - CassetteTuckInCell) - short, measures.cassetteInset),
            Size(short, long),
          ),
      )
    }
  }
}

/** What is printed on a sleeve, as the shelf showed it. */
@Immutable
data class SleevePrint(
  val name: String,
  val secondLine: String,
  val duration: String,
  val sleeveColor: SleeveColor,
  val picture: ImageBitmap?,
  val style: SleeveStyle = SleeveStyle.Plain,
  val stickers: List<LabelSticker> = emptyList(),
  /** The stripe's blocks, one for each video of a tape of several. */
  val blocks: List<SleeveBlock>? = null,
  val secondLineDanger: Boolean = false,
  val durationDanger: Boolean = false,
)

/** What a [SleeveOrigin] is on the shelf. */
enum class OriginKind {
  /** A sleeve, face out, with the tape in it. */
  Sleeve,

  /** A sleeve fitted inside something that is not one, a spine or a card, which the taping shrinks onto and fades. */
  Fitted,
}

/**
 * The sleeve a tape was taken from: where the [sleeve] and the [cassette] in it were on the screen,
 * in root coordinates, and its [print]. The takeover draws a copy of it and pulls the tape out.
 * A [kind] other than [OriginKind.Sleeve] is not a sleeve on the shelf.
 */
@Immutable
data class SleeveOrigin(
  val sleeve: Rect,
  val cassette: Rect,
  val print: SleevePrint,
  val kind: OriginKind = OriginKind.Sleeve,
) {
  fun translate(offset: Offset): SleeveOrigin =
    copy(sleeve = sleeve.translate(offset), cassette = cassette.translate(offset))

  companion object {
    /** The largest sleeve that fits in [bounds], centred in them, for the taping to land on. */
    internal fun fitted(
      bounds: Rect,
      measures: SleeveMeasures,
      print: SleevePrint,
    ): SleeveOrigin {
      val width = minOf(bounds.width, bounds.height / SleeveHeightForWidth).coerceAtLeast(0f)
      val layout = SleeveLayout.of(width / SleeveWidthInCell, measures)
      val topLeft = bounds.center - Offset(layout.sleeve.width, layout.sleeve.height) / 2f
      return layout.origin(topLeft, print).copy(kind = OriginKind.Fitted)
    }
  }
}
