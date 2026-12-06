package com.pocketvcr.ui.hardware.deck

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_well_empty
import com.pocketvcr.ui.hardware.DeckSkin
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.WellCover
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.cassette.CassetteCorner
import com.pocketvcr.ui.hardware.cassette.CassetteHubs
import com.pocketvcr.ui.hardware.cassette.CassetteView
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Draws the well 326 by 181, holding a cassette 300 wide at (13, 8).
 */
internal const val WellAspect = 326f / 181f
internal const val CassetteInWell = 300f / 326f
internal const val CassetteLeftInWell = 13f / 326f
internal const val CassetteTopInWell = 8f / 181f
private const val SpindleRadius = 10f / 300f
private const val SpindleCoreRadius = 4f / 300f
private const val CarriageEdge = 2.5f
private val CarriageClunk = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)
private const val FlapEdge = 4f
private const val ShutterEdge = 3f
private const val DoorFrame = 3f
private const val LatchWidth = 2.5f
private const val LatchHeight = 30f / 182f

// A side load's gate stands on the well's left edge and lifts from its foot, leaving this much of it showing.
private const val GateWidth = 14f / 326f
private const val GateRaised = 0.12f
private const val SideGlareCenter = 210f / 326f
private const val SideGlareWidth = 5f / 326f

// The centre and the width of each glint, in shares of the well's width.
private val LidGlints = listOf(77f / 326f to 34f / 326f, 110.5f / 326f to 9f / 326f)
private const val LidGlintCenterY = 100f / 181f
private val LidGlintReach = Offset(75f / 326f, -141f / 326f)

/**
 * Gives how far up a carriage rests while its lid is open, which is where the takeover lays the cassette on it.
 */
@Composable
internal fun deckCarriageRise(): Dp = Theme.spacing.sm

/**
 * Lays out the cassette's place whether or not one is there, so the takeover can be told where to land it.
 */
@Composable
internal fun DeckWell(
  tape: DeckTape?,
  lid: () -> Float,
  skin: DeckSkin,
  onCassettePlaced: (LayoutCoordinates) -> Unit,
  modifier: Modifier = Modifier,
) {
  val frame = Theme.borders.thin
  val shape = Theme.shapes.xs
  val rise = deckCarriageRise()
  val emptyDescription = stringResource(Res.string.deck_well_empty)

  Box(
    modifier =
      modifier
        .clip(shape)
        .background(HardwareColors.slot)
        .then(
          if (tape == null) {
            Modifier.semantics { contentDescription = emptyDescription }
          } else {
            Modifier
          },
        ).drawWithContent {
          val shut = lid().coerceIn(0f, 1f)
          // A carriage rests popped up and clunks down as its lid shuts, a little past its place and
          // back. Only the drawing moves, so the cassette's place is where the takeover is told it is.
          val lift = if (skin.cover == WellCover.Carriage) rise.toPx() * (1f - CarriageClunk.transform(shut)) else 0f
          translate(top = -lift) {
            this@drawWithContent.drawContent()
            drawCover(skin, shut, frame.toPx())
          }
          drawOutline(
            outline = shape.createOutline(size, layoutDirection, this),
            color = skin.wellFrame,
            style = Stroke(frame.toPx() * 2),
          )
        },
  ) {
    Box(
      Modifier
        .cassettePlace()
        .onGloballyPositioned(onCassettePlaced)
        .then(if (tape == null) Modifier.drawBehind { drawEmptyPlace(frame.toPx()) } else Modifier),
    ) {
      if (tape != null) {
        Cassette(
          label = tape.label,
          sleeveColor = tape.sleeveColor,
          played = tape.played,
          runtime = tape.runtime,
          reels = tape.reels,
          seated = true,
        )
      }
    }
  }
}

private fun Modifier.cassettePlace(): Modifier =
  layout { measurable, constraints ->
    val width = (constraints.maxWidth * CassetteInWell).roundToInt()
    val height = (width / CassetteView.Top.aspectRatio).roundToInt()
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(constraints.maxWidth, constraints.maxHeight) {
      placeable.place(
        (constraints.maxWidth * CassetteLeftInWell).roundToInt(),
        (constraints.maxHeight * CassetteTopInWell).roundToInt(),
      )
    }
  }

