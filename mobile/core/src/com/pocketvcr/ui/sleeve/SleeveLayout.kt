package com.pocketvcr.ui.sleeve

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.hardware.cassette.CassetteView

private const val SleeveWidthInCell = 0.76f
private const val SleeveHeightInCell = 1.446f
private const val NotchRadiusInCell = 16f / 166f

// Past flush with the cell's right edge.
private const val CassetteTuckInCell = 0.06f

internal const val SleeveHeightForWidth: Float = SleeveHeightInCell / SleeveWidthInCell

internal const val SleeveNotchInSleeve: Float = NotchRadiusInCell / SleeveWidthInCell

/**
 * Holds the theme's sleeve measures in pixels.
 */
@Immutable
internal data class SleeveMeasures(
  val shadow: Float,
  val cassetteInset: Float,
)

/**
 * Holds pixels from the cell's top left. The cassette stands on end with its door edge to the right, so its rect is
 * taller than it is wide, and most of it is under the sleeve.
 */
@Immutable
internal data class SleeveLayout(
  val cell: Size,
  val sleeve: Rect,
  val cassette: Rect,
) {
  /**
   * Measures how far the cassette slides right before none of it is under the sleeve.
   */
  val hidden: Float
    get() = sleeve.right - cassette.left

  fun cassetteAt(pull: Float): Rect = cassette.translate(hidden * pull.coerceIn(0f, 1f), 0f)

  /**
   * Places this sleeve as the takeover's start. [position] is the cell's top left in the root.
   */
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

@Immutable
internal data class SleevePrint(
  val name: String,
  val secondLine: String,
  val duration: String,
  val sleeveColor: SleeveColor,
  val picture: ImageBitmap?,
  val style: SleeveStyle = SleeveStyle.Plain,
  val stickers: List<LabelSticker> = emptyList(),
  /**
   * Stays null for a tape of one video.
   */
  val blocks: List<SleeveBlock>? = null,
  val secondLineDanger: Boolean = false,
  val durationDanger: Boolean = false,
  val case: TapeCase = TapeCase.Sleeve,
)

internal enum class OriginKind {
  Sleeve,

  /**
   * Marks a sleeve fitted into a spine or a card, which the taping shrinks onto and fades.
   */
  Fitted,
}

/**
 * Holds the sleeve and the cassette in root coordinates.
 */
@Immutable
internal data class SleeveOrigin(
  val sleeve: Rect,
  val cassette: Rect,
  val print: SleevePrint,
  val kind: OriginKind = OriginKind.Sleeve,
) {
  fun translate(offset: Offset): SleeveOrigin =
    copy(sleeve = sleeve.translate(offset), cassette = cassette.translate(offset))

  companion object {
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
