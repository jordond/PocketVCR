package app.bekindrewind.ui.theme

import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertTrue

private const val MinimumTextContrast = 4.5f

class SleeveColorTest {
    @Test
    fun sleeveContent_onItsFill_meetsMinimumContrast() {
        SleeveColor.entries.forEach { sleeve ->
            val lighter = maxOf(sleeve.fill.luminance(), sleeve.content.luminance())
            val darker = minOf(sleeve.fill.luminance(), sleeve.content.luminance())
            val ratio = (lighter + 0.05f) / (darker + 0.05f)
            assertTrue(ratio >= MinimumTextContrast, "$sleeve is $ratio")
        }
    }
}
