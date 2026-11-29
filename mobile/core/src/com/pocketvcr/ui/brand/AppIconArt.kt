package com.pocketvcr.ui.brand

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.cassette.CassetteTopArt
import com.pocketvcr.ui.hardware.cassette.CassetteTopUnits

@Immutable
internal data class GroundBand(
  val color: Color,
  val start: Float = 0f,
  val end: Float = 1f,
)

/**
 * Keep in step with `brand/app-icons/recipes.json`, which `AppIconRecipesTest` checks.
 */
@Immutable
internal data class AppIconColors(
  val ground: List<GroundBand>,
  val outline: Color,
  val shadow: Color,
  val shell: Color = HardwareColors.shell,
  val raised: Color = HardwareColors.shellRaised,
  val detail: Color = HardwareColors.shellDetail,
  val emboss: Color = HardwareColors.shellEmboss,
  val seam: Color = HardwareColors.seam,
  val slot: Color = HardwareColors.slot,
  val pack: Color = HardwareColors.tapePack,
  val packEdge: Color = HardwareColors.tapePackEdge,
  val label: Color = HardwareColors.label,
  val stripe: Color = Palette.magenta,
  val accent: Color = Palette.yellow,
) {
  val hub: Color get() = HardwareColors.hub
  val marker: Color get() = HardwareColors.marker
}

private val StaffPickDoor = Color(0xFFE6BD00)
private val StaffPickRib = Color(0xFFC9A500)

private fun ground(color: Color) = listOf(GroundBand(color))

internal val AppIcon.colors: AppIconColors
  get() =
    when (this) {
      AppIcon.Rental -> {
        AppIconColors(
          ground = ground(Palette.tealLight),
          outline = Palette.ink,
          shadow = Palette.ink,
          shell = Palette.magenta,
          raised = Palette.magentaDeep,
          detail = Palette.magentaDeep,
          emboss = Palette.magentaLight,
          seam = Palette.ink,
          slot = Palette.ink,
          pack = Palette.yellow,
          packEdge = Palette.ink,
          stripe = Palette.teal,
          accent = Palette.yellow,
        )
      }
      AppIcon.BlankTape -> {
        AppIconColors(
          ground = ground(Palette.yellow),
          outline = Palette.inkDeep,
          shadow = Palette.magenta,
          stripe = Palette.teal,
          accent = Palette.magenta,
        )
      }
      AppIcon.Stripes -> {
        AppIconColors(
          ground =
            listOf(
              GroundBand(Palette.paper, 0f, 0.24f),
              GroundBand(Palette.yellow, 0.24f, 0.41f),
              GroundBand(Palette.magenta, 0.41f, 0.59f),
              GroundBand(Palette.tealLight, 0.59f, 0.76f),
              GroundBand(Palette.ink, 0.76f, 1f),
            ),
          outline = Palette.inkDeep,
          shadow = Palette.inkDeep,
        )
      }
      AppIcon.LateNight -> {
        AppIconColors(
          ground = ground(Palette.inkSoft),
          outline = Palette.paper,
          shadow = Palette.magenta,
          shell = Palette.tealLight,
          raised = Palette.teal,
          detail = Palette.teal,
          emboss = Palette.paper,
          seam = Palette.inkDeep,
          slot = Palette.inkDeep,
          pack = Palette.magenta,
          packEdge = Palette.inkDeep,
          stripe = Palette.magenta,
          accent = Palette.yellow,
        )
      }
      AppIcon.BlueScreen -> {
        AppIconColors(
          ground = ground(HardwareColors.blueScreen),
          outline = Palette.inkDeep,
          shadow = Palette.black,
          shell = Palette.paper,
          raised = Palette.white,
          detail = Palette.mutedOnInk,
          emboss = Palette.mutedOnPaper,
          seam = Palette.ink,
          slot = Palette.ink,
          label = Palette.white,
          stripe = HardwareColors.blueScreen,
          accent = Palette.magenta,
        )
      }
      AppIcon.StaffPick -> {
        AppIconColors(
          ground = ground(Palette.magenta),
          outline = Palette.ink,
          shadow = Palette.ink,
          shell = Palette.yellow,
          raised = StaffPickDoor,
          detail = StaffPickRib,
          emboss = Palette.ink,
          seam = Palette.ink,
          slot = Palette.ink,
          pack = Palette.tealLight,
          packEdge = Palette.ink,
          stripe = Palette.magenta,
          accent = Palette.teal,
        )
      }
    }

