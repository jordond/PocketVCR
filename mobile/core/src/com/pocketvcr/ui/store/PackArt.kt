package com.pocketvcr.ui.store

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.HardwareColors

internal val PackKind.artColor: Color
  get() =
    when (this) {
      PackKind.Decks -> Palette.teal
      PackKind.Formats -> Palette.inkSoft
      PackKind.Sleeves -> Palette.yellow
      PackKind.Sounds -> Palette.magenta
    }

private const val GridWidth = 168f
private const val GridHeight = 84f
private const val Line = 2f
private val SoundBars = listOf(16f, 34f, 52f, 26f, 44f, 20f, 36f, 12f)
private const val TallestSoundBar = 2

/**
 * Draws on a 168 by 84 grid that fills the panel's height.
 */
@Composable
internal fun PackArt(
  kind: PackKind,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier.fillMaxHeight().aspectRatio(GridWidth / GridHeight)) {
    val unit = size.width / GridWidth
    when (kind) {
      PackKind.Decks -> decks(unit)
      PackKind.Formats -> formats(unit)
      PackKind.Sleeves -> sleeves(unit)
      PackKind.Sounds -> sounds(unit)
    }
  }
}

private fun DrawScope.outlined(
  fill: Color,
  x: Float,
  y: Float,
  width: Float,
  height: Float,
  unit: Float,
  radius: Float = 3f,
  outline: Color = Palette.ink,
) {
  val topLeft = Offset(x * unit, y * unit)
  val area = Size(width * unit, height * unit)
  val corner = CornerRadius(radius * unit)
  drawRoundRect(fill, topLeft, area, corner)
  drawRoundRect(outline, topLeft, area, corner, style = Stroke(Line * unit))
}

private fun DrawScope.decks(unit: Float) {
  outlined(Palette.paper, x = 57f, y = 14f, width = 54f, height = 40f, unit = unit, radius = 7f)
  drawRoundRect(
    HardwareColors.blueScreen,
    Offset(62f * unit, 19f * unit),
    Size(44f * unit, 25f * unit),
    CornerRadius(4f * unit),
  )
  outlined(HardwareColors.deckFace, x = 57f, y = 59f, width = 54f, height = 11f, unit = unit)
}

private fun DrawScope.formats(unit: Float) {
  listOf(29f to Palette.tealLight, 87f to Palette.mutedOnInk).forEach { (x, picture) ->
    outlined(picture, x = x, y = 22f, width = 52f, height = 39f, unit = unit, radius = 0f, outline = Palette.paper)
    drawRect(Palette.ink, Offset(x * unit, 48f * unit), Size(52f * unit, 6f * unit))
  }
}

private fun DrawScope.sleeves(unit: Float) {
  listOf(
    Triple(19f, Palette.inkDeep, Palette.magenta),
    Triple(65f, Palette.white, Palette.teal),
    Triple(111f, Palette.tealLight, Palette.magenta),
  ).forEach { (x, sleeve, band) ->
    outlined(sleeve, x = x, y = 14f, width = 38f, height = 56f, unit = unit)
    drawRect(band, Offset((x + Line) * unit, 49f * unit), Size((38f - Line * 2) * unit, 7f * unit))
  }
}

private fun DrawScope.sounds(unit: Float) {
  val barWidth = 7f
  val gap = 5f
  val start = (GridWidth - (SoundBars.size * barWidth + (SoundBars.size - 1) * gap)) / 2
  SoundBars.forEachIndexed { index, height ->
    drawRect(
      if (index == TallestSoundBar) Palette.yellow else Palette.white,
      Offset((start + index * (barWidth + gap)) * unit, (GridHeight - height) / 2 * unit),
      Size(barWidth * unit, height * unit),
    )
  }
}

/**
 * Gives the side of a pack thumbnail's square, in its units.
 */
internal const val PackThumbGrid = 66f
private const val ThumbRadius = 4f
private val ThumbSoundBars = listOf(14f, 30f, 44f, 22f, 36f, 12f)
private const val ThumbAccentBar = 2
private const val ThumbDeckMargin = 0.1f

internal class ThumbColors(
  val ground: Color,
  val body: Color,
  val accent: Color,
)

