package app.bekindrewind.ui.theme

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

enum class Ground {
    Paper,
    Night,
    Takeover,
    Screen,
}

val Ground.colors: Colors
    get() =
        when (this) {
            Ground.Paper -> PaperColors
            Ground.Night -> NightColors
            Ground.Takeover -> TakeoverColors
            Ground.Screen -> ScreenColors
        }

val LocalGround: ProvidableCompositionLocal<Ground> = staticCompositionLocalOf { Ground.Paper }
