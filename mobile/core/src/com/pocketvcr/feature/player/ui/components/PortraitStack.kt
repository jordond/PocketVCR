package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.television.TelevisionMeasure
import com.pocketvcr.ui.hardware.television.TelevisionStance
import com.pocketvcr.ui.hardware.television.televisionJoinOverlap
import com.pocketvcr.ui.hardware.television.televisionMeasure

/**
 * Of the television's height lying wide at the column's full width. It is the same whichever way the television stands,
 * so standing it up never starts the column scrolling.
 */
private const val MinTelevisionShare = 0.6f

/**
 * While [remoteOut] everything stays where it was with the remote in, and the taller remote scrolls into view. A
 * [joined] set's television stands straight on the deck, and all the height left over is above the television.
 */
@Composable
internal fun PortraitStack(
  remoteOut: Boolean,
  joined: Boolean,
  onRoom: (DpSize) -> Unit,
  header: @Composable () -> Unit,
  television: @Composable () -> Unit,
  deck: @Composable () -> Unit,
) {
  val measure = televisionMeasure()
  val widest = Theme.sizes.playerTelevisionMax
  val shadow = Theme.elevation.lg
  val gap = Theme.spacing.sm
  val bleed = (Theme.spacing.screenSide - Theme.spacing.xs).coerceAtLeast(0.dp)
  val overlap = if (joined) televisionJoinOverlap() else null
  val deckIn = remember { DeckIn() }
  // One policy for as long as what it measures from is the same, so recomposing the stack does not measure it again.
  val policy =
    remember(remoteOut, measure, onRoom, widest, shadow, gap, bleed, overlap, deckIn) {
      portraitStackPolicy(remoteOut, measure, onRoom, widest, shadow, gap, bleed, overlap, deckIn)
    }
  BoxWithConstraints(Modifier.fillMaxSize()) {
    Layout(
      contents = listOf(header, television, deck),
      modifier =
        Modifier
          .verticalScroll(rememberScrollState())
          .heightIn(min = if (constraints.hasBoundedHeight) maxHeight else 0.dp)
          .safeDrawingPadding()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      measurePolicy = policy,
    )
  }
}

// Keeps the deck's height with the remote in while the remote is out.
private class DeckIn {
  var height: Int = 0
}

private fun portraitStackPolicy(
  remoteOut: Boolean,
  measure: TelevisionMeasure,
  onRoom: (DpSize) -> Unit,
  widest: Dp,
  shadow: Dp,
  gap: Dp,
  bleed: Dp,
  overlap: Dp?,
  deckIn: DeckIn,
) = MultiContentMeasurePolicy { (headers, televisions, decks), constraints ->
  val loose = constraints.copy(minWidth = 0, minHeight = 0)
  val header = headers.first().measure(loose)
  val deck = decks.first().measure(loose)
  if (!remoteOut || deckIn.height == 0) deckIn.height = deck.height
  val viewport = constraints.minHeight
  val under = overlap?.roundToPx() ?: 0
  // Joined, the only gap is the one over the television.
  val gaps = gap.roundToPx() * (if (overlap == null) 2 else 1) - under
  // The television's modifier caps its width and leaves room at its end for its shadow.
  val reach = constraints.maxWidth + bleed.roundToPx() * 2
  val widthAtFull = minOf(reach.toDp(), widest) - shadow
  val shortest = (measure.height(widthAtFull, TelevisionStance.Wide).toPx() * MinTelevisionShare).toInt()
  val room = maxOf(viewport - header.height - deckIn.height - gaps, shortest)
  onRoom(DpSize(widthAtFull, room.toDp()))
  // The same height whichever way it stands, so a television that is turning is held to it throughout.
  val television = televisions.first().measure(loose.copy(maxWidth = reach, maxHeight = room))
  val spare = maxOf(viewport - header.height - television.height - deckIn.height, gaps)
  val televisionTop = header.height + if (overlap == null) spare / 2 else spare + under
  val deckTop = header.height + television.height + spare
  val width = constraints.maxWidth
  layout(width, maxOf(viewport, deckTop + deck.height)) {
    header.place((width - header.width) / 2, 0)
    television.place((width - television.width) / 2, televisionTop)
    deck.place((width - deck.width) / 2, deckTop)
  }
}
