package com.pocketvcr.feature.player.ui

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.tape.CropCentre
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

private val Log = Logger.withTag("PictureSlides")

/**
 * Tells the deck of every move, and the shelf once, when the finger lifts.
 */
internal class PictureSlides(
  private val appScope: CoroutineScope,
  private val repository: TapeRepository,
  private val deck: Deck,
  private val state: StateFlow<PlayerModel.State>,
  private val tape: () -> TapeId?,
) {
  private val at = mutableMapOf<PartId, Float>()
  private var moved: PartId? = null

  /**
   * Takes each part's stored place once. After that the place is this class's, as the look is the Model's.
   */
  fun follow(parts: List<TapePart>) {
    parts.forEach { if (it.id !in at) at[it.id] = it.cropAt }
  }

  /**
   * [by] is how far the finger moved, as a share of the picture's length along the axis it slides. The picture follows
   * the finger, so the crop moves the other way over the video.
   */
  fun slide(by: Float) {
    val current = state.value
    val crop = current.cropOnScreen ?: return
    val part = current.tape.playing.getOrNull(current.deck.part) ?: return
    val kept =
      current.tape.sizes[part]
        ?.let { cropCut(it, crop) }
        ?.second ?: return
    val from = at[part] ?: CropCentre
    val to = (from - by * kept / (1f - kept)).coerceIn(0f, 1f)
    if (to == from) return
    if (moved != part) settle()
    at[part] = to
    moved = part
    deck.setCropAt(part, to)
  }

  fun settle() {
    val part = moved ?: return
    moved = null
    val id = tape() ?: return
    val to = at[part] ?: return
    appScope.launchReporting(Log, "Could not keep where a picture was slid to") { repository.setCropAt(id, part, to) }
  }
}
