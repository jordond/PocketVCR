package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.window.WindowClass
import com.pocketvcr.designsystem.window.WindowPosture
import kotlin.time.Duration.Companion.minutes

@Composable
internal fun PreviewPlayerPicture(modifier: Modifier) {
  Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF2E6F95), Color(0xFFE0A458), Color(0xFF8C2F39)))))
}

/**
 * Returns the fold across the middle of a tabletop preview, in pixels.
 */
internal fun Density.previewTabletopFold(): Rect {
  val middle = (PreviewSizes.TabletopHeight / 2).dp.toPx()
  return Rect(0f, middle, PreviewSizes.TabletopWidth.dp.toPx(), middle)
}

internal fun previewTabletopWindow(fold: Rect): WindowClass =
  WindowClass.of(
    widthDp = PreviewSizes.TabletopWidth.toFloat(),
    heightDp = PreviewSizes.TabletopHeight.toFloat(),
    posture = WindowPosture.Tabletop,
    fold = fold,
  )

internal fun previewDeckPanel(exportFraction: Float? = null): DeckPanel =
  DeckPanel(
    name = "Summer at the lake, 1994",
    sleeve = Sleeve.Teal,
    deckReadout = { "0:12:34" },
    deckStatus = "PLAY  SP",
    transport = Transport.Playing,
    pending = null,
    loaded = true,
    exportFraction = exportFraction,
    mechanism = restingMechanismPose(loaded = true),
    played = { 0.35f },
    runtime = 42.minutes,
    onDeckBounds = {},
  )