private fun DrawScope.drawEmptyPlace(stroke: Float) {
  drawRoundRect(
    color = HardwareColors.shellRaised,
    cornerRadius = CornerRadius(CassetteCorner * size.width),
    style = Stroke(stroke),
  )
  CassetteHubs.toList().forEach { hub ->
    val center = Offset(hub.x * size.width, hub.y * size.height)
    drawCircle(HardwareColors.hub, SpindleRadius * size.width, center)
    drawCircle(HardwareColors.slot, SpindleCoreRadius * size.width, center)
  }
}

// [shut] runs from 0 to 1.
private fun DrawScope.drawCover(
  skin: DeckSkin,
  shut: Float,
  frame: Float,
) {
  when (skin.cover) {
    WellCover.Lid -> {
      drawLid(shut, HardwareColors.lidSmoke, skin.wellFrame, frame)
    }
    WellCover.Carriage -> {
      drawLid(shut, HardwareColors.carriageSmoke, skin.wellFrame, frame * CarriageEdge)
    }
    WellCover.Flap -> {
      // A tinted window whose flap lifts from its top edge, with a solid strip along its foot.
      drawLid(shut, HardwareColors.windowTint, skin.flapEdge, frame * FlapEdge)
    }
    WellCover.Door -> {
      if (shut > 0f) {
        scale(scaleX = shut, scaleY = 1f, pivot = Offset.Zero) { drawCamcorderDoor(skin.wellFrame, frame) }
      }
    }
    WellCover.Shutter -> {
      clipRect {
        translate(top = -size.height * (1f - shut)) {
          drawGlass(HardwareColors.shutterSmoke)
          drawEdge(skin.bevel, frame * ShutterEdge)
        }
      }
    }
    WellCover.Side -> {
      drawSideWindow(shut, skin.bevel, frame)
    }
  }
}

// The window stays put: the tape slides in behind it from the left, under the gate, which drops as the lid shuts.
private fun DrawScope.drawSideWindow(
  shut: Float,
  gateColor: Color,
  frame: Float,
) {
  drawGlass(HardwareColors.lidSmoke)
  clipRect {
    val middle = Offset(SideGlareCenter * size.width, LidGlintCenterY * size.height)
    val reach = LidGlintReach * size.width
    drawLine(
      color = HardwareColors.glare,
      start = middle - reach,
      end = middle + reach,
      strokeWidth = SideGlareWidth * size.width,
    )
  }
  val gate = Size(GateWidth * size.width, size.height * (GateRaised + (1f - GateRaised) * shut))
  drawRect(gateColor, size = gate)
  drawRect(
    HardwareColors.shellOutline,
    topLeft = Offset(frame / 2, frame / 2),
    size = Size(gate.width - frame, gate.height - frame),
    style = Stroke(frame),
  )
}

private fun DrawScope.drawCamcorderDoor(
  frameColor: Color,
  frame: Float,
) {
  drawGlass(HardwareColors.doorSmoke)
  val border = frame * DoorFrame
  drawRect(
    frameColor,
    topLeft = Offset(border / 2, border / 2),
    size = Size(size.width - border, size.height - border),
    style = Stroke(border),
  )
  drawRect(HardwareColors.shellOutline, style = Stroke(frame))
  val latch = Size(frame * LatchWidth, size.height * LatchHeight)
  drawRoundRect(
    color = HardwareColors.shellEmboss,
    topLeft = Offset(size.width - frame - latch.width, (size.height - latch.height) / 2),
    size = latch,
    cornerRadius = CornerRadius(frame),
  )
}

// Hinged at the rear edge, which is the top. [shut] runs from 0 to 1.
private fun DrawScope.drawLid(
  shut: Float,
  smoke: Color,
  edge: Color,
  edgeWidth: Float,
) {
  if (shut <= 0f) return
  scale(scaleX = 1f, scaleY = shut, pivot = Offset.Zero) {
    drawGlass(smoke)
    drawEdge(edge, edgeWidth)
  }
}

private fun DrawScope.drawGlass(smoke: Color) {
  drawRect(smoke)
  clipRect {
    LidGlints.forEach { (center, width) ->
      val middle = Offset(center * size.width, LidGlintCenterY * size.height)
      val reach = LidGlintReach * size.width
      drawLine(
        color = HardwareColors.lidGlint,
        start = middle - reach,
        end = middle + reach,
        strokeWidth = width * size.width,
      )
    }
  }
}

private fun DrawScope.drawEdge(
  color: Color,
  width: Float,
) {
  drawRect(color, topLeft = Offset(0f, size.height - width), size = Size(size.width, width))
}
