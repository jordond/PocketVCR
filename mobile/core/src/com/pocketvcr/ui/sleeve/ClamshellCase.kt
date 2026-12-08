package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.StickerSize
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.ui.drawing.centeredRect
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.cassette.CassetteView
import com.pocketvcr.ui.hardware.television.BlueScreen
import kotlin.math.roundToInt

// Measures from the design, in units of a case 176 wide and 272 tall.
private const val Wide = 176f
private const val Tall = 272f

/**
 * Gives the shut case's width for its height.
 */
internal const val ClamshellAspectRatio: Float = Wide / Tall

private const val CornerPercent = 14f / Wide * 100f
private const val InsertMargin = 15f / Tall
private const val InsertEnd = 10f / Wide
private const val InsertCorner = 6f / Wide
private const val WrapSpine = 15f / Wide
private const val TrayInset = 7f / Wide
private const val SpineWide = 24f / Wide
private const val CapTall = 14f / Tall

// Of the tray's height, so a few units of moulding show round the tape.
private const val TapeInTray = 242f / Tall

private const val StickerTiltDegrees = 12f

/**
 * Draws the members' plastic case shut: the tape's print as an insert under a clear wrap that also covers the spine.
 * Its width follows its height ([ClamshellAspectRatio]); the caller sizes it. The tape is hidden.
 *
 * A tape that is not [available] has an empty, colourless insert with "Missing" in place of the duration, as a
 * sleeve does. [elevation] draws the case's magenta shadow; pass none where the caller draws a pressable one with
 * [rememberClamshellShape].
 */
@Composable
internal fun ClamshellCase(
  name: String,
  secondLine: String,
  duration: String,
  sleeveColor: SleeveColor,
  modifier: Modifier = Modifier,
  available: Boolean = true,
  focused: Boolean = false,
  sticker: String? = null,
  more: SleeveMore = SleeveMore.None,
  style: SleeveStyle = SleeveStyle.Plain,
  stickers: List<LabelSticker> = emptyList(),
  blocks: List<SleeveBlock>? = null,
  secondLineDanger: Boolean = false,
  durationDanger: Boolean = false,
  elevation: Dp = Theme.elevation.md,
  onWindowBounds: ((Rect) -> Unit)? = null,
  thumbnail: (@Composable () -> Unit)? = null,
) {
  // The case and its print keep their colours on any ground.
  ProvideGround(Ground.Paper) {
    val colors = Theme.colors
    val shape = rememberClamshellShape()
    BoxWithConstraints(
      modifier.offsetShadow(elevation, shape, colors.primary),
    ) {
      val unit = maxWidth / Wide
      val spine = maxWidth * WrapSpine
      val margin = maxHeight * InsertMargin
      val end = maxWidth * InsertEnd
      val outline = Theme.borders.regular
      val marginPx = with(LocalDensity.current) { margin.toPx() }
      Latch(unit, outline)
      Box(
        Modifier
          .fillMaxSize()
          .background(HardwareColors.caseBody, shape)
          .drawBehind { drawStuds(size.width / Wide) },
      ) {
        SleeveFace(
          name = name,
          secondLine = secondLine,
          duration = duration,
          sleeveColor = sleeveColor,
          available = available,
          focused = false,
          sticker = null,
          more = SleeveMore.None,
          style = style,
          stickers = stickers,
          blocks = blocks,
          secondLineDanger = secondLineDanger,
          durationDanger = durationDanger,
          thumbnail = thumbnail,
          shape = remember { RoundedCornerShape(topEnd = InsertCorner * 100f, bottomEnd = InsertCorner * 100f) },
          spine = spine,
          // From the insert's top left, so moved down by the margin above it to read from the case's.
          onWindowBounds = onWindowBounds?.let { report -> { window -> report(window.translate(0f, marginPx)) } },
          modifier =
            Modifier
              .fillMaxSize()
              .padding(vertical = margin)
              .padding(end = end),
        )
        Box(
          Modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
            .drawBehind { drawWrap(size.width / Wide, size.height / Tall) },
        )
        OutlineOverlay(shape = shape, color = if (focused) colors.focusRing else colors.outline, width = outline)
      }
      if (more != SleeveMore.None) {
        val button = more as? SleeveMore.Button
        MoreButton(onClick = button?.onClick, modifier = button?.modifier ?: Modifier)
      }
      if (sticker != null) {
        Sticker(
          text = sticker,
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .offset(x = Theme.spacing.sm, y = -Theme.spacing.sm),
          tiltDegrees = StickerTiltDegrees,
          size = StickerSize.Small,
        )
      }
    }
  }
}

