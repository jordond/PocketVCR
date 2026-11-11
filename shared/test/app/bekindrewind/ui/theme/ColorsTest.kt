package app.bekindrewind.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MinimumTextContrast = 4.5f

class ColorsTest {
    @Test
    fun textRoles_onEveryGround_meetMinimumContrast() {
        Ground.entries.forEach { ground ->
            val colors = ground.colors
            val pairs =
                mapOf(
                    "content on ground" to (colors.content to colors.ground),
                    "contentMuted on ground" to (colors.contentMuted to colors.ground),
                    "content on surface" to (colors.content to colors.surface),
                    "onPrimary on primary" to (colors.onPrimary to colors.primary),
                    "onSecondary on secondary" to (colors.onSecondary to colors.secondary),
                    "onHighlight on highlight" to (colors.onHighlight to colors.highlight),
                    "onDanger on danger" to (colors.onDanger to colors.danger),
                )
            pairs.forEach { (name, pair) ->
                val ratio = contrast(pair.first, pair.second)
                assertTrue(ratio >= MinimumTextContrast, "$ground: $name is $ratio")
            }
        }
    }

    @Test
    fun accentTextRoles_onPaperAndNight_meetMinimumContrast() {
        listOf(Ground.Paper, Ground.Night).forEach { ground ->
            val colors = ground.colors
            listOf(colors.primaryText, colors.danger).forEach { text ->
                val ratio = contrast(text, colors.ground)
                assertTrue(ratio >= MinimumTextContrast, "$ground: $text is $ratio")
            }
        }
    }

    @Test
    fun contentFor_accentFill_returnsItsOnColour() {
        val colors = Ground.Night.colors
        assertEquals(colors.onPrimary, colors.contentFor(colors.primary))
        assertEquals(colors.onSecondary, colors.contentFor(colors.secondary))
        assertEquals(colors.onHighlight, colors.contentFor(colors.highlight))
        assertEquals(colors.onDanger, colors.contentFor(colors.danger))
    }

    @Test
    fun contentFor_unknownFill_returnsContent() {
        val colors = Ground.Paper.colors
        assertEquals(colors.content, colors.contentFor(colors.surface))
    }

    private fun contrast(first: Color, second: Color): Float {
        val lighter = maxOf(first.luminance(), second.luminance())
        val darker = minOf(first.luminance(), second.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
