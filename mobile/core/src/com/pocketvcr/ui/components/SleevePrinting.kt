package com.pocketvcr.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.sticker_boom
import com.pocketvcr.resources.sticker_directors_cut
import com.pocketvcr.resources.sticker_do_not_tape_over
import com.pocketvcr.resources.sticker_dont_watch_alone
import com.pocketvcr.resources.sticker_feel_the_burn
import com.pocketvcr.resources.sticker_first_dance
import com.pocketvcr.resources.sticker_happy_tears
import com.pocketvcr.resources.sticker_just_married
import com.pocketvcr.resources.sticker_keep_forever
import com.pocketvcr.resources.sticker_leg_day
import com.pocketvcr.resources.sticker_lights_off
import com.pocketvcr.resources.sticker_midnight
import com.pocketvcr.resources.sticker_no_pain_no_gain
import com.pocketvcr.resources.sticker_no_stunt_double
import com.pocketvcr.resources.sticker_non_stop
import com.pocketvcr.resources.sticker_part_two
import com.pocketvcr.resources.sticker_personal_best
import com.pocketvcr.resources.sticker_scary
import com.pocketvcr.resources.sticker_sleep_tight
import com.pocketvcr.resources.sticker_sweat_it_out
import com.pocketvcr.resources.sticker_the_big_day
import com.pocketvcr.resources.sticker_the_speeches
import com.pocketvcr.resources.sticker_thirty_minutes
import com.pocketvcr.resources.sticker_uncut
import com.pocketvcr.ui.theme.Palette
import com.pocketvcr.ui.theme.SleeveColor
import org.jetbrains.compose.resources.StringResource

private const val ColorMatrixFull = 255f

/** The band of a genre sleeve, which is as high as the plain sleeve's stripe and repeats along it. */
@Immutable
internal sealed interface SleeveBand {
  /** Upright blocks. Each run is a colour and its width, as a share of the band's height. */
  data class Blocks(
    val runs: List<Pair<Color, Float>>,
  ) : SleeveBand

  /** Hazard stripes at 45 degrees, each [width] of the band's height wide. */
  data class Hazard(
    val first: Color,
    val second: Color,
    val width: Float,
  ) : SleeveBand
}

/** The colours a genre prints a sleeve in. A plain sleeve has none and takes the theme's. */
@Immutable
internal class SleeveInk(
  val body: Color,
  val ink: Color,
  /** The tape length at the head of the sleeve. */
  val print: Color,
  val mute: Color,
  /** The outline of the picture and the rules around the band. */
  val frame: Color,
  val band: SleeveBand,
  val accent: Color,
  /** What the genre does to the picture. */
  val picture: ColorFilter,
)

/** A genre's sleeves, one per [SleeveColor] in its order, or null for a plain sleeve. */
internal fun SleeveStyle.ink(color: SleeveColor): SleeveInk? =
  when (this) {
    SleeveStyle.Plain -> null
    SleeveStyle.Horror -> HorrorInks[color.ordinal]
    SleeveStyle.Action -> ActionInks[color.ordinal]
    SleeveStyle.Workout -> WorkoutInks[color.ordinal]
    SleeveStyle.Wedding -> WeddingInks[color.ordinal]
  }

private fun drip(
  color: Color,
  ground: Color,
) = SleeveBand.Blocks(listOf(color to 0.875f, ground to 0.25f, color to 0.5f, ground to 0.5f))

private fun blocks(
  first: Color,
  second: Color,
  width: Float,
) = SleeveBand.Blocks(listOf(first to width, second to width))

private fun matrix(
  saturation: Float,
  contrast: Float = 1f,
  brightness: Float = 1f,
  red: Float = 1f,
  green: Float = 1f,
  blue: Float = 1f,
): ColorFilter {
  val scale = contrast * brightness
  val shift = ColorMatrixFull * (0.5f - 0.5f * contrast) * brightness
  val levels =
    ColorMatrix(
      floatArrayOf(
        scale * red,
        0f,
        0f,
        0f,
        shift,
        0f,
        scale * green,
        0f,
        0f,
        shift,
        0f,
        0f,
        scale * blue,
        0f,
        shift,
        0f,
        0f,
        0f,
        1f,
        0f,
      ),
    )
  levels *= ColorMatrix().apply { setToSaturation(saturation) }
  return ColorFilter.colorMatrix(levels)
}