/**
 * Draws a [print] in the shut case, as the label maker and the takeover show it. [onWindowBounds] gets the picture
 * window in pixels from the case's top left, whatever the case is scaled by.
 */
@Composable
internal fun ClamshellCase(
  print: SleevePrint,
  modifier: Modifier = Modifier,
  elevation: Dp = Theme.elevation.md,
  more: SleeveMore = SleeveMore.Glyph,
  onWindowBounds: ((Rect) -> Unit)? = null,
  thumbnail: (@Composable () -> Unit)? = null,
) {
  ClamshellCase(
    name = print.name,
    secondLine = print.secondLine,
    duration = print.duration,
    sleeveColor = print.sleeveColor,
    modifier = modifier,
    more = more,
    style = print.style,
    stickers = print.stickers,
    blocks = print.blocks,
    secondLineDanger = print.secondLineDanger,
    durationDanger = print.durationDanger,
    elevation = elevation,
    onWindowBounds = onWindowBounds,
    thumbnail = thumbnail,
  )
}

/**
 * Gives the shut case's outline, for a shadow drawn round it.
 */
@Composable
internal fun rememberClamshellShape(): Shape = remember { RoundedCornerShape(CornerSize(CornerPercent.roundToInt())) }

/**
 * Gives the open tray's outline, square on its hinge side, for a shadow drawn round [ClamshellTray].
 */
@Composable
internal fun rememberClamshellTrayShape(): Shape =
  remember {
    val corner = CornerSize(CornerPercent.roundToInt())
    RoundedCornerShape(topStart = CornerSize(0), topEnd = corner, bottomEnd = corner, bottomStart = CornerSize(0))
  }

/**
 * Draws the case open flat: the inside of the lid, the spine and the tray, with the tape on end on its hub posts.
 * Its width follows its height, as two cases and a spine wide.
 */
@Composable
internal fun ClamshellOpen(
  label: String,
  sleeveColor: SleeveColor,
  modifier: Modifier = Modifier,
  style: SleeveStyle = SleeveStyle.Plain,
) {
  val band = remember(style, sleeveColor) { style.ink(sleeveColor)?.body ?: sleeveColor.fill }
  val outline = Ground.Paper.colors.outline
  val border = Theme.borders.regular
  BoxWithConstraints(modifier.aspectRatio(ClamshellAspectRatio * (2f + SpineWide))) {
    val caseWidth = maxWidth / (2f + SpineWide)
    Row(Modifier.fillMaxSize()) {
      ClamshellLid(Modifier.width(caseWidth).fillMaxHeight())
      Box(
        Modifier
          .width(caseWidth * SpineWide)
          .fillMaxHeight()
          .drawBehind { drawSpine(band, outline, border.toPx()) },
      )
      ClamshellTapeTray(label, sleeveColor, Modifier.width(caseWidth).fillMaxHeight())
    }
  }
}

/**
 * Draws the tray alone with the tape labelled [label] on end on its hub posts. Give it the shut case's size.
 */
@Composable
internal fun ClamshellTapeTray(
  label: String,
  sleeveColor: SleeveColor,
  modifier: Modifier = Modifier,
) {
  ClamshellTray(modifier) {
    val long = maxHeight * TapeInTray
    val short = long / CassetteAspect
    Cassette(
      label = label,
      sleeveColor = sleeveColor,
      modifier =
        Modifier
          .align(Alignment.Center)
          .requiredSize(long, short)
          .graphicsLayer { rotationZ = CassetteOnEndDegrees },
    )
  }
}

private val CassetteAspect = CassetteView.Top.aspectRatio

/**
 * Gives where the tape stands on end in the open tray of a [case] the size of the shut one, centred on its posts.
 */
internal fun clamshellTape(case: Rect): Rect {
  val long = case.height * TapeInTray
  return centeredRect(case.center, long / CassetteAspect, long)
}

/**
 * Draws the inside of the lid alone: plain moulding, hinged on its right.
 */
