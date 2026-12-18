package com.pocketvcr.feature.player.ui

import androidx.compose.ui.ImageComposeScene
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerCoverEffectTest {
  private val calls = mutableListOf<String>()

  private fun showAndDispose(covered: Boolean) {
    val scene =
      ImageComposeScene(width = 8, height = 8) {
        PlayerCoverEffect(Unit, { covered }, onShown = { calls += "shown" }, onCovered = { calls += "covered" })
      }
    scene.render()
    scene.close()
  }

  @Test
  fun dispose_withThePlayerStillOnTop_letsGoOfNothing() {
    showAndDispose(covered = false)

    assertEquals(listOf("shown"), calls)
  }

  @Test
  fun dispose_underAnotherScreen_isCovered() {
    showAndDispose(covered = true)

    assertEquals(listOf("shown", "covered"), calls)
  }
}