private val Drained = matrix(saturation = 0f, contrast = 1.5f, brightness = 0.8f)
private val Pushed = matrix(saturation = 1.5f, contrast = 1.3f)
private val Bright = matrix(saturation = 1.6f, brightness = 1.1f)
private val Warmed = matrix(saturation = 0.8f, brightness = 1.1f, green = 0.96f, blue = 0.82f)

private fun horror(
  band: Color,
  accent: Color,
  print: Color,
) = SleeveInk(
  body = Palette.inkDeep,
  ink = Palette.paper,
  print = print,
  mute = Palette.mutedOnInk,
  frame = print,
  band = drip(band, Palette.inkDeep),
  accent = accent,
  picture = Drained,
)

private val HorrorInks =
  listOf(
    horror(Palette.magenta, Palette.magenta, Palette.magentaLight),
    horror(Palette.tealLight, Palette.teal, Palette.tealLight),
    horror(Palette.yellow, Palette.magenta, Palette.yellow),
    horror(Palette.paper, Palette.magentaLight, Palette.mutedOnInk),
    horror(Palette.orange, Palette.magenta, Palette.orange),
    horror(Palette.lime, Palette.teal, Palette.lime),
  )

private fun action(
  stripe: Color,
  accent: Color,
) = SleeveInk(
  body = Palette.yellow,
  ink = Palette.ink,
  print = Palette.ink,
  mute = Palette.ink,
  frame = Palette.ink,
  band = SleeveBand.Hazard(stripe, Palette.yellow, width = 0.625f),
  accent = accent,
  picture = Pushed,
)

private val ActionInks =
  listOf(
    action(Palette.ink, Palette.magenta),
    action(Palette.ink, Palette.teal),
    action(Palette.magenta, Palette.ink),
    action(Palette.inkSoft, Palette.white),
    action(Palette.orange, Palette.ink),
    action(Palette.ink, Palette.lime),
  )

private fun workout(
  first: Color,
  second: Color,
  accent: Color,
) = SleeveInk(
  body = Palette.tealLight,
  ink = Palette.ink,
  print = Palette.ink,
  mute = Palette.ink,
  frame = Palette.ink,
  band = blocks(first, second, width = 0.75f),
  accent = accent,
  picture = Bright,
)

private val WorkoutInks =
  listOf(
    workout(Palette.magenta, Palette.yellow, Palette.white),
    workout(Palette.ink, Palette.yellow, Palette.magenta),
    workout(Palette.magenta, Palette.white, Palette.yellow),
    workout(Palette.inkSoft, Palette.white, Palette.magenta),
    workout(Palette.orange, Palette.white, Palette.yellow),
    workout(Palette.magenta, Palette.lime, Palette.white),
  )

private fun wedding(
  ribbon: Color,
  accent: Color,
) = SleeveInk(
  body = Palette.white,
  ink = Palette.ink,
  print = Palette.magentaDeep,
  mute = Palette.mutedOnPaper,
  frame = Palette.magentaDeep,
  band = blocks(ribbon, Palette.white, width = 0.375f),
  accent = accent,
  picture = Warmed,
)

private val WeddingInks =
  listOf(
    wedding(Palette.magentaLight, Palette.yellow),
    wedding(Palette.tealLight, Palette.yellow),
    wedding(Palette.yellow, Palette.magentaLight),
    wedding(Palette.inkSoft, Palette.magentaLight),
    wedding(Palette.orange, Palette.yellow),
    wedding(Palette.lime, Palette.magentaLight),
  )

