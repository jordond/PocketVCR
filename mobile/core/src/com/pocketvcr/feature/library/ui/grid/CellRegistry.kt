package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.ui.sleeve.SleevePrint

/**
 * Reads its bounds when asked, so scrolling costs a cell nothing.
 */
@Stable
internal class CellPlace {
  var coordinates: LayoutCoordinates? = null
  var print: SleevePrint? = null

  /**
   * Gives a position not clipped to the screen, so a cell partly scrolled away keeps its size. Null once off the
   * screen.
   */
  fun origin(): CellOrigin? {
    val placed = coordinates?.takeIf { it.isAttached } ?: return null
    val print = print ?: return null
    return CellOrigin(Rect(placed.positionInRoot(), placed.size.toSize()), print)
  }
}

@Stable
internal class CellRegistry {
  private val places = mutableMapOf<DeviceVideoId, CellPlace>()

  fun join(
    id: DeviceVideoId,
    place: CellPlace,
  ) {
    places[id] = place
  }

  fun leave(
    id: DeviceVideoId,
    place: CellPlace,
  ) {
    if (places[id] === place) places.remove(id)
  }

  fun originsOf(ids: List<DeviceVideoId>): List<CellOrigin?> = ids.map(::originOf)

  fun originOf(id: DeviceVideoId?): CellOrigin? = id?.let { places[it]?.origin() }
}

internal val LocalCellRegistry = staticCompositionLocalOf { CellRegistry() }