@Composable
internal fun ClamshellLid(modifier: Modifier = Modifier) {
  // The case keeps its colours on any ground.
  val outline = Ground.Paper.colors.outline
  val border = Theme.borders.regular
  Box(
    modifier.drawBehind {
      val unit = size.width / Wide
      val corner = CornerRadius(CornerPercent / 100f * size.width)
      drawHalf(corner, hingeOnRight = true, outline, border.toPx())
      val inset = Rect(16f * unit, 16f * unit, size.width - 12f * unit, size.height - 16f * unit)
      drawRoundRect(HardwareColors.caseTray, inset.topLeft, inset.size, CornerRadius(6f * unit))
      drawRoundRect(
        HardwareColors.caseMould,
        inset.topLeft,
        inset.size,
        CornerRadius(6f * unit),
        style =
          Stroke(2f * unit),
      )
      val mark = Rect(40f * unit, size.height * 110f / Tall, size.width - 36f * unit, size.height * 150f / Tall)
      drawRoundRect(
        HardwareColors.caseMould,
        mark.topLeft,
        mark.size,
        CornerRadius(4f * unit),
        style = Stroke(2f * unit),
      )
    },
  )
}

/**
 * Draws the tray alone, hinged on its left, with [content] on it: the tape the hub posts hold.
 */
@Composable
internal fun ClamshellTray(
  modifier: Modifier = Modifier,
  content: @Composable BoxWithConstraintsScope.() -> Unit = {},
) {
  val outline = Ground.Paper.colors.outline
  val border = Theme.borders.regular
  BoxWithConstraints(
    modifier.drawBehind {
      val unit = size.width / Wide
      val corner = CornerRadius(CornerPercent / 100f * size.width)
      drawHalf(corner, hingeOnRight = false, outline, border.toPx())
      val inset = TrayInset * size.width
      val tray = Rect(inset, inset, size.width - inset, size.height - inset)
      drawRoundRect(HardwareColors.caseTray, tray.topLeft, tray.size, CornerRadius(8f * unit))
      drawRoundRect(HardwareColors.caseRim, tray.topLeft, tray.size, CornerRadius(8f * unit), style = Stroke(2f * unit))
      val cut = Size(14f * unit, 42f * unit)
      val cutTop = size.height / 2f - cut.height / 2f
      drawOval(HardwareColors.caseMould, Offset(6f * unit, cutTop), cut)
      drawOval(HardwareColors.caseMould, Offset(size.width - 6f * unit - cut.width, cutTop), cut)
      val post = 9f * unit
      drawCircle(HardwareColors.caseMould, post, Offset(size.width / 2f, size.height * 0.36f))
      drawCircle(HardwareColors.caseMould, post, Offset(size.width / 2f, size.height * 0.64f))
    },
    content = content,
  )
}

@Composable
private fun Latch(
  unit: Dp,
  outline: Dp,
) {
  val shape = remember(unit) { RoundedCornerShape(topEnd = unit * 7f, bottomEnd = unit * 7f) }
  Box(Modifier.fillMaxSize()) {
    val height = unit * 40f
    Box(
      Modifier
        .align(Alignment.CenterEnd)
        .offset(x = unit * 9f)
        .requiredSize(unit * 14f, height)
        .background(HardwareColors.caseBody, shape),
    ) {
      OutlineOverlay(shape = shape, width = outline)
    }
  }
}

private fun DrawScope.drawStuds(unit: Float) {
  val stud = Size(16f * unit, 5f * unit)
  val radius = CornerRadius(3f * unit)
  val left = 30f * unit
  val right = size.width - left - stud.width
  val top = 6f * unit
  val bottom = size.height - top - stud.height
  listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom)).forEach {
    drawRoundRect(HardwareColors.caseMould, it, stud, radius)
  }
}

/**
 * Draws over the insert: the clear wrap's rim round it, the wrap's open edge in the top margin, and the glints.
 */
private fun DrawScope.drawWrap(
  unit: Float,
  tallUnit: Float,
) {
  val line = 2f * unit
  val rim =
    Path().apply {
      val top = 18f * tallUnit
      val bottom = size.height - 18f * tallUnit
      val right = size.width - 13f * unit
      val corner = 5f * unit
      moveTo(3f * unit, top)
      lineTo(right - corner, top)
      quadraticTo(right, top, right, top + corner)
      lineTo(right, bottom - corner)
      quadraticTo(right, bottom, right - corner, bottom)
      lineTo(3f * unit, bottom)
    }
  drawPath(rim, HardwareColors.caseRim, style = Stroke(line))
  drawRect(
    HardwareColors.caseWrap,
    topLeft = Offset(22f * unit, 12f * tallUnit - line / 2f),
    size = Size(size.width - 44f * unit, line),
  )
  Glints.forEach { glint ->
    val box =
      Rect(
        glint.x * unit,
        glint.y * tallUnit,
        (glint.x + glint.width) * unit,
        glint.y * tallUnit + glint.height * unit,
      )
    rotate(GlintDegrees, box.center) {
      drawRect(HardwareColors.caseGlint, box.topLeft, box.size, alpha = GlintAlpha)
    }
  }
}

