package com.pocketvcr.feature.deck.ui.components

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
import com.pocketvcr.ui.components.TelevisionMeasure
import com.pocketvcr.ui.components.TelevisionStance
import com.pocketvcr.ui.components.televisionJoinOverlap
import com.pocketvcr.ui.components.televisionMeasure
import com.pocketvcr.ui.theme.Theme

/**
 * The shortest the television gets, as a share of its height lying wide at the column's full width,
 * before the column scrolls instead of narrowing it further. It is the same height whichever way
 * the television stands, so standing it up never starts the column scrolling.
 */
private const val MinTelevisionShare = 0.6f

/**
 * The portrait player, top to bottom: the header, the television and the deck with the row under
 * it. The television reaches past the column's side margins to within a small margin of the
 * window's edges, so the picture is as large as the width allows, up to `playerTelevisionMax`, and
 * takes its height from that width. The header stays at the top, the deck at the bottom, and the height left over is
 * shared equally between the two gaps, so a tall window is filled and not bunched at the top.
 *
 * Where the window is too short for the television at full width, it narrows to fit, down to
 * [MinTelevisionShare] of the wide set's height there; shorter than that the column scrolls. The
 * television has that height whichever way it stands, and [onRoom] is told it and the width, which
 * is what its stance is chosen from. While the remote is
 * out ([remoteOut], from the moment it starts up to the moment it is back down), everything stays
 * where it was with the remote in, and the remote, which is taller than the deck, reaches below it
 * and scrolls into view.
 *
 * A [joined] set is one box: its television stands straight on the deck, which reaches up under it
 * over the room for a stand, and all the height left over is above the television.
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
  // How far past the column's margins the television reaches on each side.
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

/** The deck's height with the remote in, which the layout keeps while the remote is out. */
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
  /** How far the television reaches past the column on each side. */
  bleed: Dp,
  /** How far the deck reaches up under a television it is joined to, or null where the two stand apart. */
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