private object IconUnits {
  const val Canvas = 1024f
  val CassetteAt = Offset(143f, 303f)
  const val CassetteScale = 1.9f
  const val Outline = 7f
  const val ShadowOffset = 14f
  const val ShadowCorner = 15f
  const val SupplyPack = 52.7f
  const val TakeUpPack = 44.5f
  const val HubHole = 8.5f
  val SquiggleStarts = listOf(Offset(122f, 76f) to 6, Offset(122f, 96f) to 3)
  const val SquiggleHalfWave = 16f
  const val SquiggleRise = 13f
  const val SquiggleWidth = 4.5f
}

private class IconArt {
  val top = CassetteTopArt()
  val body: Path =
    Path().apply {
      addRoundRect(
        RoundRect(Rect(0f, 0f, CassetteTopUnits.Width, CassetteTopUnits.Height), CornerRadius(CassetteTopUnits.Corner)),
      )
    }
  val shadow: Path =
    Path().apply {
      addRoundRect(
        RoundRect(
          Rect(
            Offset(IconUnits.ShadowOffset, IconUnits.ShadowOffset),
            Size(CassetteTopUnits.Width, CassetteTopUnits.Height),
          ),
          CornerRadius(IconUnits.ShadowCorner),
        ),
      )
    }
  val squiggles: Path =
    Path().apply {
      IconUnits.SquiggleStarts.forEach { (start, halfWaves) ->
        moveTo(start.x, start.y)
        repeat(halfWaves) { index ->
          val rise = if (index % 2 == 0) -IconUnits.SquiggleRise else IconUnits.SquiggleRise
          relativeQuadraticTo(IconUnits.SquiggleHalfWave / 2, rise, IconUnits.SquiggleHalfWave, 0f)
        }
      }
    }
}

/**
 * Draws [icon] as the generator in `brand/README.md` draws it. It has no content description: its caller names the
 * icon.
 */
@Composable
internal fun AppIconArt(
  icon: AppIcon,
  modifier: Modifier = Modifier,
) {
  val colors = icon.colors
  Box(
    modifier.aspectRatio(1f).drawWithCache {
      val art = IconArt()
      onDrawBehind {
        drawGround(colors.ground)
        withTransform({
          scale(size.width / IconUnits.Canvas, size.width / IconUnits.Canvas, pivot = Offset.Zero)
          translate(IconUnits.CassetteAt.x, IconUnits.CassetteAt.y)
          scale(IconUnits.CassetteScale, IconUnits.CassetteScale, pivot = Offset.Zero)
        }) {
          drawIconCassette(art, colors)
        }
      }
    },
  )
}

private fun DrawScope.drawGround(bands: List<GroundBand>) {
  val across = size.width + size.height
  clipRect {
    bands.forEach { band ->
      val near = across * band.start
      val far = across * band.end
      val strip =
        Path().apply {
          moveTo(near, 0f)
          lineTo(far, 0f)
          lineTo(0f, far)
          lineTo(0f, near)
          close()
        }
      drawPath(strip, band.color)
    }
  }
}

