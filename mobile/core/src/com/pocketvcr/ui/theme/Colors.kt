package com.pocketvcr.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class Colors(
  val ground: Color,
  val content: Color,
  val contentMuted: Color,
  val outline: Color,
  val shadow: Color,
  val surface: Color,
  val primary: Color,
  val onPrimary: Color,
  val primaryText: Color,
  val secondary: Color,
  val onSecondary: Color,
  val highlight: Color,
  val onHighlight: Color,
  val danger: Color,
  val onDanger: Color,
  val focusRing: Color,
  val scrim: Color,
  /** The band at the foot of a screen that holds its main action: a bold colour that stands apart from the ground. */
  val footStrip: Color,
  val onFootStrip: Color,
  /** The offset copy of a title behind it, in a colour that stands apart from the ground and the title. */
  val titleEcho: Color,
) {
  fun contentFor(fill: Color): Color =
    when (fill) {
      primary -> onPrimary
      secondary -> onSecondary
      highlight -> onHighlight
      danger -> onDanger
      else -> content
    }
}

internal val PaperColors =
  Colors(
    ground = Palette.paper,
    content = Palette.ink,
    contentMuted = Palette.mutedOnPaper,
    outline = Palette.ink,
    shadow = Palette.ink,
    surface = Palette.white,
    primary = Palette.magenta,
    onPrimary = Palette.white,
    primaryText = Palette.magentaDeep,
    secondary = Palette.teal,
    onSecondary = Palette.white,
    highlight = Palette.yellow,
    onHighlight = Palette.ink,
    danger = Palette.dangerOnPaper,
    onDanger = Palette.white,
    focusRing = Palette.magenta,
    scrim = Palette.scrim,
    footStrip = Palette.yellow,
    onFootStrip = Palette.ink,
    titleEcho = Palette.magenta,
  )

internal val NightColors =
  Colors(
    ground = Palette.ink,
    content = Palette.paper,
    contentMuted = Palette.mutedOnInk,
    outline = Palette.paper,
    shadow = Palette.inkDeep,
    surface = Palette.inkSoft,
    primary = Palette.magenta,
    onPrimary = Palette.white,
    primaryText = Palette.magentaLight,
    secondary = Palette.tealLight,
    onSecondary = Palette.ink,
    highlight = Palette.yellow,
    onHighlight = Palette.ink,
    danger = Palette.dangerOnInk,
    onDanger = Palette.ink,
    focusRing = Palette.yellow,
    scrim = Palette.scrim,
    footStrip = Palette.yellow,
    onFootStrip = Palette.ink,
    titleEcho = Palette.magenta,
  )

internal val TakeoverColors =
  PaperColors.copy(ground = Palette.yellow, footStrip = Palette.tealLight, titleEcho = Palette.white)

internal val ScreenColors = NightColors.copy(ground = Palette.black)

internal val DeckTakeoverColors =
  NightColors.copy(
    ground = Palette.tealDeep,
    contentMuted = Palette.paper,
    surface = Palette.ink,
    secondary = Palette.yellow,
    titleEcho = Palette.ink,
  )

internal val FormatTakeoverColors = NightColors.copy(ground = Palette.inkSoft, surface = Palette.ink)

internal val SleeveTakeoverColors =
  PaperColors.copy(
    ground = Palette.tealLight,
    contentMuted = Palette.ink,
    titleEcho = Palette.white,
  )

internal val SoundTakeoverColors =
  NightColors.copy(
    ground = Palette.magenta,
    content = Palette.white,
    contentMuted = Palette.white,
    surface = Palette.magentaDeep,
    primary = Palette.yellow,
    onPrimary = Palette.ink,
    primaryText = Palette.yellow,
    footStrip = Palette.ink,
    onFootStrip = Palette.white,
    titleEcho = Palette.ink,
  )

/**
 * The muted colour of paper does not read on a colour ground, so a card on it provides the paper
 * colours again. Nor does the magenta focus ring, which is ink here and magenta again in a card.
 */
internal val CounterColors =
  PaperColors.copy(
    ground = Palette.magentaLight,
    contentMuted = Palette.ink,
    focusRing = Palette.ink,
    titleEcho = Palette.white,
  )

internal val AisleColors =
  PaperColors.copy(
    ground = Palette.tealLight,
    contentMuted = Palette.ink,
    focusRing = Palette.ink,
    titleEcho = Palette.white,
  )

internal val TillColors =
  PaperColors.copy(
    ground = Palette.yellow,
    contentMuted = Palette.ink,
    focusRing = Palette.ink,
    footStrip = Palette.tealLight,
    titleEcho = Palette.white,
  )
