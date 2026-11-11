package app.bekindrewind.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MinimumTextContrast = 4.5f
private const val LuminanceOffset = 0.05f

class SleeveColorTest {
    @Test
    fun sleeveContent_onItsFill_meetsMinimumContrast() {
        SleeveColor.entries.forEach { sleeve ->
            val ratio = contrast(sleeve.fill, sleeve.content)
            assertTrue(ratio >= MinimumTextContrast, "$sleeve is $ratio")
        }
    }

    @Test
    fun sleeveContent_onItsFadedFill_meetsMinimumContrast() {
        SleeveColor.entries.forEach { sleeve ->
            val ratio = contrast(sleeve.fadedFill, sleeve.content)
            assertTrue(ratio >= MinimumTextContrast, "$sleeve faded is $ratio")
        }
    }

    @Test
    fun fadedFill_ofEverySleeve_hasNoColour() {
        SleeveColor.entries.forEach { sleeve ->
            val faded = sleeve.fadedFill
            assertEquals(faded.red, faded.green, "$sleeve")
            assertEquals(faded.green, faded.blue, "$sleeve")
        }
    }

    private fun contrast(first: Color, second: Color): Float {
        val lighter = maxOf(first.luminance(), second.luminance())
        val darker = minOf(first.luminance(), second.luminance())
        return (lighter + LuminanceOffset) / (darker + LuminanceOffset)
    }
}
