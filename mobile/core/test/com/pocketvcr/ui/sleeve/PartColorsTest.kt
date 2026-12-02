package com.pocketvcr.ui.sleeve

import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.designsystem.theme.SleeveColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PartColorsTest {
  @Test
  fun partColors_tapeOfOne_isTheSleeveColour() {
    assertEquals(listOf(SleeveColor.Teal), partColors(Sleeve.Teal, 1))
  }

  @Test
  fun partColors_noVideos_isEmpty() {
    assertTrue(partColors(Sleeve.Magenta, 0).isEmpty())
  }

  @Test
  fun partColors_sixVideos_followTheSleeveOrderFromVideoOnesColour() {
    assertEquals(
      listOf(
        SleeveColor.Yellow,
        SleeveColor.InkSoft,
        SleeveColor.Orange,
        SleeveColor.Lime,
        SleeveColor.Magenta,
        SleeveColor.Teal,
      ),
      partColors(Sleeve.Yellow, 6),
    )
  }

  @Test
  fun partColors_pastSix_theOtherColoursComeRoundAgainWithoutVideoOnes() {
    val colors = partColors(Sleeve.Magenta, 12)

    assertEquals(SleeveColor.Teal, colors[6])
    assertEquals(colors.subList(1, 6), colors.subList(6, 11))
    assertEquals(SleeveColor.Teal, colors[11])
    assertEquals(1, colors.count { it == SleeveColor.Magenta })
  }

  @Test
  fun partColors_everySleeve_startsWithItsOwnColourAndNeverPutsTheSameColourOnNeighbours() {
    Sleeve.entries.forEach { sleeve ->
      val colors = partColors(sleeve, 12)

      assertEquals(sleeve.color, colors.first())
      assertEquals(1, colors.count { it == sleeve.color })
      assertTrue(colors.zipWithNext().none { (a, b) -> a == b })
      assertEquals(SleeveColor.entries.toSet(), colors.take(6).toSet())
    }
  }
}