private fun DrawScope.drawIconCassette(
  art: IconArt,
  colors: AppIconColors,
) {
  drawPath(art.shadow, colors.shadow)
  drawPath(art.body, colors.shell)
  drawLine(
    color = colors.raised,
    start = Offset(CassetteTopUnits.BevelInset, CassetteTopUnits.BevelY),
    end = Offset(CassetteTopUnits.Width - CassetteTopUnits.BevelInset, CassetteTopUnits.BevelY),
    strokeWidth = CassetteTopUnits.BevelWidth,
    cap = StrokeCap.Round,
  )
  CassetteTopUnits.Ribs.forEach { y ->
    drawLine(
      color = colors.detail,
      start = Offset(CassetteTopUnits.RibLeft, y),
      end = Offset(CassetteTopUnits.RibRight, y),
      strokeWidth = CassetteTopUnits.RibWidth,
      cap = StrokeCap.Round,
    )
  }
  drawIconDoor(art, colors)
  drawIconLabel(art, colors)
  drawIconReel(
    art.top.supplyWindow,
    CassetteTopUnits.SupplyCenter,
    IconUnits.SupplyPack,
    CassetteTopUnits.SupplyTicks,
    colors,
  )
  drawIconReel(
    art.top.takeUpWindow,
    CassetteTopUnits.TakeUpCenter,
    IconUnits.TakeUpPack,
    CassetteTopUnits.TakeUpTicks,
    colors,
  )
  drawPath(art.body, colors.outline, style = Stroke(IconUnits.Outline))
}

private fun DrawScope.drawIconDoor(
  art: IconArt,
  colors: AppIconColors,
) {
  val door = CassetteTopUnits.Door
  drawPath(art.top.door, colors.raised)
  drawLine(colors.seam, door.topLeft, door.topRight, strokeWidth = CassetteTopUnits.DoorSeamWidth)
  drawLine(
    color = colors.detail,
    start = Offset(door.left + CassetteTopUnits.DoorLineInset, CassetteTopUnits.DoorLineY),
    end = Offset(door.right - CassetteTopUnits.DoorLineInset, CassetteTopUnits.DoorLineY),
    strokeWidth = CassetteTopUnits.DoorLineWidth,
    cap = StrokeCap.Round,
  )
  drawPath(art.top.arrow, colors.emboss)
}

private fun DrawScope.drawIconLabel(
  art: IconArt,
  colors: AppIconColors,
) {
  val label = CassetteTopUnits.Label
  clipPath(art.top.label) {
    drawRect(colors.label, label.topLeft, label.size)
    drawRect(
      color = colors.stripe,
      topLeft = label.topLeft + Offset(0f, CassetteTopUnits.PrintRow),
      size = label.size.copy(height = CassetteTopUnits.SleeveLine),
    )
    drawRect(
      color = colors.accent,
      topLeft = label.topLeft + Offset(0f, CassetteTopUnits.AccentTop),
      size = label.size.copy(height = CassetteTopUnits.AccentHeight),
    )
    drawRect(
      color = colors.stripe,
      topLeft = label.topLeft + Offset(0f, CassetteTopUnits.StripeTop),
      size = label.size.copy(height = label.height - CassetteTopUnits.StripeTop),
    )
  }
  drawPath(art.squiggles, colors.marker, style = Stroke(IconUnits.SquiggleWidth, cap = StrokeCap.Round))
}

private fun DrawScope.drawIconReel(
  window: Path,
  center: Offset,
  packRadius: Float,
  ticks: List<Float>,
  colors: AppIconColors,
) {
  drawPath(window, colors.slot)
  clipPath(window) {
    drawCircle(colors.packEdge, packRadius + CassetteTopUnits.PackEdgeWidth, center)
    drawCircle(colors.pack, packRadius, center)
    drawCircle(colors.hub, CassetteTopUnits.HubRadius, center)
    drawCircle(colors.slot, IconUnits.HubHole, center)
    ticks.forEach { left ->
      drawRect(
        color = colors.hub,
        topLeft = Offset(left, center.y - CassetteTopUnits.TickHeight / 2),
        size = Size(CassetteTopUnits.TickWidth, CassetteTopUnits.TickHeight),
      )
    }
  }
  drawPath(window, colors.raised, style = Stroke(CassetteTopUnits.WindowRing))
}

private class AppIconArtProvider : PreviewParameterProvider<AppIcon> {
  override val values = AppIcon.entries.asSequence()
}

@Preview
@Composable
private fun AppIconArtPreview(
  @PreviewParameter(AppIconArtProvider::class) icon: AppIcon,
) {
  PreviewTheme(ground = Ground.Counter, fillWindow = false) {
    AppIconArt(icon, Modifier.padding(Theme.spacing.md).size(Theme.sizes.appIconTile))
  }
}