/** Fills the draw area with [band], repeated from its left edge. */
internal fun DrawScope.drawSleeveBand(band: SleeveBand) {
  val height = size.height
  when (band) {
    is SleeveBand.Blocks -> {
      var x = 0f
      while (x < size.width) {
        band.runs.forEach { (color, share) ->
          val width = share * height
          drawRect(color, Offset(x, 0f), Size(width, height))
          x += width
        }
      }
    }
    is SleeveBand.Hazard -> {
      drawRect(band.second)
      val pitch = band.width * height * 2f
      clipRect {
        var x = -height
        while (x < size.width + height) {
          drawLine(
            color = band.first,
            start = Offset(x - height, height * 2f),
            end = Offset(x + height * 2f, -height),
            strokeWidth = band.width * height * HazardStrokeForWidth,
          )
          x += pitch
        }
      }
    }
  }
}

/** A stripe drawn at 45 degrees is this much thinner across than along the band. */
private const val HazardStrokeForWidth = 0.7071f

/** The colours of a label sticker: its fill and what is written on it. */
@Immutable
internal class StickerInk(
  val fill: Color,
  val ink: Color,
)

private val HorrorStickers =
  listOf(StickerInk(Palette.magenta, Palette.white), StickerInk(Palette.tealLight, Palette.ink))
private val ActionStickers =
  listOf(StickerInk(Palette.ink, Palette.yellow), StickerInk(Palette.magenta, Palette.white))
private val WorkoutStickers =
  listOf(StickerInk(Palette.magenta, Palette.white), StickerInk(Palette.yellow, Palette.ink))
private val WeddingStickers =
  listOf(StickerInk(Palette.magentaLight, Palette.ink), StickerInk(Palette.white, Palette.dangerOnPaper))

/** A genre's stickers alternate between its two colourings. */
internal val LabelSticker.ink: StickerInk
  get() {
    val inks =
      when (style) {
        SleeveStyle.Horror -> HorrorStickers
        SleeveStyle.Action -> ActionStickers
        SleeveStyle.Workout -> WorkoutStickers
        SleeveStyle.Wedding, SleeveStyle.Plain -> WeddingStickers
      }
    return inks[LabelSticker.of(style).indexOf(this).mod(inks.size)]
  }

val LabelSticker.text: StringResource
  get() =
    when (this) {
      LabelSticker.DontWatchAlone -> Res.string.sticker_dont_watch_alone
      LabelSticker.Midnight -> Res.string.sticker_midnight
      LabelSticker.Scary -> Res.string.sticker_scary
      LabelSticker.LightsOff -> Res.string.sticker_lights_off
      LabelSticker.DoNotTapeOver -> Res.string.sticker_do_not_tape_over
      LabelSticker.SleepTight -> Res.string.sticker_sleep_tight
      LabelSticker.NonStop -> Res.string.sticker_non_stop
      LabelSticker.Boom -> Res.string.sticker_boom
      LabelSticker.DirectorsCut -> Res.string.sticker_directors_cut
      LabelSticker.NoStuntDouble -> Res.string.sticker_no_stunt_double
      LabelSticker.Uncut -> Res.string.sticker_uncut
      LabelSticker.PartTwo -> Res.string.sticker_part_two
      LabelSticker.FeelTheBurn -> Res.string.sticker_feel_the_burn
      LabelSticker.ThirtyMinutes -> Res.string.sticker_thirty_minutes
      LabelSticker.NoPainNoGain -> Res.string.sticker_no_pain_no_gain
      LabelSticker.LegDay -> Res.string.sticker_leg_day
      LabelSticker.SweatItOut -> Res.string.sticker_sweat_it_out
      LabelSticker.PersonalBest -> Res.string.sticker_personal_best
      LabelSticker.JustMarried -> Res.string.sticker_just_married
      LabelSticker.KeepForever -> Res.string.sticker_keep_forever
      LabelSticker.FirstDance -> Res.string.sticker_first_dance
      LabelSticker.TheSpeeches -> Res.string.sticker_the_speeches
      LabelSticker.HappyTears -> Res.string.sticker_happy_tears
      LabelSticker.TheBigDay -> Res.string.sticker_the_big_day
    }
