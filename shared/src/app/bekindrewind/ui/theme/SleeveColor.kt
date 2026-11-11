package app.bekindrewind.ui.theme

import androidx.compose.ui.graphics.Color

enum class SleeveColor(val fill: Color, val content: Color) {
    Magenta(Palette.magenta, Palette.white),
    Teal(Palette.teal, Palette.white),
    Yellow(Palette.yellow, Palette.ink),
    InkSoft(Palette.inkSoft, Palette.white),
}

private const val RedWeight = 0.213f
private const val GreenWeight = 0.715f
private const val BlueWeight = 0.072f

/**
 * The fill of a sleeve whose video is missing: the sleeve's colour with the saturation removed,
 * using the same weights as a saturation colour matrix so it matches a desaturated thumbnail.
 */
val SleeveColor.fadedFill: Color
    get() {
        val grey = RedWeight * fill.red + GreenWeight * fill.green + BlueWeight * fill.blue
        return Color(grey, grey, grey)
    }