private class Glint(
  val x: Float,
  val y: Float,
  val width: Float,
  val height: Float,
)

private val Glints =
  listOf(
    Glint(102f, 26f, 7f, 96f),
    Glint(118f, 40f, 3f, 58f),
    Glint(40f, 196f, 3f, 36f),
  )

private const val GlintDegrees = 24f

// Lets the print show through, as it does under clear plastic.
private const val GlintAlpha = 0.7f

/**
 * Draws one half of the open case, with the rounded corners away from the hinge.
 */
private fun DrawScope.drawHalf(
  corner: CornerRadius,
  hingeOnRight: Boolean,
  outline: Color,
  border: Float,
) {
  val path =
    Path().apply {
      addRoundRect(
        RoundRect(
          rect = Rect(Offset.Zero, size),
          topLeft = if (hingeOnRight) corner else CornerRadius.Zero,
          bottomLeft = if (hingeOnRight) corner else CornerRadius.Zero,
          topRight = if (hingeOnRight) CornerRadius.Zero else corner,
          bottomRight = if (hingeOnRight) CornerRadius.Zero else corner,
        ),
      )
    }
  drawPath(path, HardwareColors.caseBody)
  drawContext.canvas.save()
  drawContext.canvas.clipPath(path)
  drawPath(path, outline, style = Stroke(border * 2f))
  drawContext.canvas.restore()
}

private fun DrawScope.drawSpine(
  band: Color,
  outline: Color,
  border: Float,
) {
  val cap = size.height * CapTall
  drawRect(HardwareColors.caseBody)
  drawRect(band, topLeft = Offset(0f, cap), size = Size(size.width, size.height - 2f * cap))
  drawRect(SpineShadeOver, topLeft = Offset(0f, cap), size = Size(size.width, size.height - 2f * cap))
  drawRect(outline, topLeft = Offset(0f, cap - border / 2f), size = Size(size.width, border))
  drawRect(outline, topLeft = Offset(0f, size.height - cap - border / 2f), size = Size(size.width, border))
  drawRect(outline, size = Size(size.width, border))
  drawRect(outline, topLeft = Offset(0f, size.height - border), size = Size(size.width, border))
}

private val SpineShadeOver = Color.Black.copy(alpha = 0.14f)

private class PreviewCase(
  val name: String,
  val style: SleeveStyle = SleeveStyle.Plain,
  val sleeveColor: SleeveColor = SleeveColor.Magenta,
  val available: Boolean = true,
  val sticker: String? = null,
)

private class ClamshellCaseProvider : PreviewParameterProvider<PreviewCase> {
  override val values =
    SleeveStyle.entries.asSequence().map { PreviewCase("Lake weekend", style = it) } +
      sequenceOf(
        PreviewCase("Mar 2, 2023", available = false),
        PreviewCase("Road trip", sleeveColor = SleeveColor.Teal, sticker = "New"),
        PreviewCase("Grandma and grandpa anniversary", sleeveColor = SleeveColor.InkSoft),
      )
}

@Composable
private fun ClamshellSample(case: PreviewCase) {
  val height = Theme.sizes.sleeveSample * SleeveHeightForWidth
  ClamshellCase(
    name = case.name,
    secondLine = "Aug 14, 2024",
    duration = "31 sec",
    sleeveColor = case.sleeveColor,
    modifier = Modifier.padding(Theme.spacing.lg).requiredSize(height * ClamshellAspectRatio, height),
    available = case.available,
    sticker = case.sticker,
    more = SleeveMore.Glyph,
    style = case.style,
    stickers = LabelSticker.of(case.style).take(2),
    thumbnail = { BlueScreen() },
  )
}

@Preview
@Composable
private fun ClamshellCasePreview(
  @PreviewParameter(ClamshellCaseProvider::class) case: PreviewCase,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { ClamshellSample(case) }
}

@LargeTextPreview
@Composable
private fun ClamshellCaseLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    ClamshellSample(PreviewCase("Grandma and grandpa anniversary", sleeveColor = SleeveColor.InkSoft))
  }
}

@Preview
@Composable
private fun ClamshellOpenPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    ClamshellOpen(
      label = "Lake weekend",
      sleeveColor = SleeveColor.Teal,
      modifier = Modifier.padding(Theme.spacing.lg).width(360.dp),
    )
  }
}

@Preview
@Composable
private fun ClamshellLidPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    ClamshellLid(Modifier.padding(Theme.spacing.lg).requiredSize(176.dp, 272.dp))
  }
}
