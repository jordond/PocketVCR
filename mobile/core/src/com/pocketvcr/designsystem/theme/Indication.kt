package com.pocketvcr.designsystem.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.launch

/**
 * Fills what a pointer is over the same way as what is pressed.
 */
internal data class PressFill(
  private val color: Color,
) : IndicationNodeFactory {
  override fun create(interactionSource: InteractionSource): DelegatableNode = PressFillNode(interactionSource, color)
}

private class PressFillNode(
  private val interactionSource: InteractionSource,
  private val color: Color,
) : Modifier.Node(),
  DrawModifierNode {
  private var pressCount = 0

  override fun onAttach() {
    coroutineScope.launch {
      interactionSource.interactions.collect { interaction ->
        when (interaction) {
          is PressInteraction.Press, is HoverInteraction.Enter -> {
            pressCount++
          }
          is PressInteraction.Release, is PressInteraction.Cancel, is HoverInteraction.Exit -> {
            pressCount = (pressCount - 1).coerceAtLeast(0)
          }
        }
        invalidateDraw()
      }
    }
  }

  override fun ContentDrawScope.draw() {
    if (pressCount > 0) drawRect(color)
    drawContent()
  }
}
