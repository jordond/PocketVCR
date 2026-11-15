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
  )

internal val TakeoverColors = PaperColors.copy(ground = Palette.yellow)

internal val ScreenColors = NightColors.copy(ground = Palette.black)

internal val DeckTakeoverColors =
  NightColors.copy(
    ground = Palette.tealDeep,
    contentMuted = Palette.paper,
    surface = Palette.ink,
    secondary = Palette.yellow,
  )

internal val FormatTakeoverColors = NightColors.copy(ground = Palette.inkSoft, surface = Palette.ink)

internal val SleeveTakeoverColors = PaperColors.copy(ground = Palette.tealLight, contentMuted = Palette.ink)

internal val SoundTakeoverColors =
  NightColors.copy(
    ground = Palette.magenta,
    content = Palette.white,
    contentMuted = Palette.white,
    surface = Palette.magentaDeep,
    primary = Palette.yellow,
    onPrimary = Palette.ink,
    primaryText = Palette.yellow,
  )
