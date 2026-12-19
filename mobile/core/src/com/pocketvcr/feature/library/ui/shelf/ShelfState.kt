package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.VideoLoss
import com.pocketvcr.core.model.tape.lossOf
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.stickerOn
import com.pocketvcr.feature.library.ui.common.TapeSummary
import com.pocketvcr.feature.library.ui.common.summary
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Phase
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.State

internal val State.content: ShelfContent
  get() =
    when {
      phase == Phase.Failed -> ShelfContent.Failed
      spinner -> ShelfContent.Spinner
      phase == Phase.Loading -> ShelfContent.Blank
      tapes.isEmpty() -> ShelfContent.Empty
      else -> ShelfContent.Tapes
    }

internal val State.spinner: Boolean
  get() = phase == Phase.Loading && slow

internal val State.sticker: TapeId?
  get() = stickerOn(tapes, missing)

internal val State.askingOutside: Boolean
  get() = asking?.id in outside

/**
 * Sets [State.missing] and [State.outside], and nothing else may. A set that has not changed keeps
 * its instance, so what takes it does not recompose.
 */
internal fun State.withLosses(
  gone: Map<TapeId, Set<PartId>> = goneParts,
  outsideGone: Map<TapeId, Set<PartId>> = outsideParts,
): State {
  val all =
    tapes
      .filter { it.lossOf(gone[it.id].orEmpty()) == VideoLoss.All }
      .mapTo(mutableSetOf()) { it.id }
  val outsideAll = all.filterTo(mutableSetOf()) { it in outsideGone }
  return copy(
    goneParts = gone,
    outsideParts = outsideGone,
    missing = if (all == missing) missing else all,
    outside = if (outsideAll == outside) outside else outsideAll,
  )
}

/**
 * Sets [State.summaries], and nothing else may. A map that has not changed keeps its instance, so
 * what takes it does not recompose.
 */
internal fun State.withSummaries(): State {
  val next = tapes.associate { it.id to summaryOf(it) }
  return if (next == summaries) this else copy(summaries = next)
}

internal fun State.lossOf(tape: Tape): VideoLoss = tape.lossOf(goneParts[tape.id].orEmpty())

private fun State.summaryOf(tape: Tape): TapeSummary =
  tape.summary(
    goneParts[tape.id].orEmpty(),
    adds.notAddedTo(tape),
    unmade[tape.id].orEmpty(),
    adds.failed[tape.id].orEmpty(),
    copyOnlyParts[tape.id].orEmpty(),
    outsideParts[tape.id].orEmpty(),
  )

/**
 * Takes the shelf read as [tapes] in [order]. While [expecting], a tape that was not there before is
 * the one a picked video is being made into, and waits to be taped on. A tape on the first read was
 * there already.
 */
internal fun State.loaded(
  order: ShelfOrder,
  tapes: List<Tape>,
  expecting: Boolean,
): State {
  val known = this.tapes.mapTo(mutableSetOf()) { it.id }
  val made = tapes.firstOrNull { it.id !in known }?.takeIf { expecting && phase == Phase.Loaded }
  return copy(
    phase = Phase.Loaded,
    order = order,
    tapes = tapes,
    actionsFor = actionsFor?.let { open -> tapes.firstOrNull { it.id == open.id } },
    incoming = incoming ?: made?.let { ShelfModel.Incoming(it.id) },
  ).withLosses()
}

internal fun State.withFound(found: ShelfLosses.Found): State {
  val next = withLosses(found.gone, found.outside)
  return next
    .copy(
      asking = asking?.takeIf { it.id in next.missing },
      copyOnlyParts = if (found.copyOnly == copyOnlyParts) copyOnlyParts else found.copyOnly,
    ).withSummaries()
}
