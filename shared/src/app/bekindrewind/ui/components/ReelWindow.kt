package app.bekindrewind.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import app.bekindrewind.ui.theme.Theme
import kotlin.time.Duration

/**
 * The layout of the deck slot's reel window, in millimetres of the tape pack so the packs keep
 * their real proportions. It shows no cassette detail: only the glass, the two reels and the
 * divider between them, because anything finer is lost at the slot's height.
 */
internal object ReelWindowLayout {
  const val WidthMm = 160f
  const val HeightMm = 100f
  const val AspectRatio = WidthMm / HeightMm
  const val DividerWidthMm = 8f
  private const val CentreInsetMm = 45f
  private const val CentreYMm = HeightMm / 2

  fun pxPerMm(size: Size): Float = size.height / HeightMm

  fun supplyCenter(size: Size): Offset = Offset(CentreInsetMm * pxPerMm(size), CentreYMm * pxPerMm(size))

  fun takeUpCenter(size: Size): Offset = Offset((WidthMm - CentreInsetMm) * pxPerMm(size), CentreYMm * pxPerMm(size))
}

/** The reels turn only as [played] moves; it is read while drawing, so the window never recomposes. */
@Composable
internal fun ReelWindow(
  played: () -> Float,
  runtime: Duration,
  winding: Boolean,
  modifier: Modifier = Modifier,
) {
  val shape = Theme.shapes.xs
  val edge = Theme.borders.thin

  Spacer(
    modifier
      .aspectRatio(ReelWindowLayout.AspectRatio)
      .clip(shape)
      .drawBehind {
        val position = played().coerceIn(0f, 1f)
        val mm = ReelWindowLayout.pxPerMm(size)
        drawRect(HardwareColors.reelGlass)
        clipRect {
          drawReel(
            center = ReelWindowLayout.supplyCenter(size),
            packRadius = TapeReels.supplyRadiusMm(position) * mm,
            hubRadius = TapeReels.HubRadiusMm * mm,
            turns = TapeReels.supplyTurns(position, runtime),
            blurred = winding,
            edgeWidth = edge.toPx(),
          )
          drawReel(
            center = ReelWindowLayout.takeUpCenter(size),
            packRadius = TapeReels.takeUpRadiusMm(position) * mm,
            hubRadius = TapeReels.HubRadiusMm * mm,
            turns = TapeReels.takeUpTurns(position, runtime),
            blurred = winding,
            edgeWidth = edge.toPx(),
          )
          drawRect(
            color = HardwareColors.shell,
            topLeft = Offset((size.width - ReelWindowLayout.DividerWidthMm * mm) / 2, 0f),
            size = Size(ReelWindowLayout.DividerWidthMm * mm, size.height),
          )
        }
        drawRect(HardwareColors.seam, style = Stroke(edge.toPx() * 2))
      },
  )
}