internal val Pack.thumb: ThumbColors
  get() =
    when (this) {
      Pack.Rental -> ThumbColors(Palette.ink, HardwareColors.televisionBody, HardwareColors.shellEmboss)
      Pack.RecRoom -> ThumbColors(Palette.yellow, HardwareColors.cabinetGrain, HardwareColors.silver)
      Pack.Combo -> ThumbColors(Palette.teal, HardwareColors.beige, HardwareColors.shell)
      Pack.Camcorder -> ThumbColors(Palette.magenta, HardwareColors.shell, HardwareColors.shellDetail)
      Pack.EditBay -> ThumbColors(Palette.inkSoft, HardwareColors.studioGrey, HardwareColors.studioPanel)
      Pack.MembersDeck -> ThumbColors(Palette.ink, HardwareColors.goldFace, HardwareColors.goldGlow)
      Pack.Vhs -> ThumbColors(Palette.ink, Palette.tealLight, Palette.teal)
      Pack.Betamax -> ThumbColors(Palette.ink, Palette.mutedOnInk, Palette.inkSoft)
      Pack.Hi8 -> ThumbColors(Palette.ink, Palette.yellow, Palette.magentaLight)
      Pack.Cctv -> ThumbColors(Palette.ink, HardwareColors.panelPrint, HardwareColors.shellDetail)
      Pack.Broadcast -> ThumbColors(Palette.ink, Palette.magenta, Palette.yellow)
      Pack.PlainSleeves -> ThumbColors(Palette.paper, Palette.white, Palette.magenta)
      Pack.HorrorSleeves -> ThumbColors(Palette.magenta, Palette.inkDeep, Palette.magentaLight)
      Pack.ActionSleeves -> ThumbColors(Palette.ink, Palette.yellow, Palette.ink)
      Pack.WorkoutSleeves -> ThumbColors(Palette.yellow, Palette.tealLight, Palette.magenta)
      Pack.WeddingSleeves -> ThumbColors(Palette.tealLight, Palette.white, Palette.magentaLight)
      Pack.MembersCase -> ThumbColors(Palette.magenta, HardwareColors.caseBody, HardwareColors.caseRim)
      Pack.RentalSounds -> ThumbColors(Palette.ink, Palette.paper, Palette.yellow)
      Pack.TopLoaderSounds -> ThumbColors(Palette.yellow, Palette.ink, Palette.magenta)
      Pack.ComboSounds -> ThumbColors(Palette.teal, Palette.white, Palette.yellow)
      Pack.CamcorderSounds -> ThumbColors(Palette.magenta, Palette.white, Palette.yellow)
      Pack.EditBaySounds -> ThumbColors(Palette.inkSoft, Palette.paper, Palette.tealLight)
    }

/**
 * Frames the pack's art on its ground. A deck pack shows its own deck.
 */
@Composable
internal fun PackThumb(
  pack: Pack,
  modifier: Modifier = Modifier,
) {
  val colors = pack.thumb
  val deck = pack.deckStyle
  BoxWithConstraints(
    modifier.aspectRatio(1f).drawWithContent {
      val unit = size.width / PackThumbGrid
      val corner = CornerRadius(ThumbRadius * unit)
      drawRoundRect(colors.ground, cornerRadius = corner)
      drawContent()
      val inset = Line * unit / 2
      drawRoundRect(
        Palette.ink,
        Offset(inset, inset),
        Size(size.width - inset * 2, size.height - inset * 2),
        corner,
        style = Stroke(Line * unit),
      )
    },
    contentAlignment = Alignment.Center,
  ) {
    if (deck != null) {
      PackDeck(deck, Modifier.fillMaxSize().padding(maxWidth * ThumbDeckMargin))
    } else {
      Canvas(Modifier.fillMaxSize()) { packThumbArt(pack.kind, colors, size.width / PackThumbGrid) }
    }
  }
}

/**
 * Draws on the thumbnail's [PackThumbGrid] square with its top left at the origin, and no panel behind it.
 */
internal fun DrawScope.packThumbArt(
  kind: PackKind,
  colors: ThumbColors,
  unit: Float,
) {
  when (kind) {
    // PackDeck draws a deck pack's own deck.
    PackKind.Decks -> Unit
    PackKind.Formats -> formatThumb(colors, unit)
    PackKind.Sleeves -> sleeveThumb(colors, unit)
    PackKind.Sounds -> soundThumb(colors, unit)
  }
}

private fun DrawScope.formatThumb(
  colors: ThumbColors,
  unit: Float,
) {
  drawRect(colors.body, Offset(Line * unit, Line * unit), Size(62f * unit, 38f * unit))
  drawRect(colors.accent, Offset(Line * unit, 40f * unit), Size(62f * unit, 24f * unit))
  drawCircle(Palette.white, 6f * unit, Offset(46f * unit, 18f * unit))
  drawRect(Palette.ink, Offset(Line * unit, 50f * unit), Size(62f * unit, 4f * unit))
}

private fun DrawScope.sleeveThumb(
  colors: ThumbColors,
  unit: Float,
) {
  outlined(colors.body, x = 16f, y = 8f, width = 34f, height = 50f, unit = unit)
  drawRect(colors.accent, Offset((16f + Line) * unit, 41f * unit), Size((34f - Line * 2) * unit, 7f * unit))
}

private fun DrawScope.soundThumb(
  colors: ThumbColors,
  unit: Float,
) {
  val barWidth = 6f
  val gap = 4f
  val start = (PackThumbGrid - (ThumbSoundBars.size * barWidth + (ThumbSoundBars.size - 1) * gap)) / 2
  ThumbSoundBars.forEachIndexed { index, height ->
    drawRect(
      if (index == ThumbAccentBar) colors.accent else colors.body,
      Offset((start + index * (barWidth + gap)) * unit, (PackThumbGrid - height) / 2 * unit),
      Size(barWidth * unit, height * unit),
    )
  }
}

private class PackArtProvider : PreviewParameterProvider<PackKind> {
  override val values = PackKind.entries.asSequence()
}

@Preview
@Composable
private fun PackArtPreview(
  @PreviewParameter(PackArtProvider::class) kind: PackKind,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    Box(Modifier.height(Theme.sizes.storeThumb).background(kind.artColor), contentAlignment = Alignment.Center) {
      PackArt(kind)
    }
  }
}

private class PackThumbProvider : PreviewParameterProvider<Pack> {
  override val values = Pack.entries.asSequence()
}

@Preview
@Composable
private fun PackThumbPreview(
  @PreviewParameter(PackThumbProvider::class) pack: Pack,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    PackThumb(pack, Modifier.width(Theme.sizes.storeThumb))
  }
}
